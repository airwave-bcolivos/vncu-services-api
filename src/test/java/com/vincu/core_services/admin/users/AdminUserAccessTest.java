package com.vincu.core_services.admin.users;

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

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class AdminUserAccessTest {
    private static final String PATH = "/api/v1/admin/users";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode("test");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AuthService auth;

    @Test
    void listsManageableAccountsAndInvalidatesTheTokenAfterDeletion() throws Exception {
        UUID client = createUser("a-client", "CLIENT", true);
        createUser("b-technician", "TECHNICIAN", false);
        UUID admin = createUser("c-admin", "ADMIN", true);
        String clientToken = login("a-client");
        String adminToken = login("c-admin");

        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", clientToken)).andExpect(status().isForbidden());
        mvc.perform(delete(PATH + "/{id}", client)).andExpect(status().isUnauthorized());
        mvc.perform(delete(PATH + "/{id}", client).header("Authorization", clientToken))
                .andExpect(status().isForbidden());
        mvc.perform(delete(PATH + "/{id}", admin).header("Authorization", adminToken))
                .andExpect(status().isForbidden());
        mvc.perform(get(PATH).header("Authorization", adminToken).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].role").value("TECHNICIAN"))
                .andExpect(jsonPath("$.content[0].active").value(false))
                .andExpect(jsonPath("$.content[0].name").value("b-technician@example.com"))
                .andExpect(jsonPath("$.content[0].password").doesNotHaveJsonPath());

        mvc.perform(delete(PATH + "/{id}", client).header("Authorization", adminToken))
                .andExpect(status().isNoContent());
        mvc.perform(delete(PATH + "/{id}", client).header("Authorization", adminToken))
                .andExpect(status().isNotFound());
        mvc.perform(get(PATH).header("Authorization", clientToken)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }

    private UUID createUser(String name, String role, boolean active) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password, role, is_active) VALUES (?, ?, ?, ?, ?)",
                id, name + "@example.com", PASSWORD_HASH, role, active);
        return id;
    }

    private String login(String name) {
        return "Bearer " + auth.login(new LoginRequest(name + "@example.com", "test")).token();
    }
}
