package com.booktalk.note.dto;

import com.booktalk.book.entity.Work;
import com.booktalk.chat.entity.ChatRoom;
import com.booktalk.note.entity.ReadingNote;
import java.time.LocalDateTime;

/**
 * 노트 한 건 (api-spec.md 6장). 목록·작성·수정 응답이 같은 모양이다.
 * 책은 작품 정보만 준다(노트는 판본이 아니라 작품에 붙으므로 표지는 없다).
 */
public record NoteResponse(
        Long noteId,
        Book book,
        String page,
        String quote,
        String thought,
        SourceRoom sourceRoom,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public record Book(Long workId, String title, String author) {

        static Book from(Work work) {
            return new Book(work.getId(), work.getTitle(), work.getAuthor());
        }
    }

    /** 빠른 메모로 저장한 방. 책 패널에서 쓴 노트는 sourceRoom 자체가 null. */
    public record SourceRoom(Long roomId, String title) {

        static SourceRoom from(ChatRoom room) {
            return room == null ? null : new SourceRoom(room.getId(), room.getTitle());
        }
    }

    public static NoteResponse from(ReadingNote note) {
        return new NoteResponse(note.getId(), Book.from(note.getWork()), note.getPage(), note.getQuote(),
                note.getThought(), SourceRoom.from(note.getSourceRoom()), note.getCreatedAt(), note.getUpdatedAt());
    }
}
