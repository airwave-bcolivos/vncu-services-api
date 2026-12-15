package com.vincu.core_services.admin.jobs;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
class AdminJobRepository {
    private final JdbcClient jdbc;

    Page<AdminJobResponse> list(Pageable pageable) {
        long total = jdbc.sql("SELECT COUNT(*) FROM job_offers").query(Long.class).single();
        var rows = jdbc.sql("""
                SELECT j.id, j.title, j.status, j.created_at,
                       NULLIF(TRIM(CONCAT(c.names, ' ', c.lastname)), '') AS client_name
                FROM job_offers j
                LEFT JOIN client_profiles c ON c.user_id = j.client_id
                ORDER BY j.created_at DESC NULLS LAST, j.id DESC
                LIMIT :limit OFFSET :offset
                """)
                .param("limit", pageable.getPageSize()).param("offset", pageable.getOffset())
                .query((rs, row) -> new AdminJobResponse(
                        rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("client_name"),
                        rs.getString("status"), rs.getObject("created_at", LocalDateTime.class)))
                .list();
        return new PageImpl<>(rows, pageable, total);
    }

    boolean lock(UUID id) {
        return jdbc.sql("SELECT id FROM job_offers WHERE id = :id FOR UPDATE")
                .param("id", id).query(UUID.class).optional().isPresent();
    }

    Optional<UUID> reviewedClient(UUID jobId) {
        return jdbc.sql("SELECT client_id FROM client_reviews WHERE job_offer_id = :id")
                .param("id", jobId).query(UUID.class).optional();
    }

    Optional<UUID> reviewedTechnician(UUID jobId) {
        return jdbc.sql("SELECT technician_id FROM job_reviews WHERE job_offer_id = :id")
                .param("id", jobId).query(UUID.class).optional();
    }

    void delete(UUID id) {
        jdbc.sql("DELETE FROM job_offers WHERE id = :id").param("id", id).update();
    }
}
