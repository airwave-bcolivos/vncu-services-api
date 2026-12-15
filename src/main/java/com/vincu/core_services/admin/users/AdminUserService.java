package com.vincu.core_services.admin.users;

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
class AdminUserService {
    private final AdminUserRepository users;
    private final ClientProfileRepository clients;
    private final TechnicianProfileRepository technicians;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(int page, int size) {
        return PageResponse.from(users.list(PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 50))));
    }

    @Transactional
    public void delete(UUID id) {
        String role = users.lockUser(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "La cuenta ya no existe."));
        switch (role) {
            case "CLIENT" -> deleteClient(id);
            case "TECHNICIAN" -> deleteTechnician(id);
            default -> throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo se pueden eliminar Usuarios y MOs.");
        }
    }

    private void deleteClient(UUID id) {
        clients.findByIdForUpdate(id);
        users.lockClientJobs(id);
        var affectedTechnicians = users.techniciansReviewedOnClientJobs(id);
        affectedTechnicians.forEach(technicians::findByIdForUpdate);
        users.delete(id);
        affectedTechnicians.forEach(technicians::refreshRatingSummary);
    }

    private void deleteTechnician(UUID id) {
        technicians.findByIdForUpdate(id);
        users.lockTechnicianJobs(id);
        var affectedClients = users.clientsReviewedByTechnician(id);
        affectedClients.forEach(clients::findByIdForUpdate);
        users.deleteReviewsWrittenByTechnician(id);
        users.cancelTechnicianJobs(id);
        users.delete(id);
        affectedClients.forEach(clients::refreshRatingSummary);
    }
}
