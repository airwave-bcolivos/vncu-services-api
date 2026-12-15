package com.vincu.core_services.admin.jobs;

import com.vincu.core_services.jobs.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/jobs")
@RequiredArgsConstructor
class AdminJobController {
    private final AdminJobService jobs;

    @GetMapping
    PageResponse<AdminJobResponse> list(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return jobs.list(page, size);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        try {
            jobs.delete(id);
        } catch (ConcurrencyFailureException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La publicación está siendo actualizada. Intenta de nuevo.", ex);
        }
    }
}
