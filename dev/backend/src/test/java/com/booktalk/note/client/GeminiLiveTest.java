package com.booktalk.note.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 실제 Gemini 키로 재독 가이드를 한 번 만들어 보는 수동 테스트. 평소 ./gradlew test에서는 건너뛴다(무료 등급 한도를 아낌).
 * 실행: PowerShell에서 $env:BOOKTALK_LIVE_GEMINI='true'; ./gradlew test --tests '*GeminiLiveTest'
 * DB에는 저장하지 않는다(클라이언트만 부름).
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "BOOKTALK_LIVE_GEMINI", matches = "true")
class GeminiLiveTest {

    @Autowired
    RereadGuideClient client;

    @Test
    void 어린_왕자_재독_가이드를_만든다() {
        RereadGuideContent content = client.generate(new RereadGuidePrompt("어린 왕자", "앙투안 드 생텍쥐페리", null,
                List.of(new RereadGuidePrompt.NoteInput("90", "가장 중요한 것은 눈에 보이지 않아", "여우의 말이 오래 남았다."))));

        assertThat(content.perspectives()).isNotEmpty().hasSizeLessThanOrEqualTo(3);
        assertThat(content.howToRead()).isNotBlank();
        assertThat(content.questions()).isNotEmpty();
    }
}
