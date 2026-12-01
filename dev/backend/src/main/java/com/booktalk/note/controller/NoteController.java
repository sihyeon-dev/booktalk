package com.booktalk.note.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.note.dto.NoteCreateRequest;
import com.booktalk.note.dto.NoteResponse;
import com.booktalk.note.dto.NoteUpdateRequest;
import com.booktalk.note.service.NoteService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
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

/** 독서 노트 API (api-spec.md 6장). 모두 회원 전용(SecurityConfig의 /api/** 기본값), 본인 확인은 서비스가 한다. */
@RestController
@RequestMapping("/api/notes")
@RequiredArgsConstructor
public class NoteController {

    private final NoteService noteService;

    @GetMapping
    public ResponseEntity<SliceResponse<NoteResponse>> list(
            @RequestParam(required = false)
            @Positive(message = "workId를 확인해 주세요.")
            Long workId,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page는 0~100000입니다.")
            @Max(value = 100000, message = "page는 0~100000입니다.")
            int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "size는 1~50입니다.")
            @Max(value = 50, message = "size는 1~50입니다.")
            int size,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(noteService.getMyNotes(loginMember.memberId(), workId, page, size));
    }

    @PostMapping
    public ResponseEntity<NoteResponse> create(
            @RequestBody @Valid NoteCreateRequest request,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED).body(noteService.create(loginMember.memberId(), request));
    }

    @PatchMapping("/{noteId}")
    public ResponseEntity<NoteResponse> update(
            @PathVariable Long noteId,
            @RequestBody @Valid NoteUpdateRequest request,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(noteService.update(noteId, loginMember.memberId(), request));
    }

    @DeleteMapping("/{noteId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long noteId,
            @AuthenticationPrincipal LoginMember loginMember) {
        noteService.delete(noteId, loginMember.memberId());
        return ResponseEntity.noContent().build();
    }
}
