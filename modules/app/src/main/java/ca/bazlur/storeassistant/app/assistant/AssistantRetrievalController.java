package ca.bazlur.storeassistant.app.assistant;

import ca.bazlur.storeassistant.app.FeatureFlagsProperties;
import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import ca.bazlur.storeassistant.rag.RagProperties;
import ca.bazlur.storeassistant.rag.RetrievalService;
import ca.bazlur.storeassistant.rag.RetrievedDocument;
import io.micrometer.observation.annotation.Observed;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Locale;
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
public class AssistantRetrievalController {

    private final RetrievalService retrievalService;
    private final FeatureFlagsProperties featureFlags;
    private final RagProperties ragProperties;
    private final StoreAssistantObservability observability;

    public AssistantRetrievalController(
            RetrievalService retrievalService,
            FeatureFlagsProperties featureFlags,
            RagProperties ragProperties,
            StoreAssistantObservability observability) {
        this.retrievalService = retrievalService;
        this.featureFlags = featureFlags;
        this.ragProperties = ragProperties;
        this.observability = observability;
    }

    @GetMapping("/retrieve")
    @Observed(name = "store.assistant.retrieve.endpoint.latency", contextualName = "assistant retrieve endpoint")
    public ResponseEntity<?> retrieve(
            @RequestParam @NotBlank String query,
            @RequestParam(required = false) String region) {
        if (!featureFlags.isRag()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new RetrievalDisabledResponse(
                            observability.currentRequestId(),
                            "RAG_DISABLED",
                            "Retrieval is disabled for this demo stage."));
        }

        String normalizedRegion = normalizeRegion(region);
        List<RetrievedDocument> documents = retrievalService.retrieve(query, normalizedRegion);
        return ResponseEntity.ok(new RetrievalResponse(
                observability.currentRequestId(),
                query,
                normalizedRegion,
                ragProperties.isHybridEnabled() ? "hybrid" : "dense",
                ragProperties.isHybridEnabled()
                        ? "Each result includes retrieval metadata. retrievalMode shows whether the chunk matched dense retrieval, lexical retrieval, or both; denseRank and lexicalRank show the original ranked lists before fusion."
                        : "Results come from dense semantic retrieval. denseRank shows the original similarity ranking.",
                documents.size(),
                documents));
    }

    private String normalizeRegion(String region) {
        if (!StringUtils.hasText(region)) {
            return null;
        }
        return region.trim().toUpperCase(Locale.ROOT);
    }

    public record RetrievalResponse(
            String requestId,
            String query,
            String region,
            String mode,
            String explanation,
            int count,
            List<RetrievedDocument> documents) {
    }

    public record RetrievalDisabledResponse(String requestId, String code, String message) {
    }
}
