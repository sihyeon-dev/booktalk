package com.booktalk.member.service;

import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.dto.MemberResponse;
import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 (prd.md 4.1). member 테이블은 이 서비스만 다룬다. auth는 가입·로그인 때 이 서비스를 거친다
 * (개발_적용_가이드.md 2장 ⑥).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private static final String EMAIL_UNIQUE_KEY = "uk_member_email";

    private final MemberRepository memberRepository;

    public boolean isEmailAvailable(String email) {
        return !memberRepository.existsByEmail(email);
    }

    public boolean isNicknameAvailable(String nickname) {
        return !memberRepository.existsByNickname(nickname);
    }

    /**
     * 중복을 확인하고 회원을 저장한다. 비밀번호는 이미 BCrypt로 바꾼 값을 받는다.
     * 동시에 같은 값으로 가입하면 둘 다 중복 확인을 통과할 수 있어, 유니크 키 위반도 409로 바꾼다.
     */
    @Transactional
    public Member join(String email, String encodedPassword, String nickname) {
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (memberRepository.existsByNickname(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }
        try {
            return memberRepository.saveAndFlush(Member.join(email, encodedPassword, nickname));
        } catch (DataIntegrityViolationException e) {
            String cause = String.valueOf(e.getMostSpecificCause().getMessage());
            throw new BusinessException(cause.contains(EMAIL_UNIQUE_KEY)
                    ? ErrorCode.DUPLICATE_EMAIL : ErrorCode.DUPLICATE_NICKNAME);
        }
    }

    public Optional<Member> findByEmail(String email) {
        return memberRepository.findByEmail(email);
    }

    /**
     * 내 정보. role은 토큰이 아니라 DB에서 읽어 관리자로 바뀐 것이 바로 보이게 한다.
     * 토큰은 맞는데 회원이 없으면(DB 초기화 뒤 남은 토큰) 401로 돌려 프론트가 토큰을 지우게 한다(api-spec.md 2장).
     */
    public MemberResponse getMe(Long memberId) {
        return MemberResponse.from(getMember(memberId));
    }

    /**
     * 로그인한 회원 엔티티. 다른 도메인 서비스(chat 등)가 연관관계·닉네임에 쓴다(서비스끼리는 엔티티를 주고받음).
     * 토큰은 맞는데 회원이 없으면 401 LOGIN_REQUIRED.
     */
    public Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
    }

    /**
     * 다른 도메인이 연관관계(글·댓글 작성자 등)에 넣을 로그인 회원.
     * 토큰은 맞는데 회원이 없으면 getMe와 같이 401이다.
     */
    public Member getLoginMember(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
    }
}
