package com.vincu.core_services.admin.reviews;

import com.vincu.core_services.jobs.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class AdminReviewService {

    private final AdminReviewRepository reviews;

    @Transactional(readOnly = true)
    public AdminReviewsSummaryResponse getReviews(AdminReviewTarget target, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.clamp(size, 1, 50);

        AdminReviewRepository.SummaryStats stats = reviews.summarize(target);
        Page<AdminReviewItemResponse> pageResult = stats.totalReviews() == 0
                ? Page.empty(PageRequest.of(safePage, safeSize))
                : reviews.list(target, PageRequest.of(safePage, safeSize), stats.totalReviews());

        return new AdminReviewsSummaryResponse(
                target,
                stats.averageRating(),
                stats.totalReviews(),
                PageResponse.from(pageResult)
        );
    }
}
