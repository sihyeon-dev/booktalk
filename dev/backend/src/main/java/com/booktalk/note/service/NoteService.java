package com.booktalk.note.service;

import com.booktalk.book.entity.Work;
import com.booktalk.book.repository.WorkRepository;
import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.chat.repository.ChatParticipantRepository;
import com.booktalk.chat.repository.ChatRoomRepository;
import com.booktalk.common.exception.BusinessException;
import com.booktalk.common.exception.ErrorCode;
import com.booktalk.common.response.SliceResponse;
import com.booktalk.member.repository.MemberRepository;
import com.booktalk.note.dto.NoteCreateRequest;
import com.booktalk.note.dto.NoteResponse;
import com.booktalk.note.dto.NoteUpdateRequest;
import com.booktalk.note.entity.ReadingNote;
import com.booktalk.note.repository.ReadingNoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 독서 노트 (api-spec.md 6장, prd.md 4.6). 노트는 본인만 보고 고친다.
 *
 * <p>다른 사람의 노트를 고치거나 지우려 하면 403이 아니라 404다. 노트는 누구에게도 공개되지 않으므로,
 * 403으로 "그 번호의 노트가 있다"는 사실까지 알려 줄 이유가 없다.
 * 책이 내 서재에 없어도 쓸 수 있다(서재에 담지 않은 책의 대화방에서도 빠른 메모를 남기도록).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoteService {

    private final ReadingNoteRepository noteRepository;
    private final MemberRepository memberRepository;
    private final WorkRepository workRepository;
    private final ChatRoomRepository roomRepository;
    private final ChatParticipantRepository participantRepository;

    public SliceResponse<NoteResponse> getMyNotes(Long memberId, Long workId, int page, int size) {
        return SliceResponse.from(noteRepository.findMine(memberId, workId, PageRequest.of(page, size)),
                NoteResponse::from);
    }

    @Transactional
    public NoteResponse create(Long memberId, NoteCreateRequest request) {
        Work work = workRepository.findById(request.workId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        ChatRoom sourceRoom = request.sourceRoomId() == null ? null : sourceRoom(memberId, request);
        ReadingNote note = noteRepository.save(ReadingNote.write(memberRepository.getReferenceById(memberId),
                work, sourceRoom, request.page(), request.quote(), request.thought()));
        return NoteResponse.from(note);
    }

    @Transactional
    public NoteResponse update(Long noteId, Long memberId, NoteUpdateRequest request) {
        ReadingNote note = findOwnNote(noteId, memberId);
        note.edit(request.page(), request.quote(), request.thought());
        noteRepository.flush(); // 응답의 updatedAt을 새 값으로 채우기 위해
        return NoteResponse.from(note);
    }

    @Transactional
    public void delete(Long noteId, Long memberId) {
        noteRepository.delete(findOwnNote(noteId, memberId));
    }

    /** 빠른 메모의 출처 방: 지금 참여 중인 방이어야 하고(종료된 방도 참여 중이면 됨), 방의 작품이 workId와 같아야 한다. */
    private ChatRoom sourceRoom(Long memberId, NoteCreateRequest request) {
        ChatRoom room = roomRepository.findById(request.sourceRoomId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!participantRepository.existsByRoomIdAndMemberIdAndLeftAtIsNull(room.getId(), memberId)) {
            throw new BusinessException(ErrorCode.NOT_PARTICIPANT);
        }
        if (!room.getWork().getId().equals(request.workId())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "대화방의 책과 노트의 책이 다릅니다.");
        }
        return room;
    }

    private ReadingNote findOwnNote(Long noteId, Long memberId) {
        return noteRepository.findById(noteId)
                .filter(note -> note.isWrittenBy(memberId))
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
