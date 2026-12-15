package com.vincu.core_services.admin.reviews;

import com.vincu.core_services.jobs.dto.PageResponse;

import java.math.BigDecimal;

public record AdminReviewsSummaryResponse(
        AdminReviewTarget target,
        BigDecimal averageRating,
        long totalReviews,
        PageResponse<AdminReviewItemResponse> reviews
) {
}
