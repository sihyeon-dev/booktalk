package com.booktalk.post.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.common.response.PageResponse;
import com.booktalk.post.dto.CommentRequest;
import com.booktalk.post.dto.CommentResponse;
import com.booktalk.post.dto.LikeResponse;
import com.booktalk.post.dto.PostDetailResponse;
import com.booktalk.post.dto.PostIdResponse;
import com.booktalk.post.dto.PostListItem;
import com.booktalk.post.dto.PostSaveRequest;
import com.booktalk.post.dto.PostSearchType;
import com.booktalk.post.dto.PostView;
import com.booktalk.post.entity.PostCategory;
import com.booktalk.post.service.PostService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 게시글·추천·글의 댓글 API (api-spec.md 7장). GET /api/posts/** 는 누구나, 나머지는 회원(api-spec.md 10장).
 * 작성자 확인은 서비스가 한다.
 */
@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @GetMapping
    public ResponseEntity<PageResponse<PostListItem>> list(
            @RequestParam(defaultValue = "ALL") PostView view,
            @RequestParam(required = false) PostCategory category,
            @RequestParam(defaultValue = "TITLE_CONTENT") PostSearchType searchType,
            @RequestParam(defaultValue = "")
            @Size(max = 100, message = "검색어는 100자 이하입니다.")
            String keyword,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0~100000입니다.")
            @Max(value = 100000, message = "page는 0~100000입니다.")
            int page,
            @RequestParam(defaultValue = "15")
            @Pattern(regexp = "15|30|50", message = "보기 개수는 15·30·50 중 하나입니다.")
            String size) {
        return ResponseEntity.ok(
                postService.getPosts(view, category, searchType, keyword, page, Integer.parseInt(size)));
    }

    /** 이번 주 인기글(커뮤니티 오른쪽 영역). 페이지 없이 배열. */
    @GetMapping("/weekly-popular")
    public ResponseEntity<List<PostListItem>> weeklyPopular(
            @RequestParam(defaultValue = "5")
            @Min(value = 1, message = "size는 1~10입니다.") @Max(value = 10, message = "size는 1~10입니다.")
            int size) {
        return ResponseEntity.ok(postService.getWeeklyPopular(size));
    }

    @GetMapping("/{postId}")
    public ResponseEntity<PostDetailResponse> detail(
            @PathVariable Long postId,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(postService.getDetail(postId, memberId(loginMember)));
    }

    @PostMapping
    public ResponseEntity<PostIdResponse> create(
            @RequestBody @Valid PostSaveRequest request,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(postService.create(loginMember.memberId(), request));
    }

    @PatchMapping("/{postId}")
    public ResponseEntity<PostIdResponse> update(
            @PathVariable Long postId,
            @RequestBody @Valid PostSaveRequest request,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(postService.update(postId, loginMember.memberId(), request));
    }

    @DeleteMapping("/{postId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long postId,
            @AuthenticationPrincipal LoginMember loginMember) {
        postService.delete(postId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{postId}/like")
    public ResponseEntity<LikeResponse> like(
            @PathVariable Long postId,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(postService.like(postId, loginMember.memberId()));
    }

    @GetMapping("/{postId}/comments")
    public ResponseEntity<List<CommentResponse>> comments(
            @PathVariable Long postId,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(postService.getComments(postId, memberId(loginMember)));
    }

    @PostMapping("/{postId}/comments")
    public ResponseEntity<CommentResponse> addComment(
            @PathVariable Long postId,
            @RequestBody @Valid CommentRequest request,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(postService.addComment(postId, loginMember.memberId(), request));
    }

    private static Long memberId(LoginMember loginMember) {
        return loginMember == null ? null : loginMember.memberId();
    }
}
