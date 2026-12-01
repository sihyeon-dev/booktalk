package com.booktalk.note.service;

import com.booktalk.book.entity.Work;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.note.client.RereadGuideClient;
import com.booktalk.note.client.RereadGuideContent;
import com.booktalk.note.client.RereadGuidePrompt;
import com.booktalk.note.dto.RereadGuideResponse;
import com.booktalk.note.entity.ReadingNote;
import com.booktalk.note.entity.RereadGuide;
import com.booktalk.note.repository.ReadingNoteRepository;
import com.booktalk.note.repository.RereadGuideRepository;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * 재독 가이드 (api-spec.md 6장, prd.md 4.6). 회원·책마다 하나를 저장하고, 다시 만들면 덮어쓴다.
 *
 * <p><b>만들기에는 트랜잭션을 걸지 않는다.</b> AI 호출은 수 초가 걸리므로 그동안 DB 연결을 붙잡지 않도록
 * 재료 읽기(저장소 호출마다 짧은 트랜잭션) → AI 호출(트랜잭션 없음) → 저장(RereadGuideWriter의 새 트랜잭션) 순서로 나눈다.
 * 같은 클래스 안의 @Transactional 메서드를 부르면 프록시를 거치지 않아 적용되지 않으므로 저장은 다른 빈에 둔다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RereadGuideService {

    /** AI에 보내는 노트 수와 길이 (무료 등급 토큰을 아끼고 답이 늦어지지 않게, 제안). */
    static final int NOTES_MAX = 20;
    static final int THOUGHT_MAX = 500;
    static final int QUOTE_MAX = 300;
    static final int NOTES_TOTAL_MAX = 6000;

    private static final String MEMBER_LIMIT_MESSAGE = "재독 가이드는 하루에 %d번까지 만들 수 있습니다. 내일 다시 시도해 주세요.";
    private static final String TOTAL_LIMIT_MESSAGE = "오늘은 재독 가이드를 더 만들 수 없습니다. 내일 다시 시도해 주세요.";

    private final RereadGuideRepository guideRepository;
    private final ReadingNoteRepository noteRepository;
    private final WorkRepository workRepository;
    private final RereadGuideWriter writer;
    private final RereadGuideClient client;
    private final RereadGuideRateLimiter limiter;
    private final RereadGuideLimitProperties limitProperties;
    private final ObjectMapper objectMapper;

    /** 저장된 가이드. 없으면(아직 만들지 않았거나 없는 작품) 404. */
    @Transactional(readOnly = true)
    public RereadGuideResponse get(Long memberId, Long workId) {
        RereadGuide guide = guideRepository.findByMemberIdAndWorkId(memberId, workId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        RereadGuideContent content = objectMapper.readValue(guide.getContent(), RereadGuideContent.class);
        return RereadGuideResponse.of(workId, content, guide.getCreatedAt());
    }

    /** 만들기·다시 만들기. 없는 작품 404, 우리 쪽 횟수 제한 429, AI 실패는 클라이언트가 던진 429·502. */
    public RereadGuideResponse generate(Long memberId, Long workId) {
        Work work = workRepository.findById(workId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        RereadGuidePrompt prompt = new RereadGuidePrompt(work.getTitle(), work.getAuthor(), description(workId),
                notes(memberId, workId));

        switch (limiter.tryAcquire(memberId)) {
            case MEMBER -> throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS,
                    MEMBER_LIMIT_MESSAGE.formatted(limitProperties.memberPerDay()));
            case TOTAL -> throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, TOTAL_LIMIT_MESSAGE);
            case OK -> {
            }
        }

        RereadGuideContent content = client.generate(prompt);
        String json = objectMapper.writeValueAsString(content);
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS); // DATETIME(6)과 같은 정밀도
        save(memberId, workId, json, now);
        log.info("재독 가이드 생성 memberId={} workId={} notes={}", memberId, workId, prompt.notes().size());
        return RereadGuideResponse.of(workId, content, now);
    }

    private void save(Long memberId, Long workId, String json, LocalDateTime now) {
        try {
            writer.save(memberId, workId, json, now);
        } catch (DataIntegrityViolationException e) {
            // 같은 회원이 같은 책을 동시에 처음 만들어 유니크 키에 걸림: 먼저 저장된 줄을 덮어쓴다.
            writer.save(memberId, workId, json, now);
        }
    }

    private String description(Long workId) {
        List<String> descriptions = guideRepository.findDescriptions(workId, PageRequest.of(0, 1));
        return descriptions.isEmpty() ? null : descriptions.getFirst();
    }

    /** 이 책의 내 노트 최근 것부터 NOTES_MAX개, 칸마다 자르고 합계 길이를 넘으면 거기까지. */
    private List<RereadGuidePrompt.NoteInput> notes(Long memberId, Long workId) {
        List<RereadGuidePrompt.NoteInput> inputs = new ArrayList<>();
        int total = 0;
        for (ReadingNote note : noteRepository.findMine(memberId, workId, PageRequest.of(0, NOTES_MAX))) {
            RereadGuidePrompt.NoteInput input = new RereadGuidePrompt.NoteInput(
                    note.getPage(), cut(note.getQuote(), QUOTE_MAX), cut(note.getThought(), THOUGHT_MAX));
            int length = input.thought().length() + (input.quote() == null ? 0 : input.quote().length());
            if (!inputs.isEmpty() && total + length > NOTES_TOTAL_MAX) {
                break;
            }
            inputs.add(input);
            total += length;
        }
        return inputs;
    }

    private static String cut(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }
}
