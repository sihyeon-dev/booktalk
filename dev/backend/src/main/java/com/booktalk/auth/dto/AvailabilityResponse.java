package com.booktalk.auth.dto;

/** 이메일·닉네임 중복 확인 응답. 쓸 수 있으면 true. */
public record AvailabilityResponse(boolean available) {
}
