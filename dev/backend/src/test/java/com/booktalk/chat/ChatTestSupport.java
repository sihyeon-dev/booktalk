package com.booktalk.chat;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 대화방 테스트 공통: 회원·책 준비와 정리. 개설은 작품·판본을 별도 트랜잭션으로 커밋하므로
 * 테스트를 롤백으로 되돌릴 수 없어, 만든 행을 끝날 때 직접 지운다(BookServiceStorageTest와 같은 방식).
 */
public class ChatTestSupport {

    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbc;
    private final Map<String, BookInfo> books = new HashMap<>();
    private final List<String> isbns = new ArrayList<>();
    private final List<Long> memberIds = new ArrayList<>();
    /** 실행마다 다른 값. 방 제목에 넣어 키워드 검색이 다른 데이터와 섞이지 않게 한다. */
    public final String runId = UUID.randomUUID().toString().replace("-", "").substring(0, 8);

    public ChatTestSupport(MemberRepository memberRepository, JdbcTemplate jdbc, BookSearchClient bookSearchClient) {
        this.memberRepository = memberRepository;
        this.jdbc = jdbc;
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
    }

    /** 카카오 목에 책을 등록하고 ISBN13을 돌려준다. 번호는 900번대를 쓴다(다른 테스트와 겹치지 않게). */
    public String registerBook(int number, String title) {
        String isbn = testIsbn(number);
        books.put(isbn, book(isbn, title, "테스트저자"));
        isbns.add(isbn);
        return isbn;
    }

    public Member member() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        Member member = memberRepository.saveAndFlush(
                Member.join("c" + suffix + "@test.booktalk", "hash", "c" + suffix));
        memberIds.add(member.getId());
        return member;
    }

    public long countSystemMessages(Long roomId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM chat_message WHERE room_id = ? AND type = 'SYSTEM'",
                Long.class, roomId);
    }

    /** 일반 메시지를 직접 넣는다(메시지 전송은 다음 항목에서 만듦). 방의 last_message_at도 함께 맞춘다. */
    public void insertTalk(Long roomId, Long senderId, String content, int minutesAgo) {
        jdbc.update("""
                INSERT INTO chat_message (room_id, sender_id, type, content, created_at)
                VALUES (?, ?, 'TALK', ?, NOW(6) - INTERVAL ? MINUTE)
                """, roomId, senderId, content, minutesAgo);
        jdbc.update("""
                UPDATE chat_room SET last_message_at =
                  (SELECT MAX(created_at) FROM chat_message WHERE room_id = ? AND type = 'TALK') WHERE id = ?
                """, roomId, roomId);
    }

    public void cleanUp() {
        for (String isbn : isbns) {
            List<Long> workIds = jdbc.queryForList("SELECT work_id FROM edition WHERE isbn13 = ?", Long.class, isbn);
            for (Long workId : workIds) {
                List<Long> roomIds = jdbc.queryForList("SELECT id FROM chat_room WHERE work_id = ?", Long.class, workId);
                for (Long roomId : roomIds) {
                    jdbc.update("DELETE FROM chat_message WHERE room_id = ?", roomId);
                    jdbc.update("DELETE FROM chat_participant WHERE room_id = ?", roomId);
                    jdbc.update("DELETE FROM chat_room_tag WHERE room_id = ?", roomId);
                    jdbc.update("DELETE FROM chat_room WHERE id = ?", roomId);
                }
                jdbc.update("DELETE FROM edition WHERE work_id = ?", workId);
                jdbc.update("DELETE FROM work WHERE id = ?", workId);
            }
        }
        for (Long memberId : memberIds) {
            jdbc.update("DELETE FROM member WHERE id = ?", memberId);
        }
    }
}
