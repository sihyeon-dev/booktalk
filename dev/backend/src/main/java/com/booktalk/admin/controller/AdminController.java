package com.booktalk.admin.controller;

import com.booktalk.admin.dto.AdminCommentItem;
import com.booktalk.admin.dto.AdminMemberItem;
import com.booktalk.admin.dto.AdminNoticeRequest;
import com.booktalk.admin.dto.AdminPostItem;
import com.booktalk.admin.dto.AdminReportItem;
import com.booktalk.admin.dto.AdminRoomItem;
import com.booktalk.admin.service.AdminActionService;
import com.booktalk.admin.service.AdminNoticeService;
import com.booktalk.admin.service.AdminQueryService;
import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.chat.entity.RoomStatus;
import com.booktalk.common.response.PageResponse;
import com.booktalk.notice.dto.NoticeDetail;
import com.booktalk.report.entity.ReportStatus;
import com.booktalk.report.entity.ReportTargetType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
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
 * 관리자 API (api-spec.md 9장). 관리자 여부는 SecurityConfig의 /api/admin/** hasRole("ADMIN")이 확인한다
 * (일반 회원 403, 비회원 401). 표는 모두 페이지 번호 방식(page 0부터, size 1~50, 기본 20)이다.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private static final String SIZE_MESSAGE = "size는 1~50입니다.";
    private static final String PAGE_MESSAGE = "page는 0~100000입니다.";
    private static final String KEYWORD_MESSAGE = "검색어는 100자 이하입니다.";

    private final AdminQueryService queryService;
    private final AdminActionService actionService;
    private final AdminNoticeService noticeService;

    // ===== 신고 =====

    @GetMapping("/reports")
    public ResponseEntity<PageResponse<AdminReportItem>> reports(
            @RequestParam(defaultValue = "PENDING") ReportStatus status,
            @RequestParam(required = false) ReportTargetType targetType,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE)
            @Max(value = 100000, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 50, message = SIZE_MESSAGE) int size) {
        return ResponseEntity.ok(queryService.getReports(status, targetType, page, size));
    }

    @PostMapping("/reports/{reportId}/resolve")
    public ResponseEntity<Void> resolve(@PathVariable Long reportId,
                                        @AuthenticationPrincipal LoginMember loginMember) {
        actionService.resolveReport(reportId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reports/{reportId}/reject")
    public ResponseEntity<Void> reject(@PathVariable Long reportId,
                                       @AuthenticationPrincipal LoginMember loginMember) {
        actionService.rejectReport(reportId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    // ===== 회원 =====

    @GetMapping("/members")
    public ResponseEntity<PageResponse<AdminMemberItem>> members(
            @RequestParam(defaultValue = "") @Size(max = 100, message = KEYWORD_MESSAGE) String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE)
            @Max(value = 100000, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 50, message = SIZE_MESSAGE) int size) {
        return ResponseEntity.ok(queryService.getMembers(keyword, page, size));
    }

    // ===== 게시글·댓글 =====

    @GetMapping("/posts")
    public ResponseEntity<PageResponse<AdminPostItem>> posts(
            @RequestParam(defaultValue = "") @Size(max = 100, message = KEYWORD_MESSAGE) String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE)
            @Max(value = 100000, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 50, message = SIZE_MESSAGE) int size) {
        return ResponseEntity.ok(queryService.getPosts(keyword, page, size));
    }

    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(@PathVariable Long postId,
                                           @AuthenticationPrincipal LoginMember loginMember) {
        actionService.deletePost(postId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/comments")
    public ResponseEntity<PageResponse<AdminCommentItem>> comments(
            @RequestParam(defaultValue = "") @Size(max = 100, message = KEYWORD_MESSAGE) String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE)
            @Max(value = 100000, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 50, message = SIZE_MESSAGE) int size) {
        return ResponseEntity.ok(queryService.getComments(keyword, page, size));
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long commentId,
                                              @AuthenticationPrincipal LoginMember loginMember) {
        actionService.deleteComment(commentId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    // ===== 대화방 =====

    @GetMapping("/rooms")
    public ResponseEntity<PageResponse<AdminRoomItem>> rooms(
            @RequestParam(required = false) RoomStatus status,
            @RequestParam(defaultValue = "") @Size(max = 100, message = KEYWORD_MESSAGE) String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = PAGE_MESSAGE)
            @Max(value = 100000, message = PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = SIZE_MESSAGE)
            @Max(value = 50, message = SIZE_MESSAGE) int size) {
        return ResponseEntity.ok(queryService.getRooms(status, keyword, page, size));
    }

    @PostMapping("/rooms/{roomId}/close")
    public ResponseEntity<Void> closeRoom(@PathVariable Long roomId,
                                          @AuthenticationPrincipal LoginMember loginMember) {
        actionService.closeRoom(roomId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    // ===== 공지 (목록·상세는 누구나 쓰는 /api/notices를 그대로 쓴다, 8장) =====

    @PostMapping("/notices")
    public ResponseEntity<NoticeDetail> createNotice(@RequestBody @Valid AdminNoticeRequest request,
                                                     @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED).body(noticeService.create(request, loginMember.memberId()));
    }

    @PatchMapping("/notices/{noticeId}")
    public ResponseEntity<NoticeDetail> updateNotice(@PathVariable Long noticeId,
                                                     @RequestBody @Valid AdminNoticeRequest request,
                                                     @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(noticeService.update(noticeId, request, loginMember.memberId()));
    }

    @DeleteMapping("/notices/{noticeId}")
    public ResponseEntity<Void> deleteNotice(@PathVariable Long noticeId,
                                             @AuthenticationPrincipal LoginMember loginMember) {
        noticeService.delete(noticeId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }
}
