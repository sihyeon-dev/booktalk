package com.booktalk.note.service;

import com.booktalk.book.repository.WorkRepository;
import com.booktalk.member.repository.MemberRepository;
import com.booktalk.note.entity.RereadGuide;
import com.booktalk.note.repository.RereadGuideRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 재독 가이드 저장만 하는 곳. RereadGuideService만 부른다.
 *
 * <p>AI 호출(수 초)이 끝난 뒤에 짧은 새 트랜잭션으로 저장한다. 호출하는 동안 DB 연결과 트랜잭션을 붙잡지 않기 위해서다.
 * 같은 회원이 같은 책을 동시에 처음 만들면 한쪽이 유니크 키에 걸리는데, 이 트랜잭션만 롤백되고 서비스가 한 번 더 부르면
 * 먼저 저장된 줄을 덮어쓴다(EditionWriter와 같은 방식).
 */
@Component
@RequiredArgsConstructor
public class RereadGuideWriter {

    private final RereadGuideRepository guideRepository;
    private final MemberRepository memberRepository;
    private final WorkRepository workRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RereadGuide save(Long memberId, Long workId, String content, LocalDateTime createdAt) {
        return guideRepository.findByMemberIdAndWorkId(memberId, workId)
                .map(guide -> {
                    guide.overwrite(content, createdAt);
                    return guide;
                })
                .orElseGet(() -> guideRepository.saveAndFlush(RereadGuide.create(
                        memberRepository.getReferenceById(memberId), workRepository.getReferenceById(workId),
                        content, createdAt)));
    }
}
