package com.booktalk.note.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * 재독 가이드 내용 (prd.md 4.6 출력): 주목할 관점 2~3개, 읽는 방법, 생각해 볼 질문.
 * DB의 reread_guide.content에 이 모양 그대로 JSON으로 저장하고, 응답에도 같은 이름으로 내보낸다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RereadGuideContent(List<Perspective> perspectives, String howToRead, List<String> questions) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Perspective(String title, String description) {
    }
}
