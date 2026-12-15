package com.vincu.core_services.admin.complaints;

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

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "server.port=0",
        "spring.datasource.url=jdbc:h2:mem:admin;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureMockMvc
@Transactional
class AdminComplaintAccessTest {
    private static final String PATH = "/api/v1/admin/complaints";
    private static final String LEGACY_PATH = "/api/v1/complaints/all";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode("test");
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 1, 12, 10, 0);

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AuthService auth;

    @Test
    void requiresAdminForBothGeneralLists() throws Exception {
        String client = login(createUser("CLIENT"));
        String technician = login(createUser("TECHNICIAN"));
        String admin = login(createUser("ADMIN"));

        for (String path : List.of(PATH, LEGACY_PATH)) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization", client)).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization", technician)).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization", admin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isEmpty());
        }
    }

    @Test
    void returnsOnlyReceivedComplaintsFromClientsAndTechniciansWithStablePagination() throws Exception {
        UUID client = createUser("CLIENT");
        UUID technician = createUser("TECHNICIAN");
        UUID admin = createUser("ADMIN");
        String authorization = login(admin);

        UUID earlierId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID laterId = UUID.fromString("00000000-0000-0000-0000-000000000002");
        insertComplaint(earlierId, client, "RECEIVED", CREATED_AT);
        insertComplaint(laterId, technician, "RECEIVED", CREATED_AT);
        insertComplaint(UUID.randomUUID(), client, "RECEIVED", CREATED_AT.minusDays(1));
        insertComplaint(UUID.randomUUID(), admin, "RECEIVED", CREATED_AT.plusDays(1));
        for (String state : List.of("IN_REVIEW", "RESOLVED", "REJECTED")) {
            insertComplaint(UUID.randomUUID(), client, state, CREATED_AT.plusDays(1));
        }

        mvc.perform(get(PATH).header("Authorization", authorization).param("size", "1").param("status", "RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].complaintId").value(laterId.toString()))
                .andExpect(jsonPath("$.content[0].status").value("RECEIVED"))
                .andExpect(jsonPath("$.content[0].userRole").value("TECHNICIAN"))
                .andExpect(jsonPath("$.content[0].userName").isEmpty())
                .andExpect(jsonPath("$.content[0].userEmail").doesNotHaveJsonPath());

        mvc.perform(get(PATH).header("Authorization", authorization).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].complaintId").value(earlierId.toString()))
                .andExpect(jsonPath("$.content[0].userRole").value("CLIENT"));
    }

    private UUID createUser(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password, role) VALUES (?, ?, ?, ?)",
                id, id + "@example.com", PASSWORD_HASH, role);
        return id;
    }

    private String login(UUID id) {
        return "Bearer " + auth.login(new LoginRequest(id + "@example.com", "test")).token();
    }

    private void insertComplaint(UUID id, UUID userId, String state, LocalDateTime createdAt) {
        jdbc.update("""
                INSERT INTO complaint (complaint_id, user_id, title, description, status, created_at)
                VALUES (?, ?, 'Reclamo', 'Descripción', ?, ?)
                """, id, userId, state, createdAt);
    }
}
