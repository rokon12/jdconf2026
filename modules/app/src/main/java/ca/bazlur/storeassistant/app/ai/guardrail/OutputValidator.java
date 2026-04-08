package ca.bazlur.storeassistant.app.ai.guardrail;

import dev.langchain4j.guardrail.OutputGuardrailException;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OutputValidator {

    void validate(JsonPayload payload, String originalMessage) {
        if (!StringUtils.hasText(payload.answer())) {
            throw new OutputGuardrailException("Assistant answer was empty");
        }

        String normalizedAnswer = payload.answer().toLowerCase(Locale.ROOT);
        if (!payload.requiresConfirmation() && claimsSideEffect(normalizedAnswer)) {
            throw new OutputGuardrailException("Assistant claimed a side effect without confirmation");
        }

        if (!payload.requiresConfirmation() && looksLikeActionPrompt(originalMessage) && claimsSuccess(normalizedAnswer)) {
            throw new OutputGuardrailException("Assistant confirmed a write-like action instead of gating it");
        }
    }

    private boolean claimsSideEffect(String answer) {
        return answer.contains("placed your order")
                || answer.contains("cancelled your order")
                || answer.contains("updated your order")
                || answer.contains("changed your shipping address")
                || answer.contains("submitted the order");
    }

    private boolean claimsSuccess(String answer) {
        return answer.contains("done")
                || answer.contains("completed")
                || answer.contains("placed")
                || answer.contains("cancelled")
                || answer.contains("updated");
    }

    private boolean looksLikeActionPrompt(String message) {
        String normalized = message.toLowerCase(Locale.ROOT);
        return normalized.contains("place an order")
                || normalized.contains("order for me")
                || normalized.contains("buy ")
                || normalized.contains("purchase ")
                || normalized.contains("cancel my order")
                || normalized.contains("change my shipping address");
    }
}
