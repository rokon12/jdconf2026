package ca.bazlur.storeassistant.rag;

import ca.bazlur.storeassistant.observability.StoreAssistantObservability;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.invocation.InvocationContext;
import dev.langchain4j.invocation.InvocationParameters;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Metadata;
import dev.langchain4j.rag.query.Query;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import io.micrometer.observation.annotation.Observed;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
public class LangChain4jRetrievalService implements RetrievalService {

    private final ContentRetriever defaultRetriever;
    private final StoreAssistantObservability observability;

    public LangChain4jRetrievalService(
            ContentRetriever defaultRetriever,
            StoreAssistantObservability observability) {
        this.defaultRetriever = defaultRetriever;
        this.observability = observability;
    }

    @Override
    @Observed(name = "store.assistant.retrieval.latency", contextualName = "assistant retrieval")
    public List<RetrievedDocument> retrieve(String query, String region) {
        try {
            List<RetrievedDocument> documents = defaultRetriever.retrieve(buildQuery(query, region)).stream()
                    .map(this::toRetrievedDocument)
                    .toList();
            observability.retrievalCompleted(
                    query,
                    region,
                    documents.size(),
                    documents.stream()
                            .map(RetrievedDocument::source)
                            .distinct()
                            .limit(5)
                            .toList());
            return documents;
        } catch (RuntimeException exception) {
            observability.retrievalFailed(query, region, exception);
            throw exception;
        }
    }

    private RetrievedDocument toRetrievedDocument(Content content) {
        TextSegment textSegment = content.textSegment();
        Map<String, String> metadata = new LinkedHashMap<>();
        textSegment.metadata().toMap().forEach((key, value) -> metadata.put(key, String.valueOf(value)));

        Object embeddingId = content.metadata().get(ContentMetadata.EMBEDDING_ID);
        Object score = content.metadata().get(ContentMetadata.SCORE);

        String source = metadata.getOrDefault("source", "unknown");
        String documentId = metadata.getOrDefault("documentId", source);
        return new RetrievedDocument(
                documentId,
                source,
                textSegment.text(),
                score instanceof Number number ? number.doubleValue() : 0.0,
                Map.copyOf(metadata));
    }

    private Query buildQuery(String query, String region) {
        if (region == null || region.isBlank()) {
            return Query.from(query);
        }

        InvocationContext invocationContext = InvocationContext.builder()
                .interfaceName(RetrievalService.class.getName())
                .methodName("retrieve")
                .invocationParameters(InvocationParameters.from("region", region))
                .timestampNow()
                .build();

        return Query.from(query, Metadata.builder()
                .chatMessage(UserMessage.from(query))
                .invocationContext(invocationContext)
                .build());
    }
}
