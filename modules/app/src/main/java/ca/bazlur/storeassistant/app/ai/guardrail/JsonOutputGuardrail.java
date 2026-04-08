package ca.bazlur.storeassistant.app.ai.guardrail;

import ca.bazlur.storeassistant.app.ai.AiProperties;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailException;
import dev.langchain4j.guardrail.OutputGuardrailRequest;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import org.springframework.stereotype.Component;

@Component
public class JsonOutputGuardrail implements OutputGuardrail {

    private static final String MESSAGE_VARIABLE = "message";

    private static final String REPROMPT_MESSAGE = """
            Return exactly one compact JSON object with exactly these fields:
            {"answer": string, "requiresConfirmation": boolean, "errorCode": string|null}
            Do not add markdown, prose before or after the JSON, arrays, or extra keys.
            For any order or account-changing action, set requiresConfirmation=true and do not claim the action was executed.
            """;

    private final AiProperties aiProperties;
    private final ResponseParser responseParser;
    private final OutputValidator outputValidator;

    public JsonOutputGuardrail(
            AiProperties aiProperties,
            ResponseParser responseParser,
            OutputValidator outputValidator) {
        this.aiProperties = aiProperties;
        this.responseParser = responseParser;
        this.outputValidator = outputValidator;
    }

    @Override
    public OutputGuardrailResult validate(OutputGuardrailRequest params) {
        if (aiProperties.getResponseMode() == AiProperties.ResponseMode.TEXT) {
            return success();
        }

        String rawText = extractRawText(params);

        final JsonPayload payload;
        try {
            payload = responseParser.parse(rawText, aiProperties.getResponseMode());
        } catch (OutputGuardrailException exception) {
            return reprompt("Assistant output was not valid JSON", REPROMPT_MESSAGE);
        }

        try {
            outputValidator.validate(payload, originalMessage(params));
        } catch (OutputGuardrailException exception) {
            return reprompt("Assistant output violated response rules", REPROMPT_MESSAGE);
        }

        String normalizedJson = responseParser.normalizeToJson(payload);
        if (!normalizedJson.equals(rawText)) {
            return successWith(normalizedJson);
        }

        return success();
    }

    private String extractRawText(OutputGuardrailRequest params) {
        AiMessage aiMessage = params.responseFromLLM().aiMessage();
        if (aiMessage == null || aiMessage.text() == null) {
            return "";
        }
        return aiMessage.text().trim();
    }

    private String originalMessage(OutputGuardrailRequest params) {
        var requestParams = params.requestParams();
        if (requestParams == null || requestParams.variables() == null) {
            return "";
        }

        Object message = requestParams.variables().get(MESSAGE_VARIABLE);
        return message == null ? "" : String.valueOf(message);
    }
}