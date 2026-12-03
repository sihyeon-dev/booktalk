package com.booktalk.book.service;

import static com.booktalk.book.BookFixtures.book;
import static com.booktalk.book.BookFixtures.testIsbn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.booktalk.book.client.BookInfo;
import com.booktalk.book.client.BookSearchClient;
import com.booktalk.book.entity.Edition;
import com.booktalk.book.repository.EditionRepository;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.book.support.WorkKeyNormalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 작품·판본이 실제 DB에 의도대로 저장되는지 (로컬 MySQL). 카카오는 목이다.
 * 저장은 별도 트랜잭션으로 커밋되므로 테스트가 만든 행은 끝날 때 지운다.
 */
@SpringBootTest
class BookServiceStorageTest {

    @Autowired
    BookService bookService;

    @Autowired
    EditionRepository editionRepository;

    @Autowired
    WorkRepository workRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @MockitoBean
    BookSearchClient bookSearchClient;

    private final Map<String, BookInfo> books = new HashMap<>();
    private final List<String> isbns = new ArrayList<>();

    @BeforeEach
    void setUp() {
        given(bookSearchClient.findByIsbn13(anyString()))
                .willAnswer(inv -> Optional.ofNullable(books.get(inv.<String>getArgument(0))));
    }

    @AfterEach
    void cleanUp() {
        List<Long> workIds = new ArrayList<>();
        for (String isbn : isbns) {
            editionRepository.findWithWorkByIsbn13(isbn).ifPresent(edition -> {
                workIds.add(edition.getWork().getId());
                editionRepository.delete(edition);
            });
        }
        workIds.stream().distinct().forEach(workRepository::deleteById);
    }

    private String register(int number, String title, String author) {
        String isbn = testIsbn(number);
        books.put(isbn, book(isbn, title, author));
        isbns.add(isbn);
        return isbn;
    }

    @Test
    void 같은_작품의_다른_판본은_작품_하나에_판본_둘로_저장된다() {
        String first = register(101, "테스트 작품(초판본)", "테스트 저자");
        String second = register(102, "테스트작품(리커버 에디션)", "테스트 저자");

        Edition a = bookService.getOrCreateEdition(first);
        Edition b = bookService.getOrCreateEdition(second);

        assertThat(a.getWork().getId()).isEqualTo(b.getWork().getId());
        var work = workRepository.findById(a.getWork().getId()).orElseThrow();
        assertThat(work.getWorkKey()).isEqualTo("테스트작품::테스트저자");
        assertThat(work.getTitle()).isEqualTo("테스트 작품(초판본)");   // 처음 저장된 판본의 제목
        assertThat(work.getAuthor()).isEqualTo("테스트 저자");
        assertThat(work.getCreatedAt()).isNotNull();
        Edition stored = editionRepository.findWithWorkByIsbn13(second).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("테스트작품(리커버 에디션)");
        assertThat(stored.getAuthors()).isEqualTo("테스트 저자");
        assertThat(stored.getTranslators()).isEqualTo("번역가");
        assertThat(stored.getSalePrice()).isEqualTo(9000);
    }

    @Test
    void 저자가_다르면_다른_작품으로_저장된다() {
        Edition a = bookService.getOrCreateEdition(register(103, "테스트 동명 작품", "저자 가"));
        Edition b = bookService.getOrCreateEdition(register(104, "테스트 동명 작품", "저자 나"));

        assertThat(a.getWork().getId()).isNotEqualTo(b.getWork().getId());
    }

    @Test
    void 이미_저장된_판본은_다시_저장하지_않는다() {
        String isbn = register(105, "테스트 한 번만", "저자");

        Edition first = bookService.getOrCreateEdition(isbn);
        Edition again = bookService.getOrCreateEdition(isbn);

        assertThat(again.getId()).isEqualTo(first.getId());
        // 사진으로 등록한 책의 판본(V4, isbn13 없음)이 DB에 있어도 깨지지 않게 isbn 쪽에서 비교한다
        assertThat(editionRepository.findAll().stream().filter(e -> isbn.equals(e.getIsbn13()))).hasSize(1);
    }

    @Test
    void 부른_쪽_트랜잭션_안에서_써도_판본과_작품을_돌려주고_롤백돼도_판본은_남는다() {
        String isbn = register(106, "테스트 바깥 트랜잭션", "저자");

        Long workId = transactionTemplate.execute(status -> {
            Edition edition = bookService.getOrCreateEdition(isbn);
            status.setRollbackOnly();   // 예: 대화방 개설이 뒤에서 실패
            return edition.getWork().getId();
        });

        assertThat(editionRepository.findWithWorkByIsbn13(isbn)).isPresent();
        assertThat(workRepository.findById(workId)).isPresent();
    }

    @Test
    void 여러_요청이_동시에_같은_책을_처음_골라도_작품_판본은_하나씩만_저장되고_모두_같은_판본을_받는다() throws Exception {
        String isbn = register(107, "테스트 동시 저장", "동시 저자");
        // 같은 작품의 다른 판본도 동시에 → 작품 유니크 키 충돌 경로
        String sibling = register(108, "테스트 동시 저장(특별판)", "동시 저자");
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Edition>> results = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                String target = i % 2 == 0 ? isbn : sibling;
                Callable<Edition> task = () -> {
                    start.await();
                    return bookService.getOrCreateEdition(target);
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            for (Future<Edition> result : results) {
                result.get();   // 예외 없이 끝나야 함
            }
        } finally {
            pool.shutdown();
        }

        Edition a = editionRepository.findWithWorkByIsbn13(isbn).orElseThrow();
        Edition b = editionRepository.findWithWorkByIsbn13(sibling).orElseThrow();
        assertThat(a.getWork().getId()).isEqualTo(b.getWork().getId());
        assertThat(workRepository.findByWorkKey(WorkKeyNormalizer.workKey("테스트 동시 저장", "동시 저자"))).isPresent();
        for (int i = 0; i < threads; i++) {
            Long expected = (i % 2 == 0 ? a : b).getId();
            assertThat(results.get(i).get().getId()).isEqualTo(expected);
        }
    }
}
