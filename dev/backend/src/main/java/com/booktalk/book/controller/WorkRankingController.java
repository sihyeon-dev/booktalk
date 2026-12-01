package com.booktalk.book.controller;

import com.booktalk.book.dto.WorkRankItem;
import com.booktalk.book.service.WorkRankingService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * "책" 메뉴 첫 화면 목록 (api-spec.md 3장). 누구나 호출할 수 있다(api-spec.md 10장 permitAll).
 * 페이지 없이 배열 하나를 돌려주고, 비어 있으면 [] 이다.
 */
@RestController
@RequestMapping("/api/works")
@RequiredArgsConstructor
public class WorkRankingController {

    private final WorkRankingService workRankingService;

    @GetMapping("/most-talked")
    public ResponseEntity<List<WorkRankItem>> mostTalked(
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "size는 1~20입니다.") @Max(value = 20, message = "size는 1~20입니다.")
            int size) {
        return ResponseEntity.ok(workRankingService.getMostTalked(size));
    }

    @GetMapping("/most-read")
    public ResponseEntity<List<WorkRankItem>> mostRead(
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "size는 1~20입니다.") @Max(value = 20, message = "size는 1~20입니다.")
            int size) {
        return ResponseEntity.ok(workRankingService.getMostRead(size));
    }
}
