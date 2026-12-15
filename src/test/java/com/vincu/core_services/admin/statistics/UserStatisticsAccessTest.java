package com.vincu.core_services.admin.statistics;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
class UserStatisticsAccessTest {
    private static final String PATH = "/api/v1/admin/statistics/users";
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AuthService auth;

    private String login(String role) {
        String email = role + "@example.com";
        jdbc.update("INSERT INTO users (id,email,password,role) VALUES (?,?,?,?)",
                UUID.randomUUID(), email, new BCryptPasswordEncoder(4).encode("test"), role);
        return "Bearer " + auth.login(new LoginRequest(email, "test")).token();
    }

    @Test
    void onlyAdministratorsCanReadCounts() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        for (String role : new String[]{"CLIENT", "TECHNICIAN"}) {
            mvc.perform(get(PATH).header("Authorization", login(role))).andExpect(status().isForbidden());
        }
        String admin = login("ADMIN");
        mvc.perform(get(PATH).header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalRegistered").value(2));
        mvc.perform(get(PATH).header("Authorization", admin).param("startDate", "2025-01-01"))
                .andExpect(status().isBadRequest());
    }
}
