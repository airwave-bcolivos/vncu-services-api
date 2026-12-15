package com.vincu.core_services.users.dto;

import jakarta.validation.constraints.NotBlank;

public record ValidateDniRequest(
        @NotBlank(message = "El DNI es obligatorio")
        String dni,
        String names,
        String lastname,
        String secondLastname
) {
}
