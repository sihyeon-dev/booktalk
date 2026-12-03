package com.booktalk.library.service;

import com.booktalk.book.entity.Edition;
import com.booktalk.book.service.BookService;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.storage.FileStorage;
import com.booktalk.common.storage.UploadProperties;
import com.booktalk.library.dto.ShelfBookAddRequest;
import com.booktalk.library.dto.ShelfBookFinishResponse;
import com.booktalk.library.dto.MemberShelfResponse;
import com.booktalk.library.dto.ShelfBookResponse;
import com.booktalk.library.dto.ShelfBookUpdateRequest;
import com.booktalk.library.dto.ShelfCardResponse;
import com.booktalk.library.dto.ShelfResponse;
import com.booktalk.library.dto.ShelfUpdateRequest;
import com.booktalk.library.dto.ShelfViewResponse;
import com.booktalk.library.dto.UnlockedResponse;
import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.entity.CoverSource;
import com.booktalk.library.entity.ReadStatus;
import com.booktalk.library.entity.ShelfBook;
import com.booktalk.library.entity.ShelfStage;
import com.booktalk.library.repository.BookshelfLikeRepository;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.ReadingHistoryRepository;
import com.booktalk.library.repository.ShelfBookRepository;
import com.booktalk.library.support.CoverColor;
import com.booktalk.library.support.CoverImage;
import com.booktalk.library.support.ShelfProperties;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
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

    /** 서재 탐색 카드의 책등 미리보기 권수 (api-spec.md 5.2) */
    private static final int SPINE_PREVIEW_SIZE = 5;

    private final BookshelfRepository bookshelfRepository;
    private final ShelfBookRepository shelfBookRepository;
    private final ReadingHistoryRepository readingHistoryRepository;
    /** 서재 정보의 liked(내가 좋아요 했는지)만 읽는다. 좋아요를 바꾸는 일은 ShelfSocialService가 한다. */
    private final BookshelfLikeRepository bookshelfLikeRepository;
    private final BookService bookService;
    private final ShelfProperties shelfProperties;
    /** 꾸미기(단계·아이템·자리). 서재 정보의 decor와 완독 때 아이템 해금을 맡긴다. */
    private final ShelfDecorService shelfDecorService;
    private final TransactionTemplate transactionTemplate;
    /**
     * 비공개 서재를 관리자가 볼 수 있는지 DB 권한으로 확인한다(토큰의 권한은 발급 뒤 바뀌었을 수 있음).
     * MemberService는 가입 때 이 서비스를 부르므로(서재 생성) 거꾸로 부르면 순환 의존이 생겨 리포지토리를 직접 읽는다.
     */
    private final MemberRepository memberRepository;
    /** 표지 업로드 파일 저장소(api-spec.md 5.1). 개발·시연은 LocalFileStorage */
    private final FileStorage fileStorage;
    private final UploadProperties uploadProperties;

    /** 표지 파일을 두는 저장소 폴더 이름 → 주소 /files/covers/... */
    private static final String COVER_DIRECTORY = "covers";

    /** 회원가입 트랜잭션 안에서 부른다(db-design.md 7장: member 추가 + bookshelf 생성). */
    @Transactional
    public Bookshelf createShelf(Member member) {
        return bookshelfRepository.save(Bookshelf.createFor(member));
    }

    public ShelfResponse getMyShelf(Long memberId) {
        Bookshelf shelf = findShelf(memberId);
        return ShelfResponse.of(shelf, stats(shelf), decor(shelf));
    }

    /**
     * 내 서재 설정 변경: 공개 설정 (api-spec.md 5.1). 바꿀 값이 없으면 그대로 돌려준다.
     * 다른 변경과 같이 서재 행을 먼저 잠그고, 갱신 시각을 올린다(서재 탐색 최근 갱신순).
     */
    @Transactional
    public ShelfResponse updateMyShelf(Long memberId, ShelfUpdateRequest request) {
        Bookshelf shelf = lockShelf(memberId);
        if (!request.isEmpty()) {
            shelf.changeVisibility(request.isPublic());
            touch(shelf);
        }
        return ShelfResponse.of(shelf, stats(shelf), decor(shelf));
    }

    // ---------- 서재 탐색과 다른 사람의 서재 (api-spec.md 5.2) ----------

    /**
     * 서재 탐색: 공개이면서 책이 1권 이상인 서재. sort = RECENT(최근 갱신순, 기본) | LIKES(좋아요순).
     * 카드의 책등 미리보기는 한 번의 쿼리로 모든 카드 몫을 읽는다.
     */
    public SliceResponse<ShelfCardResponse> getShelves(String sort, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Slice<Bookshelf> shelves = "LIKES".equals(sort)
                ? bookshelfRepository.findExploreByLikes(pageable)
                : bookshelfRepository.findExploreByRecent(pageable);
        List<Long> ids = shelves.getContent().stream().map(Bookshelf::getId).toList();
        Map<Long, List<ShelfCardResponse.Spine>> spines = ids.isEmpty() ? Map.of()
                : shelfBookRepository.findRecentSpines(ids, SPINE_PREVIEW_SIZE).stream()
                        .collect(Collectors.groupingBy(ShelfBookRepository.SpineRow::getShelfId,
                                Collectors.mapping(row -> new ShelfCardResponse.Spine(row.getTitle(), row.getSpineColor()),
                                        Collectors.toList())));
        return SliceResponse.from(shelves,
                shelf -> ShelfCardResponse.of(shelf, spines.getOrDefault(shelf.getId(), List.of())));
    }

    /** 회원의 서재 번호와 공개 여부. 없는 회원이면 404(서재는 가입 때 만들어지므로 회원이 있으면 있다). */
    public MemberShelfResponse getMemberShelf(Long memberId) {
        return bookshelfRepository.findByMemberId(memberId)
                .map(MemberShelfResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    /** 다른 사람(또는 내)의 서재 정보. 비공개면 주인·관리자만 본다(아니면 403 PRIVATE_SHELF). */
    public ShelfViewResponse getShelf(Long shelfId, Long viewerId) {
        Bookshelf shelf = findViewableShelf(shelfId, viewerId);
        boolean mine = isOwner(shelf, viewerId);
        boolean liked = viewerId != null && !mine
                && bookshelfLikeRepository.existsByBookshelfIdAndMemberId(shelf.getId(), viewerId);
        return ShelfViewResponse.of(shelf, stats(shelf), decor(shelf), liked, mine);
    }

    /** 그 서재의 책장(읽기 전용, 꽂힌 순서). 권한은 서재 정보와 같다. */
    public List<ShelfBookResponse> getShelfBooks(Long shelfId, Long viewerId) {
        Bookshelf shelf = findViewableShelf(shelfId, viewerId);
        return shelfBookRepository.findShelf(shelf.getId()).stream()
                .map(ShelfBookResponse::from)
                .toList();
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

    /** 사진 책의 제목·저자 최대 길이(글자) */
    private static final int PHOTO_TITLE_MAX = 200;
    private static final int PHOTO_AUTHOR_MAX = 100;

    /**
     * 사진으로 책 등록 (shelf-3d.md 5.2 B안, api-spec.md 5.1): 표지 사진과 직접 쓴 제목(필수)·저자(선택)만으로 담는다.
     * 그 회원만 쓰는 작품·판본을 새로 만들고(ISBN 없음) 사진은 업로드 표지로 저장한다. 같은 책을 두 번 등록해도 막지 않는다.
     * 파일·입력 검사는 잠그기 전에 한다(DB 조회가 없어 잠금이 첫 조회라는 규칙은 그대로). 저장한 사진은 트랜잭션이 실패하면 지운다.
     */
    @Transactional
    public ShelfBookResponse addPhotoBook(Long memberId, MultipartFile file, String title, String author,
                                          ReadStatus readStatus) {
        CoverImage image = CoverImage.of(file, uploadProperties.coverMaxSize());
        String cleanTitle = title == null ? "" : title.strip();
        if (cleanTitle.isEmpty() || cleanTitle.length() > PHOTO_TITLE_MAX) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "책 제목을 1~" + PHOTO_TITLE_MAX + "자로 써 주세요.");
        }
        String cleanAuthor = author == null || author.isBlank() ? null : author.strip();
        if (cleanAuthor != null && cleanAuthor.length() > PHOTO_AUTHOR_MAX) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "저자는 " + PHOTO_AUTHOR_MAX + "자까지 쓸 수 있습니다.");
        }
        ReadStatus status = readStatus == null ? ReadStatus.BEFORE : readStatus;
        String coverColor = CoverColor.of(image.content()).orElse(null); // 잠그기 전에(이미지 계산은 DB와 무관)
        Bookshelf shelf = lockShelf(memberId);
        Edition edition = bookService.createPhotoEdition(memberId, cleanTitle, cleanAuthor);
        String stored = fileStorage.store(COVER_DIRECTORY, image.type().extension(), image.content());
        cleanUpFiles(stored, null);
        return placeOnShelf(shelf, edition, CoverSource.NONE, stored, coverColor, status);
    }

    private ShelfBookResponse placeOnShelf(Long memberId, Edition edition, CoverSource coverSource,
                                           ReadStatus readStatus) {
        return placeOnShelf(lockShelf(memberId), edition, coverSource, null, null, readStatus);
    }

    /** uploadedCover가 있으면 그 파일을 표지로, coverColor(그 사진의 대표 색)를 책등 색으로 쓴다(사진 등록) */
    private ShelfBookResponse placeOnShelf(Bookshelf shelf, Edition edition, CoverSource coverSource,
                                           String uploadedCover, String coverColor, ReadStatus readStatus) {
        if (shelfBookRepository.existsByBookshelfIdAndEditionId(shelf.getId(), edition.getId())) {
            throw new BusinessException(ErrorCode.ALREADY_IN_LIBRARY);
        }
        int lastOrder = shelfBookRepository.findMaxSortOrder(shelf.getId());
        ShelfBook shelfBook = shelfBookRepository.save(
                ShelfBook.place(shelf, edition, lastOrder + 1, coverSource));
        if (uploadedCover != null) {
            shelfBook.useUploadedCover(uploadedCover, coverColor);
        }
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
            String uploaded = shelfBook.uploadedCoverUrl();
            shelfBook.changeCover(CoverSource.valueOf(request.coverSource()));
            cleanUpFiles(null, uploaded); // 올린 표지에서 카카오·기본 표지로 바꾸면 그 파일은 커밋 뒤 지운다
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
        ShelfBook shelfBook = findMyBook(shelf, shelfBookId);
        cleanUpFiles(null, shelfBook.uploadedCoverUrl());
        shelfBookRepository.delete(shelfBook);
        shelf.removeBook();
        touch(shelf);
    }

    /**
     * 표지 업로드(api-spec.md 5.1): 검사한 이미지를 서버가 정한 이름으로 저장하고 표지 출처를 UPLOAD로 바꾼다.
     * 파일 검사는 잠그기 전에 한다(DB 조회가 없어 잠금이 첫 조회라는 규칙은 그대로). 이전에 올린 표지 파일은
     * 커밋 뒤 지우고, 트랜잭션이 실패하면 방금 저장한 파일을 지운다.
     */
    @Transactional
    public ShelfBookResponse uploadCover(Long memberId, Long shelfBookId, MultipartFile file) {
        CoverImage image = CoverImage.of(file, uploadProperties.coverMaxSize());
        String coverColor = CoverColor.of(image.content()).orElse(null); // 새 표지의 색으로 책등 색도 바꾼다
        Bookshelf shelf = lockShelf(memberId);
        ShelfBook shelfBook = findMyBook(shelf, shelfBookId);
        String previous = shelfBook.uploadedCoverUrl();
        String stored = fileStorage.store(COVER_DIRECTORY, image.type().extension(), image.content());
        cleanUpFiles(stored, previous);
        shelfBook.useUploadedCover(stored, coverColor);
        touch(shelf);
        return ShelfBookResponse.from(shelfBook);
    }

    /**
     * 파일은 DB 트랜잭션에 묶이지 않으므로 끝난 결과를 보고 정리한다: 커밋되면 더 쓰지 않는 파일(stale)을,
     * 되돌려지면 이번에 새로 저장한 파일(created)을 지운다. 둘 다 null이면 아무것도 하지 않는다.
     */
    private void cleanUpFiles(String created, String stale) {
        if (created == null && stale == null) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                fileStorage.delete(status == STATUS_COMMITTED ? stale : created);
            }
        });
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

    /**
     * 완독 한 번을 기록하고, 읽은 권수가 최고 기록을 넘으면 갱신한다. 단계가 올랐으면 그 단계를,
     * 새로 열린 아이템이 있으면 그 아이템을 알린다(같은 트랜잭션·서재 잠금 안).
     */
    private UnlockedResponse recordFinish(Bookshelf shelf, ShelfBook shelfBook) {
        List<Integer> thresholds = shelfProperties.stageThresholds();
        ShelfStage before = ShelfStage.of(shelf.getMaxReadCount(), thresholds);
        readingHistoryRepository.save(shelfBook.finishReading(LocalDate.now(KOREA)));
        shelf.recordReadCount((int) countReadBooks(shelf));
        ShelfStage after = ShelfStage.of(shelf.getMaxReadCount(), thresholds);
        return new UnlockedResponse(after != before ? after : null, shelfDecorService.unlockNewItems(shelf));
    }

    private ShelfResponse.Stats stats(Bookshelf shelf) {
        YearMonth thisMonth = YearMonth.now(KOREA);
        return new ShelfResponse.Stats(
                shelf.getBookCount(),
                countReadBooks(shelf),
                readingHistoryRepository.countFinished(shelf.getId(), thisMonth.atDay(1), thisMonth.atEndOfMonth()),
                shelf.getLikeCount());
    }

    private ShelfResponse.Decor decor(Bookshelf shelf) {
        return shelfDecorService.decor(shelf);
    }

    /**
     * 없는 서재 404 → 비공개인데 주인·관리자가 아니면 403 PRIVATE_SHELF (비회원 포함).
     * 좋아요·방명록(ShelfSocialService)도 같은 규칙을 쓰도록 패키지 안에 연다.
     */
    Bookshelf findViewableShelf(Long shelfId, Long viewerId) {
        Bookshelf shelf = bookshelfRepository.findWithMemberById(shelfId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!shelf.isPublicShelf() && !isOwner(shelf, viewerId) && !isAdmin(viewerId)) {
            throw new BusinessException(ErrorCode.PRIVATE_SHELF);
        }
        return shelf;
    }

    static boolean isOwner(Bookshelf shelf, Long viewerId) {
        return viewerId != null && shelf.getMember().getId().equals(viewerId);
    }

    boolean isAdmin(Long viewerId) {
        return viewerId != null && memberRepository.findById(viewerId)
                .map(member -> member.getRole() == Role.ADMIN)
                .orElse(false);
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
