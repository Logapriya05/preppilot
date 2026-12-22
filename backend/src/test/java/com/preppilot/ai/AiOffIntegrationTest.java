package com.preppilot.ai;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class AiOffIntegrationTest {
    @Autowired TestApi api;

    @Test
    void withoutAKeyTheAppRunsAndSaysThatAiIsOff() throws Exception {
        var asha = api.newAccount();
        String question = api.read(GET, "/questions", asha, null, "$.items[0].id");
        api.send(GET, "/ai/status", asha, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
        api.send(POST, "/ai/explain", asha, Map.of("questionId", question, "level", "NEW"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("AI_OFF"));
    }
}
