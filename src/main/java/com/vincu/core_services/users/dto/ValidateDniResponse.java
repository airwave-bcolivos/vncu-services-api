package com.vincu.core_services.users.dto;

public record ValidateDniResponse(
        boolean valid,
        boolean identityMatches,
        String message
) {
}
