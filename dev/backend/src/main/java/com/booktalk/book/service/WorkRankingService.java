package com.booktalk.book.service;

import com.booktalk.book.dto.WorkRankItem;
import com.booktalk.book.repository.WorkRankingRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "책" 메뉴 첫 화면: 지금 대화가 많은 책, 회원들이 많이 완독한 책 (api-spec.md 3장, prd.md 4.2).
 * 저장된 작품만 세고 카카오는 부르지 않는다. 아무것도 저장하지 않는 읽기 전용 서비스다.
 *
 * <p>누구나 여는 화면이라 결과를 서버 메모리에 짧게(기본 1분) 담아 둔다. 다른 캐시(검색 10분)와 유지 시간이
 * 달라 공용 spring.cache 설정에 넣지 않고 이 서비스 안에 둔다. 1분 늦게 보여도 순위 화면이라 문제없다.
 */
@Service
@Transactional(readOnly = true)
public class WorkRankingService {

    /** 대화방 인기순과 같은 기준: 최근 24시간 (prd.md 4.3) */
    private static final Duration TALK_WINDOW = Duration.ofHours(24);

    private final WorkRankingRepository workRankingRepository;
    private final Cache<String, List<WorkRankItem>> cache;

    /** 캐시 유지 시간은 테스트가 0으로 끌 수 있게 설정값으로 받는다(기본 1분, application.yml에는 두지 않음). */
    public WorkRankingService(WorkRankingRepository workRankingRepository,
                              @Value("${booktalk.book.ranking-cache-ttl:PT1M}") Duration cacheTtl) {
        this.workRankingRepository = workRankingRepository;
        this.cache = Caffeine.newBuilder().expireAfterWrite(cacheTtl).maximumSize(100).build();
    }

    public List<WorkRankItem> getMostTalked(int size) {
        return cache.get("talked:" + size, key -> workRankingRepository
                .findMostTalked(LocalDateTime.now().minus(TALK_WINDOW), size).stream()
                .map(WorkRankItem::from)
                .toList());
    }

    public List<WorkRankItem> getMostRead(int size) {
        return cache.get("read:" + size, key -> workRankingRepository.findMostRead(size).stream()
                .map(WorkRankItem::from)
                .toList());
    }
}
