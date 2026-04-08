package ca.bazlur.storeassistant.app.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import ca.bazlur.storeassistant.app.FeatureFlagsProperties;
import ca.bazlur.storeassistant.app.ai.guardrail.ResponseParser;
import ca.bazlur.storeassistant.app.assistant.AssistantResponse;
import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import ca.bazlur.storeassistant.rag.RetrievalService;
import ca.bazlur.storeassistant.rag.RetrievedDocument;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReliableAssistantServiceTest {

    @Mock
    private AiServiceFactory aiServiceFactory;

    @Mock
    private RetrievalService retrievalService;

    @Mock
    private StoreAssistantObservability observability;

    private FeatureFlagsProperties featureFlags;
    private AiProperties aiProperties;
    private ResponseParser responseParser;

    @BeforeEach
    void setUp() {
        featureFlags = new FeatureFlagsProperties();
        featureFlags.setRag(true);
        featureFlags.setGuardrails(true);

        aiProperties = new AiProperties();
        aiProperties.setResponseMode(AiProperties.ResponseMode.JSON);

        responseParser = new ResponseParser();
    }

    @Mock
    private StoreAssistantAiService primaryAssistant;

    @Mock
    private StoreAssistantFallbackAiService fallbackAssistant;

    @Test
    void fallsBackWhenPrimaryModelFails() {
        when(aiServiceFactory.getPrimaryAssistant()).thenReturn(primaryAssistant);
        when(aiServiceFactory.getFallbackAssistant()).thenReturn(fallbackAssistant);
        var service = createService();
        when(observability.currentRequestId()).thenReturn("req-2");
        when(retrievalService.retrieve("When does UK express delivery arrive?", "UK")).thenReturn(List.of(
                new RetrievedDocument("shipping_policy_uk_v2", "uk/shipping.md", "next business day", 0.92, java.util.Map.of())));
        when(primaryAssistant.chat(anyString(), anyString())).thenThrow(new IllegalStateException("timeout"));
        when(fallbackAssistant.chat(anyString(), anyString())).thenReturn("""
                {"answer":"UK express delivery is next business day for eligible postcodes.","requiresConfirmation":false,"errorCode":null}
                """);

        AssistantResponse response = service.chat("conv-2", "When does UK express delivery arrive?", "UK");

        assertThat(response.route()).isEqualTo("fallback");
        assertThat(response.answer()).contains("next business day");
        assertThat(response.citations()).containsExactly("uk/shipping.md");
    }

    @Test
    void returnsSafeFailureWhenBothModelRoutesFail() {
        when(aiServiceFactory.getPrimaryAssistant()).thenReturn(primaryAssistant);
        when(aiServiceFactory.getFallbackAssistant()).thenReturn(fallbackAssistant);
        var service = createService();
        when(observability.currentRequestId()).thenReturn("req-3");
        when(retrievalService.retrieve("Can I return opened headphones in Canada?", "CA")).thenReturn(List.of());
        when(primaryAssistant.chat(anyString(), anyString())).thenThrow(new IllegalStateException("timeout"));
        when(fallbackAssistant.chat(anyString(), anyString())).thenThrow(new IllegalStateException("bad gateway"));

        AssistantResponse response = service.chat("conv-3", "Can I return opened headphones in Canada?", "CA");

        assertThat(response.route()).isEqualTo("safe-refusal");
        assertThat(response.errorCode()).isEqualTo("SAFE_FAILURE");
    }

    @Test
    void returnsAiUnavailableWhenNoFallbackAvailable() {
        when(aiServiceFactory.getPrimaryAssistant()).thenReturn(primaryAssistant);
        when(aiServiceFactory.getFallbackAssistant()).thenReturn(null);
        var service = createService();
        when(observability.currentRequestId()).thenReturn("req-4");
        when(retrievalService.retrieve("What is the return policy?", "CA")).thenReturn(List.of());
        when(primaryAssistant.chat(anyString(), anyString())).thenThrow(new IllegalStateException("timeout"));

        AssistantResponse response = service.chat("conv-4", "What is the return policy?", "CA");

        assertThat(response.route()).isEqualTo("safe-refusal");
        assertThat(response.errorCode()).isEqualTo("AI_UNAVAILABLE");
    }

    @Test
    void includesRetrievedContextInUserMessage() {
        when(aiServiceFactory.getPrimaryAssistant()).thenReturn(primaryAssistant);
        var service = createService();
        when(observability.currentRequestId()).thenReturn("req-5");
        when(retrievalService.retrieve("What is the return policy?", "CA")).thenReturn(List.of(
                new RetrievedDocument("returns_ca", "ca/returns.md", "30 day return policy for Canada", 0.95, java.util.Map.of())));
        when(primaryAssistant.chat(anyString(), anyString())).thenAnswer(invocation -> {
            String userMsg = invocation.getArgument(1);
            assertThat(userMsg).contains("Customer region: CA");
            assertThat(userMsg).contains("What is the return policy?");
            assertThat(userMsg).contains("30 day return policy for Canada");
            return "{\"answer\":\"You have 30 days to return.\",\"requiresConfirmation\":false,\"errorCode\":null}";
        });

        AssistantResponse response = service.chat("conv-5", "What is the return policy?", "CA");

        assertThat(response.answer()).contains("30 days");
        assertThat(response.citations()).containsExactly("ca/returns.md");
    }

    @Test
    void skipsRetrievalWhenRagDisabled() {
        when(aiServiceFactory.getPrimaryAssistant()).thenReturn(primaryAssistant);
        featureFlags.setRag(false);
        var service = createService();
        when(observability.currentRequestId()).thenReturn("req-6");
        when(primaryAssistant.chat(anyString(), anyString())).thenAnswer(invocation -> {
            String userMsg = invocation.getArgument(1);
            assertThat(userMsg).doesNotContain("Retrieved context:");
            return "{\"answer\":\"I don't have enough information.\",\"requiresConfirmation\":false,\"errorCode\":null}";
        });

        AssistantResponse response = service.chat("conv-6", "What is the return policy?", null);

        assertThat(response.citations()).isEmpty();
    }

    private ReliableAssistantService createService() {
        return new ReliableAssistantService(
                aiServiceFactory,
                retrievalService,
                featureFlags,
                aiProperties,
                responseParser,
                observability);
    }
}
