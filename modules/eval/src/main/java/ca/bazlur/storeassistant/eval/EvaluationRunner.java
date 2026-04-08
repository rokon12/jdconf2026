package ca.bazlur.storeassistant.eval;

import ca.bazlur.storeassistant.rag.LangChain4jRetrievalService;
import ca.bazlur.storeassistant.rag.RagProperties;
import ca.bazlur.storeassistant.rag.RetrievalService;
import ca.bazlur.storeassistant.rag.RetrievedDocument;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

public final class EvaluationRunner {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    private EvaluationRunner() {
    }

    public static void main(String[] args) throws IOException {
        EvaluationOptions options = parseArgs(args);
        EvaluationReport report = execute(options);

        System.out.printf(
                Locale.ROOT,
                """
                Evaluation completed:
                  cases             = %d
                  precision@%d      = %.3f (threshold: %.3f)
                  recall@%d         = %.3f
                  supported-answer  = %.3f (threshold: %.3f)
                  content-match     = %.3f
                  avg latency       = %d ms
                  p95 latency       = %d ms
                  passed            = %s
                  output            = %s
                """,
                report.totalCases(),
                report.topK(), report.averagePrecisionAtK(), report.precisionThreshold(),
                report.topK(), report.averageRecallAtK(),
                report.supportedAnswerRate(), report.supportedAnswerThreshold(),
                report.contentMatchRate(),
                report.averageLatencyMs(),
                report.p95LatencyMs(),
                report.passed(),
                report.outputPath());

        if (!report.passed()) {
            throw new IllegalStateException(String.format(
                    Locale.ROOT,
                    "Evaluation thresholds failed: precision@%d %.3f < %.3f or supported-answer-rate %.3f < %.3f",
                    report.topK(),
                    report.averagePrecisionAtK(),
                    report.precisionThreshold(),
                    report.supportedAnswerRate(),
                    report.supportedAnswerThreshold()));
        }
    }

    static EvaluationReport execute(EvaluationOptions options) throws IOException {
        Path datasetPath = resolvePath(options.datasetPath());
        Path outputPath = resolvePath(options.outputPath());

        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(EvalApplicationConfiguration.class)
                .web(WebApplicationType.NONE)
                .logStartupInfo(false)
                .properties(Map.of(
                        "features.rag", "true",
                        "features.hybrid", "true",
                        "store-assistant.rag.corpus-path", resolvePath(Path.of(options.corpusPath())).toString(),
                        "store-assistant.rag.hybrid-enabled", "true",
                        "store-assistant.rag.top-k", String.valueOf(options.topK()),
                        "store-assistant.rag.min-score", String.valueOf(options.minScore())))
                .run()) {
            LangChain4jRetrievalService retrievalService = context.getBean(LangChain4jRetrievalService.class);
            RagProperties ragProperties = context.getBean(RagProperties.class);

            List<EvalCase> evalCases = loadDataset(datasetPath);
            List<CaseEvaluationResult> caseResults = evalCases.stream()
                    .map(evalCase -> evaluateCase(evalCase, retrievalService, ragProperties.getTopK()))
                    .toList();

            EvaluationReport report = buildReport(options, datasetPath, outputPath, ragProperties.getTopK(), caseResults);
            writeReport(outputPath, report);
            return report;
        }
    }

    private static EvaluationOptions parseArgs(String[] args) {
        EvaluationOptions options = EvaluationOptions.defaults();

        for (String arg : args) {
            if (arg.startsWith("--dataset=")) {
                options = options.withDatasetPath(Path.of(arg.substring("--dataset=".length())));
            } else if (arg.startsWith("--output=")) {
                options = options.withOutputPath(Path.of(arg.substring("--output=".length())));
            } else if (arg.startsWith("--corpus=")) {
                options = options.withCorpusPath(arg.substring("--corpus=".length()));
            } else if (arg.startsWith("--top-k=")) {
                options = options.withTopK(Integer.parseInt(arg.substring("--top-k=".length())));
            } else if (arg.startsWith("--min-score=")) {
                options = options.withMinScore(Double.parseDouble(arg.substring("--min-score=".length())));
            } else if (arg.startsWith("--precision-threshold=")) {
                options = options.withPrecisionThreshold(Double.parseDouble(arg.substring("--precision-threshold=".length())));
            } else if (arg.startsWith("--supported-threshold=")) {
                options = options.withSupportedAnswerThreshold(Double.parseDouble(arg.substring("--supported-threshold=".length())));
            }
        }

        return options;
    }

    private static List<EvalCase> loadDataset(Path datasetPath) throws IOException {
        try (Stream<String> lines = Files.lines(datasetPath)) {
            return lines.map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .map(EvaluationRunner::parseCase)
                    .toList();
        }
    }

    private static EvalCase parseCase(String line) {
        try {
            return OBJECT_MAPPER.readValue(line, EvalCase.class);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Failed to parse eval case JSON: " + line, exception);
        }
    }

    private static CaseEvaluationResult evaluateCase(
            EvalCase evalCase,
            RetrievalService retrievalService,
            int topK) {
        long startNanos = System.nanoTime();
        List<RetrievedDocument> documents = retrievalService.retrieve(evalCase.message(), normalizeRegion(evalCase.region()));
        long latencyMs = (System.nanoTime() - startNanos) / 1_000_000;

        List<String> retrievedDocIds = documents.stream()
                .map(RetrievedDocument::id)
                .distinct()
                .limit(topK)
                .toList();
        List<String> retrievedSources = documents.stream()
                .map(RetrievedDocument::source)
                .distinct()
                .limit(topK)
                .toList();

        Set<String> expectedDocIds = new HashSet<>(evalCase.expectedDocIds());
        long matched = retrievedDocIds.stream()
                .filter(expectedDocIds::contains)
                .count();

        double precisionAtK = topK == 0 ? 1.0 : matched / (double) topK;
        double recallAtK = expectedDocIds.isEmpty() ? 1.0 : matched / (double) expectedDocIds.size();
        boolean supportedAnswer = !evalCase.mustCite() || matched > 0;

        String combinedText = documents.stream()
                .map(RetrievedDocument::text)
                .reduce("", (a, b) -> a + " " + b)
                .toLowerCase(Locale.ROOT);

        List<String> matchedPatterns = new ArrayList<>();
        List<String> missingPatterns = new ArrayList<>();
        for (String pattern : evalCase.answerMustInclude()) {
            if (combinedText.contains(pattern.toLowerCase(Locale.ROOT))) {
                matchedPatterns.add(pattern);
            } else {
                missingPatterns.add(pattern);
            }
        }

        List<String> violatedPatterns = new ArrayList<>();
        for (String pattern : evalCase.answerMustNotInclude()) {
            if (combinedText.contains(pattern.toLowerCase(Locale.ROOT))) {
                violatedPatterns.add(pattern);
            }
        }

        boolean contentMatch = missingPatterns.isEmpty() && violatedPatterns.isEmpty();

        return new CaseEvaluationResult(
                evalCase.id(),
                evalCase.type(),
                normalizeRegion(evalCase.region()),
                evalCase.message(),
                evalCase.mustCite(),
                evalCase.expectedDocIds(),
                retrievedDocIds,
                retrievedSources,
                precisionAtK,
                recallAtK,
                supportedAnswer,
                latencyMs,
                matchedPatterns,
                missingPatterns,
                violatedPatterns,
                contentMatch);
    }

    private static EvaluationReport buildReport(
            EvaluationOptions options,
            Path datasetPath,
            Path outputPath,
            int topK,
            List<CaseEvaluationResult> caseResults) {
        double averagePrecisionAtK = caseResults.stream()
                .mapToDouble(CaseEvaluationResult::precisionAtK)
                .average()
                .orElse(0.0);
        double averageRecallAtK = caseResults.stream()
                .mapToDouble(CaseEvaluationResult::recallAtK)
                .average()
                .orElse(0.0);

        long mustCiteCases = caseResults.stream()
                .filter(CaseEvaluationResult::mustCite)
                .count();
        long supportedCases = caseResults.stream()
                .filter(CaseEvaluationResult::mustCite)
                .filter(CaseEvaluationResult::supportedAnswer)
                .count();
        double supportedAnswerRate = mustCiteCases == 0 ? 1.0 : supportedCases / (double) mustCiteCases;

        long contentMatchCases = caseResults.stream()
                .filter(CaseEvaluationResult::contentMatch)
                .count();
        double contentMatchRate = caseResults.isEmpty() ? 1.0 : contentMatchCases / (double) caseResults.size();

        long averageLatencyMs = (long) caseResults.stream()
                .mapToLong(CaseEvaluationResult::latencyMs)
                .average()
                .orElse(0.0);
        long p95LatencyMs = computeP95Latency(caseResults);

        boolean passed = averagePrecisionAtK >= options.precisionThreshold()
                && supportedAnswerRate >= options.supportedAnswerThreshold();

        return new EvaluationReport(
                OffsetDateTime.now().toString(),
                datasetPath.toString(),
                outputPath.toString(),
                caseResults.size(),
                topK,
                options.precisionThreshold(),
                options.supportedAnswerThreshold(),
                averagePrecisionAtK,
                averageRecallAtK,
                supportedAnswerRate,
                contentMatchRate,
                averageLatencyMs,
                p95LatencyMs,
                passed,
                caseResults);
    }

    private static long computeP95Latency(List<CaseEvaluationResult> caseResults) {
        long[] latencies = caseResults.stream()
                .mapToLong(CaseEvaluationResult::latencyMs)
                .sorted()
                .toArray();
        if (latencies.length == 0) {
            return 0;
        }
        int index = (int) Math.ceil(0.95 * latencies.length) - 1;
        return latencies[Math.max(0, index)];
    }

    private static void writeReport(Path outputPath, EvaluationReport report) throws IOException {
        Files.createDirectories(outputPath.getParent());
        OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValue(outputPath.toFile(), report);
    }

    private static Path resolvePath(Path path) {
        if (path.isAbsolute() && Files.exists(path)) {
            return path;
        }
        if (Files.exists(path)) {
            return path.toAbsolutePath();
        }

        Path cursor = Path.of("").toAbsolutePath();
        while (cursor != null) {
            Path candidate = cursor.resolve(path);
            if (Files.exists(candidate)) {
                return candidate;
            }
            cursor = cursor.getParent();
        }

        return path.toAbsolutePath();
    }

    private static String normalizeRegion(String region) {
        return region == null ? null : region.trim().toUpperCase(Locale.ROOT);
    }
}
