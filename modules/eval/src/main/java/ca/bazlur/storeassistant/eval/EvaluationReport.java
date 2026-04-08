package ca.bazlur.storeassistant.eval;

import java.util.List;

record EvaluationReport(
        String generatedAt,
        String datasetPath,
        String outputPath,
        int totalCases,
        int topK,
        double precisionThreshold,
        double supportedAnswerThreshold,
        double averagePrecisionAtK,
        double averageRecallAtK,
        double supportedAnswerRate,
        double contentMatchRate,
        long averageLatencyMs,
        long p95LatencyMs,
        boolean passed,
        List<CaseEvaluationResult> cases) {
}
