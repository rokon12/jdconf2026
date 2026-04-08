package ca.bazlur.storeassistant.rag;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class HybridContentRetriever implements ContentRetriever {

    private final ContentRetriever denseRetriever;
    private final ContentRetriever keywordRetriever;
    private final RagProperties properties;

    HybridContentRetriever(
            ContentRetriever denseRetriever,
            ContentRetriever keywordRetriever,
            RagProperties properties) {
        this.denseRetriever = denseRetriever;
        this.keywordRetriever = keywordRetriever;
        this.properties = properties;
    }

    @Override
    public List<Content> retrieve(Query query) {
        if (!properties.isHybridEnabled()) {
            return denseRetriever.retrieve(query);
        }

        List<List<Content>> rankedLists = List.of(
                denseRetriever.retrieve(query),
                keywordRetriever.retrieve(query));

        Map<String, FusedContent> fused = new LinkedHashMap<>();
        for (List<Content> rankedList : rankedLists) {
            for (int rank = 0; rank < rankedList.size(); rank++) {
                Content content = rankedList.get(rank);
                String key = contentKey(content);
                double contribution = 1.0 / (properties.getRrfK() + rank + 1.0);
                fused.compute(key, (ignored, existing) -> {
                    if (existing == null) {
                        return FusedContent.from(content, contribution);
                    }
                    return existing.add(content, contribution);
                });
            }
        }

        List<FusedContent> ordered = new ArrayList<>(fused.values());
        ordered.sort(Comparator.comparingDouble(FusedContent::score).reversed());
        return ordered.stream()
                .limit(properties.getTopK())
                .map(FusedContent::toContent)
                .toList();
    }

    private String contentKey(Content content) {
        Object embeddingId = content.metadata().get(ContentMetadata.EMBEDDING_ID);
        if (embeddingId != null) {
            return String.valueOf(embeddingId);
        }

        Object segmentId = content.textSegment().metadata().toMap().get("segmentId");
        if (segmentId != null) {
            return String.valueOf(segmentId);
        }

        return content.textSegment().text();
    }

    private record FusedContent(Content content, double score, Integer denseRank, Integer lexicalRank) {

        static FusedContent from(Content content, double contribution) {
            return new FusedContent(
                    content,
                    contribution,
                    integerMetadata(content, "denseRank"),
                    integerMetadata(content, "lexicalRank"));
        }

        FusedContent add(Content candidate, double contribution) {
            return new FusedContent(
                    content,
                    score + contribution,
                    firstNonNull(denseRank, integerMetadata(candidate, "denseRank")),
                    firstNonNull(lexicalRank, integerMetadata(candidate, "lexicalRank")));
        }

        Content toContent() {
            Metadata segmentMetadata = content.textSegment().metadata().copy();
            if (denseRank != null) {
                segmentMetadata.put("denseRank", denseRank);
            }
            if (lexicalRank != null) {
                segmentMetadata.put("lexicalRank", lexicalRank);
            }
            segmentMetadata.put("retrievalMode", retrievalMode());

            TextSegment segment = TextSegment.from(content.textSegment().text(), segmentMetadata);
            Map<ContentMetadata, Object> metadata = new EnumMap<>(ContentMetadata.class);
            metadata.putAll(content.metadata());
            metadata.put(ContentMetadata.SCORE, score);

            Object segmentId = content.textSegment().metadata().toMap().get("segmentId");
            if (segmentId != null) {
                metadata.putIfAbsent(ContentMetadata.EMBEDDING_ID, segmentId);
            }
            return Content.from(segment, metadata);
        }

        private String retrievalMode() {
            if (denseRank != null && lexicalRank != null) {
                return "dense+lexical";
            }
            if (denseRank != null) {
                return "dense";
            }
            return "lexical";
        }

        private static Integer integerMetadata(Content content, String key) {
            Object value = content.textSegment().metadata().toMap().get(key);
            if (value instanceof Number number) {
                return number.intValue();
            }
            return null;
        }

        private static Integer firstNonNull(Integer current, Integer candidate) {
            return current != null ? current : candidate;
        }
    }
}
