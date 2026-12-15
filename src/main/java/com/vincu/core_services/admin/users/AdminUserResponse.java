package com.vincu.core_services.admin.users;

import java.time.LocalDateTime;
import java.util.UUID;

record AdminUserResponse(UUID id, String name, String email, String role, boolean active, LocalDateTime createdAt) {}
