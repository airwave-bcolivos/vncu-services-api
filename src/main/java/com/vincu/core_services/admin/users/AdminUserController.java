package com.vincu.core_services.admin.users;

import com.vincu.core_services.jobs.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
class AdminUserController {
    private final AdminUserService users;

    @GetMapping
    PageResponse<AdminUserResponse> list(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        return users.list(page, size);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        try {
            users.delete(id);
        } catch (ConcurrencyFailureException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cuenta está siendo actualizada. Intenta de nuevo.", ex);
        }
    }
}
