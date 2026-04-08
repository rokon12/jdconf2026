package ca.bazlur.storeassistant.app.assistant;

import ca.bazlur.storeassistant.app.FeatureFlagsProperties;
import ca.bazlur.storeassistant.app.ai.AiProperties;
import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import ca.bazlur.storeassistant.rag.RagProperties;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/assistant")
public class AssistantStatusController {

    private final FeatureFlagsProperties featureFlags;
    private final RagProperties ragProperties;
    private final AiProperties aiProperties;
    private final StoreAssistantObservability observability;
    private final String appName;

    public AssistantStatusController(
            FeatureFlagsProperties featureFlags,
            RagProperties ragProperties,
            AiProperties aiProperties,
            StoreAssistantObservability observability,
            @Value("${spring.application.name}") String appName,
            @Value("${store-assistant.demo.stage:bootstrap}") String stage) {
        this.featureFlags = featureFlags;
        this.ragProperties = ragProperties;
        this.aiProperties = aiProperties;
        this.observability = observability;
        this.appName = appName;
        this.featureFlags.setStage(stage);
    }

    @GetMapping("/info")
    public AssistantInfoResponse info() {
        return new AssistantInfoResponse(
                appName,
                featureFlags.getStage(),
                aiProperties.getResponseMode().name(),
                Map.of(
                        "rag", featureFlags.isRag(),
                        "hybrid", ragProperties.isHybridEnabled(),
                        "tools.read", featureFlags.getTools().isRead(),
                        "tools.write", featureFlags.getTools().isWrite(),
                        "observability", featureFlags.isObservability(),
                        "guardrails", featureFlags.isGuardrails()));
    }

    @PostMapping("/config")
    public void updateConfig(@RequestBody DemoConfigRequest request) {
        featureFlags.setStage(request.stage());

        featureFlags.setRag(request.features().getOrDefault("rag", false));
        ragProperties.setHybridEnabled(request.features().getOrDefault("hybrid", false));
        featureFlags.setHybrid(request.features().getOrDefault("hybrid", false));
        featureFlags.getTools().setRead(request.features().getOrDefault("tools.read", false));
        featureFlags.getTools().setWrite(request.features().getOrDefault("tools.write", false));
        boolean observabilityEnabled = request.features().getOrDefault("observability", false);
        featureFlags.setObservability(observabilityEnabled);
        observability.setVerbose(observabilityEnabled);
        featureFlags.setGuardrails(request.features().getOrDefault("guardrails", false));
        
        if (request.responseMode() != null) {
            aiProperties.setResponseMode(AiProperties.ResponseMode.valueOf(request.responseMode().toUpperCase()));
        }
    }

    public record AssistantInfoResponse(
            String application,
            String stage,
            String responseMode,
            Map<String, Boolean> features) {
    }

    public record DemoConfigRequest(
            String stage,
            String responseMode,
            Map<String, Boolean> features) {
    }
}
