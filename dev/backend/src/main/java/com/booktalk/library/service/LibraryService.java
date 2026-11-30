package com.booktalk.library.service;

import com.booktalk.book.entity.Edition;
import com.booktalk.book.service.BookService;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.library.dto.ShelfBookAddRequest;
import com.booktalk.library.dto.ShelfBookFinishResponse;
import com.booktalk.library.dto.ShelfBookResponse;
import com.booktalk.library.dto.ShelfBookUpdateRequest;
import com.booktalk.library.dto.ShelfResponse;
import com.booktalk.library.dto.UnlockedResponse;
import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.entity.CoverSource;
import com.booktalk.library.entity.ReadStatus;
import com.booktalk.library.entity.ShelfBook;
import com.booktalk.library.entity.ShelfStage;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ReadingHistoryRepository;
import com.booktalk.library.repository.ShelfBookRepository;
import com.booktalk.library.support.ShelfProperties;
import com.booktalk.member.entity.Member;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서재 (prd.md 4.4, api-spec.md 5.1). bookshelf·shelf_book·reading_history는 이 서비스만 다룬다.
 *
 * <p>서재를 바꾸는 메서드는 모두 내 서재 행을 먼저 잠근다(lockShelf). 같은 서재의 요청이 동시에 와도
 * 책 수·꽂힌 순서·회독 수가 차례로 바뀐다. 잠금은 그 트랜잭션의 첫 조회여야 한다(MySQL 반복 읽기에서는
 * 앞서 읽은 것이 있으면 그 시점의 값이 보인다).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryService {

    /** 완독일·이번 달의 기준 시간대 (api-spec.md 1.1) */
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final BookshelfRepository bookshelfRepository;
    private final ShelfBookRepository shelfBookRepository;
    private final ReadingHistoryRepository readingHistoryRepository;
    private final BookService bookService;
    private final ShelfProperties shelfProperties;
    private final TransactionTemplate transactionTemplate;

    /** 회원가입 트랜잭션 안에서 부른다(db-design.md 7장: member 추가 + bookshelf 생성). */
    @Transactional
    public Bookshelf createShelf(Member member) {
        return bookshelfRepository.save(Bookshelf.createFor(member));
    }

    public ShelfResponse getMyShelf(Long memberId) {
        Bookshelf shelf = findShelf(memberId);
        YearMonth thisMonth = YearMonth.now(KOREA);
        ShelfResponse.Stats stats = new ShelfResponse.Stats(
                shelf.getBookCount(),
                countReadBooks(shelf),
                readingHistoryRepository.countFinished(shelf.getId(), thisMonth.atDay(1), thisMonth.atEndOfMonth()),
                shelf.getLikeCount());
        return ShelfResponse.of(shelf, stats,
                ShelfResponse.Decor.of(shelf.getMaxReadCount(), shelfProperties.stageThresholds()));
    }

    public List<ShelfBookResponse> getMyBooks(Long memberId) {
        return shelfBookRepository.findShelf(findShelf(memberId).getId()).stream()
                .map(ShelfBookResponse::from)
                .toList();
    }

    /**
     * 책 담기. 판본 찾기·저장은 BookService가 하고(없으면 카카오 조회), 서재에 꽂는 일만 트랜잭션으로 묶는다.
     * SUPPORTS: 카카오 응답을 기다리는 동안 DB 연결을 잡지 않도록 여기서는 트랜잭션을 열지 않는다
     * (개발_적용_가이드.md 6장). 작품·판본은 담기가 실패해도 남는다(db-design.md 7장).
     */
    @Transactional(propagation = Propagation.SUPPORTS)
    public ShelfBookResponse addBook(Long memberId, ShelfBookAddRequest request) {
        Edition edition = bookService.getOrCreateEdition(request.isbn13());
        return transactionTemplate.execute(status -> placeOnShelf(
                memberId, edition, request.coverSourceOrDefault(), request.readStatusOrDefault()));
    }

    private ShelfBookResponse placeOnShelf(Long memberId, Edition edition, CoverSource coverSource,
                                           ReadStatus readStatus) {
        Bookshelf shelf = lockShelf(memberId);
        if (shelfBookRepository.existsByBookshelfIdAndEditionId(shelf.getId(), edition.getId())) {
            throw new BusinessException(ErrorCode.ALREADY_IN_LIBRARY);
        }
        int lastOrder = shelfBookRepository.findMaxSortOrder(shelf.getId());
        ShelfBook shelfBook = shelfBookRepository.save(
                ShelfBook.place(shelf, edition, lastOrder + 1, coverSource));
        shelf.addBook();
        UnlockedResponse unlocked = null;
        if (readStatus == ReadStatus.DONE) {
            unlocked = recordFinish(shelf, shelfBook);
        } else {
            shelfBook.changeStatus(readStatus);
        }
        touch(shelf);
        return ShelfBookResponse.from(shelfBook, unlocked);
    }

    /** 바꿀 값만 반영한다. 완독이 아니던 책을 DONE으로 바꾸면 완독 1회다(api-spec.md 5.1). */
    @Transactional
    public ShelfBookResponse updateBook(Long memberId, Long shelfBookId, ShelfBookUpdateRequest request) {
        Bookshelf shelf = lockShelf(memberId);
        ShelfBook shelfBook = findMyBook(shelf, shelfBookId);
        if (request.isEmpty()) {
            return ShelfBookResponse.from(shelfBook);
        }
        if (request.oneLineReview() != null) {
            shelfBook.writeReview(request.oneLineReview());
        }
        if (request.coverSource() != null) {
            shelfBook.changeCover(CoverSource.valueOf(request.coverSource()));
        }
        UnlockedResponse unlocked = null;
        ReadStatus status = request.readStatus();
        if (status != null && status != shelfBook.getReadStatus()) {
            if (status == ReadStatus.DONE) {
                unlocked = recordFinish(shelf, shelfBook);
            } else {
                shelfBook.changeStatus(status);
            }
        }
        touch(shelf);
        return ShelfBookResponse.from(shelfBook, unlocked);
    }

    /** 완독(+1회). 이미 완독인 책도 다시 부르면 회독 수가 오른다(다시 완독). */
    @Transactional
    public ShelfBookFinishResponse finishBook(Long memberId, Long shelfBookId) {
        Bookshelf shelf = lockShelf(memberId);
        ShelfBook shelfBook = findMyBook(shelf, shelfBookId);
        UnlockedResponse unlocked = recordFinish(shelf, shelfBook);
        touch(shelf);
        return new ShelfBookFinishResponse(ShelfBookResponse.from(shelfBook), unlocked);
    }

    /** 받은 id가 내 책장의 책 전부와 정확히 같을 때만 1부터 다시 번호를 매긴다. */
    @Transactional
    public void saveOrder(Long memberId, List<Long> shelfBookIds) {
        Bookshelf shelf = lockShelf(memberId);
        Map<Long, ShelfBook> books = shelfBookRepository.findShelf(shelf.getId()).stream()
                .collect(Collectors.toMap(ShelfBook::getId, Function.identity()));
        Set<Long> requested = new HashSet<>(shelfBookIds);
        if (requested.size() != shelfBookIds.size() || !requested.equals(books.keySet())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "책장의 책 목록이 바뀌었습니다. 책장을 다시 불러온 뒤 옮겨 주세요.");
        }
        for (int i = 0; i < shelfBookIds.size(); i++) {
            books.get(shelfBookIds.get(i)).moveTo(i + 1);
        }
        touch(shelf);
    }

    /** 서재에서 빼기. 완독 이력은 DB의 ON DELETE CASCADE로 함께 지워진다. 성장 단계는 내려가지 않는다. */
    @Transactional
    public void removeBook(Long memberId, Long shelfBookId) {
        Bookshelf shelf = lockShelf(memberId);
        shelfBookRepository.delete(findMyBook(shelf, shelfBookId));
        shelf.removeBook();
        touch(shelf);
    }

    // ---------- 책 검색·상세 화면 조합용 조회 (architecture.md 4.2) ----------

    /** isbns 가운데 내 서재에 담긴 것. 비회원(memberId null)이면 빈 값. */
    public Set<String> findShelvedIsbns(Long memberId, Collection<String> isbns) {
        if (memberId == null || isbns.isEmpty()) {
            return Set.of();
        }
        return shelfBookRepository.findShelvedIsbns(memberId, isbns);
    }

    /** 그 작품을 한 번 이상 완독한 회원 수 */
    public long countReaders(Long workId) {
        return shelfBookRepository.countReadersByWorkId(workId);
    }

    // ---------- 내부 ----------

    /** 완독 한 번을 기록하고, 읽은 권수가 최고 기록을 넘으면 갱신한다. 단계가 올랐으면 그 단계를 알린다. */
    private UnlockedResponse recordFinish(Bookshelf shelf, ShelfBook shelfBook) {
        List<Integer> thresholds = shelfProperties.stageThresholds();
        ShelfStage before = ShelfStage.of(shelf.getMaxReadCount(), thresholds);
        readingHistoryRepository.save(shelfBook.finishReading(LocalDate.now(KOREA)));
        shelf.recordReadCount((int) countReadBooks(shelf));
        ShelfStage after = ShelfStage.of(shelf.getMaxReadCount(), thresholds);
        return UnlockedResponse.stageOnly(after != before ? after : null);
    }

    private long countReadBooks(Bookshelf shelf) {
        return shelfBookRepository.countByBookshelfIdAndReadCountGreaterThanEqual(shelf.getId(), 1);
    }

    /** 서재는 가입할 때 만들어지므로, 없으면 토큰의 회원이 DB에 없는 것이다 → 401로 토큰을 지우게 한다. */
    private Bookshelf findShelf(Long memberId) {
        return bookshelfRepository.findByMemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
    }

    private Bookshelf lockShelf(Long memberId) {
        return bookshelfRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
    }

    /** 없는 책은 404, 다른 회원의 책은 403 */
    private ShelfBook findMyBook(Bookshelf shelf, Long shelfBookId) {
        ShelfBook shelfBook = shelfBookRepository.findWithBookById(shelfBookId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!shelfBook.getBookshelf().getId().equals(shelf.getId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return shelfBook;
    }

    private void touch(Bookshelf shelf) {
        bookshelfRepository.touch(shelf.getId(), LocalDateTime.now());
    }
}
