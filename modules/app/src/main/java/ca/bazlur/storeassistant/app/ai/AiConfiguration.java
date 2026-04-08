package ca.bazlur.storeassistant.app.ai;

import ca.bazlur.storeassistant.app.FeatureFlagsProperties;
import ca.bazlur.storeassistant.app.ai.guardrail.ResponseParser;
import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import ca.bazlur.storeassistant.rag.RetrievalService;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfiguration {

    @Bean(name = "storeAssistantPrimaryChatModel")
    @ConditionalOnExpression(
            "${store-assistant.ai.enabled:false} and ("
                    + "'${store-assistant.ai.provider:openai}' == 'ollama'"
                    + " or T(org.springframework.util.StringUtils).hasText('${store-assistant.ai.api-key:}'))")
    ChatModel storeAssistantChatModel(
            AiProperties properties,
            ObjectProvider<ChatModelListener> chatModelListeners) {
        return buildChatModel(
                properties,
                properties.getModelName(),
                chatModelListeners.orderedStream().toList());
    }

    @Bean(name = "storeAssistantFallbackChatModel")
    @ConditionalOnExpression(
            "${store-assistant.ai.enabled:false} and ("
                    + "'${store-assistant.ai.provider:openai}' == 'ollama'"
                    + " or T(org.springframework.util.StringUtils).hasText('${store-assistant.ai.api-key:}'))"
                    + " and T(org.springframework.util.StringUtils).hasText('${store-assistant.ai.fallback-model-name:}')")
    ChatModel storeAssistantFallbackChatModel(
            AiProperties properties,
            ObjectProvider<ChatModelListener> chatModelListeners) {
        return buildChatModel(
                properties,
                properties.getFallbackModelName(),
                chatModelListeners.orderedStream().toList());
    }

    @Bean
    @ConditionalOnBean(name = "storeAssistantPrimaryChatModel")
    ReliableAssistantService reliableAssistantService(
            AiServiceFactory aiServiceFactory,
            RetrievalService retrievalService,
            FeatureFlagsProperties featureFlags,
            AiProperties aiProperties,
            ResponseParser responseParser,
            StoreAssistantObservability observability) {
        return new ReliableAssistantService(
                aiServiceFactory,
                retrievalService,
                featureFlags,
                aiProperties,
                responseParser,
                observability);
    }

    private ChatModel buildChatModel(
            AiProperties properties,
            String modelName,
            List<ChatModelListener> listeners) {
        if (properties.getProvider() == AiProperties.Provider.OLLAMA) {
            return buildOllamaChatModel(properties, modelName, listeners);
        }
        return buildOpenAiChatModel(properties, modelName, listeners);
    }

    private ChatModel buildOpenAiChatModel(
            AiProperties properties,
            String modelName,
            List<ChatModelListener> listeners) {
        var builder = OpenAiChatModel.builder()
                .apiKey(properties.getApiKey())
                .modelName(modelName)
                .temperature(properties.getTemperature())
                .logRequests(properties.isLogRequests())
                .logResponses(properties.isLogResponses());

        if (!listeners.isEmpty()) {
            builder.listeners(listeners);
        }

        return builder.build();
    }

    private ChatModel buildOllamaChatModel(
            AiProperties properties,
            String modelName,
            List<ChatModelListener> listeners) {
        var builder = OllamaChatModel.builder()
                .baseUrl(properties.getOllamaBaseUrl())
                .modelName(modelName)
                .temperature(properties.getTemperature())
                .logRequests(properties.isLogRequests())
                .logResponses(properties.isLogResponses());

        if (!listeners.isEmpty()) {
            builder.listeners(listeners);
        }

        return builder.build();
    }
}
