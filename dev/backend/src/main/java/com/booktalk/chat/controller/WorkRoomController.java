package com.booktalk.chat.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.chat.dto.RoomCardResponse;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.common.response.SliceResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 작품의 대화방 목록 GET /api/works/{workId}/rooms (api-spec.md 3장, 누구나).
 * 경로는 /api/works로 시작하지만 대화방 데이터이므로 chat 패키지에 둔다(architecture.md 4.1).
 */
@RestController
@RequestMapping("/api/works")
@RequiredArgsConstructor
public class WorkRoomController {

    private final ChatRoomService chatRoomService;

    @GetMapping("/{workId}/rooms")
    public ResponseEntity<SliceResponse<RoomCardResponse>> rooms(
            @PathVariable Long workId,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0 이상입니다.")
            int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "size는 1~50입니다.") @Max(value = 50, message = "size는 1~50입니다.")
            int size,
            @AuthenticationPrincipal LoginMember loginMember) {
        Long memberId = loginMember == null ? null : loginMember.memberId();
        return ResponseEntity.ok(chatRoomService.getWorkRooms(workId, page, size, memberId));
    }
}
