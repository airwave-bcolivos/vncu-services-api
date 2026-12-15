package com.vincu.core_services.admin.reviews;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminReviewItemResponse(
        UUID id,
        UUID jobOfferId,
        String jobOfferTitle,
        String authorName,
        String targetName,
        Integer rating,
        String comment,
        LocalDateTime createdAt
) {
}
