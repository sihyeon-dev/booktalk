package com.booktalk.book.service;

import com.booktalk.book.client.BookInfo;
import com.booktalk.book.entity.Edition;
import com.booktalk.book.entity.Work;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.book.support.WorkKeyNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 작품·판본 저장만 하는 곳. BookService만 부른다.
 *
 * <p><b>왜 새 트랜잭션(REQUIRES_NEW)인가</b>: 같은 책을 두 사람이 동시에 처음 고르면 둘 다 "없음"을 보고 저장하다
 * 한쪽이 유니크 키(uk_work_work_key, uk_edition_isbn13)에 걸린다. 이 저장을 부른 쪽(대화방 개설·서재 담기)의
 * 트랜잭션 안에서 하면, 예외를 잡아도 그 트랜잭션이 이미 롤백 전용으로 표시되어 대화방 개설까지 실패한다.
 * 저장을 별도 트랜잭션으로 떼면 실패는 이 안에서만 롤백되고, BookService가 한 번 더 부르면 새 트랜잭션이
 * 먼저 저장된 행을 읽는다(개발_적용_가이드.md 6장).
 */
@Component
@RequiredArgsConstructor
public class EditionWriter {

    private static final int TITLE_MAX = 255;
    private static final int AUTHOR_MAX = 255;

    private final WorkRepository workRepository;
    private final EditionRepository editionRepository;

    /**
     * 판본이 있으면 그대로, 없으면 작품(없으면 새로)과 판본을 저장해 돌려준다. 작품은 함께 읽어 둔다.
     * 유니크 키에 걸리면 DataIntegrityViolationException이 그대로 나간다(이 트랜잭션만 롤백됨).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Edition saveIfAbsent(BookInfo info) {
        return editionRepository.findWithWorkByIsbn13(info.isbn13())
                .orElseGet(() -> editionRepository.saveAndFlush(Edition.create(findOrCreateWork(info), info)));
    }

    private Work findOrCreateWork(BookInfo info) {
        String workKey = WorkKeyNormalizer.workKey(info.title(), info.firstAuthor());
        return workRepository.findByWorkKey(workKey)
                .orElseGet(() -> workRepository.saveAndFlush(
                        Work.create(workKey, cut(info.title(), TITLE_MAX), cut(info.firstAuthor(), AUTHOR_MAX))));
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
