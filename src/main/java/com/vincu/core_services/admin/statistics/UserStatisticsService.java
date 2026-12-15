package com.vincu.core_services.admin.statistics;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
class UserStatisticsService {
    private final UserStatisticsRepository repository;

    record Statistics(LocalDate startDate, LocalDate endDate,
                      long totalClients, long totalTechnicians, long totalRegistered,
                      long newClients, long newTechnicians, long totalNewRegistered) {}

    Statistics get(LocalDate start, LocalDate end) {
        LocalDate today = LocalDate.now(ZoneId.of("America/Lima"));
        if (start == null && end == null) {
            start = today.minusDays(27);
            end = today;
        }
        if (start == null || end == null || start.isAfter(end) || end.isAfter(today) || start.getYear() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rango de fechas inválido");
        }

        long clients = 0, technicians = 0, newClients = 0, newTechnicians = 0;
        for (var counts : repository.countByRole(start, end)) {
            if ("CLIENT".equals(counts.role())) {
                clients = counts.total();
                newClients = counts.recent();
            } else {
                technicians = counts.total();
                newTechnicians = counts.recent();
            }
        }
        return new Statistics(start, end, clients, technicians, clients + technicians,
                newClients, newTechnicians, newClients + newTechnicians);
    }
}
