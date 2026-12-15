package com.vincu.core_services.admin.statistics;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.*;

class UserStatisticsTest {
    @Test
    void countsBothRolesIncludingInactiveAndExcludesNextMidnight() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:stats;DB_CLOSE_DELAY=-1"));
        jdbc.execute("create table users(role varchar, created_at timestamp, is_active boolean)");
        var service = new UserStatisticsService(new UserStatisticsRepository(jdbc));
        var today = LocalDate.now(ZoneId.of("America/Lima"));
        assertThat(service.get(null, null)).isEqualTo(
                new UserStatisticsService.Statistics(today.minusDays(27), today, 0, 0, 0, 0, 0, 0));
        jdbc.execute("""
                insert into users values
                ('CLIENT','2025-01-01 00:00:00',false),
                ('TECHNICIAN','2025-01-01 23:59:59.999999',true),
                ('CLIENT','2025-01-02 00:00:00',true),
                ('ADMIN','2025-01-01 12:00:00',true)
                """);
        var day = LocalDate.of(2025, 1, 1);
        assertThat(service.get(day, day)).isEqualTo(
                new UserStatisticsService.Statistics(day, day, 2, 1, 3, 1, 1, 2));
        assertThatThrownBy(() -> service.get(day, null)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.get(today, day)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.get(day, today.plusDays(1))).isInstanceOf(ResponseStatusException.class);
    }
}
