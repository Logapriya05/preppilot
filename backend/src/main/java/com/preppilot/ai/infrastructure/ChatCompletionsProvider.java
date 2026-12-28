package com.preppilot.ai.infrastructure;

import com.openai.errors.InternalServerException;
import com.openai.errors.OpenAIInvalidDataException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIServiceException;
import com.preppilot.ai.domain.AiPrompt;
import com.preppilot.ai.domain.AiProvider;
import com.preppilot.ai.domain.AiReply;
import com.preppilot.ai.domain.AiReply.Ending;
import com.preppilot.ai.domain.AiUnavailableException;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/**
 * Any service that speaks the widely copied "chat completions" format with strict JSON schemas, such as Groq, which has
 * a free plan. Spring AI's OpenAI model speaks that format. It exists only when a key is set and this service is chosen.
 */
@Component
@ConditionalOnExpression("!@environment.getProperty('preppilot.ai.key', '').isBlank()"
        + " && @environment.getProperty('preppilot.ai.service') == 'chat-completions'")
class ChatCompletionsProvider implements AiProvider {
    private final OpenAiChatModel chat;
    private final AiProperties settings;

    ChatCompletionsProvider(AiProperties settings) {
        this.settings = settings;
        this.chat = OpenAiChatModel.builder().options(options().build()).build();
    }

    private OpenAiChatOptions.Builder options() {
        return OpenAiChatOptions.builder()
                .apiKey(settings.key())
                .baseUrl(settings.baseUrl())
                .timeout(settings.timeout())
                .maxRetries(0) // The library would also ask again at the service's limit, after waiting for up to a minute.
                .model(settings.model())
                .maxCompletionTokens(settings.maxOutputTokens())
                .reasoningEffort("low");
    }

    @Override
    public AiReply ask(AiPrompt prompt) {
        Prompt request = new Prompt(
                List.of(new SystemMessage(prompt.instructions()), new UserMessage(prompt.data())),
                options().outputSchema(prompt.schema()).build());
        try {
            return read(call(request));
        } catch (OpenAIInvalidDataException e) { // An answer in the wrong format.
            return new AiReply("", Ending.OTHER, 0, 0);
        } catch (OpenAIServiceException e) { // Its message can quote the request, which must not reach the logs.
            throw new AiUnavailableException(new IllegalStateException("The AI service answered " + e.statusCode()));
        } catch (RuntimeException e) { // Whatever goes wrong out there must reach the user as "AI is not available".
            throw new AiUnavailableException(e);
        }
    }

    /** Tries once more after a lost connection or a server error. Asking again at a limit would only make it worse. */
    private ChatResponse call(Prompt request) {
        try {
            return chat.call(request);
        } catch (OpenAIIoException | InternalServerException e) {
            return chat.call(request);
        }
    }

    private static AiReply read(ChatResponse response) {
        Generation result = response.getResult();
        if (result == null) {
            return new AiReply("", Ending.OTHER, 0, 0);
        }
        var usage = response.getMetadata().getUsage();
        return new AiReply(Objects.requireNonNullElse(result.getOutput().getText(), ""),
                switch (result.getMetadata().getFinishReasonCategory()) {
                    case COMPLETED -> Ending.COMPLETE;
                    case FILTERED -> Ending.REFUSED;
                    default -> Ending.OTHER;
                }, usage.getPromptTokens(), usage.getCompletionTokens());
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
