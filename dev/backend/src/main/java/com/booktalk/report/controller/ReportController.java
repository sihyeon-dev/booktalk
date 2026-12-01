package com.booktalk.report.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.report.dto.ReportCreateRequest;
import com.booktalk.report.dto.ReportResponse;
import com.booktalk.report.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 신고 접수 API (api-spec.md 8장). 회원 전용(SecurityConfig의 /api/** 기본값). */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping
    public ResponseEntity<ReportResponse> create(
            @RequestBody @Valid ReportCreateRequest request,
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reportService.create(loginMember.memberId(), request));
    }
}
