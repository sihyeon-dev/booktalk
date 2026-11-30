package com.booktalk.post.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.post.dto.CommentRequest;
import com.booktalk.post.dto.CommentResponse;
import com.booktalk.post.service.PostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 댓글 수정·삭제 API (api-spec.md 7장). 회원만 통과하고, 작성자 확인은 서비스가 한다. */
@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final PostService postService;

    @PatchMapping("/{commentId}")
    public ResponseEntity<CommentResponse> update(
            @PathVariable Long commentId,
            @RequestBody @Valid CommentRequest request,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(postService.updateComment(commentId, loginMember.memberId(), request));
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long commentId,
            @AuthenticationPrincipal LoginMember loginMember) {
        postService.deleteComment(commentId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }
}
