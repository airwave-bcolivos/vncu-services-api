package com.vincu.core_services.specialty;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
class SpecialtyController {
    private final SpecialtyService specialties;

    record ActiveSpecialty(UUID id, String code, String name) {}

    @GetMapping("/api/v1/specialties")
    List<ActiveSpecialty> list() {
        return specialties.listActive().stream()
                .map(specialty -> new ActiveSpecialty(specialty.id(), specialty.code(), specialty.name()))
                .toList();
    }
}
