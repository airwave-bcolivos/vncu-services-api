package com.vincu.core_services.admin.reviews;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
class AdminReviewRepository {

    private record ReviewQuerySpec(String tableName, String summarySql, String pageSql) {
    }

    private static final Map<AdminReviewTarget, ReviewQuerySpec> QUERIES = Map.of(
            AdminReviewTarget.TECHNICIAN, new ReviewQuerySpec(
                    "job_reviews",
                    """
                    SELECT COUNT(*) AS total_reviews,
                           ROUND(AVG(CAST(rating AS DECIMAL(10, 2))), 2) AS average_rating
                    FROM job_reviews
                    """,
                    """
                    SELECT r.id,
                           r.job_offer_id,
                           j.title AS job_offer_title,
                           NULLIF(TRIM(CONCAT(c.names, ' ', c.lastname, ' ', COALESCE(c.second_lastname, ''))), '') AS author_name,
                           NULLIF(TRIM(CONCAT(t.names, ' ', t.lastname, ' ', COALESCE(t.second_lastname, ''))), '') AS target_name,
                           r.rating,
                           r.comment,
                           r.created_at
                    FROM job_reviews r
                    LEFT JOIN job_offers j ON j.id = r.job_offer_id
                    LEFT JOIN client_profiles c ON c.user_id = j.client_id
                    LEFT JOIN technician_profiles t ON t.user_id = r.technician_id
                    ORDER BY r.created_at DESC NULLS LAST, r.id DESC
                    LIMIT :limit OFFSET :offset
                    """
            ),
            AdminReviewTarget.CLIENT, new ReviewQuerySpec(
                    "client_reviews",
                    """
                    SELECT COUNT(*) AS total_reviews,
                           ROUND(AVG(CAST(rating AS DECIMAL(10, 2))), 2) AS average_rating
                    FROM client_reviews
                    """,
                    """
                    SELECT r.id,
                           r.job_offer_id,
                           j.title AS job_offer_title,
                           NULLIF(TRIM(CONCAT(t.names, ' ', t.lastname, ' ', COALESCE(t.second_lastname, ''))), '') AS author_name,
                           NULLIF(TRIM(CONCAT(c.names, ' ', c.lastname, ' ', COALESCE(c.second_lastname, ''))), '') AS target_name,
                           r.rating,
                           r.comment,
                           r.created_at
                    FROM client_reviews r
                    LEFT JOIN job_offers j ON j.id = r.job_offer_id
                    LEFT JOIN technician_profiles t ON t.user_id = j.technician_id
                    LEFT JOIN client_profiles c ON c.user_id = r.client_id
                    ORDER BY r.created_at DESC NULLS LAST, r.id DESC
                    LIMIT :limit OFFSET :offset
                    """
            )
    );

    record SummaryStats(long totalReviews, BigDecimal averageRating) {
    }

    private final JdbcClient jdbc;

    SummaryStats summarize(AdminReviewTarget target) {
        ReviewQuerySpec spec = QUERIES.get(target);
        return jdbc.sql(spec.summarySql())
                .query((rs, rowNum) -> new SummaryStats(
                        rs.getLong("total_reviews"),
                        rs.getBigDecimal("average_rating")
                ))
                .single();
    }

    Page<AdminReviewItemResponse> list(AdminReviewTarget target, Pageable pageable, long total) {
        ReviewQuerySpec spec = QUERIES.get(target);
        var rows = jdbc.sql(spec.pageSql())
                .param("limit", pageable.getPageSize())
                .param("offset", pageable.getOffset())
                .query((rs, rowNum) -> new AdminReviewItemResponse(
                        rs.getObject("id", UUID.class),
                        rs.getObject("job_offer_id", UUID.class),
                        rs.getString("job_offer_title"),
                        rs.getString("author_name"),
                        rs.getString("target_name"),
                        rs.getObject("rating", Integer.class),
                        rs.getString("comment"),
                        rs.getObject("created_at", LocalDateTime.class)
                ))
                .list();
        return new PageImpl<>(rows, pageable, total);
    }
}
