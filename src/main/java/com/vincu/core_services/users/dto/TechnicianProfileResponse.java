package com.vincu.core_services.users.dto;


import java.math.BigDecimal;
import java.util.UUID;


public record TechnicianProfileResponse(
        UUID userId,
        String names,
        String lastname,
        String secondLastname,
        String fullLastname,
        String email,
        String documentTypeCode,
        String documentTypeName,
        String documentId,
        String specialty,
        String bioDescription,
        Boolean isActive,
        BigDecimal averageRating,
        Integer ratingCount
) { }
