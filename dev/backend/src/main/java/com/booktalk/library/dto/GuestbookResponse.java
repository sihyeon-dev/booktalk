package com.booktalk.library.dto;

import com.booktalk.library.entity.Guestbook;
import com.booktalk.member.entity.Member;
import java.time.LocalDateTime;

/**
 * 방명록 한 개 (api-spec.md 5.2). deletable은 보는 사람이 지울 수 있는지(작성자·서재 주인·관리자),
 * 비회원은 항상 false다.
 */
public record GuestbookResponse(
        Long guestbookId,
        Writer writer,
        String content,
        LocalDateTime createdAt,
        boolean deletable
) {

    /** 작성자. 이메일 등 다른 회원 정보는 넣지 않는다. */
    public record Writer(Long memberId, String nickname) {

        static Writer from(Member member) {
            return new Writer(member.getId(), member.getNickname());
        }
    }

    public static GuestbookResponse of(Guestbook guestbook, boolean deletable) {
        return new GuestbookResponse(guestbook.getId(), Writer.from(guestbook.getWriter()), guestbook.getContent(),
                guestbook.getCreatedAt(), deletable);
    }
}
