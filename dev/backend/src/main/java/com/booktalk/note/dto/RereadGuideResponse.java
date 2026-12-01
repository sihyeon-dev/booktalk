package com.booktalk.note.dto;

import com.booktalk.note.client.RereadGuideContent;
import java.time.LocalDateTime;
import java.util.List;

/** 재독 가이드 (api-spec.md 6장). createdAt은 마지막으로 만든 시각. */
public record RereadGuideResponse(Long workId, List<RereadGuideContent.Perspective> perspectives, String howToRead,
                                  List<String> questions, LocalDateTime createdAt) {

    public static RereadGuideResponse of(Long workId, RereadGuideContent content, LocalDateTime createdAt) {
        return new RereadGuideResponse(workId, content.perspectives(), content.howToRead(), content.questions(),
                createdAt);
    }
}
