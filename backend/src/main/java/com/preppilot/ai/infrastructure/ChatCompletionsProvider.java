package com.preppilot.ai.infrastructure;

import com.preppilot.ai.domain.AiPrompt;
import com.preppilot.ai.domain.AiProvider;
import com.preppilot.ai.domain.AiReply;
import com.preppilot.ai.domain.AiReply.Ending;
import com.preppilot.ai.domain.AiUnavailableException;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Any service that speaks the widely copied "chat completions" format with strict JSON schemas, such as Groq, which has
 * a free plan. It exists only when a key is set and this service is chosen.
 */
@Component
@ConditionalOnExpression("!@environment.getProperty('preppilot.ai.key', '').isBlank()"
        + " && @environment.getProperty('preppilot.ai.service') == 'chat-completions'")
class ChatCompletionsProvider implements AiProvider {
    private final RestClient http;
    private final AiProperties settings;
    private final JsonMapper json;

    ChatCompletionsProvider(AiProperties settings, JsonMapper json) {
        this.settings = settings;
        this.json = json;
        var requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(settings.timeout()).build());
        requests.setReadTimeout(settings.timeout());
        this.http = RestClient.builder().baseUrl(settings.baseUrl()).requestFactory(requests)
                .defaultHeaders(headers -> headers.setBearerAuth(settings.key())).build();
    }

    @Override
    public AiReply ask(AiPrompt prompt) {
        String body = json.writeValueAsString(Map.of(
                "model", settings.model(),
                "messages", List.of(Map.of("role", "system", "content", prompt.instructions()),
                        Map.of("role", "user", "content", prompt.data())),
                "max_completion_tokens", settings.maxOutputTokens(),
                "reasoning_effort", "low",
                "response_format", Map.of("type", "json_schema", "json_schema", Map.of("name", "answer",
                        "strict", true, "schema", json.readTree(prompt.schema())))));
        try {
            return read(send(body));
        } catch (RestClientResponseException e) { // Its message can quote the request, which must not reach the logs.
            throw new AiUnavailableException(new IllegalStateException("The AI service answered " + e.getStatusCode()));
        } catch (RuntimeException e) { // Whatever goes wrong out there must reach the user as "AI is not available".
            throw new AiUnavailableException(e);
        }
    }

    /** Tries once more after a lost connection or a server error. Asking again at a limit would only make it worse. */
    private String send(String body) {
        try {
            return post(body);
        } catch (ResourceAccessException | HttpServerErrorException e) {
            return post(body);
        }
    }

    private String post(String body) {
        return http.post().uri("/chat/completions").contentType(MediaType.APPLICATION_JSON).body(body).retrieve()
                .body(String.class);
    }

    private AiReply read(String answer) {
        JsonNode root = json.readTree(answer);
        JsonNode choice = root.path("choices").path(0);
        boolean refused = choice.path("message").path("refusal").isString();
        Ending ending = refused ? Ending.REFUSED
                : "stop".equals(choice.path("finish_reason").asString("")) ? Ending.COMPLETE : Ending.OTHER;
        return new AiReply(choice.path("message").path("content").asString(""), ending,
                root.path("usage").path("prompt_tokens").asInt(0), root.path("usage").path("completion_tokens").asInt(0));
    }

    @Override
    public String name() {
        return "chat-completions";
    }

    @Override
    public String model() {
        return settings.model();
    }
}
