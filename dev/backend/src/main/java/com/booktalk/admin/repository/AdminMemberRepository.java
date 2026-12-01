package com.booktalk.admin.repository;

import com.booktalk.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 관리자 회원 조회 (api-spec.md 9장). 닉네임·이메일 검색, 조회만 한다(정지·삭제 없음, prd.md 4.8). */
public interface AdminMemberRepository extends Repository<Member, Long> {

    @Query(value = """
            select m from Member m
            where (:keyword is null or m.nickname like :keyword or m.email like :keyword)
            order by m.id desc
            """)
    Page<Member> search(@Param("keyword") String keyword, Pageable pageable);
}
