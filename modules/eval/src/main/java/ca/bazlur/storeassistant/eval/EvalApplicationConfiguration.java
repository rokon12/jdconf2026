package ca.bazlur.storeassistant.eval;

import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import ca.bazlur.storeassistant.rag.LangChain4jRetrievalService;
import ca.bazlur.storeassistant.rag.RagConfiguration;
import ca.bazlur.storeassistant.rag.RagFallbackConfiguration;
import ca.bazlur.storeassistant.rag.RagProperties;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@ConfigurationPropertiesScan(basePackageClasses = RagProperties.class)
@Import({
        RagConfiguration.class,
        RagFallbackConfiguration.class,
        LangChain4jRetrievalService.class
})
class EvalApplicationConfiguration {

    @Bean
    StoreAssistantObservability evalObservability() {
        return new StoreAssistantObservability() {
            @Override public String currentRequestId() { return UUID.randomUUID().toString(); }
            @Override public void retrievalCompleted(String query, String region, int count, List<String> sources) {}
            @Override public void retrievalFailed(String query, String region, RuntimeException exception) {}
            @Override public void toolExecutionStarted(String toolCallId, String toolName, String arguments) {}
            @Override public void toolExecutionCompleted(String toolCallId, String toolName, String arguments, String result, boolean failed) {}
            @Override public void setVerbose(boolean verbose) {}
        };
    }
}
