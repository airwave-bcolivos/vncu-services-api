package com.vincu.core_services.admin.jobs;

import com.vincu.core_services.jobs.dto.PageResponse;
import com.vincu.core_services.users.repository.ClientProfileRepository;
import com.vincu.core_services.users.repository.TechnicianProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@RequiredArgsConstructor
class AdminJobService {
    private final AdminJobRepository jobs;
    private final ClientProfileRepository clients;
    private final TechnicianProfileRepository technicians;

    @Transactional(readOnly = true)
    public PageResponse<AdminJobResponse> list(int page, int size) {
        return PageResponse.from(jobs.list(PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50))));
    }

    @Transactional
    public void delete(UUID id) {
        if (!jobs.lock(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La publicación ya no existe.");
        }
        var reviewedClient = jobs.reviewedClient(id);
        var reviewedTechnician = jobs.reviewedTechnician(id);
        reviewedClient.ifPresent(clients::findByIdForUpdate);
        reviewedTechnician.ifPresent(technicians::findByIdForUpdate);

        jobs.delete(id);

        reviewedClient.ifPresent(clients::refreshRatingSummary);
        reviewedTechnician.ifPresent(technicians::refreshRatingSummary);
    }
}
