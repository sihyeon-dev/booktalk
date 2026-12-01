package com.booktalk.member.entity;

import com.booktalk.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** member 테이블 (db-design.md 4장). setter 없이 의미 있는 메서드만 연다(개발_적용_가이드.md 2장 ⑧). */
@Getter
@Entity
@Table(name = "member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String email;

    /** BCrypt 해시 */
    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 20)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    private Member(String email, String encodedPassword, String nickname) {
        this.email = email;
        this.password = encodedPassword;
        this.nickname = nickname;
        this.role = Role.USER;
    }

    /** 가입. 관리자는 가입 후 db/03_make_admin.sql로만 바꾼다(dev-setup.md 4장). */
    public static Member join(String email, String encodedPassword, String nickname) {
        return new Member(email, encodedPassword, nickname);
    }

    /** 닉네임 변경 (prd.md 4.1 마이페이지). 형식·중복은 요청 DTO와 MemberService가 확인한다. */
    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    /** 비밀번호 변경. BCrypt로 바꾼 값을 받는다. 현재 비밀번호 확인은 MemberService가 한다. */
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }
}
