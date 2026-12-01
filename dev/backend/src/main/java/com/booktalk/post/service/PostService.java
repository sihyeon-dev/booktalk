package com.booktalk.post.service;

import com.booktalk.book.entity.Edition;
import com.booktalk.book.service.BookService;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.response.PageResponse;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.member.entity.Member;
import com.booktalk.member.service.MemberService;
import com.booktalk.post.dto.CommentRequest;
import com.booktalk.post.dto.CommentResponse;
import com.booktalk.post.dto.LikeResponse;
import com.booktalk.post.dto.PostDetailResponse;
import com.booktalk.post.dto.PostIdResponse;
import com.booktalk.post.dto.PostListItem;
import com.booktalk.post.dto.PostSaveRequest;
import com.booktalk.post.dto.PostSearchType;
import com.booktalk.post.dto.PostView;
import com.booktalk.post.entity.Comment;
import com.booktalk.post.entity.Post;
import com.booktalk.post.entity.PostCategory;
import com.booktalk.post.entity.PostLike;
import com.booktalk.post.repository.CommentRepository;
import com.booktalk.post.repository.PostLikeRepository;
import com.booktalk.post.repository.PostRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 커뮤니티 게시글·댓글·추천 (prd.md 4.7, api-spec.md 7장). 작성자 본인만 수정·삭제한다.
 * 관리자 삭제는 ⑦의 admin 서비스가 맡는다(api-spec.md 9장).
 *
 * <p>추천·댓글은 <b>글의 숫자를 먼저 갱신하고 그다음 기록을 넣는다.</b> 순서를 바꾸면 기록을 넣을 때 FK 확인이
 * 글 행에 공유 잠금을 걸고, 그 상태에서 두 요청이 서로 글 행을 갱신하려다 교착 상태가 된다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private static final String LIKE_UNIQUE_KEY = "uk_post_like_post_member";
    private static final int WEEKLY_DAYS = 7;

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final MemberService memberService;
    private final BookService bookService;
    private final TransactionTemplate transactionTemplate;

    // ===== 게시글 =====

    public PageResponse<PostListItem> getPosts(PostView view, PostCategory category, PostSearchType searchType,
                                               String keyword, int page, int size) {
        return PageResponse.from(postRepository.search(category, likePattern(keyword),
                searchType.inTitle(), searchType.inContent(), searchType.inWriter(),
                PageRequest.of(page, size, view.sort())));
    }

    /**
     * 이번 주 인기글: 최근 7일 안에 쓴 글을 인기글과 같은 순서(추천 수, 같으면 최신)로. 추천이 없는 글은 뺀다.
     * "이번 주"를 월요일부터로 잡으면 월요일 아침마다 목록이 비므로 지금부터 7일 전까지로 잡는다(제안).
     */
    public List<PostListItem> getWeeklyPopular(int size) {
        return postRepository.findPopularSince(LocalDateTime.now().minusDays(WEEKLY_DAYS),
                PageRequest.of(0, size, PostView.POPULAR.sort()));
    }

    /** 작품의 추천글(최신순, 무한 스크롤). 우리 DB에 없는 작품이면 404(프론트는 workId가 null이면 부르지 않음). */
    public SliceResponse<PostListItem> getWorkPosts(Long workId, int page, int size) {
        if (!bookService.existsWork(workId)) {
            throw notFound();
        }
        return SliceResponse.from(postRepository.findByWork(workId, PageRequest.of(page, size, PostView.ALL.sort())));
    }

    /** 부를 때마다 조회 수를 1 올린다. memberId는 비회원이면 null. */
    @Transactional
    public PostDetailResponse getDetail(Long postId, Long memberId) {
        requireChanged(postRepository.increaseViewCount(postId));
        Post post = postRepository.findDetail(postId).orElseThrow(PostService::notFound);
        boolean liked = memberId != null && postLikeRepository.existsByPostIdAndMemberId(postId, memberId);
        return PostDetailResponse.from(post, liked, post.isWrittenBy(memberId));
    }

    /**
     * 책추천이면 책을 먼저 찾는다. 카카오를 부를 수 있으므로 트랜잭션(=DB 연결)을 잡지 않고(SUPPORTS),
     * 글 저장만 save의 트랜잭션에서 한다(개발_적용_가이드.md 6장).
     */
    @Transactional(propagation = Propagation.SUPPORTS)
    public PostIdResponse create(Long memberId, PostSaveRequest request) {
        Member writer = memberService.getLoginMember(memberId);
        Edition edition = findBook(request);
        Post post = postRepository.save(
                Post.write(writer, request.category(), request.title(), request.content(), edition));
        return new PostIdResponse(post.getId());
    }

    /** 대상·작성자를 먼저 확인해, 남의 글에 대한 요청으로는 책을 찾거나 저장하지 않는다. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public PostIdResponse update(Long postId, Long memberId, PostSaveRequest request) {
        transactionTemplate.executeWithoutResult(status -> findOwnPost(postId, memberId));
        Edition edition = findBook(request);
        // 책을 찾는 동안 삭제됐을 수 있으므로 다시 읽어 고친다.
        transactionTemplate.executeWithoutResult(status -> findOwnPost(postId, memberId)
                .edit(request.category(), request.title(), request.content(), edition));
        return new PostIdResponse(postId);
    }

    @Transactional
    public void delete(Long postId, Long memberId) {
        findOwnPost(postId, memberId);
        requireChanged(postRepository.softDelete(postId, LocalDateTime.now()));
    }

    /** 1인 1회. 두 번째는 유니크 키에 걸려 409가 되고, 함께 올린 추천 수도 롤백된다. */
    @Transactional
    public LikeResponse like(Long postId, Long memberId) {
        Member member = memberService.getLoginMember(memberId);
        requireChanged(postRepository.increaseLikeCount(postId));
        try {
            postLikeRepository.saveAndFlush(PostLike.of(postRepository.getReferenceById(postId), member));
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(LIKE_UNIQUE_KEY)) {
                throw new BusinessException(ErrorCode.ALREADY_LIKED);
            }
            throw e;
        }
        return new LikeResponse(postRepository.findLikeCount(postId), true);
    }

    // ===== 댓글 =====

    public List<CommentResponse> getComments(Long postId, Long memberId) {
        if (!postRepository.existsByIdAndDeletedAtIsNull(postId)) {
            throw notFound();
        }
        return commentRepository.findAllByPostId(postId).stream()
                .map(comment -> CommentResponse.from(comment, memberId))
                .toList();
    }

    @Transactional
    public CommentResponse addComment(Long postId, Long memberId, CommentRequest request) {
        Member writer = memberService.getLoginMember(memberId);
        requireChanged(postRepository.increaseCommentCount(postId));
        Comment comment = commentRepository.saveAndFlush(
                Comment.write(postRepository.getReferenceById(postId), writer, request.content()));
        return CommentResponse.from(comment, memberId);
    }

    @Transactional
    public CommentResponse updateComment(Long commentId, Long memberId, CommentRequest request) {
        Comment comment = findOwnComment(commentId, memberId);
        comment.edit(request.content());
        commentRepository.flush(); // 응답의 updatedAt이 이번 수정 시각이 되게 먼저 반영한다.
        return CommentResponse.from(comment, memberId);
    }

    @Transactional
    public void deleteComment(Long commentId, Long memberId) {
        Long postId = findOwnComment(commentId, memberId).getPost().getId();
        requireChanged(postRepository.decreaseCommentCount(postId));
        // 같은 댓글을 동시에 두 번 지우면 한쪽은 0이 되어 404로 롤백되고, 댓글 수는 한 번만 줄어든다.
        requireChanged(commentRepository.softDelete(commentId, LocalDateTime.now()));
    }

    // ===== 내부 =====

    /** 책추천이면 판본을 찾거나 저장해 돌려주고, 일반 글이면 null(보낸 isbn13은 쓰지 않음). */
    private Edition findBook(PostSaveRequest request) {
        return request.category() == PostCategory.RECOMMEND
                ? bookService.getOrCreateEdition(request.isbn13())
                : null;
    }

    private Post findOwnPost(Long postId, Long memberId) {
        Post post = postRepository.findByIdAndDeletedAtIsNull(postId).orElseThrow(PostService::notFound);
        if (!post.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return post;
    }

    private Comment findOwnComment(Long commentId, Long memberId) {
        Comment comment = commentRepository.findActive(commentId).orElseThrow(PostService::notFound);
        if (!comment.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return comment;
    }

    private static void requireChanged(int updatedRows) {
        if (updatedRows == 0) {
            throw notFound();
        }
    }

    private static BusinessException notFound() {
        return new BusinessException(ErrorCode.NOT_FOUND);
    }

    /** 검색어를 LIKE 무늬로. 비었으면 null(검색 안 함). '%'·'_'는 글자 그대로 찾도록 '!'로 이스케이프한다. */
    private static String likePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
