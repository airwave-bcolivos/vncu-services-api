package com.vincu.core_services.admin.users;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
class AdminUserRepository {
    private final JdbcClient jdbc;

    Page<AdminUserResponse> list(Pageable pageable) {
        long total = jdbc.sql("SELECT COUNT(*) FROM users WHERE role IN ('CLIENT', 'TECHNICIAN')")
                .query(Long.class).single();
        var rows = jdbc.sql("""
                SELECT u.id, u.email, u.role, COALESCE(u.is_active, TRUE) AS active, u.created_at,
                       COALESCE(NULLIF(TRIM(CONCAT(c.names, ' ', c.lastname)), ''),
                                NULLIF(TRIM(CONCAT(t.names, ' ', t.lastname)), '')) AS name
                FROM users u
                LEFT JOIN client_profiles c ON c.user_id = u.id AND u.role = 'CLIENT'
                LEFT JOIN technician_profiles t ON t.user_id = u.id AND u.role = 'TECHNICIAN'
                WHERE u.role IN ('CLIENT', 'TECHNICIAN')
                ORDER BY u.email, u.id
                LIMIT :limit OFFSET :offset
                """)
                .param("limit", pageable.getPageSize()).param("offset", pageable.getOffset())
                .query((rs, row) -> {
                    String email = rs.getString("email");
                    String name = rs.getString("name");
                    return new AdminUserResponse(rs.getObject("id", UUID.class), name == null ? email : name,
                            email, rs.getString("role"), rs.getBoolean("active"),
                            rs.getObject("created_at", LocalDateTime.class));
                }).list();
        return new PageImpl<>(rows, pageable, total);
    }

    Optional<String> lockUser(UUID id) {
        return jdbc.sql("SELECT role FROM users WHERE id = :id FOR UPDATE")
                .param("id", id).query(String.class).optional();
    }

    void lockClientJobs(UUID id) {
        jdbc.sql("SELECT id FROM job_offers WHERE client_id = :id ORDER BY id FOR UPDATE")
                .param("id", id).query(UUID.class).list();
    }

    void lockTechnicianJobs(UUID id) {
        jdbc.sql("SELECT id FROM job_offers WHERE technician_id = :id ORDER BY id FOR UPDATE")
                .param("id", id).query(UUID.class).list();
    }

    List<UUID> techniciansReviewedOnClientJobs(UUID clientId) {
        return jdbc.sql("""
                SELECT DISTINCT r.technician_id FROM job_reviews r
                JOIN job_offers j ON j.id = r.job_offer_id
                WHERE j.client_id = :id ORDER BY r.technician_id
                """).param("id", clientId).query(UUID.class).list();
    }

    List<UUID> clientsReviewedByTechnician(UUID technicianId) {
        return jdbc.sql("""
                SELECT DISTINCT r.client_id FROM client_reviews r
                JOIN job_offers j ON j.id = r.job_offer_id
                WHERE j.technician_id = :id ORDER BY r.client_id
                """).param("id", technicianId).query(UUID.class).list();
    }

    void deleteReviewsWrittenByTechnician(UUID id) {
        jdbc.sql("""
                DELETE FROM client_reviews
                WHERE job_offer_id IN (SELECT id FROM job_offers WHERE technician_id = :id)
                """).param("id", id).update();
    }

    void cancelTechnicianJobs(UUID id) {
        jdbc.sql("""
                UPDATE diagnostic_offers SET status = 'REJECTED', updated_at = CURRENT_TIMESTAMP
                WHERE status = 'PENDING' AND job_offer_id IN (
                    SELECT id FROM job_offers WHERE technician_id = :id AND status = 'IN_PROGRESS'
                )
                """).param("id", id).update();
        jdbc.sql("""
                UPDATE job_offers SET status = 'CANCELED', updated_at = CURRENT_TIMESTAMP
                WHERE technician_id = :id AND status = 'IN_PROGRESS'
                """).param("id", id).update();
    }

    void delete(UUID id) {
        jdbc.sql("DELETE FROM users WHERE id = :id").param("id", id).update();
    }
}
