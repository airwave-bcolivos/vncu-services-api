package com.vincu.core_services.complaint.dto;

import com.vincu.core_services.complaint.domain.ComplaintStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminComplaintResponse(
        UUID complaintId,
        String userName,
        String userRole,
        String title,
        String description,
        ComplaintStatus status,
        LocalDateTime createdAt
) {}
