package com.preppilot;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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
}
