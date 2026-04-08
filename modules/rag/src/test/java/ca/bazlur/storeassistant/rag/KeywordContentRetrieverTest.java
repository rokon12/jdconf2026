package ca.bazlur.storeassistant.rag;

import static org.assertj.core.api.Assertions.assertThat;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.invocation.InvocationContext;
import dev.langchain4j.invocation.InvocationParameters;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class KeywordContentRetrieverTest {

    @Test
    void exactSkuQueriesPreferCatalogSegments() {
        RagProperties properties = new RagProperties();
        properties.setLexicalTopK(3);
        properties.setLexicalMinScore(0.1);

        KeywordContentRetriever retriever = new KeywordContentRetriever(List.of(
                segment(
                        "catalog_headphones_v1#segment-0",
                        "catalog/headphones.md",
                        "GLOBAL",
                        "SKU HDPH-100 True North QuietComfort is the primary demo headphone."),
                segment(
                        "shipping_policy_ca_v2#segment-0",
                        "ca/shipping.md",
                        "CA",
                        "Standard shipping in Canada usually arrives in 3 to 6 business days.")),
                properties);

        List<String> sources = retriever.retrieve(Query.from("Tell me about SKU HDPH-100."))
                .stream()
                .map(content -> String.valueOf(content.textSegment().metadata().toMap().get("source")))
                .toList();

        assertThat(sources).contains("catalog/headphones.md");
        assertThat(sources.getFirst()).isEqualTo("catalog/headphones.md");
    }

    @Test
    void regionFilterExcludesOtherRegionalPolicies() {
        RagProperties properties = new RagProperties();
        properties.setLexicalTopK(3);
        properties.setLexicalMinScore(0.1);

        KeywordContentRetriever retriever = new KeywordContentRetriever(List.of(
                segment(
                        "shipping_policy_ca_v2#segment-0",
                        "ca/shipping.md",
                        "CA",
                        "Standard shipping in Canada usually arrives in 3 to 6 business days."),
                segment(
                        "shipping_policy_uk_v2#segment-0",
                        "uk/shipping.md",
                        "UK",
                        "Express delivery is next business day for eligible postcodes.")),
                properties);

        List<String> sources = retriever.retrieve(queryWithRegion("When does express delivery arrive?", "UK"))
                .stream()
                .map(content -> String.valueOf(content.textSegment().metadata().toMap().get("source")))
                .toList();

        assertThat(sources).contains("uk/shipping.md");
        assertThat(sources).doesNotContain("ca/shipping.md");
    }

    private static TextSegment segment(String segmentId, String source, String region, String text) {
        return TextSegment.from(text, Metadata.from(Map.of(
                "segmentId", segmentId,
                "documentId", source.replace('/', '_'),
                "source", source,
                "region", region,
                "sourceType", "policy")));
    }

    private static Query queryWithRegion(String text, String region) {
        InvocationContext invocationContext = InvocationContext.builder()
                .interfaceName(RetrievalService.class.getName())
                .methodName("retrieve")
                .invocationParameters(InvocationParameters.from("region", region))
                .timestampNow()
                .build();

        return Query.from(text, dev.langchain4j.rag.query.Metadata.builder()
                .chatMessage(UserMessage.from(text))
                .invocationContext(invocationContext)
                .build());
    }
}
