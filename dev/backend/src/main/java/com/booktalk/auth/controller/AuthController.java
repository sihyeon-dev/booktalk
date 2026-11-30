package com.booktalk.auth.controller;

import com.booktalk.auth.dto.AvailabilityResponse;
import com.booktalk.auth.dto.LoginRequest;
import com.booktalk.auth.dto.LoginResponse;
import com.booktalk.auth.dto.SignupRequest;
import com.booktalk.auth.dto.SignupResponse;
import com.booktalk.auth.dto.SignupRules;
import com.booktalk.auth.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 인증 API (api-spec.md 2장). /api/auth/** 는 누구나 호출할 수 있다(api-spec.md 10장).
 * 중복 확인도 가입과 같은 형식 규칙을 적용해, 형식이 틀린 값에 "사용 가능"이라고 답하지 않는다.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @GetMapping("/check-email")
    public ResponseEntity<AvailabilityResponse> checkEmail(
            @RequestParam
            @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
            @Email(message = SignupRules.EMAIL_FORMAT_MESSAGE)
            @Size(max = SignupRules.EMAIL_MAX, message = SignupRules.EMAIL_SIZE_MESSAGE)
            String email) {
        return ResponseEntity.ok(authService.checkEmail(email));
    }

    @GetMapping("/check-nickname")
    public ResponseEntity<AvailabilityResponse> checkNickname(
            @RequestParam
            @NotBlank(message = SignupRules.REQUIRED_MESSAGE)
            @Pattern(regexp = SignupRules.NICKNAME_PATTERN, message = SignupRules.NICKNAME_MESSAGE)
            String nickname) {
        return ResponseEntity.ok(authService.checkNickname(nickname));
    }

    @PostMapping("/signup")
    public ResponseEntity<SignupResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(request));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
