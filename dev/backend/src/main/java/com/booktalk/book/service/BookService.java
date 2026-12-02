package com.booktalk.book.service;

import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.client.BookSearchCondition;
import com.booktalk.book.client.BookSearchPage;
import com.booktalk.book.entity.Edition;
import com.booktalk.book.entity.Work;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.book.support.Isbn13;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 책의 핵심 서비스 (prd.md 4.2, architecture.md 4.2). 다른 도메인은 작품·판본을 이 서비스로만 얻는다.
 * 아무 도메인도 부르지 않는다(맨 아래 층). 서재 값(inMyShelf·readerCount)이 붙는 화면 응답은 BookDetailService가 만든다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookService {

    private static final List<String> UNIQUE_KEYS = List.of("uk_work_work_key", "uk_edition_isbn13");
    private static final int MAX_SAVE_ATTEMPTS = 3;

    private final BookSearchClient bookSearchClient;
    private final EditionRepository editionRepository;
    private final WorkRepository workRepository;
    private final EditionWriter editionWriter;

    /**
     * 카카오를 부르는 메서드(search·lookup·getOrCreateEdition)는 SUPPORTS: 부른 쪽 트랜잭션이 있으면 함께 쓰고,
     * 없으면 트랜잭션(=DB 연결)을 열지 않는다. 카카오 응답을 기다리는 동안(최대 5초) DB 연결을 붙잡지 않기 위해서다.
     */
    @Transactional(propagation = Propagation.SUPPORTS)
    public BookSearchPage search(BookSearchCondition condition) {
        return bookSearchClient.search(condition);
    }

    /** 우리 DB에 저장된 작품인지. 작품별 목록(대화방·추천글)이 없는 작품에 404를 주려고 쓴다. */
    public boolean existsWork(Long workId) {
        return workRepository.existsById(workId);
    }

    /**
     * 사진으로 등록한 책의 작품·판본을 새로 만든다(shelf-3d.md 5.2 B-2). 그 회원만 쓰는 행이라 같은 제목이어도 매번 새로 만든다.
     * 부른 쪽(서재 담기) 트랜잭션 안에서 저장한다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Edition createPhotoEdition(Long memberId, String title, String author) {
        Work work = workRepository.save(Work.photo(memberId, title, author));
        return editionRepository.save(Edition.photo(work, title, author));
    }

    /** 우리 DB에 저장된 판본(작품 포함). 저장되지 않았으면 빈 값. 카카오는 부르지 않는다. */
    public Optional<Edition> findEdition(String isbn13) {
        return editionRepository.findWithWorkByIsbn13(isbn13);
    }

    /** 카카오에서 ISBN13이 정확히 같은 책. 저장하지 않는다(책 상세 보기용). */
    @Transactional(propagation = Propagation.SUPPORTS)
    public Optional<BookInfo> lookup(String isbn13) {
        return bookSearchClient.findByIsbn13(isbn13);
    }

    /**
     * ISBN13으로 판본 찾기, 없으면 카카오에서 다시 조회해 작품·판본 저장 (api-spec.md 1.5).
     * 대화방 개설·서재 담기·추천글이 책을 고를 때 부른다. 프론트가 보낸 제목·저자는 쓰지 않는다.
     *
     * <p>저장은 EditionWriter의 별도 트랜잭션에서 한다. 그래서 부른 쪽 트랜잭션이 나중에 롤백돼도 작품·판본은 남는다
     * (책 정보는 누구 것도 아닌 참조 데이터라 남아도 문제없음, db-design.md 7장).
     * 돌려준 판본은 부른 쪽 영속성 컨텍스트 밖의 객체이므로, 연관관계에는 그대로 넣거나
     * getReferenceById(id)로 쓰고 같은 트랜잭션에서 다시 조회하지 않는다(MySQL 반복 읽기라 안 보일 수 있음).
     *
     * @throws BusinessException ISBN13_REQUIRED(값 없음), INVALID_INPUT(형식 틀림), NOT_FOUND(카카오에 없음),
     *                           BOOK_API_ERROR(카카오 호출 실패)
     */
    @Transactional(propagation = Propagation.SUPPORTS)
    public Edition getOrCreateEdition(String isbn13) {
        if (isbn13 == null || isbn13.isBlank()) {
            throw new BusinessException(ErrorCode.ISBN13_REQUIRED);
        }
        if (!Isbn13.isValid(isbn13)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return editionRepository.findWithWorkByIsbn13(isbn13).orElseGet(() -> createEdition(isbn13));
    }

    /**
     * 동시에 같은 책(또는 같은 작품의 다른 판본)을 저장한 요청이 먼저 커밋하면 유니크 키에 걸린다.
     * 새 트랜잭션으로 다시 하면 그 행을 읽는다. 충돌은 작품 키 한 번, 판본 키 한 번까지 날 수 있어 최대 3번 한다.
     */
    private Edition createEdition(String isbn13) {
        BookInfo info = bookSearchClient.findByIsbn13(isbn13)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        for (int attempt = 1; ; attempt++) {
            try {
                return editionWriter.saveIfAbsent(info);
            } catch (DataIntegrityViolationException e) {
                if (!isUniqueConflict(e) || attempt >= MAX_SAVE_ATTEMPTS) {
                    throw e;
                }
                log.info("작품·판본 동시 저장 충돌, 다시 시도 isbn13={} attempt={}", isbn13, attempt);
            }
        }
    }

    private static boolean isUniqueConflict(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage());
        return UNIQUE_KEYS.stream().anyMatch(message::contains);
    }
}
