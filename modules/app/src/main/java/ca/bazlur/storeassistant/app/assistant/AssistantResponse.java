package ca.bazlur.storeassistant.app.assistant;

import java.util.List;

public record AssistantResponse(
        String requestId,
        String answer,
        List<String> citations,
        boolean requiresConfirmation,
        String errorCode,
        String route) {

    public AssistantResponse {
        citations = citations == null ? List.of() : List.copyOf(citations);
    }
}
