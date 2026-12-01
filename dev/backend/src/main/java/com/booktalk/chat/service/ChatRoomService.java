package com.booktalk.chat.service;

import com.booktalk.book.entity.Edition;
import com.booktalk.book.service.BookService;
import com.booktalk.chat.dto.ChatMessageResponse;
import com.booktalk.chat.dto.RoomCardResponse;
import com.booktalk.chat.dto.RoomCreateRequest;
import com.booktalk.chat.dto.RoomListCondition;
import com.booktalk.chat.entity.ChatMessage;
import com.booktalk.chat.entity.ChatParticipant;
import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.chat.entity.ChatRoomTag;
import com.booktalk.chat.repository.ChatMessageRepository;
import com.booktalk.chat.repository.ChatParticipantRepository;
import com.booktalk.chat.repository.ChatRoomRepository;
import com.booktalk.chat.repository.ChatRoomTagRepository;
import com.booktalk.chat.repository.RoomCount;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.member.entity.Member;
import com.booktalk.member.service.MemberService;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 대화방 (prd.md 4.3, api-spec.md 4.1): 목록·카드·개설·입장·나가기.
 * 작품·판본은 BookService로, 회원은 MemberService로만 얻는다(개발_적용_가이드.md 2장 ⑥).
 * 상태가 바뀌면 시스템 메시지를 저장하고 ChatMessageCreatedEvent를 발행한다. 방 안 사람들에게 보내는 일은
 * 커밋 뒤 STOMP 발행기가 한다(architecture.md 3.2).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomService {

    private final ChatRoomRepository roomRepository;
    private final ChatRoomTagRepository tagRepository;
    private final ChatParticipantRepository participantRepository;
    private final ChatMessageRepository messageRepository;
    private final BookService bookService;
    private final MemberService memberService;
    private final TransactionTemplate transactionTemplate;
    private final ApplicationEventPublisher eventPublisher;

    /** 홈 대화방 목록 (무한 스크롤). 비회원의 내 대화방은 경로가 열려 있으므로 여기서 401로 막는다(api-spec.md 10장). */
    public SliceResponse<RoomCardResponse> getRooms(RoomListCondition condition, Long memberId) {
        if (condition.scope() == RoomListCondition.Scope.MINE && memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        int limit = condition.size() + 1;   // 한 건 더 읽어 다음 페이지가 있는지 본다
        long offset = (long) condition.page() * condition.size();
        String keyword = condition.keywordPattern();

        List<Long> ids = switch (condition.sort()) {
            case POPULAR -> roomRepository.findExplorePopularIds(
                    LocalDateTime.now().minusHours(24), keyword, limit, offset);
            case LATEST -> roomRepository.findExploreLatestIds(keyword, limit, offset);
            case RECENT_MESSAGE -> roomRepository.findMineRecentMessageIds(memberId, keyword, limit, offset);
            case JOINED -> roomRepository.findMineJoinedIds(memberId, keyword, limit, offset);
        };
        boolean hasNext = ids.size() > condition.size();
        List<Long> pageIds = hasNext ? ids.subList(0, condition.size()) : ids;
        return new SliceResponse<>(toCards(pageIds, memberId), condition.page(), condition.size(), hasNext);
    }

    /** 카드 1건. 상태와 상관없이 보여 준다(종료된 방도 내 대화방에서 열 수 있으므로). */
    public RoomCardResponse getRoom(Long roomId, Long memberId) {
        if (!roomRepository.existsById(roomId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return toCard(roomId, memberId);
    }

    /**
     * 개설: 작품·판본 찾기(없으면 카카오 조회 후 저장) → 방 + 태그 + 방장 참여 + 시스템 메시지 (db-design.md 7장).
     * 카카오를 기다리는 동안 DB 연결을 잡지 않도록 이 메서드는 트랜잭션을 열지 않고(SUPPORTS),
     * 책을 얻은 뒤 저장 묶음만 TransactionTemplate으로 한 트랜잭션에서 한다(개발_적용_가이드.md 6장).
     * 뒤에서 실패해도 작품·판본은 남는다(별도 트랜잭션, 문제없음).
     */
    @Transactional(propagation = Propagation.SUPPORTS)
    public RoomCardResponse create(RoomCreateRequest request, Long memberId) {
        Edition edition = bookService.getOrCreateEdition(request.isbn13());
        return transactionTemplate.execute(status -> createRoom(request, edition, memberId));
    }

    private RoomCardResponse createRoom(RoomCreateRequest request, Edition edition, Long memberId) {
        Member creator = memberService.getMember(memberId);
        int maxMembers = request.maxMembers() == null ? RoomCreateRequest.DEFAULT_MAX_MEMBERS : request.maxMembers();
        // 돌려받은 판본은 작품을 함께 읽어 둔 객체다. 다시 조회하지 않고 그대로 연관관계에 넣는다(BookService 설명).
        ChatRoom room = roomRepository.save(ChatRoom.open(edition, creator, request.title().strip(), maxMembers));
        normalizeTags(request.tags()).forEach(tag -> tagRepository.save(ChatRoomTag.of(room, tag)));
        participantRepository.save(ChatParticipant.join(room, creator, LocalDateTime.now()));
        sendSystemMessage(room, creator.getNickname() + " 님이 대화방을 만들었습니다.", null);
        return toCard(room.getId(), memberId);
    }

    /**
     * 입장. 이미 참여 중이면 아무것도 바꾸지 않고 카드를 돌려준다.
     * 종료·폐쇄된 방은 참여 중인 사람(나가지 않은 사람)만 들어가 지난 메시지를 읽고, 그 밖의 사람은 409 ROOM_CLOSED.
     * 정원이 찼으면 409 ROOM_FULL. 나갔다가 다시 들어오면 같은 줄을 다시 쓴다.
     */
    @Transactional
    public RoomCardResponse join(Long roomId, Long memberId) {
        ChatRoom room = lockRoom(roomId);
        ChatParticipant participant = participantRepository.findByRoomIdAndMemberId(roomId, memberId).orElse(null);
        if (participant != null && participant.isActive()) {
            return toCard(roomId, memberId);
        }
        if (!room.isOpen()) {
            throw new BusinessException(ErrorCode.ROOM_CLOSED);
        }
        if (participantRepository.countByRoomIdAndLeftAtIsNull(roomId) >= room.getMaxMembers()) {
            throw new BusinessException(ErrorCode.ROOM_FULL);
        }
        Member member = memberService.getMember(memberId);
        if (participant == null) {
            participantRepository.save(ChatParticipant.join(room, member, LocalDateTime.now()));
        } else {
            participant.rejoin(LocalDateTime.now());
        }
        sendSystemMessage(room, member.getNickname() + " 님이 들어왔습니다.", RoomEvent.JOIN);
        return toCard(roomId, memberId);
    }

    /**
     * 나가기. 참여 중이 아니면 403 NOT_PARTICIPANT.
     * 진행 중인 방에서 방장이 나가면 가장 먼저 들어온 참여자에게 넘기고, 남은 사람이 없으면 방을 종료한다(prd.md 4.3).
     * 이미 종료·폐쇄된 방에서 나가면 내 대화방에서 빼기만 하고 알림·위임은 하지 않는다.
     */
    @Transactional
    public void leave(Long roomId, Long memberId) {
        ChatRoom room = lockRoom(roomId);
        ChatParticipant participant = participantRepository.findByRoomIdAndMemberId(roomId, memberId)
                .filter(ChatParticipant::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_PARTICIPANT));
        participant.leave(LocalDateTime.now());
        if (!room.isOpen()) {
            return;
        }
        sendSystemMessage(room, participant.getMember().getNickname() + " 님이 나갔습니다.", RoomEvent.LEAVE);
        if (!room.isOwnedBy(memberId)) {
            return;
        }
        participantRepository.findNextOwner(roomId, memberId).ifPresentOrElse(
                next -> {
                    room.changeOwner(next.getMember());
                    sendSystemMessage(room, next.getMember().getNickname() + " 님이 방장이 되었습니다.",
                            RoomEvent.OWNER_CHANGED);
                },
                () -> {
                    room.endBecauseEmpty();
                    sendSystemMessage(room, "참여자가 없어 대화방이 종료되었습니다.", RoomEvent.ROOM_ENDED);
                });
    }

    /** 트랜잭션의 첫 조회여야 한다. 뒤의 참여자 수 조회가 잠금 이후(다른 입장이 커밋된 뒤)의 값을 보게 하기 위해서다. */
    private ChatRoom lockRoom(Long roomId) {
        return roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private void sendSystemMessage(ChatRoom room, String content, RoomEvent event) {
        ChatMessage message = messageRepository.save(ChatMessage.system(room, content));
        eventPublisher.publishEvent(
                new ChatMessageCreatedEvent(room.getId(), ChatMessageResponse.from(message), event));
    }

    /** 앞의 # 하나를 떼고, 같은 태그는 한 번만(입력 순서 유지). 개수·길이는 요청 DTO가 이미 확인했다. */
    static List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String tag : tags) {
            String name = tag.strip();
            if (name.startsWith("#")) {
                name = name.substring(1);
            }
            if (!name.isEmpty()) {
                result.add(name);
            }
        }
        return List.copyOf(result);
    }

    private RoomCardResponse toCard(Long roomId, Long memberId) {
        return toCards(List.of(roomId), memberId).getFirst();
    }

    /** 방 id 순서대로 카드를 만든다. 카드 값은 방마다가 아니라 id 묶음으로 한 번씩 조회한다(N+1 방지). */
    private List<RoomCardResponse> toCards(List<Long> roomIds, Long memberId) {
        if (roomIds.isEmpty()) {
            return List.of();
        }
        Map<Long, ChatRoom> rooms = roomRepository.findAllWithBookByIdIn(roomIds).stream()
                .collect(Collectors.toMap(ChatRoom::getId, Function.identity()));
        Map<Long, List<String>> tags = tagRepository.findAllByRoomIds(roomIds).stream()
                .collect(Collectors.groupingBy(t -> t.getRoom().getId(),
                        Collectors.mapping(ChatRoomTag::getName, Collectors.toList())));
        Map<Long, Long> participantCounts = toMap(participantRepository.countActiveByRoomIds(roomIds));
        Map<Long, Long> messageCounts = toMap(messageRepository.countTalkByRoomIds(roomIds));
        Map<Long, ChatMessage> lastMessages = messageRepository.findLastTalkByRoomIds(roomIds).stream()
                .collect(Collectors.toMap(m -> m.getRoom().getId(), Function.identity()));
        Set<Long> joinedIds = memberId == null
                ? Set.of() : new HashSet<>(participantRepository.findActiveRoomIds(memberId, roomIds));

        return roomIds.stream()
                .map(rooms::get)
                .filter(Objects::nonNull)
                .map(room -> RoomCardResponse.of(room,
                        tags.getOrDefault(room.getId(), List.of()),
                        participantCounts.getOrDefault(room.getId(), 0L),
                        messageCounts.getOrDefault(room.getId(), 0L),
                        lastMessages.get(room.getId()),
                        joinedIds.contains(room.getId()),
                        room.isOwnedBy(memberId)))
                .toList();
    }

    private static Map<Long, Long> toMap(List<RoomCount> counts) {
        return counts.stream().collect(Collectors.toMap(RoomCount::roomId, RoomCount::count));
    }
}
