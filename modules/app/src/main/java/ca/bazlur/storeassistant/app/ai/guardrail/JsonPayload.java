package ca.bazlur.storeassistant.app.ai.guardrail;

public record JsonPayload(
        String answer,
        boolean requiresConfirmation,
        String errorCode) {
}
