package com.booktalk.member.service;

import com.booktalk.common.response.PageResponse;
import com.booktalk.member.dto.MyCommentItem;
import com.booktalk.member.dto.MyPostItem;
import com.booktalk.member.repository.MyActivityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 마이페이지 활동 내역 (prd.md 4.1): 내가 쓴 글, 내 댓글. 둘 다 페이지 번호 방식이다(api-spec.md 1.3).
 * "참여한 대화방"은 별도 API 없이 홈의 내 대화방(GET /api/rooms?scope=MINE)을 쓴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyActivityService {

    private final MyActivityRepository activityRepository;

    public PageResponse<MyPostItem> getMyPosts(Long memberId, int page, int size) {
        return PageResponse.from(activityRepository.findMyPosts(memberId, PageRequest.of(page, size)));
    }

    public PageResponse<MyCommentItem> getMyComments(Long memberId, int page, int size) {
        return PageResponse.from(activityRepository.findMyComments(memberId, PageRequest.of(page, size)));
    }
}
