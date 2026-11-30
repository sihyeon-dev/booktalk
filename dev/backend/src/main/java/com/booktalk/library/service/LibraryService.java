package com.booktalk.library.service;

import com.booktalk.library.entity.Bookshelf;
import com.booktalk.library.repository.BookshelfRepository;
import com.booktalk.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 서재 (prd.md 4.4·4.5). 지금은 가입 때 서재 만들기만 있다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryService {

    private final BookshelfRepository bookshelfRepository;

    /** 회원가입 트랜잭션 안에서 부른다(db-design.md 7장: member 추가 + bookshelf 생성). */
    @Transactional
    public Bookshelf createShelf(Member member) {
        return bookshelfRepository.save(Bookshelf.createFor(member));
    }
}
