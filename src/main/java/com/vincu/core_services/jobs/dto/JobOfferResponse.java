package com.vincu.core_services.jobs.dto;

import com.vincu.core_services.jobs.domain.JobStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record JobOfferResponse(
        UUID id,
        UUID clientId,
        String title,
        String specialty,
        String description,
        BigDecimal maxBudget,
        JobStatus status,
        String ubigeoDistrictId,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal clientAverageRating,
        Integer clientRatingCount,
        LocalDateTime createdAt
) {}
