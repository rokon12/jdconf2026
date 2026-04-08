package ca.bazlur.storeassistant.eval;

import java.nio.file.Path;

record EvaluationOptions(
        Path datasetPath,
        Path outputPath,
        String corpusPath,
        int topK,
        double minScore,
        double precisionThreshold,
        double supportedAnswerThreshold) {

    static EvaluationOptions defaults() {
        return new EvaluationOptions(
                Path.of("datasets/golden.jsonl"),
                Path.of("modules/eval/target/evaluation-report.json"),
                "policy-corpus",
                1,
                0.6,
                0.6,
                0.8);
    }

    EvaluationOptions withDatasetPath(Path datasetPath) {
        return new EvaluationOptions(
                datasetPath,
                outputPath,
                corpusPath,
                topK,
                minScore,
                precisionThreshold,
                supportedAnswerThreshold);
    }

    EvaluationOptions withOutputPath(Path outputPath) {
        return new EvaluationOptions(
                datasetPath,
                outputPath,
                corpusPath,
                topK,
                minScore,
                precisionThreshold,
                supportedAnswerThreshold);
    }

    EvaluationOptions withCorpusPath(String corpusPath) {
        return new EvaluationOptions(
                datasetPath,
                outputPath,
                corpusPath,
                topK,
                minScore,
                precisionThreshold,
                supportedAnswerThreshold);
    }

    EvaluationOptions withTopK(int topK) {
        return new EvaluationOptions(
                datasetPath,
                outputPath,
                corpusPath,
                topK,
                minScore,
                precisionThreshold,
                supportedAnswerThreshold);
    }

    EvaluationOptions withMinScore(double minScore) {
        return new EvaluationOptions(
                datasetPath,
                outputPath,
                corpusPath,
                topK,
                minScore,
                precisionThreshold,
                supportedAnswerThreshold);
    }

    EvaluationOptions withPrecisionThreshold(double precisionThreshold) {
        return new EvaluationOptions(
                datasetPath,
                outputPath,
                corpusPath,
                topK,
                minScore,
                precisionThreshold,
                supportedAnswerThreshold);
    }

    EvaluationOptions withSupportedAnswerThreshold(double supportedAnswerThreshold) {
        return new EvaluationOptions(
                datasetPath,
                outputPath,
                corpusPath,
                topK,
                minScore,
                precisionThreshold,
                supportedAnswerThreshold);
    }
}
