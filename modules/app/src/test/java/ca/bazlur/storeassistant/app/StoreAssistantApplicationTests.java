package ca.bazlur.storeassistant.app;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bazlur.storeassistant.app.ai.ConversationScopedChatMemory;
import ca.bazlur.storeassistant.domain.inventory.StockView;
import ca.bazlur.storeassistant.domain.order.OrderStatus;
import ca.bazlur.storeassistant.domain.order.OrderStatusView;
import ca.bazlur.storeassistant.domain.pricing.PriceQuoteView;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "store-assistant.ai.enabled=false",
                "features.rag=true",
                "features.hybrid=true",
                "features.observability=true",
                "store-assistant.rag.hybrid-enabled=true"
        })
class StoreAssistantApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ConversationScopedChatMemory conversationScopedChatMemory;

    @Test
    void infoEndpointShowsPhase6ReliabilityStage() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "http://localhost:" + port + "/assistant/info",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("stage", "stage-1");
        assertThat(response.getBody()).containsKey("features");
        assertThat(response.getBody()).containsKey("responseMode");
        assertThat(response.getHeaders().containsKey("X-Request-Id")).isTrue();
    }

    @Test
    void chatEndpointReturnsServiceUnavailableWithoutApiKey() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "http://localhost:" + port + "/assistant/chat?message=Where%20is%20order%20100045",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).containsEntry("errorCode", "AI_UNAVAILABLE");
        assertThat(response.getBody()).containsEntry("route", "unavailable");
        assertThat(response.getBody()).containsKey("requestId");
    }

    @Test
    void memoryExportEndpointReturnsConversationSnapshot() {
        String conversationId = "conv-export";
        var memory = conversationScopedChatMemory.get(conversationId, 10);
        memory.add(UserMessage.from("Where is order 100045?"));
        memory.add(AiMessage.from("Order 100045 is currently in transit."));

        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "http://localhost:" + port + "/assistant/memory/export?conversationId={conversationId}",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                },
                conversationId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("conversationId", conversationId);
        assertThat(response.getBody()).containsEntry("messageCount", 2);
        assertThat(response.getBody()).extractingByKey("messages")
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(Object.class))
                .hasSize(2);
    }

    @Test
    void memoryExportEndpointReturnsNotFoundForUnknownConversation() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/assistant/memory/export?conversationId=missing-conversation",
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void retrieveEndpointReturnsCanadaPolicyHits() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "http://localhost:" + port + "/assistant/retrieve?query={query}&region={region}",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                },
                "Can I return opened headphones in Canada?",
                "CA");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("region", "CA");
        assertThat(response.getBody()).containsEntry("mode", "hybrid");
        assertThat(response.getBody()).containsKey("requestId");
        assertThat(response.getBody()).extractingByKey("count").asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.INTEGER)
                .isGreaterThan(0);
        assertThat(response.getBody()).extractingByKey("documents")
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(Map.class))
                .anySatisfy(document -> {
                    assertThat(document).containsEntry("source", "ca/returns.md");
                    assertThat(document.get("metadata"))
                            .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.map(String.class, String.class))
                            .containsKey("retrievalMode");
                });
    }

    @Test
    void retrieveEndpointReturnsCatalogHitForSkuQuery() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "http://localhost:" + port + "/assistant/retrieve?query={query}&region={region}",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                },
                "Tell me about SKU HDPH-100.",
                "CA");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).extractingByKey("documents")
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(Map.class))
                .anySatisfy(document -> {
                    assertThat(document).containsEntry("source", "catalog/headphones.md");
                    assertThat(document.get("metadata"))
                            .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.map(String.class, String.class))
                            .containsKey("retrievalMode");
                });
    }

    @Test
    void retrieveEndpointReturnsNoHitsForUnrelatedQuestion() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "http://localhost:" + port + "/assistant/retrieve?query={query}",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                },
                "How do I book a hotel room?");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsKey("requestId");
        assertThat(response.getBody()).extractingByKey("documents")
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(Map.class))
                .noneSatisfy(document -> assertThat(document)
                        .extracting("source").asString()
                        .containsAnyOf("returns", "shipping", "headphones"));
    }

    @Test
    void prometheusEndpointExposesStageFiveRetrievalMetrics() {
        restTemplate.getForEntity(
                "http://localhost:" + port + "/assistant/retrieve?query={query}&region={region}",
                String.class,
                "Can I return opened headphones in Canada?",
                "CA");

        ResponseEntity<Map<String, Object>> documentsMetricResponse = restTemplate.exchange(
                "http://localhost:" + port + "/actuator/metrics/store.assistant.retrieval.documents",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });
        ResponseEntity<Map<String, Object>> requestsMetricResponse = restTemplate.exchange(
                "http://localhost:" + port + "/actuator/metrics/store.assistant.retrieval.requests",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });

        assertThat(documentsMetricResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(documentsMetricResponse.getBody()).containsEntry("name", "store.assistant.retrieval.documents");
        assertThat(requestsMetricResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(requestsMetricResponse.getBody()).containsEntry("name", "store.assistant.retrieval.requests");
    }

    @Test
    void orderEndpointReturnsSeededOrder() {
        ResponseEntity<OrderStatusView> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/store/orders/100045",
                OrderStatusView.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().orderId()).isEqualTo(100045L);
        assertThat(response.getBody().status()).isEqualTo(OrderStatus.IN_TRANSIT);
    }

    @Test
    void inventoryEndpointReturnsSeededStock() {
        ResponseEntity<StockView> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/store/inventory/HDPH-100?region=CA",
                StockView.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().sku()).isEqualTo("HDPH-100");
        assertThat(response.getBody().productName()).isEqualTo("True North QuietComfort");
        assertThat(response.getBody().availableQuantity()).isEqualTo(18);
        assertThat(response.getBody().inStock()).isTrue();
    }

    @Test
    void priceEndpointReturnsSeededPrice() {
        ResponseEntity<PriceQuoteView> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/store/prices/HDPH-100?region=CA",
                PriceQuoteView.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().sku()).isEqualTo("HDPH-100");
        assertThat(response.getBody().productName()).isEqualTo("True North QuietComfort");
        assertThat(response.getBody().currency()).isEqualTo("CAD");
        assertThat(response.getBody().price().toPlainString()).isEqualTo("269.99");
    }
}
