package ca.bazlur.storeassistant.eval;

import java.util.List;

record CaseEvaluationResult(
        String id,
        String type,
        String region,
        String message,
        boolean mustCite,
        List<String> expectedDocIds,
        List<String> retrievedDocIds,
        List<String> retrievedSources,
        double precisionAtK,
        double recallAtK,
        boolean supportedAnswer,
        long latencyMs,
        List<String> matchedContentPatterns,
        List<String> missingContentPatterns,
        List<String> violatedContentPatterns,
        boolean contentMatch) {
}
