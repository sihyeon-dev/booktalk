package com.booktalk.auth.service;

import com.booktalk.auth.dto.AvailabilityResponse;
import com.booktalk.auth.dto.LoginRequest;
import com.booktalk.auth.dto.LoginResponse;
import com.booktalk.auth.dto.SignupRequest;
import com.booktalk.auth.dto.SignupResponse;
import com.booktalk.auth.jwt.JwtTokenProvider;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.library.service.LibraryService;
import com.booktalk.member.dto.MemberResponse;
import com.booktalk.member.entity.Member;
import com.booktalk.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 가입·중복 확인·로그인 (prd.md 4.1). 회원은 MemberService, 서재는 LibraryService를 거친다
 * (개발_적용_가이드.md 2장 ⑥: auth → member, library).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final MemberService memberService;
    private final LibraryService libraryService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public AvailabilityResponse checkEmail(String email) {
        return new AvailabilityResponse(memberService.isEmailAvailable(email));
    }

    public AvailabilityResponse checkNickname(String nickname) {
        return new AvailabilityResponse(memberService.isNicknameAvailable(nickname));
    }

    /** 회원 추가 + 서재 생성을 한 트랜잭션으로 (db-design.md 7장). 서재 생성이 실패하면 회원도 남지 않는다. */
    @Transactional
    public SignupResponse signup(SignupRequest request) {
        Member member = memberService.join(
                request.email(), passwordEncoder.encode(request.password()), request.nickname());
        libraryService.createShelf(member);
        log.info("회원가입 memberId={}", member.getId());
        return SignupResponse.from(member);
    }

    /** 이메일이 없거나 비밀번호가 틀려도 같은 LOGIN_FAILED (어느 쪽이 틀렸는지 알려 주지 않음, api-spec.md 1.4). */
    public LoginResponse login(LoginRequest request) {
        Member member = memberService.findByEmail(request.email())
                .filter(m -> passwordEncoder.matches(request.password(), m.getPassword()))
                .orElseThrow(() -> {
                    // 이메일 원문은 남기지 않는다(개발_적용_가이드.md 7장).
                    log.warn("로그인 실패");
                    return new BusinessException(ErrorCode.LOGIN_FAILED);
                });
        String token = tokenProvider.createAccessToken(member.getId(), member.getRole());
        log.info("로그인 memberId={}", member.getId());
        return LoginResponse.bearer(token, tokenProvider.getValiditySeconds(), MemberResponse.from(member));
    }
}
