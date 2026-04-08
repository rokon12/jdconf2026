package ca.bazlur.storeassistant.observability;

import static org.assertj.core.api.Assertions.assertThat;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.ModelProvider;
import dev.langchain4j.model.chat.listener.ChatModelErrorContext;
import dev.langchain4j.model.chat.listener.ChatModelRequestContext;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class StoreAssistantChatModelObservationListenerTest {

    @Test
    void recordsTokenMetricsOnSuccessfulResponse() {
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        StoreAssistantChatModelObservationListener listener =
                new StoreAssistantChatModelObservationListener(ObservationRegistry.create(), meterRegistry);
        Map<Object, Object> attributes = new HashMap<>();
        ChatRequest chatRequest = ChatRequest.builder()
                .modelName("gpt-5.4-mini")
                .messages(UserMessage.from("Where is order 100045?"))
                .build();

        MDC.put(RequestCorrelation.MDC_KEY, "req-123");
        try {
            listener.onRequest(new ChatModelRequestContext(chatRequest, ModelProvider.OPEN_AI, attributes));
            listener.onResponse(new ChatModelResponseContext(
                    ChatResponse.builder()
                            .aiMessage(AiMessage.from("Your order is in transit."))
                            .modelName("gpt-5.4-mini")
                            .tokenUsage(new TokenUsage(12, 8, 20))
                            .build(),
                    chatRequest,
                    ModelProvider.OPEN_AI,
                    attributes));
        } finally {
            MDC.remove(RequestCorrelation.MDC_KEY);
        }

        assertThat(meterRegistry.find("store.assistant.tokens")
                .tags("provider", "open_ai", "model", "gpt-5.4-mini", "type", "input")
                .summary())
                .isNotNull();
        assertThat(meterRegistry.find("store.assistant.tokens")
                .tags("provider", "open_ai", "model", "gpt-5.4-mini", "type", "input")
                .summary()
                .totalAmount())
                .isEqualTo(12.0);
    }

    @Test
    void recordsInferenceErrors() {
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        StoreAssistantChatModelObservationListener listener =
                new StoreAssistantChatModelObservationListener(ObservationRegistry.create(), meterRegistry);
        Map<Object, Object> attributes = new HashMap<>();
        ChatRequest chatRequest = ChatRequest.builder()
                .modelName("gpt-5.4-mini")
                .messages(UserMessage.from("What is the price of HDPH-100?"))
                .build();

        listener.onRequest(new ChatModelRequestContext(chatRequest, ModelProvider.OPEN_AI, attributes));
        listener.onError(new ChatModelErrorContext(
                new IllegalStateException("provider timeout"),
                chatRequest,
                ModelProvider.OPEN_AI,
                attributes));

        assertThat(meterRegistry.find("store.assistant.inference.errors")
                .tags("provider", "open_ai", "model", "gpt-5.4-mini")
                .counter())
                .isNotNull();
        assertThat(meterRegistry.find("store.assistant.inference.errors")
                .tags("provider", "open_ai", "model", "gpt-5.4-mini")
                .counter()
                .count())
                .isEqualTo(1.0);
    }
}
