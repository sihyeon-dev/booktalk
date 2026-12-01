package com.booktalk.chat.service;

import com.booktalk.book.entity.Edition;
import com.booktalk.book.service.BookService;
import com.booktalk.chat.dto.ChatMessageResponse;
import com.booktalk.chat.dto.ChatSendRequest;
import com.booktalk.chat.dto.ParticipantResponse;
import com.booktalk.chat.dto.RoomCardResponse;
import com.booktalk.chat.dto.RoomCreateRequest;
import com.booktalk.chat.dto.RoomListCondition;
import com.booktalk.chat.dto.RoomUpdateRequest;
import com.booktalk.chat.entity.ChatMessage;
import com.booktalk.chat.entity.ChatParticipant;
import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.chat.entity.ChatRoomTag;
import com.booktalk.chat.repository.ChatMessageRepository;
import com.booktalk.chat.repository.ChatParticipantRepository;
import com.booktalk.chat.repository.ChatRoomRepository;
import com.booktalk.chat.repository.ChatRoomTagRepository;
import com.booktalk.chat.repository.RoomCount;
import com.booktalk.common.config.JpaConfig;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.response.CursorResponse;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.member.entity.Member;
import com.booktalk.member.entity.Role;
import com.booktalk.member.service.MemberService;
import java.time.LocalDateTime;
import java.util.Comparator;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 대화방 (prd.md 4.3, api-spec.md 4.1): 목록·카드·개설·입장·나가기, 메시지 이어 불러오기·참여자 목록, 방 설정·종료(방장).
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

    /**
     * 책 상세의 이 작품 대화방 (api-spec.md 3장, 무한 스크롤). 진행 중인 방만, 지금 대화가 활발한 방부터.
     * 우리 DB에 없는 작품이면 404(프론트는 workId가 null이면 부르지 않음).
     */
    public SliceResponse<RoomCardResponse> getWorkRooms(Long workId, int page, int size, Long memberId) {
        if (!bookService.existsWork(workId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        List<Long> ids = roomRepository.findWorkPopularIds(workId, LocalDateTime.now().minusHours(24),
                size + 1, (long) page * size);
        boolean hasNext = ids.size() > size;
        List<Long> pageIds = hasNext ? ids.subList(0, size) : ids;
        return new SliceResponse<>(toCards(pageIds, memberId), page, size, hasNext);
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
        participantRepository.save(ChatParticipant.join(room, creator, JpaConfig.now()));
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
            participantRepository.save(ChatParticipant.join(room, member, JpaConfig.now()));
        } else {
            participant.rejoin(JpaConfig.now());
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
        participant.leave(JpaConfig.now());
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

    /**
     * 메시지 이어 불러오기 (api-spec.md 1.3 커서). before보다 오래된 메시지를 size건, 오래된 순서로 돌려준다.
     * 참여 중인 사람과 관리자만 읽는다. 종료·폐쇄된 방도 참여 중이면 읽을 수 있다(prd.md 4.3).
     */
    public CursorResponse<ChatMessageResponse> getMessages(Long roomId, Long before, int size, Long memberId) {
        checkCanRead(roomId, memberId);
        List<ChatMessageResponse> newestFirst = messageRepository
                .findNewestFirst(roomId, before, PageRequest.of(0, size + 1)).stream()
                .map(ChatMessageResponse::from)
                .toList();
        return CursorResponse.fromNewestFirst(newestFirst, size);
    }

    /** 참여자 목록. 방장을 맨 앞에 두고 나머지는 들어온 순서. 참여 중인 사람과 관리자만. */
    public List<ParticipantResponse> getParticipants(Long roomId, Long memberId) {
        ChatRoom room = checkCanRead(roomId, memberId);
        return participantRepository.findActiveWithMember(roomId).stream()
                .map(p -> ParticipantResponse.from(p, room.isOwnedBy(p.getMember().getId())))
                .sorted(Comparator.comparing(ParticipantResponse::owner).reversed())   // 정렬이 안정적이라 입장순 유지
                .toList();
    }

    /**
     * 방 설정 변경 (방장). 보낸 값만 바꾸고, tags를 보내면 통째로 바꾼다.
     * 방장이 아니면 403 FORBIDDEN, 종료·폐쇄된 방은 409 ROOM_CLOSED,
     * 최대 인원이 지금 참여자 수보다 작으면 400 INVALID_MAX_MEMBERS. 입장과 겹치지 않도록 방 행을 잠근다.
     */
    @Transactional
    public RoomCardResponse updateSettings(Long roomId, RoomUpdateRequest request, Long memberId) {
        ChatRoom room = lockRoom(roomId);
        checkOwner(room, memberId);
        if (!room.isOpen()) {
            throw new BusinessException(ErrorCode.ROOM_CLOSED);
        }
        if (request.title() == null && request.tags() == null && request.maxMembers() == null) {
            return toCard(roomId, memberId);
        }
        if (request.maxMembers() != null
                && request.maxMembers() < participantRepository.countByRoomIdAndLeftAtIsNull(roomId)) {
            throw new BusinessException(ErrorCode.INVALID_MAX_MEMBERS);
        }
        room.changeSettings(request.title() == null ? null : request.title().strip(), request.maxMembers());
        if (request.tags() != null) {
            tagRepository.deleteAllByRoomId(roomId);
            normalizeTags(request.tags()).forEach(tag -> tagRepository.save(ChatRoomTag.of(room, tag)));
        }
        sendSystemMessage(room, "방장이 방 설정을 바꿨습니다.", RoomEvent.ROOM_UPDATED);
        return toCard(roomId, memberId);
    }

    /** 방 종료 (방장). 참여자는 남아 지난 메시지를 읽는다. 이미 종료·폐쇄된 방이면 409 ROOM_CLOSED. */
    @Transactional
    public void end(Long roomId, Long memberId) {
        ChatRoom room = lockRoom(roomId);
        checkOwner(room, memberId);
        if (!room.isOpen()) {
            throw new BusinessException(ErrorCode.ROOM_CLOSED);
        }
        room.endByOwner();
        sendSystemMessage(room, "방장이 대화방을 종료했습니다.", RoomEvent.ROOM_ENDED);
    }

    /**
     * 관리자 폐쇄 (api-spec.md 9장). 관리자 여부는 Security 경로 규칙과 admin 서비스가 확인한다.
     * 이미 폐쇄된 방이면 아무것도 하지 않고 false를 돌려준다(신고 처리를 다시 해도 실패하지 않게).
     */
    @Transactional
    public boolean closeByAdmin(Long roomId) {
        ChatRoom room = lockRoom(roomId);
        if (room.isClosed()) {
            return false;
        }
        room.closeByAdmin();
        sendSystemMessage(room, "관리자가 대화방을 폐쇄했습니다.", RoomEvent.ROOM_CLOSED);
        return true;
    }

    /**
     * 메시지 보내기 (api-spec.md 4.2, STOMP). 저장 + 방의 최근 메시지 시각 갱신을 한 트랜잭션에서 하고,
     * 커밋 뒤 발행은 ChatMessageCreatedEvent를 받은 쪽이 한다.
     * 방 행을 먼저 잠근다. 잠그지 않으면 두 사람이 동시에 보낼 때, 메시지 INSERT가 외래 키 확인으로 방 행에 공유 잠금을
     * 걸고 last_message_at UPDATE가 같은 행의 배타 잠금을 기다리며 서로 막혀 MySQL 교착 상태(1213)가 난다.
     * 같은 잠금으로 방장의 종료와 겹친 전송도 ROOM_CLOSED로 정확히 걸러진다.
     */
    @Transactional
    public void sendMessage(Long roomId, Long memberId, String content) {
        String text = content == null ? "" : content.strip();
        if (text.isEmpty() || text.length() > ChatSendRequest.MAX_CONTENT_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "메시지는 1~1000자입니다.");
        }
        ChatRoom room = lockRoom(roomId);
        ChatParticipant participant = participantRepository.findByRoomIdAndMemberId(roomId, memberId)
                .filter(ChatParticipant::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_PARTICIPANT));
        if (!room.isOpen()) {
            throw new BusinessException(ErrorCode.ROOM_CLOSED);
        }
        ChatMessage message = messageRepository.save(ChatMessage.talk(room, participant.getMember(), text));
        room.recordTalk(message.getCreatedAt());
        eventPublisher.publishEvent(new ChatMessageCreatedEvent(roomId, ChatMessageResponse.from(message), null));
    }

    /** STOMP 구독 확인용 (StompAuthChannelInterceptor). 나가기를 누르지 않은 참여자면 true. */
    public boolean isActiveParticipant(Long roomId, Long memberId) {
        return participantRepository.existsByRoomIdAndMemberIdAndLeftAtIsNull(roomId, memberId);
    }

    /**
     * 참여 중인 사람이거나 관리자인지. 관리자 여부는 토큰이 아니라 DB에서 본다(바뀔 수 있는 값은 DB 기준,
     * 개발_적용_가이드.md 2장 ⑥). 참여자가 아닐 때만 회원을 조회한다.
     */
    private ChatRoom checkCanRead(Long roomId, Long memberId) {
        ChatRoom room = roomRepository.findById(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (participantRepository.existsByRoomIdAndMemberIdAndLeftAtIsNull(roomId, memberId)
                || memberService.getMember(memberId).getRole() == Role.ADMIN) {
            return room;
        }
        throw new BusinessException(ErrorCode.NOT_PARTICIPANT);
    }

    private static void checkOwner(ChatRoom room, Long memberId) {
        if (!room.isOwnedBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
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
