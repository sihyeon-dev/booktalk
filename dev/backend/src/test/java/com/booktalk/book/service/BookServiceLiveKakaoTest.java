package com.booktalk.book.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.booktalk.book.entity.Edition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 실제 카카오 키로 판본 저장을 확인하는 수동 테스트. 평소 ./gradlew test에서는 건너뛴다.
 * 실행: PowerShell에서 $env:BOOKTALK_LIVE_KAKAO='true'; ./gradlew test --tests '*BookServiceLiveKakaoTest'
 * 저장한 작품·판본은 실제 책 데이터라 지우지 않는다(이후 대화방·서재가 그대로 씀).
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "BOOKTALK_LIVE_KAKAO", matches = "true")
class BookServiceLiveKakaoTest {

    @Autowired
    BookService bookService;

    @Test
    void 어린_왕자_두_판본은_한_작품으로_저장되고_데미안은_다른_작품이다() {
        Edition yeollin = bookService.getOrCreateEdition("9788932917245");   // 열린책들, 황현산 옮김
        Edition munhak = bookService.getOrCreateEdition("9788954603096");    // 문학동네, 김화영 옮김
        Edition firstEdition = bookService.getOrCreateEdition("9791164455300"); // 더스토리 초판본
        Edition demian = bookService.getOrCreateEdition("9788937460449");    // 민음사

        assertThat(munhak.getWork().getId()).isEqualTo(yeollin.getWork().getId());
        assertThat(firstEdition.getWork().getId()).isEqualTo(yeollin.getWork().getId());
        assertThat(demian.getWork().getId()).isNotEqualTo(yeollin.getWork().getId());
        assertThat(yeollin.getWork().getWorkKey()).isEqualTo("어린왕자::앙투안드생텍쥐페리");
    }
}
