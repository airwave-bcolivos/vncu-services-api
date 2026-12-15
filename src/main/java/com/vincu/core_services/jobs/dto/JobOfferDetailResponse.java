package com.vincu.core_services.jobs.dto;

import com.vincu.core_services.jobs.domain.JobStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record JobOfferDetailResponse(
        UUID id,
        UUID clientId,
        String clientName,
        String clientPhone, // null si no tiene permiso
        String clientEmail, // null si no tiene permiso
        UUID technicianId,
        String technicianName,
        String title,
        String specialty,
        String description,
        BigDecimal maxBudget,
        JobStatus status,
        String ubigeoDistrictId,
        String ubigeoDistrictName,
        String ubigeoProvinceId,
        String ubigeoProvinceName,
        String ubigeoDepartmentId,
        String ubigeoDepartmentName,
        String specificAddress, // null si el que consulta no tiene permiso
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal clientAverageRating,
        Integer clientRatingCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean diagnosticOfferSubmitted
) { }
