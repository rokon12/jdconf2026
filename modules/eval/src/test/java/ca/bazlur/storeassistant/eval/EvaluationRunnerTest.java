package ca.bazlur.storeassistant.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class EvaluationRunnerTest {

    @Test
    void defaultDatasetMeetsStageFiveThresholds() throws Exception {
        Path outputPath = Path.of("modules/eval/target/test-evaluation-report.json");

        EvaluationReport report = EvaluationRunner.execute(
                EvaluationOptions.defaults().withOutputPath(outputPath));

        assertThat(report.passed()).isTrue();
        assertThat(report.averagePrecisionAtK()).isGreaterThanOrEqualTo(report.precisionThreshold());
        assertThat(report.supportedAnswerRate()).isGreaterThanOrEqualTo(report.supportedAnswerThreshold());
        assertThat(report.contentMatchRate()).isGreaterThan(0.0);
        assertThat(report.averageLatencyMs()).isGreaterThanOrEqualTo(0);
        assertThat(report.p95LatencyMs()).isGreaterThanOrEqualTo(0);
        assertThat(Files.exists(outputPath)).isTrue();

        assertThat(report.cases()).allSatisfy(result -> {
            assertThat(result.latencyMs()).isGreaterThanOrEqualTo(0);
            assertThat(result.matchedContentPatterns()).isNotNull();
            assertThat(result.missingContentPatterns()).isNotNull();
            assertThat(result.violatedContentPatterns()).isEmpty();
        });
    }
}
