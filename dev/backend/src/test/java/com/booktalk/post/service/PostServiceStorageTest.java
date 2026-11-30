package com.booktalk.post.service;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.booktalk.book.client.BookSearchClient;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.member.entity.Member;
import com.booktalk.member.repository.MemberRepository;
import com.booktalk.post.dto.CommentRequest;
import com.booktalk.post.dto.PostDetailResponse;
import com.booktalk.post.dto.PostSaveRequest;
import com.booktalk.post.entity.Post;
import com.booktalk.post.entity.PostCategory;
import com.booktalk.post.repository.PostRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제로 커밋해야 확인되는 것 (로컬 MySQL): 동시 추천·댓글의 숫자, 실패한 추천의 롤백,
 * 수정이 동시에 바뀐 숫자를 덮지 않음, 처음 고른 책의 저장. 만든 행은 끝날 때 지운다.
 */
@SpringBootTest
class PostServiceStorageTest {

    private static final int THREADS = 8;

    @Autowired
    PostService postService;

    @Autowired
    PostRepository postRepository;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final List<Long> memberIds = new ArrayList<>();
    private final List<String> isbns = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (Long memberId : memberIds) {
            jdbcTemplate.update("delete from post_like where post_id in (select id from post where member_id = ?)",
                    memberId);
            jdbcTemplate.update("delete from comment where post_id in (select id from post where member_id = ?)",
                    memberId);
            jdbcTemplate.update("delete from post where member_id = ?", memberId);
        }
        memberIds.forEach(id -> jdbcTemplate.update("delete from member where id = ?", id));
        for (String isbn : isbns) {
            List<Long> workIds = jdbcTemplate.queryForList("select work_id from edition where isbn13 = ?", Long.class,
                    isbn);
            jdbcTemplate.update("delete from edition where isbn13 = ?", isbn);
            workIds.forEach(id -> jdbcTemplate.update("delete from work where id = ?", id));
        }
    }

    @Test
    void 여러_명이_동시에_추천해도_교착_없이_모두_센다() throws Exception {
        Long postId = newPost(newMember());
        List<Long> likers = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            likers.add(newMember());
        }

        List<String> results = runTogether(likers.stream()
                .<Callable<Object>>map(id -> () -> postService.like(postId, id))
                .toList());

        assertThat(results).containsOnly("OK");
        assertThat(count("select like_count from post where id = ?", postId)).isEqualTo(THREADS);
        assertThat(count("select count(*) from post_like where post_id = ?", postId)).isEqualTo(THREADS);
    }

    @Test
    void 같은_회원이_동시에_추천하면_한_번만_되고_숫자도_1이다() throws Exception {
        Long postId = newPost(newMember());
        Long liker = newMember();
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> postService.like(postId, liker));
        }

        List<String> results = runTogether(tasks);

        assertThat(results).filteredOn("OK"::equals).hasSize(1);
        assertThat(results).filteredOn(ErrorCode.ALREADY_LIKED.name()::equals).hasSize(THREADS - 1);
        assertThat(count("select like_count from post where id = ?", postId)).isEqualTo(1);
    }

    @Test
    void 동시에_댓글을_쓰고_같은_댓글을_동시에_지워도_댓글_수가_맞는다() throws Exception {
        Long writer = newMember();
        Long postId = newPost(writer);
        List<Callable<Object>> writes = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            writes.add(() -> postService.addComment(postId, writer, new CommentRequest("댓글")));
        }
        assertThat(runTogether(writes)).containsOnly("OK");
        assertThat(count("select comment_count from post where id = ?", postId)).isEqualTo(THREADS);

        Long commentId = jdbcTemplate.queryForObject("select min(id) from comment where post_id = ?", Long.class,
                postId);
        List<Callable<Object>> deletes = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            deletes.add(() -> {
                postService.deleteComment(commentId, writer);
                return null;
            });
        }

        List<String> results = runTogether(deletes);

        assertThat(results).filteredOn("OK"::equals).hasSize(1);
        assertThat(results).filteredOn(ErrorCode.NOT_FOUND.name()::equals).hasSize(THREADS - 1);
        assertThat(count("select comment_count from post where id = ?", postId)).isEqualTo(THREADS - 1);
    }

    @Test
    void 글을_고치는_동안_늘어난_숫자와_삭제_표시는_덮이지_않는다() {
        Long writer = newMember();
        Long postId = newPost(writer);
        Long liker = newMember();

        transactionTemplate.executeWithoutResult(status -> {
            Post post = postRepository.findById(postId).orElseThrow();
            // 글을 읽은 뒤 다른 요청(다른 스레드 = 다른 트랜잭션)이 추천하고 지운다.
            CompletableFuture.runAsync(() -> {
                postService.like(postId, liker);
                postService.delete(postId, writer);
            }).join();
            post.edit(PostCategory.GENERAL, "고친 제목", "고친 내용", null);
        });

        assertThat(count("select like_count from post where id = ?", postId)).isEqualTo(1);
        assertThat(count("select count(*) from post where id = ? and deleted_at is not null", postId)).isEqualTo(1);
    }

    @Test
    void 추천과_댓글은_글의_수정_시각을_바꾸지_않는다() {
        Long writer = newMember();
        Long postId = newPost(writer);
        PostDetailResponse before = postService.getDetail(postId, writer);
        var updatedAt = jdbcTemplate.queryForObject("select updated_at from post where id = ?",
                java.time.LocalDateTime.class, postId);

        postService.like(postId, writer);
        postService.addComment(postId, writer, new CommentRequest("댓글"));
        PostDetailResponse after = postService.getDetail(postId, writer);

        assertThat(after.viewCount()).isEqualTo(before.viewCount() + 1);
        assertThat(jdbcTemplate.queryForObject("select updated_at from post where id = ?",
                java.time.LocalDateTime.class, postId)).isEqualTo(updatedAt);
    }

    @Test
    void 처음_고른_책으로_추천글을_쓰고_고치면_작품과_판본이_저장되어_연결된다() {
        Long writer = newMember();
        String first = register(602, "post-테스트 새 책 602");
        String second = register(603, "post-테스트 새 책 603");

        Long postId = postService.create(writer,
                new PostSaveRequest(PostCategory.RECOMMEND, "post-추천", "내용", first)).postId();
        PostDetailResponse created = postService.getDetail(postId, writer);
        postService.update(postId, writer,
                new PostSaveRequest(PostCategory.RECOMMEND, "post-추천", "내용", second));
        PostDetailResponse updated = postService.getDetail(postId, writer);

        assertThat(created.book().isbn13()).isEqualTo(first);
        assertThat(updated.book().isbn13()).isEqualTo(second);
        assertThat(updated.book().workId()).isNotEqualTo(created.book().workId());
        assertThat(count("select work_id from post where id = ?", postId))
                .isEqualTo(updated.book().workId().intValue());
    }

    // ===== 도우미 =====

    private Long newMember() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Long id = memberRepository.saveAndFlush(
                Member.join("post-" + suffix + "@test.booktalk", "hash", "p" + suffix)).getId();
        memberIds.add(id);
        return id;
    }

    private Long newPost(Long memberId) {
        return postService.create(memberId,
                new PostSaveRequest(PostCategory.GENERAL, "post-동시성", "내용", null)).postId();
    }

    private String register(int number, String title) {
        String isbn = testIsbn(number);
        isbns.add(isbn);
        given(bookSearchClient.findByIsbn13(anyString())).willAnswer(inv -> {
            String requested = inv.getArgument(0);
            return isbns.contains(requested)
                    ? Optional.of(book(requested, "post-테스트 새 책 " + requested, "post-저자"))
                    : Optional.empty();
        });
        return isbn;
    }

    private int count(String sql, Long id) {
        return jdbcTemplate.queryForObject(sql, Integer.class, id);
    }

    /** 모두 준비된 뒤 한꺼번에 시작한다. 결과는 "OK" 또는 오류 코드 이름. */
    private static List<String> runTogether(List<Callable<Object>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        // close()는 남은 작업이 끝날 때까지 기다린다. 하나가 실패해도 다른 작업이 정리(cleanUp)와 겹치지 않는다.
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<String>> futures = tasks.stream()
                    .map(task -> executor.submit(() -> {
                        start.await();
                        try {
                            task.call();
                            return "OK";
                        } catch (BusinessException e) {
                            return e.getErrorCode().name();
                        }
                    }))
                    .toList();
            start.countDown();
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get()); // 교착 같은 다른 예외는 여기서 테스트를 실패시킨다.
            }
            return results;
        }
    }
}
