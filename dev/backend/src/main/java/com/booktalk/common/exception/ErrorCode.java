package com.booktalk.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 오류 코드 목록. 기준은 api-spec.md 1.4이며, 이 enum과 표가 1:1로 맞아야 한다.
 * 프론트는 code 값을 보고 화면 처리를 정한다(개발_적용_가이드.md 5장).
 */
@Getter
public enum ErrorCode {

    // 400
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    INVALID_MAX_MEMBERS(HttpStatus.BAD_REQUEST, "최대 인원은 현재 참여자 수보다 작을 수 없습니다."),
    ISBN13_REQUIRED(HttpStatus.BAD_REQUEST, "ISBN13이 없는 책은 사용할 수 없습니다."),
    SELF_LIKE(HttpStatus.BAD_REQUEST, "내 서재에는 좋아요를 누를 수 없습니다."),
    ITEM_LOCKED(HttpStatus.BAD_REQUEST, "아직 얻지 못한 아이템입니다."),
    SLOT_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "이 자리에는 놓을 수 없습니다."),

    // 401
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 올바르지 않습니다."),

    // 403
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    PRIVATE_SHELF(HttpStatus.FORBIDDEN, "비공개 서재입니다."),
    NOT_PARTICIPANT(HttpStatus.FORBIDDEN, "참여하지 않은 대화방입니다."),

    // 404
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 대상을 찾을 수 없습니다."),

    // 405
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다."),

    // 409
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
    ROOM_FULL(HttpStatus.CONFLICT, "정원이 가득 찬 대화방입니다."),
    ROOM_CLOSED(HttpStatus.CONFLICT, "종료된 대화방입니다."),
    ALREADY_IN_LIBRARY(HttpStatus.CONFLICT, "이미 서재에 담은 책입니다."),
    ALREADY_LIKED(HttpStatus.CONFLICT, "이미 추천했습니다."),
    ALREADY_REPORTED(HttpStatus.CONFLICT, "이미 신고한 대상입니다."),

    // 429
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."),

    // 5xx
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),
    BOOK_API_ERROR(HttpStatus.BAD_GATEWAY, "책 정보를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요."),
    AI_API_ERROR(HttpStatus.BAD_GATEWAY, "재독 가이드를 만들지 못했습니다. 잠시 후 다시 시도해 주세요."),

    // 400 (표지 업로드, api-spec.md 5.1)
    FILE_TOO_LARGE(HttpStatus.BAD_REQUEST, "파일이 너무 큽니다. 표지 이미지는 2MB 이하만 올릴 수 있습니다."),
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST, "jpg·png·webp 이미지만 올릴 수 있습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }
}
