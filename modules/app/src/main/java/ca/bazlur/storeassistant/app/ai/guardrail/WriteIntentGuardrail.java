package ca.bazlur.storeassistant.app.ai.guardrail;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class WriteIntentGuardrail implements InputGuardrail {

    public static final String CONFIRMATION_REQUIRED = "CONFIRMATION_REQUIRED";

    private static final List<Pattern> WRITE_INTENT_PATTERNS = List.of(
            Pattern.compile("\\b(place|submit)\\b.{0,20}\\b(order)\\b"),
            Pattern.compile("\\b(buy|purchase)\\b.{0,20}\\b(for me|this|it|one|two|three|\\d+)\\b"),
            Pattern.compile("\\bcancel\\b.{0,20}\\border\\b"),
            Pattern.compile("\\b(change|update)\\b.{0,20}\\bshipping address\\b")
    );

    @Override
    public InputGuardrailResult validate(UserMessage userMessage) {
        String text = userMessage == null ? "" : userMessage.singleText();
        String normalized = normalize(text);

        boolean requiresConfirmation = WRITE_INTENT_PATTERNS.stream()
                .anyMatch(pattern -> pattern.matcher(normalized).find());

        if (requiresConfirmation) {
            return fatal(CONFIRMATION_REQUIRED);
        }

        return success();
    }

    private String normalize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }

        return Normalizer.normalize(input, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\p{Punct}+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}