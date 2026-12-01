package com.booktalk.post.controller;

import com.booktalk.common.response.SliceResponse;
import com.booktalk.post.dto.PostListItem;
import com.booktalk.post.service.PostService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 작품의 추천글 GET /api/works/{workId}/posts (api-spec.md 3장, 누구나).
 * 경로는 /api/works로 시작하지만 게시글 데이터이므로 post 패키지에 둔다(architecture.md 4.1).
 */
@RestController
@RequestMapping("/api/works")
@RequiredArgsConstructor
public class WorkPostController {

    private final PostService postService;

    @GetMapping("/{workId}/posts")
    public ResponseEntity<SliceResponse<PostListItem>> posts(
            @PathVariable Long workId,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0 이상입니다.")
            int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "size는 1~50입니다.") @Max(value = 50, message = "size는 1~50입니다.")
            int size) {
        return ResponseEntity.ok(postService.getWorkPosts(workId, page, size));
    }
}
