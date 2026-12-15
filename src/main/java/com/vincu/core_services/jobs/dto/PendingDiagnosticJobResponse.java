package com.vincu.core_services.jobs.dto;


import java.time.LocalDateTime;
import java.util.UUID;

public record PendingDiagnosticJobResponse(
        UUID id,
        String title,
        String specialty,
        String description,
        LocalDateTime createdAt
) {}
