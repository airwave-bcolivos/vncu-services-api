package com.vincu.core_services.jobs.dto;

import com.vincu.core_services.jobs.domain.JobStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record JobOfferSummaryResponse(
        String id,
        String title,
        String specialty,
        BigDecimal maxBudget,
        JobStatus status,
        String ubigeoDistrictId,
        String ubigeoDistrictName,
        BigDecimal clientAverageRating,
        Integer clientRatingCount,
        LocalDateTime createdAt,
        Long propuestasCount
) { }
