package com.vincu.core_services.admin.specialties;

import com.vincu.core_services.specialty.SpecialtyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/specialties")
@RequiredArgsConstructor
class AdminSpecialtyController {
    private final SpecialtyService specialties;

    record Request(String name, Boolean active) {}
    record DeletionResponse(SpecialtyService.Deletion action) {}

    @GetMapping
    List<SpecialtyService.Specialty> list() {
        return specialties.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SpecialtyService.Specialty create(@RequestBody Request request) {
        return specialties.create(request.name());
    }

    @PutMapping("/{id}")
    SpecialtyService.Specialty update(@PathVariable UUID id, @RequestBody Request request) {
        return specialties.update(id, request.name(), request.active());
    }

    @DeleteMapping("/{id}")
    DeletionResponse delete(@PathVariable UUID id) {
        return new DeletionResponse(specialties.deleteOrDeactivate(id));
    }
}
