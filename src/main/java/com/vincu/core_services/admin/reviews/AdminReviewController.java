package com.vincu.core_services.admin.reviews;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@RestController
@RequestMapping("/api/v1/admin/reviews")
@RequiredArgsConstructor
class AdminReviewController {

    private final AdminReviewService service;

    @GetMapping
    AdminReviewsSummaryResponse list(
            @RequestParam(defaultValue = "TECHNICIAN") String target,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        AdminReviewTarget parsedTarget = parseTarget(target);
        return service.getReviews(parsedTarget, page, size);
    }

    private static AdminReviewTarget parseTarget(String raw) {
        if (raw == null || raw.isBlank()) {
            return AdminReviewTarget.TECHNICIAN;
        }
        try {
            return AdminReviewTarget.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El parámetro target debe ser TECHNICIAN o CLIENT."
            );
        }
    }
}
