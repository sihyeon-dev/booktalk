package com.booktalk.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
import com.booktalk.member.entity.Role;
import com.booktalk.member.service.MemberService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    MemberService memberService;

    @Mock
    LibraryService libraryService;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    JwtTokenProvider tokenProvider;

    @InjectMocks
    AuthService authService;

    @Test
    void 가입하면_비밀번호를_해시로_저장하고_서재를_만든다() {
        Member member = member(1L, Role.USER);
        given(passwordEncoder.encode("abcd1234")).willReturn("bcrypt-hash");
        given(memberService.join("reader@example.com", "bcrypt-hash", "책벌레")).willReturn(member);

        SignupResponse response = authService.signup(
                new SignupRequest("reader@example.com", "책벌레", "abcd1234", "abcd1234"));

        assertThat(response).isEqualTo(new SignupResponse(1L, "reader@example.com", "책벌레"));
        verify(libraryService).createShelf(member);
    }

    @Test
    void 가입이_중복으로_실패하면_서재를_만들지_않는다() {
        given(passwordEncoder.encode(any())).willReturn("bcrypt-hash");
        given(memberService.join(any(), any(), any()))
                .willThrow(new BusinessException(ErrorCode.DUPLICATE_EMAIL));

        assertThatThrownBy(() -> authService.signup(
                new SignupRequest("reader@example.com", "책벌레", "abcd1234", "abcd1234")))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
        verify(libraryService, never()).createShelf(any());
    }

    @Test
    void 로그인하면_토큰과_회원_정보를_준다() {
        Member member = member(1L, Role.ADMIN);
        given(memberService.findByEmail("reader@example.com")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("abcd1234", "bcrypt-hash")).willReturn(true);
        given(tokenProvider.createAccessToken(1L, Role.ADMIN)).willReturn("token");
        given(tokenProvider.getValiditySeconds()).willReturn(43200L);

        LoginResponse response = authService.login(new LoginRequest("reader@example.com", "abcd1234"));

        assertThat(response).isEqualTo(new LoginResponse("token", "Bearer", 43200L,
                new MemberResponse(1L, "책벌레", Role.ADMIN)));
    }

    @Test
    void 비밀번호가_틀리면_LOGIN_FAILED() {
        given(memberService.findByEmail("reader@example.com")).willReturn(Optional.of(member(1L, Role.USER)));
        given(passwordEncoder.matches("wrong1234", "bcrypt-hash")).willReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("reader@example.com", "wrong1234")))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
    }

    @Test
    void 없는_이메일도_같은_LOGIN_FAILED() {
        given(memberService.findByEmail("nobody@example.com")).willReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.com", "abcd1234")))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        verify(tokenProvider, never()).createAccessToken(any(), any());
    }

    private Member member(Long id, Role role) {
        Member member = Member.join("reader@example.com", "bcrypt-hash", "책벌레");
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "role", role);
        return member;
    }
}
