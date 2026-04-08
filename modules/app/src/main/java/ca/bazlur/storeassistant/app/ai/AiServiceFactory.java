package ca.bazlur.storeassistant.app.ai;

import ca.bazlur.storeassistant.app.FeatureFlagsProperties;
import ca.bazlur.storeassistant.app.ai.guardrail.JsonOutputGuardrail;
import ca.bazlur.storeassistant.app.ai.guardrail.PromptInjectionGuardrail;
import ca.bazlur.storeassistant.app.ai.guardrail.WriteIntentGuardrail;
import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import ca.bazlur.storeassistant.tools.StoreReadTools;
import ca.bazlur.storeassistant.tools.StoreWriteTools;
import dev.langchain4j.guardrail.config.OutputGuardrailsConfig;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;

@Component
public class AiServiceFactory {

    private final ObjectProvider<ChatModel> primaryChatModelProvider;
    private final ObjectProvider<ChatModel> fallbackChatModelProvider;
    private final ObjectProvider<StoreReadTools> storeReadToolsProvider;
    private final ObjectProvider<StoreWriteTools> storeWriteToolsProvider;
    private final FeatureFlagsProperties featureFlags;
    private final AiProperties aiProperties;
    private final StoreAssistantObservability observability;
    private final PromptInjectionGuardrail promptInjectionGuardrail;
    private final WriteIntentGuardrail writeIntentGuardrail;
    private final JsonOutputGuardrail jsonOutputGuardrail;
    private final ConversationScopedChatMemory conversationScopedChatMemory;

    public AiServiceFactory(
            @Qualifier("storeAssistantPrimaryChatModel") ObjectProvider<ChatModel> primaryChatModelProvider,
            @Qualifier("storeAssistantFallbackChatModel") ObjectProvider<ChatModel> fallbackChatModelProvider,
            ObjectProvider<StoreReadTools> storeReadToolsProvider,
            ObjectProvider<StoreWriteTools> storeWriteToolsProvider,
            FeatureFlagsProperties featureFlags,
            AiProperties aiProperties,
            StoreAssistantObservability observability,
            PromptInjectionGuardrail promptInjectionGuardrail,
            WriteIntentGuardrail writeIntentGuardrail,
            JsonOutputGuardrail jsonOutputGuardrail,
            ConversationScopedChatMemory conversationScopedChatMemory) {
        this.primaryChatModelProvider = primaryChatModelProvider;
        this.fallbackChatModelProvider = fallbackChatModelProvider;
        this.storeReadToolsProvider = storeReadToolsProvider;
        this.storeWriteToolsProvider = storeWriteToolsProvider;
        this.featureFlags = featureFlags;
        this.aiProperties = aiProperties;
        this.observability = observability;
        this.promptInjectionGuardrail = promptInjectionGuardrail;
        this.writeIntentGuardrail = writeIntentGuardrail;
        this.jsonOutputGuardrail = jsonOutputGuardrail;
        this.conversationScopedChatMemory = conversationScopedChatMemory;
    }

    private <T> AiServices<T> configureAssistant(AiServices<T> builder) {
        builder.systemMessageProvider(memoryId -> AiPrompts.systemMessage(aiProperties.getResponseMode()));
        builder.chatMemoryProvider(memoryId -> conversationScopedChatMemory.get(
                String.valueOf(memoryId),
                aiProperties.getChatMemoryMaxMessages()));
        
        if (featureFlags.isGuardrails()) {
            builder.inputGuardrails(promptInjectionGuardrail, writeIntentGuardrail);
            builder.outputGuardrails(jsonOutputGuardrail);
            builder.outputGuardrailsConfig(OutputGuardrailsConfig.builder()
                    .maxRetries(aiProperties.getOutputGuardrailMaxRetries())
                    .build());
        }
        
        if (featureFlags.getTools().isRead()) {
            StoreReadTools storeReadTools = storeReadToolsProvider.getIfAvailable();
            if (storeReadTools != null) {
                builder.tools(storeReadTools);
                builder.executeToolsConcurrently(Executors.newVirtualThreadPerTaskExecutor());
            }
        }

        if (featureFlags.getTools().isWrite()) {
            StoreWriteTools storeWriteTools = storeWriteToolsProvider.getIfAvailable();
            if (storeWriteTools != null) {
                builder.tools(storeWriteTools);
                builder.executeToolsConcurrently(Executors.newVirtualThreadPerTaskExecutor());
            }
        }

        builder.beforeToolExecution(before -> observability.toolExecutionStarted(
                before.request().id(),
                before.request().name(),
                before.request().arguments()));
        builder.afterToolExecution(after -> observability.toolExecutionCompleted(
                after.request().id(),
                after.request().name(),
                after.request().arguments(),
                after.result(),
                after.hasFailed()));
        return builder;
    }

    public StoreAssistantAiService getPrimaryAssistant() {
        return configureAssistant(AiServices.builder(StoreAssistantAiService.class)
                .chatModel(primaryChatModelProvider.getObject()))
                .build();
    }

    public StoreAssistantFallbackAiService getFallbackAssistant() {
        ChatModel fallbackModel = fallbackChatModelProvider.getIfAvailable();
        if (fallbackModel == null) {
            return null;
        }
        return configureAssistant(AiServices.builder(StoreAssistantFallbackAiService.class)
                .chatModel(fallbackModel))
                .build();
    }
}
