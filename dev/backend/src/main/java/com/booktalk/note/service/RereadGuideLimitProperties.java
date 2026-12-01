package com.booktalk.note.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml의 booktalk.reread-guide.limit (제안 값). Gemini 무료 등급 한도는 프로젝트(키) 하나에 걸리므로,
 * 한 회원이 다 써 버리지 않게 회원별 하루 횟수와 서버 전체 하루 횟수를 우리 쪽에서 먼저 막는다.
 */
@ConfigurationProperties(prefix = "booktalk.reread-guide.limit")
public record RereadGuideLimitProperties(int memberPerDay, int totalPerDay) {
}
