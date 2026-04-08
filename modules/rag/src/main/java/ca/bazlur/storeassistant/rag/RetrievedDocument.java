package ca.bazlur.storeassistant.rag;

import java.util.Map;

public record RetrievedDocument(
        String id,
        String source,
        String text,
        double score,
        Map<String, String> metadata) {
}
