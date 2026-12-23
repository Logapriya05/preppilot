package com.preppilot.ai.infrastructure;

import com.anthropic.models.messages.OutputConfig;
import com.preppilot.ai.domain.AiPrompt;
import com.preppilot.ai.domain.AiProvider;
import com.preppilot.ai.domain.AiReply;
import com.preppilot.ai.domain.AiReply.Ending;
import com.preppilot.ai.domain.AiUnavailableException;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/** Claude through Spring AI. It exists only when a key is set and no other service is chosen. */
@Component
@ConditionalOnExpression("!@environment.getProperty('preppilot.ai.key', '').isBlank()"
        + " && @environment.getProperty('preppilot.ai.service') == 'claude'")
class ClaudeProvider implements AiProvider {
    private final AnthropicChatModel chat;
    private final AiProperties settings;

    ClaudeProvider(AiProperties settings) {
        this.settings = settings;
        this.chat = AnthropicChatModel.builder().options(options().build()).build();
    }

    /** No temperature or thinking budget: current Claude models refuse requests that set them. */
    private AnthropicChatOptions.Builder options() {
        return AnthropicChatOptions.builder()
                .apiKey(settings.key())
                .baseUrl(settings.baseUrl())
                .timeout(settings.timeout())
                .maxRetries(1) // Only for lost connections, timeouts, rate limits and server errors.
                .model(settings.model())
                .maxTokens(settings.maxOutputTokens());
    }

    @Override
    public AiReply ask(AiPrompt prompt) {
        ChatResponse response;
        try {
            response = chat.call(new Prompt(
                    List.of(new SystemMessage(prompt.instructions()), new UserMessage(prompt.data())),
                    options().outputSchema(prompt.schema()).effort(OutputConfig.Effort.LOW).build()));
        } catch (RuntimeException e) { // Whatever goes wrong out there must reach the user as "AI is not available".
            throw new AiUnavailableException(e);
        }
        Generation result = response.getResult();
        if (result == null) { // Claude can refuse without writing anything.
            return new AiReply("", Ending.OTHER, 0, 0);
        }
        var usage = response.getMetadata().getUsage();
        return new AiReply(result.getOutput().getText(),
                switch (Objects.requireNonNullElse(result.getMetadata().getFinishReason(), "")) {
                    case "end_turn" -> Ending.COMPLETE;
                    case "refusal" -> Ending.REFUSED;
                    default -> Ending.OTHER;
                }, usage.getPromptTokens(), usage.getCompletionTokens());
    }

    @Override
    public String name() {
        return "anthropic";
    }

    @Override
    public String model() {
        return settings.model();
    }
}
