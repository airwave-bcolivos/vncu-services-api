package com.vincu.core_services.admin.reviews;

import com.vincu.core_services.users.dto.LoginRequest;
import com.vincu.core_services.users.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "server.port=0",
        "spring.datasource.url=jdbc:h2:mem:admin_reviews;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureMockMvc
@Transactional
class AdminReviewAccessTest {

    private static final String PATH = "/api/v1/admin/reviews";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode("test");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AuthService auth;

    @Test
    void requiresAdminAndHandlesEmptyState() throws Exception {
        String client = login(createUser("CLIENT"));
        String technician = login(createUser("TECHNICIAN"));
        String admin = login(createUser("ADMIN"));

        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", client)).andExpect(status().isForbidden());
        mvc.perform(get(PATH).header("Authorization", technician)).andExpect(status().isForbidden());

        mvc.perform(get(PATH).header("Authorization", admin).param("target", "TECHNICIAN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.target").value("TECHNICIAN"))
                .andExpect(jsonPath("$.totalReviews").value(0))
                .andExpect(jsonPath("$.averageRating").isEmpty())
                .andExpect(jsonPath("$.reviews.content").isEmpty());

        mvc.perform(get(PATH).header("Authorization", admin).param("target", "INVALID"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsOrderedReviewsAndAverageForBothTargets() throws Exception {
        UUID docTypeId = UUID.randomUUID();
        jdbc.update("INSERT INTO document_type (document_type_id, name, code) VALUES (?, 'DNI', 'DNI')", docTypeId);
        jdbc.update("INSERT INTO ubigeo_departments (id, name) VALUES ('15', 'Lima')");
        jdbc.update("INSERT INTO ubigeo_provinces (id, department_id, name) VALUES ('1501', '15', 'Lima')");
        jdbc.update("INSERT INTO ubigeo_districts (id, province_id, name) VALUES ('150101', '1501', 'Lima')");

        UUID clientId = createUser("CLIENT");
        jdbc.update("""
                INSERT INTO client_profiles (user_id, names, lastname, second_lastname, document_type_id, document_id)
                VALUES (?, 'Ana', 'Torres', 'Quispe', ?, '11111111')
                """, clientId, docTypeId);

        UUID techId = createUser("TECHNICIAN");
        jdbc.update("""
                INSERT INTO technician_profiles (user_id, names, lastname, second_lastname, document_type_id, document_id, specialty, bio_description)
                VALUES (?, 'Carlos', 'Mendoza', 'Ruiz', ?, '22222222', 'GASFITERO', 'Gasfitero experto')
                """, techId, docTypeId);

        UUID job1 = insertCompletedJob(clientId, techId, "Reparar cañería");
        UUID job2 = insertCompletedJob(clientId, techId, "Cambiar llave de paso");

        LocalDateTime base = LocalDateTime.of(2026, 6, 1, 10, 0);
        jdbc.update("""
                INSERT INTO job_reviews (id, job_offer_id, technician_id, rating, comment, created_at)
                VALUES (?, ?, ?, 4, 'Buen trabajo', ?)
                """, UUID.randomUUID(), job1, techId, base);
        jdbc.update("""
                INSERT INTO job_reviews (id, job_offer_id, technician_id, rating, comment, created_at)
                VALUES (?, ?, ?, 5, 'Excelente atención', ?)
                """, UUID.randomUUID(), job2, techId, base.plusHours(2));

        jdbc.update("""
                INSERT INTO client_reviews (id, job_offer_id, client_id, rating, comment, created_at)
                VALUES (?, ?, ?, 5, 'Cliente muy puntual', ?)
                """, UUID.randomUUID(), job1, clientId, base.plusHours(3));

        String admin = login(createUser("ADMIN"));

        mvc.perform(get(PATH).header("Authorization", admin).param("target", "TECHNICIAN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalReviews").value(2))
                .andExpect(jsonPath("$.averageRating").value(4.5))
                .andExpect(jsonPath("$.reviews.content[0].jobOfferTitle").value("Cambiar llave de paso"))
                .andExpect(jsonPath("$.reviews.content[0].authorName").value("Ana Torres Quispe"))
                .andExpect(jsonPath("$.reviews.content[0].targetName").value("Carlos Mendoza Ruiz"))
                .andExpect(jsonPath("$.reviews.content[0].rating").value(5))
                .andExpect(jsonPath("$.reviews.content[1].jobOfferTitle").value("Reparar cañería"));

        mvc.perform(get(PATH).header("Authorization", admin).param("target", "CLIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalReviews").value(1))
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.reviews.content[0].jobOfferTitle").value("Reparar cañería"))
                .andExpect(jsonPath("$.reviews.content[0].authorName").value("Carlos Mendoza Ruiz"))
                .andExpect(jsonPath("$.reviews.content[0].targetName").value("Ana Torres Quispe"))
                .andExpect(jsonPath("$.reviews.content[0].comment").value("Cliente muy puntual"));
    }

    private UUID insertCompletedJob(UUID clientId, UUID techId, String title) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO job_offers (id, client_id, technician_id, title, specialty, description, max_budget, status,
                    ubigeo_district_id, specific_address, latitude, longitude, created_at)
                VALUES (?, ?, ?, ?, 'GASFITERO', 'Desc', 120.00, 'COMPLETED', '150101', 'Av. Lima 123', 0, 0, CURRENT_TIMESTAMP)
                """, id, clientId, techId, title);
        return id;
    }

    private UUID createUser(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password, role, is_active) VALUES (?, ?, ?, ?, true)",
                id, id + "@example.com", PASSWORD_HASH, role);
        return id;
    }

    private String login(UUID userId) {
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
        return "Bearer " + auth.login(new LoginRequest(email, "test")).token();
    }
}
