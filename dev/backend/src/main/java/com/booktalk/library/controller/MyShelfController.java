package com.booktalk.library.controller;

import com.booktalk.auth.jwt.LoginMember;
import com.booktalk.library.dto.ShelfBookAddRequest;
import com.booktalk.library.dto.ShelfBookFinishResponse;
import com.booktalk.library.dto.ShelfBookOrderRequest;
import com.booktalk.library.dto.ShelfBookResponse;
import com.booktalk.library.dto.ShelfBookUpdateRequest;
import com.booktalk.library.dto.ShelfItemResponse;
import com.booktalk.library.dto.ShelfItemPlacementRequest;
import com.booktalk.library.dto.ShelfResponse;
import com.booktalk.library.dto.ShelfStatsResponse;
import com.booktalk.library.dto.ShelfUpdateRequest;
import com.booktalk.library.entity.ReadStatus;
import com.booktalk.library.service.LibraryService;
import com.booktalk.library.service.ShelfDecorService;
import com.booktalk.library.service.ShelfStatsService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 내 서재 API (api-spec.md 5.1). /api/shelves/me/** 는 Security에서 회원만 통과한다.
 * "내 책인가"는 서비스에서 확인한다.
 */
@RestController
@RequestMapping("/api/shelves/me")
@RequiredArgsConstructor
public class MyShelfController {

    private final LibraryService libraryService;
    private final ShelfDecorService shelfDecorService;
    private final ShelfStatsService shelfStatsService;

    @GetMapping
    public ResponseEntity<ShelfResponse> myShelf(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(libraryService.getMyShelf(loginMember.memberId()));
    }

    /** 공개 설정 변경 { "isPublic": true } (api-spec.md 5.1). 꾸미기 theme은 ⑧에서 받는다. */
    @PatchMapping
    public ResponseEntity<ShelfResponse> update(@AuthenticationPrincipal LoginMember loginMember,
                                                @RequestBody ShelfUpdateRequest request) {
        return ResponseEntity.ok(libraryService.updateMyShelf(loginMember.memberId(), request));
    }

    @GetMapping("/books")
    public ResponseEntity<List<ShelfBookResponse>> books(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(libraryService.getMyBooks(loginMember.memberId()));
    }

    @PostMapping("/books")
    public ResponseEntity<ShelfBookResponse> add(@AuthenticationPrincipal LoginMember loginMember,
                                                 @RequestBody @Valid ShelfBookAddRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(libraryService.addBook(loginMember.memberId(), request));
    }

    /**
     * 사진으로 책 등록(multipart/form-data: file, title, author, readStatus) → 담긴 서재 책 (shelf-3d.md 5.2, api-spec.md 5.1).
     * 응답의 book.isbn13은 null이고 표지는 올린 사진(UPLOAD)이다. file이 없으면 서비스가 400 INVALID_INPUT.
     */
    @PostMapping("/books/photo")
    public ResponseEntity<ShelfBookResponse> addPhoto(@AuthenticationPrincipal LoginMember loginMember,
                                                      @RequestParam(value = "file", required = false) MultipartFile file,
                                                      @RequestParam(value = "title", required = false) String title,
                                                      @RequestParam(value = "author", required = false) String author,
                                                      @RequestParam(value = "readStatus", required = false)
                                                      ReadStatus readStatus) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(libraryService.addPhotoBook(loginMember.memberId(), file, title, author, readStatus));
    }

    @PutMapping("/books/order")
    public ResponseEntity<Void> saveOrder(@AuthenticationPrincipal LoginMember loginMember,
                                          @RequestBody @Valid ShelfBookOrderRequest request) {
        libraryService.saveOrder(loginMember.memberId(), request.shelfBookIds());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/books/{shelfBookId}")
    public ResponseEntity<ShelfBookResponse> update(@AuthenticationPrincipal LoginMember loginMember,
                                                    @PathVariable Long shelfBookId,
                                                    @RequestBody @Valid ShelfBookUpdateRequest request) {
        return ResponseEntity.ok(libraryService.updateBook(loginMember.memberId(), shelfBookId, request));
    }

    @PostMapping("/books/{shelfBookId}/finish")
    public ResponseEntity<ShelfBookFinishResponse> finish(@AuthenticationPrincipal LoginMember loginMember,
                                                          @PathVariable Long shelfBookId) {
        return ResponseEntity.ok(libraryService.finishBook(loginMember.memberId(), shelfBookId));
    }

    /**
     * 표지 이미지 업로드(multipart/form-data, 칸 이름 file) → 바뀐 서재 책 한 권 (api-spec.md 5.1).
     * file이 없으면 서비스가 400 INVALID_INPUT을 돌려주도록 required=false로 받는다.
     */
    @PostMapping("/books/{shelfBookId}/cover")
    public ResponseEntity<ShelfBookResponse> uploadCover(@AuthenticationPrincipal LoginMember loginMember,
                                                         @PathVariable Long shelfBookId,
                                                         @RequestParam(value = "file", required = false)
                                                         MultipartFile file) {
        return ResponseEntity.ok(libraryService.uploadCover(loginMember.memberId(), shelfBookId, file));
    }

    @DeleteMapping("/books/{shelfBookId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal LoginMember loginMember,
                                       @PathVariable Long shelfBookId) {
        libraryService.removeBook(loginMember.memberId(), shelfBookId);
        return ResponseEntity.noContent().build();
    }

    /** 아이템 전부(잠긴 것 포함)와 열렸는지·놓은 곳 (api-spec.md 5.1) */
    @GetMapping("/items")
    public ResponseEntity<List<ShelfItemResponse>> items(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(shelfDecorService.getMyItems(loginMember.memberId()));
    }

    /** 아이템 놓기·옮기기 { "surface": "FLOOR", "x", "y", "z", "rotation" }, 보관함으로 { "surface": null } → 바뀐 아이템 한 개 */
    @PutMapping("/items/{itemId}/placement")
    public ResponseEntity<ShelfItemResponse> placeItem(@AuthenticationPrincipal LoginMember loginMember,
                                                       @PathVariable Long itemId,
                                                       @RequestBody ShelfItemPlacementRequest request) {
        return ResponseEntity.ok(shelfDecorService.placeItem(loginMember.memberId(), itemId, request));
    }

    /** 독서 통계: 그 해 월별 완독 수·요약 (api-spec.md 5.1). year가 없으면 올해(한국 시간) */
    @GetMapping("/stats")
    public ResponseEntity<ShelfStatsResponse> stats(@AuthenticationPrincipal LoginMember loginMember,
                                                    @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(shelfStatsService.getMyStats(loginMember.memberId(), year));
    }
}
