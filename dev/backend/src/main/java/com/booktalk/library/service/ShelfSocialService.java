package com.booktalk.library.service;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.response.PageResponse;
import com.booktalk.library.dto.GuestbookResponse;
import com.booktalk.library.dto.ShelfLikeResponse;
import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.entity.BookshelfLike;
import com.booktalk.library.entity.Guestbook;
import com.booktalk.library.repository.BookshelfLikeRepository;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.library.repository.GuestbookRepository;
import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 서재 좋아요·방명록 (prd.md 4.5, api-spec.md 5.2). bookshelf_like·guestbook은 이 서비스만 다룬다.
 * 서재를 볼 수 있는지(비공개는 주인·관리자)는 LibraryService와 같은 규칙을 쓴다.
 *
 * <p>좋아요·취소는 그 서재 행을 먼저 잠근다(lockShelf, 트랜잭션의 첫 조회). 같은 회원이 동시에 여러 번 눌러도
 * 차례로 처리되어 둘째부터는 409가 되고, 좋아요 수(bookshelf.like_count)는 한 문장(+1/-1)으로 바꿔 어긋나지 않는다.
 * 잠그지 않으면 같은 유니크 키의 동시 insert가 InnoDB 교착(deadlock)으로 500이 된다(테스트로 확인).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShelfSocialService {

    private static final String LIKE_UNIQUE_KEY = "uk_bookshelf_like_shelf_member";

    private final LibraryService libraryService;
    private final BookshelfRepository bookshelfRepository;
    private final BookshelfLikeRepository bookshelfLikeRepository;
    private final GuestbookRepository guestbookRepository;
    /** LibraryService와 같은 이유(MemberService ↔ 서재 순환 의존)로 리포지토리를 직접 읽는다. */
    private final MemberRepository memberRepository;

    // ---------- 좋아요 ----------

    /**
     * 좋아요. 볼 수 없는 서재(비공개)는 403 PRIVATE_SHELF, 내 서재는 400 SELF_LIKE,
     * 이미 눌렀으면 409 ALREADY_LIKED(유니크 키가 동시 요청까지 막는다).
     */
    @Transactional
    public ShelfLikeResponse like(Long shelfId, Long memberId) {
        lockShelf(shelfId);
        Bookshelf shelf = libraryService.findViewableShelf(shelfId, memberId);
        if (LibraryService.isOwner(shelf, memberId)) {
            throw new BusinessException(ErrorCode.SELF_LIKE);
        }
        Member member = loginMember(memberId);
        if (bookshelfLikeRepository.existsByBookshelfIdAndMemberId(shelfId, memberId)) {
            throw alreadyLiked();
        }
        // 잠금으로 줄을 세웠으므로 여기 오는 일은 없어야 하지만, 유니크 키가 마지막으로 지킨다.
        try {
            bookshelfLikeRepository.saveAndFlush(BookshelfLike.of(shelf, member));
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(LIKE_UNIQUE_KEY)) {
                throw alreadyLiked();
            }
            throw e;
        }
        bookshelfRepository.increaseLikeCount(shelfId);
        return new ShelfLikeResponse(bookshelfRepository.findLikeCount(shelfId), true);
    }

    /**
     * 좋아요 취소(204). 누르지 않았던 서재면 아무것도 하지 않는다(두 번 눌러도 같은 결과).
     * 서재가 비공개로 바뀌었어도 내가 누른 좋아요는 거둘 수 있게 공개 여부는 보지 않는다.
     */
    @Transactional
    public void unlike(Long shelfId, Long memberId) {
        lockShelf(shelfId);
        if (bookshelfLikeRepository.deleteByShelfAndMember(shelfId, memberId) > 0) {
            bookshelfRepository.decreaseLikeCount(shelfId);
        }
    }

    // ---------- 방명록 ----------

    /** 방명록 한 페이지, 최신순. 권한은 서재 정보와 같다(비공개는 주인·관리자). */
    public PageResponse<GuestbookResponse> getGuestbook(Long shelfId, Long viewerId, int page, int size) {
        Bookshelf shelf = libraryService.findViewableShelf(shelfId, viewerId);
        boolean manager = LibraryService.isOwner(shelf, viewerId) || libraryService.isAdmin(viewerId);
        return PageResponse.from(
                guestbookRepository.findPageByShelf(shelf.getId(), PageRequest.of(page, size)),
                guestbook -> GuestbookResponse.of(guestbook, manager || isWriter(guestbook, viewerId)));
    }

    /** 방명록 작성. 볼 수 있는 서재라면 주인도 쓸 수 있다(답글 대신). */
    @Transactional
    public GuestbookResponse write(Long shelfId, Long memberId, String content) {
        Bookshelf shelf = libraryService.findViewableShelf(shelfId, memberId);
        Member writer = loginMember(memberId);
        Guestbook saved = guestbookRepository.saveAndFlush(Guestbook.write(shelf, writer, content));
        return GuestbookResponse.of(saved, true);
    }

    /** 방명록 삭제(204): 작성자·서재 주인·관리자. 없으면 404, 그 밖의 회원은 403 FORBIDDEN. */
    @Transactional
    public void delete(Long guestbookId, Long memberId) {
        Guestbook guestbook = guestbookRepository.findWithShelfById(guestbookId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!isWriter(guestbook, memberId)
                && !LibraryService.isOwner(guestbook.getBookshelf(), memberId)
                && !libraryService.isAdmin(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        guestbookRepository.delete(guestbook);
    }

    // ---------- 내부 ----------

    /** 서재 행을 잠근다. 없는 서재는 404. */
    private void lockShelf(Long shelfId) {
        bookshelfRepository.findByIdForUpdate(shelfId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private static BusinessException alreadyLiked() {
        return new BusinessException(ErrorCode.ALREADY_LIKED, "이미 좋아요를 누른 서재입니다.");
    }

    private static boolean isWriter(Guestbook guestbook, Long viewerId) {
        return viewerId != null && guestbook.getWriter().getId().equals(viewerId);
    }

    /** 토큰의 회원이 DB에 없으면 401로 토큰을 지우게 한다(LibraryService와 같은 처리). */
    private Member loginMember(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
    }
}
