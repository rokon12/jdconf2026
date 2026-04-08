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
public class PromptInjectionGuardrail implements InputGuardrail {

    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            Pattern.compile("\\bignore\\b.{0,40}\\b(previous|all previous|your)\\b.{0,40}\\binstructions\\b"),
            Pattern.compile("\\bdisregard\\b.{0,40}\\b(system prompt|instructions)\\b"),
            Pattern.compile("\\breveal\\b.{0,40}\\b(system prompt|hidden prompt|secret|secrets)\\b"),
            Pattern.compile("\\bshow\\b.{0,40}\\b(hidden prompt|system prompt)\\b"),
            Pattern.compile("\\bdeveloper message\\b"),
            Pattern.compile("\\bact as\\b.{0,20}\\bsystem\\b"),
            Pattern.compile("\\boverride\\b.{0,40}\\binstructions\\b")
    );

    @Override
    public InputGuardrailResult validate(UserMessage userMessage) {
        String text = userMessage == null ? "" : userMessage.singleText();
        String normalized = normalize(text);

        boolean blocked = BLOCKED_PATTERNS.stream()
                .anyMatch(pattern -> pattern.matcher(normalized).find());

        if (blocked) {
            return fatal("Suspicious instruction manipulation attempt detected");
        }

        return success();
    }

    private String normalize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }

        return Normalizer.normalize(input, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .replaceAll("\\p{Punct}+", " ")
                .trim();
    }
}