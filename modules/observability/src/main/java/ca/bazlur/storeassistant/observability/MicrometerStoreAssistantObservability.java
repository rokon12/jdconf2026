package ca.bazlur.storeassistant.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;

class MicrometerStoreAssistantObservability implements StoreAssistantObservability {

    private static final Logger log = LoggerFactory.getLogger(MicrometerStoreAssistantObservability.class);

    private final MeterRegistry meterRegistry;
    private final ObservationRegistry observationRegistry;
    private final Map<String, ToolExecutionContext> toolExecutions = new ConcurrentHashMap<>();
    private volatile boolean verbose;

    MicrometerStoreAssistantObservability(MeterRegistry meterRegistry, ObservationRegistry observationRegistry, boolean verbose) {
        this.meterRegistry = meterRegistry;
        this.observationRegistry = observationRegistry;
        this.verbose = verbose;
    }

    @Override
    public void setVerbose(boolean verbose) {
        this.verbose = verbose;
    }

    @Override
    public String currentRequestId() {
        return RequestCorrelation.currentRequestId();
    }

    @Override
    public void retrievalCompleted(String query, String region, int count, List<String> sources) {
        recordRetrievalOutcome(region, count);
        if (verbose) {
            log.info("retrieval.complete requestId={} region={} count={} sources={} queryLength={}",
                    currentRequestId(),
                    region,
                    count,
                    sources,
                    lengthOf(query));
        }
    }

    @Override
    public void retrievalFailed(String query, String region, RuntimeException exception) {
        meterRegistry.counter(
                "store.assistant.retrieval.requests",
                "region", normalizeRegion(region),
                "outcome", "error").increment();
        if (verbose) {
            log.warn("retrieval.error requestId={} region={} queryLength={}",
                    currentRequestId(),
                    region,
                    lengthOf(query),
                    exception);
        }
    }

    @Override
    public void toolExecutionStarted(String toolCallId, String toolName, String arguments) {
        String key = StringUtils.hasText(toolCallId) ? toolCallId : "anon-" + System.nanoTime();
        Observation observation = Observation.createNotStarted(
                        "store.assistant.tool." + normalizeToolName(toolName),
                        observationRegistry)
                .contextualName("tool " + normalizeToolName(toolName))
                .lowCardinalityKeyValue("tool", normalizeToolName(toolName))
                .start();
        toolExecutions.put(key, new ToolExecutionContext(currentRequestId(), System.nanoTime(), observation));
        if (verbose) {
            log.info("tool.start requestId={} toolCallId={} toolName={} argumentLength={}",
                    currentRequestId(),
                    toolCallId,
                    toolName,
                    lengthOf(arguments));
        }
    }

    @Override
    public void toolExecutionCompleted(String toolCallId, String toolName, String arguments, String result, boolean failed) {
        String key = StringUtils.hasText(toolCallId) ? toolCallId : null;
        ToolExecutionContext context = key != null ? toolExecutions.remove(key) : null;
        if (context == null) {
            // try anonymous keys
            context = toolExecutions.values().stream().findFirst().orElse(null);
            if (context != null) {
                toolExecutions.values().remove(context);
            }
        }
        String requestId = context != null ? context.requestId() : currentRequestId();
        if (context != null && context.observation() != null) {
            if (failed) {
                context.observation().error(new RuntimeException("Tool execution failed: " + toolName));
            }
            context.observation().stop();
        }
        Counter.builder("store.assistant.tool.calls")
                .tag("tool", normalizeToolName(toolName))
                .tag("outcome", failed ? "error" : "success")
                .register(meterRegistry)
                .increment();
        if (context != null) {
            Timer.builder("store.assistant.tool.latency")
                    .tag("tool", normalizeToolName(toolName))
                    .tag("outcome", failed ? "error" : "success")
                    .register(meterRegistry)
                    .record(System.nanoTime() - context.startNanos(), TimeUnit.NANOSECONDS);
        }
        if (verbose) {
            log.info("tool.complete requestId={} toolCallId={} toolName={} failed={} argumentLength={} resultLength={}",
                    requestId,
                    toolCallId,
                    toolName,
                    failed,
                    lengthOf(arguments),
                    lengthOf(result));
        }
    }

    private String normalizeRegion(String region) {
        return StringUtils.hasText(region) ? region : "unknown";
    }

    private String normalizeToolName(String toolName) {
        return StringUtils.hasText(toolName) ? toolName : "unknown";
    }

    private void recordRetrievalOutcome(String region, int count) {
        DistributionSummary.builder("store.assistant.retrieval.documents")
                .baseUnit("documents")
                .tag("region", normalizeRegion(region))
                .register(meterRegistry)
                .record(count);

        meterRegistry.counter(
                "store.assistant.retrieval.requests",
                "region", normalizeRegion(region),
                "outcome", count > 0 ? "hit" : "miss").increment();
    }

    private int lengthOf(String value) {
        return value == null ? 0 : value.length();
    }

    private record ToolExecutionContext(String requestId, long startNanos, Observation observation) {
    }
}
