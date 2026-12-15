package com.vincu.core_services.admin.statistics;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
@RequiredArgsConstructor
class UserStatisticsRepository {
    private final JdbcTemplate jdbc;

    record Counts(String role, long total, long recent) {}

    List<Counts> countByRole(LocalDate start, LocalDate end) {
        return jdbc.query("""
                SELECT role, COUNT(*) AS total,
                       COUNT(CASE WHEN created_at >= ? AND created_at < ? THEN 1 END) AS recent
                FROM users
                WHERE role IN ('CLIENT', 'TECHNICIAN')
                GROUP BY role
                """, (rs, row) -> new Counts(rs.getString("role"), rs.getLong("total"), rs.getLong("recent")),
                start.atStartOfDay(), end.plusDays(1).atStartOfDay());
    }
}
