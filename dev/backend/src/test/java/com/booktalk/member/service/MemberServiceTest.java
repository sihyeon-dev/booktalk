package com.booktalk.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.dto.MemberResponse;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.repository.MemberRepository;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    MemberRepository memberRepository;

    @InjectMocks
    MemberService memberService;

    @Test
    void 이메일이_이미_있으면_DUPLICATE_EMAIL() {
        given(memberRepository.existsByEmail("a@b.com")).willReturn(true);

        assertThatThrownBy(() -> memberService.join("a@b.com", "hash", "책벌레"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void 닉네임이_이미_있으면_DUPLICATE_NICKNAME() {
        given(memberRepository.existsByNickname("책벌레")).willReturn(true);

        assertThatThrownBy(() -> memberService.join("a@b.com", "hash", "책벌레"))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_NICKNAME);
    }

    @Test
    void 동시에_가입해_이메일_유니크키에_걸리면_DUPLICATE_EMAIL() {
        given(memberRepository.saveAndFlush(any())).willThrow(uniqueViolation("member.uk_member_email"));

        assertThatThrownBy(() -> memberService.join("a@b.com", "hash", "책벌레"))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void 동시에_가입해_닉네임_유니크키에_걸리면_DUPLICATE_NICKNAME() {
        given(memberRepository.saveAndFlush(any())).willThrow(uniqueViolation("member.uk_member_nickname"));

        assertThatThrownBy(() -> memberService.join("a@b.com", "hash", "책벌레"))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_NICKNAME);
    }

    @Test
    void 내_정보는_DB의_권한을_돌려준다() {
        Member member = Member.join("a@b.com", "hash", "책벌레");
        ReflectionTestUtils.setField(member, "id", 3L);
        ReflectionTestUtils.setField(member, "role", Role.ADMIN);
        given(memberRepository.findById(3L)).willReturn(Optional.of(member));

        assertThat(memberService.getMe(3L)).isEqualTo(new MemberResponse(3L, "책벌레", Role.ADMIN));
    }

    @Test
    void 토큰의_회원이_DB에_없으면_LOGIN_REQUIRED() {
        given(memberRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberService.getMe(99L))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
    }

    private DataIntegrityViolationException uniqueViolation(String key) {
        return new DataIntegrityViolationException("duplicate",
                new SQLIntegrityConstraintViolationException("Duplicate entry 'x' for key '" + key + "'"));
    }
}
