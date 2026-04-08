package ca.bazlur.storeassistant.app.ai;

import ca.bazlur.storeassistant.app.FeatureFlagsProperties;
import ca.bazlur.storeassistant.app.ai.guardrail.JsonPayload;
import ca.bazlur.storeassistant.app.ai.guardrail.ResponseParser;
import ca.bazlur.storeassistant.app.assistant.AssistantResponse;
import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import ca.bazlur.storeassistant.rag.RetrievalService;
import ca.bazlur.storeassistant.rag.RetrievedDocument;
import dev.langchain4j.guardrail.InputGuardrailException;
import java.util.List;

public class ReliableAssistantService {

    private final AiServiceFactory aiServiceFactory;
    private final RetrievalService retrievalService;
    private final FeatureFlagsProperties featureFlags;
    private final AiProperties aiProperties;
    private final ResponseParser responseParser;
    private final StoreAssistantObservability observability;

    public ReliableAssistantService(
            AiServiceFactory aiServiceFactory,
            RetrievalService retrievalService,
            FeatureFlagsProperties featureFlags,
            AiProperties aiProperties,
            ResponseParser responseParser,
            StoreAssistantObservability observability) {
        this.aiServiceFactory = aiServiceFactory;
        this.retrievalService = retrievalService;
        this.featureFlags = featureFlags;
        this.aiProperties = aiProperties;
        this.responseParser = responseParser;
        this.observability = observability;
    }

    public AssistantResponse chat(String conversationId, String message, String region) {
        List<RetrievedDocument> retrievedDocuments = featureFlags.isRag()
                ? retrievalService.retrieve(message, region)
                : List.of();
        List<String> citations = retrievedDocuments.stream()
                .map(RetrievedDocument::source)
                .distinct()
                .limit(3)
                .toList();

        String userMessage = buildUserMessage(message, region, retrievedDocuments);

        try {
            return toResponse(aiServiceFactory.getPrimaryAssistant().chat(conversationId, userMessage), citations, "primary");
        } catch (InputGuardrailException guardrailException) {
            throw guardrailException;
        } catch (RuntimeException primaryFailure) {
            StoreAssistantFallbackAiService fallbackAssistant = aiServiceFactory.getFallbackAssistant();
            if (fallbackAssistant != null) {
                try {
                    return toResponse(fallbackAssistant.chat(conversationId, userMessage), citations, "fallback");
                } catch (InputGuardrailException guardrailException) {
                    throw guardrailException;
                } catch (RuntimeException fallbackFailure) {
                    return safeFailure("SAFE_FAILURE", "safe-refusal");
                }
            }
            return safeFailure("AI_UNAVAILABLE", "safe-refusal");
        }
    }

    private String buildUserMessage(String message, String region, List<RetrievedDocument> documents) {
        var sb = new StringBuilder();
        if (region != null) {
            sb.append("Customer region: ").append(region).append("\n");
        }
        sb.append("Question: ").append(message);
        if (!documents.isEmpty()) {
            sb.append("\n\nRetrieved context:\n");
            for (RetrievedDocument doc : documents) {
                sb.append("---\n").append(doc.text()).append("\n");
            }
        }
        return sb.toString();
    }

    private AssistantResponse toResponse(String rawResponse, List<String> citations, String route) {
        JsonPayload payload = responseParser.parse(rawResponse, aiProperties.getResponseMode());
        return new AssistantResponse(
                observability.currentRequestId(),
                payload.answer(),
                citations,
                payload.requiresConfirmation(),
                payload.errorCode(),
                route);
    }

    private AssistantResponse safeFailure(String errorCode, String route) {
        return new AssistantResponse(
                observability.currentRequestId(),
                "I can't answer that safely right now. Please try again or contact store support.",
                List.of(),
                false,
                errorCode,
                route);
    }
}
