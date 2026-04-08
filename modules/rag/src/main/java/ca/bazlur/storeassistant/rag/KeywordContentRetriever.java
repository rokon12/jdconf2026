package ca.bazlur.storeassistant.rag;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class KeywordContentRetriever implements ContentRetriever {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-z0-9-]+");
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "after", "about", "can", "does", "do", "for", "how",
            "i", "in", "is", "it", "me", "my", "of", "on", "tell", "the", "to", "what",
            "when", "where", "with");
    private static final double K1 = 1.2;
    private static final double B = 0.75;

    private final List<IndexedSegment> segments;
    private final Map<String, Integer> documentFrequency;
    private final double averageDocumentLength;
    private final int maxResults;
    private final double minScore;

    KeywordContentRetriever(Collection<TextSegment> segments, RagProperties properties) {
        List<IndexedSegment> indexedSegments = segments.stream()
                .map(IndexedSegment::from)
                .toList();
        this.segments = indexedSegments;
        this.documentFrequency = buildDocumentFrequency(indexedSegments);
        this.averageDocumentLength = indexedSegments.stream()
                .mapToInt(IndexedSegment::length)
                .average()
                .orElse(1.0);
        this.maxResults = properties.getLexicalTopK();
        this.minScore = properties.getLexicalMinScore();
    }

    @Override
    public List<Content> retrieve(Query query) {
        List<String> queryTerms = tokenize(query.text());
        if (queryTerms.isEmpty()) {
            return List.of();
        }

        return segments.stream()
                .filter(segment -> RagQueryFilters.matchesRegion(segment.segment(), query))
                .map(segment -> score(segment, query.text(), queryTerms))
                .filter(result -> result.score() >= minScore)
                .sorted(Comparator.comparingDouble(KeywordResult::score).reversed())
                .limit(maxResults)
                .map(KeywordResult::toContent)
                .toList();
    }

    private KeywordResult score(IndexedSegment segment, String queryText, List<String> queryTerms) {
        double bm25 = 0.0;
        int matchedTerms = 0;
        for (String term : queryTerms) {
            int termFrequency = segment.termFrequency().getOrDefault(term, 0);
            if (termFrequency == 0) {
                continue;
            }

            matchedTerms++;
            int docFrequency = documentFrequency.getOrDefault(term, 0);
            double idf = Math.log1p((segments.size() - docFrequency + 0.5) / (docFrequency + 0.5));
            double lengthNormalization = 1.0 - B + B * (segment.length() / averageDocumentLength);
            bm25 += idf * (termFrequency * (K1 + 1.0)) / (termFrequency + (K1 * lengthNormalization));
        }

        double coverage = matchedTerms == 0 ? 0.0 : matchedTerms / (double) queryTerms.size();
        double boostedScore = bm25 * coverage + exactMatchBoost(segment.normalizedText(), queryText, queryTerms);
        return new KeywordResult(segment.segment(), boostedScore);
    }

    private double exactMatchBoost(String normalizedSegmentText, String queryText, List<String> queryTerms) {
        String normalizedQueryText = queryText.toLowerCase(Locale.ROOT);
        double boost = normalizedSegmentText.contains(normalizedQueryText) ? 1.0 : 0.0;

        for (String term : queryTerms) {
            if (term.length() >= 5 && normalizedSegmentText.contains(term)) {
                boost += 0.15;
            }
            if ((term.contains("-") || term.chars().anyMatch(Character::isDigit)) && normalizedSegmentText.contains(term)) {
                boost += 0.35;
            }
        }
        return boost;
    }

    private Map<String, Integer> buildDocumentFrequency(List<IndexedSegment> indexedSegments) {
        Map<String, Integer> frequencies = new HashMap<>();
        for (IndexedSegment segment : indexedSegments) {
            Set<String> uniqueTerms = new HashSet<>(segment.termFrequency().keySet());
            for (String term : uniqueTerms) {
                frequencies.merge(term, 1, Integer::sum);
            }
        }
        return Map.copyOf(frequencies);
    }

    private static List<String> tokenize(String text) {
        var matcher = TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        List<String> tokens = new ArrayList<>();
        while (matcher.find()) {
            String token = matcher.group();
            if (token.length() <= 1 || STOP_WORDS.contains(token)) {
                continue;
            }
            tokens.add(token);
        }
        return tokens;
    }

    private record IndexedSegment(
            TextSegment segment,
            Map<String, Integer> termFrequency,
            int length,
            String normalizedText) {

        static IndexedSegment from(TextSegment segment) {
            List<String> terms = tokenize(segment.text());
            Map<String, Integer> termFrequency = new LinkedHashMap<>();
            for (String term : terms) {
                termFrequency.merge(term, 1, Integer::sum);
            }
            return new IndexedSegment(
                    segment,
                    Map.copyOf(termFrequency),
                    Math.max(terms.size(), 1),
                    segment.text().toLowerCase(Locale.ROOT));
        }
    }

    private record KeywordResult(TextSegment segment, double score) {

        Content toContent() {
            Map<ContentMetadata, Object> metadata = new EnumMap<>(ContentMetadata.class);
            metadata.put(ContentMetadata.SCORE, score);
            Object segmentId = segment.metadata().toMap().get("segmentId");
            if (segmentId != null) {
                metadata.put(ContentMetadata.EMBEDDING_ID, segmentId);
            }
            return Content.from(segment, metadata);
        }
    }
}
