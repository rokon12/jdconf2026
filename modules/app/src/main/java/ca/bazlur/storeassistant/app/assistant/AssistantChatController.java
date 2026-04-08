package ca.bazlur.storeassistant.app.assistant;

import ca.bazlur.storeassistant.app.ai.ConversationScopedChatMemory;
import ca.bazlur.storeassistant.app.ai.ReliableAssistantService;
import ca.bazlur.storeassistant.app.ai.guardrail.WriteIntentGuardrail;
import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import dev.langchain4j.guardrail.InputGuardrailException;
import io.micrometer.observation.annotation.Observed;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/assistant")
public class AssistantChatController {

    private static final Logger log = LoggerFactory.getLogger(AssistantChatController.class);

    private final ObjectProvider<ReliableAssistantService> assistantProvider;
    private final ConversationScopedChatMemory conversationScopedChatMemory;
    private final StoreAssistantObservability observability;

    public AssistantChatController(
            ObjectProvider<ReliableAssistantService> assistantProvider,
            ConversationScopedChatMemory conversationScopedChatMemory,
            StoreAssistantObservability observability) {
        this.assistantProvider = assistantProvider;
        this.conversationScopedChatMemory = conversationScopedChatMemory;
        this.observability = observability;
    }

    @GetMapping("/chat")
    @Observed(name = "store.assistant.chat.latency", contextualName = "assistant chat")
    public ResponseEntity<AssistantResponse> chat(
            @RequestParam @NotBlank String message,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String conversationId) {
        ReliableAssistantService assistant = assistantProvider.getIfAvailable();
        if (assistant == null) {
            return unavailable();
        }

        String normalizedRegion = normalizeRegion(region);
        String effectiveConversationId = normalizeConversationId(conversationId);
        try {
            return ResponseEntity.ok(assistant.chat(effectiveConversationId, message, normalizedRegion));
        } catch (InputGuardrailException exception) {
            if (isConfirmationRequired(exception)) {
                return ResponseEntity.ok(new AssistantResponse(
                        observability.currentRequestId(),
                        "I can help with that, but I need explicit confirmation before any order or account-changing action.",
                        List.of(),
                        true,
                        "CONFIRMATION_REQUIRED",
                        "confirmation"));
            }
            log.warn("Input guardrail blocked request: {}", exception.getMessage());
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(new AssistantResponse(
                            observability.currentRequestId(),
                            "I can't help with that request.",
                            List.of(),
                            false,
                            "PROMPT_INJECTION_BLOCKED",
                            "guardrail"));
        } catch (RuntimeException exception) {
            log.error("Chat request failed unexpectedly", exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new AssistantResponse(
                            observability.currentRequestId(),
                            "The AI assistant is temporarily unavailable.",
                            List.of(),
                            false,
                            "AI_UNAVAILABLE",
                            "unavailable"));
        }
    }

    @GetMapping("/memory/export")
    public ResponseEntity<Map<String, Object>> exportMemory(
            @RequestParam @NotBlank String conversationId) {
        return conversationScopedChatMemory.findMessages(conversationId.trim())
                .map(messages -> {
                    List<Map<String, String>> simplified = messages.stream()
                            .map(m -> Map.of(
                                    "type", m.type().name(),
                                    "text", m.toString()))
                            .toList();
                    return ResponseEntity.ok().<Map<String, Object>>body(Map.of(
                            "conversationId", conversationId.trim(),
                            "messageCount", messages.size(),
                            "messages", simplified));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<AssistantResponse> unavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new AssistantResponse(
                        observability.currentRequestId(),
                        "No chat model is configured. Set OPENAI_API_KEY to enable the assistant.",
                        List.of(),
                        false,
                        "AI_UNAVAILABLE",
                        "unavailable"));
    }

    private boolean isConfirmationRequired(InputGuardrailException exception) {
        return exception.getMessage() != null
                && exception.getMessage().contains(WriteIntentGuardrail.CONFIRMATION_REQUIRED);
    }

    private String normalizeRegion(String region) {
        if (!StringUtils.hasText(region)) {
            return null;
        }
        return region.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeConversationId(String conversationId) {
        if (!StringUtils.hasText(conversationId)) {
            return observability.currentRequestId();
        }
        return conversationId.trim();
    }
}
