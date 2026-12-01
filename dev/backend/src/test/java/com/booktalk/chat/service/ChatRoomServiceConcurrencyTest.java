package com.booktalk.chat.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.booktalk.book.client.BookSearchClient;
import com.booktalk.chat.ChatTestSupport;
import com.booktalk.chat.dto.RoomCreateRequest;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 정원이 한 자리 남은 방에 여러 명이 동시에 들어올 때 한 명만 들어가는지 (방 행 잠금, ChatRoomRepository.findByIdForUpdate).
 * 잠금 없이 "참여자 수 확인 → 추가"를 하면 모두가 같은 수를 보고 통과해 정원을 넘는다.
 */
@SpringBootTest
class ChatRoomServiceConcurrencyTest {

    private static final int THREADS = 5;

    @Autowired
    ChatRoomService chatRoomService;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    BookSearchClient bookSearchClient;

    ChatTestSupport support;

    @BeforeEach
    void setUp() {
        support = new ChatTestSupport(memberRepository, jdbc, bookSearchClient);
    }

    @AfterEach
    void cleanUp() {
        support.cleanUp();
    }

    @Test
    void 한_자리_남은_방에_동시에_입장하면_한_명만_들어간다() throws Exception {
        String isbn = support.registerBook(902, "동시입장책");
        Member owner = support.member();
        Long roomId = chatRoomService.create(new RoomCreateRequest(isbn, "두 명 방", List.of(), 2), owner.getId())
                .roomId();
        List<Member> readers = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            readers.add(support.member());
        }

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<Future<ErrorCode>> results = new ArrayList<>();
        for (Member reader : readers) {
            Callable<ErrorCode> task = () -> {
                start.await();
                try {
                    chatRoomService.join(roomId, reader.getId());
                    return null;
                } catch (BusinessException e) {
                    return e.getErrorCode();
                }
            };
            results.add(pool.submit(task));
        }
        start.countDown();
        List<ErrorCode> codes = new ArrayList<>();
        for (Future<ErrorCode> result : results) {
            codes.add(result.get());
        }
        pool.shutdown();

        assertThat(codes).filteredOn(c -> c == null).hasSize(1);
        assertThat(codes).filteredOn(c -> c == ErrorCode.ROOM_FULL).hasSize(THREADS - 1);
        Long active = jdbc.queryForObject(
                "SELECT COUNT(*) FROM chat_participant WHERE room_id = ? AND left_at IS NULL", Long.class, roomId);
        assertThat(active).isEqualTo(2);
    }
}
