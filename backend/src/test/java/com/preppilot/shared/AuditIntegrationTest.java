package com.preppilot.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class AuditIntegrationTest {
    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;

    @Test
    void changesAreRecordedAndOutliveTheAccountWithoutNamingIt() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        Cookie asha = api.register(email, TestApi.PASSWORD).andReturn().getResponse().getCookie(TestApi.SESSION);
        String user = jdbc.queryForObject("SELECT id::text FROM users WHERE email = ?", String.class, email);
        api.setUp(asha, 49, 240);
        api.send(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false))
                .andExpect(status().isCreated());
        assertThat(actions("actor_id = '" + user + "'")).containsExactly("ACCOUNT_CREATED", "PLAN_CREATED");

        int before = count();
        api.send(POST, "/me/deletion", asha, Map.of("password", TestApi.PASSWORD)).andExpect(status().isNoContent());
        assertThat(count()).isEqualTo(before + 1);
        assertThat(actions("subject = '" + user + "'")).containsExactly("ACCOUNT_CREATED", "ACCOUNT_DELETED");
        assertThat(actions("actor_id = '" + user + "'")).isEmpty();
        assertThat(jdbc.queryForList("SELECT * FROM audit_events").toString()).doesNotContain(email, "Asha");
    }

    @Test
    void aRefusedChangeLeavesNoRecord() throws Exception {
        Cookie asha = api.newAccount();
        api.setUp(asha, 5, 30);
        int before = count();
        api.send(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false))
                .andExpect(status().isUnprocessableContent());
        assertThat(count()).isEqualTo(before);
    }

    @Test
    void onlyAdminsReadIt() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        Cookie asha = api.register(email, TestApi.PASSWORD).andReturn().getResponse().getCookie(TestApi.SESSION);
        api.send(GET, "/admin/audit", asha, null).andExpect(status().isForbidden());
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE email = ?", email);
        Cookie admin = api.login(email, TestApi.PASSWORD).andReturn().getResponse().getCookie(TestApi.SESSION);
        api.send(GET, "/admin/audit?size=5", admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").isNotEmpty());
    }

    private List<String> actions(String where) {
        return jdbc.queryForList("SELECT action FROM audit_events WHERE " + where + " ORDER BY created_at", String.class);
    }

    private int count() {
        return jdbc.queryForObject("SELECT count(*) FROM audit_events", Integer.class);
    }
}
