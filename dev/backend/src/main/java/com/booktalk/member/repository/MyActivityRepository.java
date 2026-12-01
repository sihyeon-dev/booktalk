package com.booktalk.member.repository;

import com.booktalk.member.dto.MyCommentItem;
import com.booktalk.member.dto.MyPostItem;
import com.booktalk.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 마이페이지 활동 내역 조회 (api-spec.md 2장, prd.md 4.1). 글·댓글 테이블을 읽지만 post 패키지의 저장소·서비스를
 * 고치지 않도록 member 쪽에 따로 둔다. 의존 방향은 post → member라서, 여기서는 post 클래스를 import하지 않고
 * JPQL 문자열의 엔티티 이름과 DTO 생성자 조회로만 읽는다(member → post 순환을 만들지 않음).
 * 삭제된 글, 삭제된 댓글, 삭제된 글에 단 댓글은 보이지 않는다(눌러도 없는 글이 되는 줄을 보여 주지 않게).
 */
public interface MyActivityRepository extends Repository<Member, Long> {

    @Query(value = """
            select new com.booktalk.member.dto.MyPostItem(
                p.id, cast(p.category as String), p.title, p.commentCount, p.likeCount, p.viewCount, p.createdAt)
            from Post p
            where p.writer.id = :memberId and p.deletedAt is null
            order by p.id desc""",
            countQuery = "select count(p) from Post p where p.writer.id = :memberId and p.deletedAt is null")
    Page<MyPostItem> findMyPosts(@Param("memberId") Long memberId, Pageable pageable);

    @Query(value = """
            select new com.booktalk.member.dto.MyCommentItem(c.id, p.id, p.title, c.content, c.createdAt)
            from Comment c join c.post p
            where c.writer.id = :memberId and c.deletedAt is null and p.deletedAt is null
            order by c.id desc""",
            countQuery = """
            select count(c) from Comment c join c.post p
            where c.writer.id = :memberId and c.deletedAt is null and p.deletedAt is null""")
    Page<MyCommentItem> findMyComments(@Param("memberId") Long memberId, Pageable pageable);
}
