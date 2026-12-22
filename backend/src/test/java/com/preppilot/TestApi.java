package com.preppilot;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

/** Calls the API as a browser would. Each call uses a fresh address unless told otherwise, so limits do not interfere. */
public class TestApi {
    public static final String PASSWORD = "correct-horse-9";
    public static final String SESSION = "PREPPILOT_SESSION";

    private final MockMvc mvc;
    private final JsonMapper json;
    private final AtomicInteger addresses = new AtomicInteger();

    public TestApi(MockMvc mvc, JsonMapper json) {
        this.mvc = mvc;
        this.json = json;
    }

    public ResultActions send(HttpMethod method, String path, Cookie session, Object body) throws Exception {
        int n = addresses.incrementAndGet();
        return sendFrom("10.0." + n / 250 + "." + n % 250, method, path, session, body);
    }

    public ResultActions sendFrom(String address, HttpMethod method, String path, Cookie session, Object body)
            throws Exception {
        MockHttpServletRequestBuilder call = request(method, "/api/v1" + path).with(csrf()).with(r -> {
            r.setRemoteAddr(address);
            return r;
        });
        if (session != null) {
            call.cookie(session);
        }
        if (body != null) {
            call.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return mvc.perform(call);
    }

    public ResultActions register(String email, String password) throws Exception {
        return send(HttpMethod.POST, "/auth/register", null,
                Map.of("displayName", "Asha", "email", email, "password", password));
    }

    public ResultActions login(String email, String password) throws Exception {
        return send(HttpMethod.POST, "/auth/login", null, Map.of("email", email, "password", password));
    }

    /** Registers a new account and returns its session. */
    public Cookie newAccount() throws Exception {
        return register(UUID.randomUUID() + "@example.com", PASSWORD).andReturn().getResponse().getCookie(SESSION);
    }

    /** Sets a goal that starts today and the same study time on every day of the week. */
    public void setUp(Cookie who, int daysAhead, int minutesADay) throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        send(HttpMethod.PUT, "/me/profile", who, Map.of("candidateType", "FRESHER", "experienceYears", 0, "targetRole",
                "SDE-1", "language", "Java", "selfRatedLevel", "BEGINNER", "interviewedBefore", false, "startDate",
                today, "targetDate", today.plusDays(daysAhead), "timezone", "UTC")).andExpect(status().isOk());
        send(HttpMethod.PUT, "/me/availability", who, Map.of("minutes", Arrays.stream(DayOfWeek.values())
                .collect(Collectors.toMap(DayOfWeek::name, day -> minutesADay)))).andExpect(status().isOk());
    }

    /** Sends a request that must succeed and reads one value from the answer. */
    public <T> T read(HttpMethod method, String path, Cookie session, Object body, String jsonPath) throws Exception {
        return JsonPath.read(send(method, path, session, body).andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString(), jsonPath);
    }
}
