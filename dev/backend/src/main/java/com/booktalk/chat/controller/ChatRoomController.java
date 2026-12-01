package com.booktalk.chat.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.chat.dto.ChatMessageResponse;
import com.booktalk.chat.dto.ParticipantResponse;
import com.booktalk.chat.dto.RoomCardResponse;
import com.booktalk.chat.dto.RoomCreateRequest;
import com.booktalk.chat.dto.RoomListCondition;
import com.booktalk.chat.dto.RoomUpdateRequest;
import com.booktalk.chat.service.ChatRoomService;
import com.booktalk.common.response.CursorResponse;
import com.booktalk.common.response.SliceResponse;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 대화방 REST (api-spec.md 4.1). 목록·카드는 누구나, 나머지는 회원(api-spec.md 10장).
 * 방장·참여자 확인은 서비스가 한다.
 */
@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class ChatRoomController {

    private final ChatRoomService chatRoomService;

    @GetMapping
    public ResponseEntity<SliceResponse<RoomCardResponse>> list(
            @RequestParam(defaultValue = "EXPLORE")
            @Pattern(regexp = "EXPLORE|MINE", message = "scope는 EXPLORE·MINE 중 하나입니다.")
            String scope,
            @RequestParam(required = false)
            @Pattern(regexp = "POPULAR|LATEST|RECENT_MESSAGE|JOINED",
                    message = "sort는 POPULAR·LATEST·RECENT_MESSAGE·JOINED 중 하나입니다.")
            String sort,
            @RequestParam(required = false)
            @Size(max = 50, message = "검색어는 50자 이하입니다.")
            String keyword,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0 이상입니다.")
            int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "size는 1~50입니다.") @Max(value = 50, message = "size는 1~50입니다.")
            int size,
            @AuthenticationPrincipal LoginMember loginMember) {
        RoomListCondition condition = RoomListCondition.of(scope, sort, keyword, page, size);
        return ResponseEntity.ok(chatRoomService.getRooms(condition, memberId(loginMember)));
    }

    @GetMapping("/{roomId}")
    public ResponseEntity<RoomCardResponse> card(@PathVariable Long roomId,
                                                 @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(chatRoomService.getRoom(roomId, memberId(loginMember)));
    }

    @PostMapping
    public ResponseEntity<RoomCardResponse> create(@Valid @RequestBody RoomCreateRequest request,
                                                   @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chatRoomService.create(request, loginMember.memberId()));
    }

    @PostMapping("/{roomId}/join")
    public ResponseEntity<RoomCardResponse> join(@PathVariable Long roomId,
                                                 @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(chatRoomService.join(roomId, loginMember.memberId()));
    }

    @PostMapping("/{roomId}/leave")
    public ResponseEntity<Void> leave(@PathVariable Long roomId,
                                      @AuthenticationPrincipal LoginMember loginMember) {
        chatRoomService.leave(roomId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{roomId}/messages")
    public ResponseEntity<CursorResponse<ChatMessageResponse>> messages(
            @PathVariable Long roomId,
            @RequestParam(required = false)
            @Min(value = 1, message = "before는 1 이상입니다.")
            Long before,
            @RequestParam(defaultValue = "30")
            @Min(value = 1, message = "size는 1~100입니다.") @Max(value = 100, message = "size는 1~100입니다.")
            int size,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(chatRoomService.getMessages(roomId, before, size, loginMember.memberId()));
    }

    @GetMapping("/{roomId}/participants")
    public ResponseEntity<List<ParticipantResponse>> participants(@PathVariable Long roomId,
                                                                  @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(chatRoomService.getParticipants(roomId, loginMember.memberId()));
    }

    @PatchMapping("/{roomId}")
    public ResponseEntity<RoomCardResponse> updateSettings(@PathVariable Long roomId,
                                                           @Valid @RequestBody RoomUpdateRequest request,
                                                           @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(chatRoomService.updateSettings(roomId, request, loginMember.memberId()));
    }

    @PostMapping("/{roomId}/end")
    public ResponseEntity<Void> end(@PathVariable Long roomId,
                                    @AuthenticationPrincipal LoginMember loginMember) {
        chatRoomService.end(roomId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }

    private static Long memberId(LoginMember loginMember) {
        return loginMember == null ? null : loginMember.memberId();
    }
}
