package ca.bazlur.storeassistant.rag;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import java.util.EnumMap;
import java.util.List;

final class AnnotatingContentRetriever implements ContentRetriever {

    private final ContentRetriever delegate;
    private final String channel;

    AnnotatingContentRetriever(ContentRetriever delegate, String channel) {
        this.delegate = delegate;
        this.channel = channel;
    }

    @Override
    public List<Content> retrieve(Query query) {
        List<Content> rankedResults = delegate.retrieve(query);
        return java.util.stream.IntStream.range(0, rankedResults.size())
                .mapToObj(index -> annotate(rankedResults.get(index), index + 1))
                .toList();
    }

    private Content annotate(Content content, int rank) {
        Metadata metadata = content.textSegment().metadata().copy();
        metadata.put("retrievalMode", channel);
        if ("dense".equals(channel)) {
            metadata.put("denseRank", rank);
        } else if ("lexical".equals(channel)) {
            metadata.put("lexicalRank", rank);
        }

        TextSegment segment = TextSegment.from(content.textSegment().text(), metadata);
        EnumMap<ContentMetadata, Object> contentMetadata = new EnumMap<>(ContentMetadata.class);
        contentMetadata.putAll(content.metadata());
        return Content.from(segment, contentMetadata);
    }
}
