package com.booktalk.note.client;

/**
 * 재독 가이드를 만드는 생성형 AI (architecture.md 6장, 개발_적용_가이드.md 2장 ③). 지금 구현은 Gemini 하나다.
 * 서비스는 이 인터페이스에만 의존하므로 다른 AI로 바꿔도 서비스 코드는 그대로다. 테스트는 이 인터페이스를 대역으로 바꾼다.
 *
 * <p>실패는 BusinessException으로 던진다: AI 쪽 사용량 초과는 TOO_MANY_REQUESTS(429),
 * 그 밖의 실패(키 없음, 시간 초과, 잘못된 응답, 차단)는 AI_API_ERROR(502).
 */
public interface RereadGuideClient {

    RereadGuideContent generate(RereadGuidePrompt prompt);
}
