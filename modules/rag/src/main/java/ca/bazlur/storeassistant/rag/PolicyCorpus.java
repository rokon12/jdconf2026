package ca.bazlur.storeassistant.rag;

import dev.langchain4j.data.segment.TextSegment;
import java.nio.file.Path;
import java.util.List;

record PolicyCorpus(
        Path root,
        int documentCount,
        List<TextSegment> segments,
        List<String> segmentIds) {
}
