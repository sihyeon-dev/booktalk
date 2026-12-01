package com.booktalk.admin.service;

import com.booktalk.admin.dto.AdminCommentItem;
import com.booktalk.admin.dto.AdminMemberItem;
import com.booktalk.admin.dto.AdminPostItem;
import com.booktalk.admin.dto.AdminReportItem;
import com.booktalk.admin.dto.AdminReportItem.TargetSummary;
import com.booktalk.admin.dto.AdminRoomItem;
import com.booktalk.admin.repository.AdminCommentRepository;
import com.booktalk.admin.repository.AdminMemberRepository;
import com.booktalk.admin.repository.AdminPostRepository;
import com.booktalk.admin.repository.AdminRoomRepository;
import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.chat.entity.RoomStatus;
import com.booktalk.chat.repository.ChatParticipantRepository;
import com.booktalk.chat.repository.RoomCount;
import com.booktalk.common.response.PageResponse;
import com.booktalk.post.entity.Comment;
import com.booktalk.post.entity.Post;
import com.booktalk.report.entity.Report;
import com.booktalk.report.entity.ReportStatus;
import com.booktalk.report.entity.ReportTargetType;
import com.booktalk.report.repository.ReportRepository;
import com.booktalk.report.repository.TargetCount;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 표 조회 (api-spec.md 9장, prd.md 4.8): 신고, 회원, 게시글, 댓글, 대화방. 모두 페이지 번호 방식이고 최신순이다.
 * 한 페이지에 필요한 대상 요약·건수·참여자 수는 id를 모아 종류별로 한 번씩 읽는다(줄마다 조회하지 않게).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminQueryService {

    private static final int SUMMARY_MAX_LENGTH = 80;

    private final ReportRepository reportRepository;
    private final AdminMemberRepository memberRepository;
    private final AdminPostRepository postRepository;
    private final AdminCommentRepository commentRepository;
    private final AdminRoomRepository roomRepository;
    private final ChatParticipantRepository participantRepository;

    public PageResponse<AdminReportItem> getReports(ReportStatus status, ReportTargetType targetType,
                                                    int page, int size) {
        Page<Report> reports = reportRepository.findForAdmin(status, targetType, PageRequest.of(page, size));
        Map<ReportTargetType, Set<Long>> idsByType = reports.getContent().stream()
                .collect(Collectors.groupingBy(Report::getTargetType,
                        Collectors.mapping(Report::getTargetId, Collectors.toSet())));
        Map<String, TargetSummary> summaries = loadSummaries(idsByType);
        Map<String, Long> counts = new HashMap<>();
        Set<Long> allIds = reports.getContent().stream().map(Report::getTargetId).collect(Collectors.toSet());
        if (!allIds.isEmpty()) {
            for (TargetCount count : reportRepository.countByTargets(allIds)) {
                counts.put(key(count.targetType(), count.targetId()), count.count());
            }
        }
        return PageResponse.from(reports, report -> {
            String key = key(report.getTargetType(), report.getTargetId());
            return AdminReportItem.of(report, summaries.get(key), counts.getOrDefault(key, 1L));
        });
    }

    public PageResponse<AdminMemberItem> getMembers(String keyword, int page, int size) {
        return PageResponse.from(memberRepository.search(pattern(keyword), PageRequest.of(page, size)),
                AdminMemberItem::from);
    }

    public PageResponse<AdminPostItem> getPosts(String keyword, int page, int size) {
        return PageResponse.from(postRepository.search(pattern(keyword), PageRequest.of(page, size)),
                AdminPostItem::from);
    }

    public PageResponse<AdminCommentItem> getComments(String keyword, int page, int size) {
        return PageResponse.from(commentRepository.search(pattern(keyword), PageRequest.of(page, size)),
                AdminCommentItem::from);
    }

    public PageResponse<AdminRoomItem> getRooms(RoomStatus status, String keyword, int page, int size) {
        Page<ChatRoom> rooms = roomRepository.search(status, pattern(keyword), PageRequest.of(page, size));
        Map<Long, Long> participants = rooms.isEmpty() ? Map.of()
                : participantRepository.countActiveByRoomIds(rooms.map(ChatRoom::getId).toList()).stream()
                        .collect(Collectors.toMap(RoomCount::roomId, RoomCount::count));
        return PageResponse.from(rooms,
                room -> AdminRoomItem.of(room, participants.getOrDefault(room.getId(), 0L)));
    }

    // ===== 내부 =====

    private Map<String, TargetSummary> loadSummaries(Map<ReportTargetType, Set<Long>> idsByType) {
        Map<String, TargetSummary> result = new HashMap<>();
        Set<Long> roomIds = idsByType.get(ReportTargetType.ROOM);
        if (roomIds != null) {
            for (ChatRoom room : roomRepository.findAllWithOwner(roomIds)) {
                result.put(key(ReportTargetType.ROOM, room.getId()), new TargetSummary(room.getTitle(),
                        room.getOwner() == null ? null : room.getOwner().getNickname(),
                        room.getStatus().name(), null));
            }
        }
        Set<Long> postIds = idsByType.get(ReportTargetType.POST);
        if (postIds != null) {
            for (Post post : postRepository.findAllWithWriter(postIds)) {
                result.put(key(ReportTargetType.POST, post.getId()), new TargetSummary(post.getTitle(),
                        post.getWriter().getNickname(), state(post.getDeletedAt() != null), post.getId()));
            }
        }
        Set<Long> commentIds = idsByType.get(ReportTargetType.COMMENT);
        if (commentIds != null) {
            for (Comment comment : commentRepository.findAllWithWriter(commentIds)) {
                result.put(key(ReportTargetType.COMMENT, comment.getId()), new TargetSummary(
                        shorten(comment.getContent()), comment.getWriter().getNickname(),
                        state(comment.isDeleted()), comment.getPost().getId()));
            }
        }
        return result;
    }

    private static String key(ReportTargetType type, Long id) {
        return type.name() + ":" + id;
    }

    private static String state(boolean deleted) {
        return deleted ? "DELETED" : "ACTIVE";
    }

    private static String shorten(String text) {
        return text.length() <= SUMMARY_MAX_LENGTH ? text : text.substring(0, SUMMARY_MAX_LENGTH) + "…";
    }

    /** 앞뒤 공백을 떼고 비었으면 검색하지 않는다(조건 없이 전체). */
    static String pattern(String keyword) {
        return keyword == null || keyword.isBlank() ? null : "%" + keyword.strip() + "%";
    }
}
