package ca.bazlur.storeassistant.rag;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.store.embedding.filter.Filter;
import dev.langchain4j.store.embedding.filter.MetadataFilterBuilder;
import dev.langchain4j.store.embedding.filter.logical.Or;

final class RagQueryFilters {

    private RagQueryFilters() {
    }

    static Filter regionFilter(Query query) {
        String region = region(query);
        if (region == null) {
            return null;
        }

        return new Or(
                MetadataFilterBuilder.metadataKey("region").isEqualTo(region),
                MetadataFilterBuilder.metadataKey("region").isEqualTo("GLOBAL"));
    }

    static String region(Query query) {
        if (query.metadata() == null || query.metadata().invocationContext() == null) {
            return null;
        }

        String region = query.metadata().invocationContext().invocationParameters().get("region");
        if (region == null || region.isBlank()) {
            return null;
        }
        return region;
    }

    static boolean matchesRegion(TextSegment segment, Query query) {
        String requestedRegion = region(query);
        if (requestedRegion == null) {
            return true;
        }

        String segmentRegion = String.valueOf(segment.metadata().toMap().getOrDefault("region", "GLOBAL"));
        return requestedRegion.equalsIgnoreCase(segmentRegion) || "GLOBAL".equalsIgnoreCase(segmentRegion);
    }
}
