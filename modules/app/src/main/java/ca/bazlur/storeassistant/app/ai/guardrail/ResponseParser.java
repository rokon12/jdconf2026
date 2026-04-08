package ca.bazlur.storeassistant.app.ai.guardrail;

import ca.bazlur.storeassistant.app.ai.AiProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.guardrail.OutputGuardrailException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ResponseParser {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public JsonPayload parse(String rawResponse, AiProperties.ResponseMode responseMode) {
        if (responseMode == AiProperties.ResponseMode.TEXT) {
            return new JsonPayload(rawResponse == null ? "" : rawResponse.trim(), false, null);
        }

        String json = extractJson(rawResponse);
        try {
            return OBJECT_MAPPER.readValue(json, JsonPayload.class);
        } catch (Exception exception) {
            throw new OutputGuardrailException("Assistant output was not valid JSON", exception);
        }
    }

    public String normalizeToJson(JsonPayload payload) {
        try {
            return OBJECT_MAPPER.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new OutputGuardrailException("Assistant output could not be normalized to JSON", exception);
        }
    }

    private String extractJson(String rawResponse) {
        if (!StringUtils.hasText(rawResponse)) {
            throw new OutputGuardrailException("Assistant output was empty");
        }

        String trimmed = rawResponse.trim();
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed;
        }

        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }

        throw new OutputGuardrailException("Assistant output did not contain a JSON object");
    }
}
