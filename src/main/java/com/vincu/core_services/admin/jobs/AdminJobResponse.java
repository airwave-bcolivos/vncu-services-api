package com.vincu.core_services.admin.jobs;

import java.time.LocalDateTime;
import java.util.UUID;

record AdminJobResponse(UUID id, String title, String clientName, String status, LocalDateTime createdAt) {}
