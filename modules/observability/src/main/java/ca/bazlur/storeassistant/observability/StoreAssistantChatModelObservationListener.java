package ca.bazlur.storeassistant.observability;

import dev.langchain4j.model.ModelProvider;
import dev.langchain4j.model.chat.listener.ChatModelErrorContext;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.listener.ChatModelRequestContext;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import dev.langchain4j.model.output.TokenUsage;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;

class StoreAssistantChatModelObservationListener implements ChatModelListener {

    private static final Logger log = LoggerFactory.getLogger(StoreAssistantChatModelObservationListener.class);
    private static final String OBSERVATION_KEY = StoreAssistantChatModelObservationListener.class.getName() + ".observation";

    private final ObservationRegistry observationRegistry;
    private final MeterRegistry meterRegistry;

    StoreAssistantChatModelObservationListener(
            ObservationRegistry observationRegistry,
            MeterRegistry meterRegistry) {
        this.observationRegistry = observationRegistry;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public void onRequest(ChatModelRequestContext context) {
        String provider = normalizeProvider(context.modelProvider());
        String model = normalizeModel(context.chatRequest().modelName());
        String requestId = RequestCorrelation.currentRequestId();

        Observation observation = Observation.createNotStarted("store.assistant.inference.latency", observationRegistry)
                .contextualName("assistant inference")
                .lowCardinalityKeyValue("provider", provider)
                .lowCardinalityKeyValue("model", model)
                .start();

        context.attributes().put(OBSERVATION_KEY, observation);

        log.info("inference.request requestId={} provider={} model={} messageCount={}",
                requestId,
                provider,
                model,
                context.chatRequest().messages() == null ? 0 : context.chatRequest().messages().size());
    }

    @Override
    public void onResponse(ChatModelResponseContext context) {
        Observation observation = observationFrom(context.attributes(), context.modelProvider(), context.chatRequest().modelName());
        String provider = normalizeProvider(context.modelProvider());
        String model = normalizeModel(firstNonBlank(
                context.chatResponse().modelName(),
                context.chatResponse().metadata() != null ? context.chatResponse().metadata().modelName() : null,
                context.chatRequest().modelName()));
        String requestId = RequestCorrelation.currentRequestId();
        TokenUsage tokenUsage = context.chatResponse().tokenUsage();

        try (Observation.Scope ignored = observation.openScope()) {
            observation.lowCardinalityKeyValue("provider", provider);
            observation.lowCardinalityKeyValue("model", model);
            observation.lowCardinalityKeyValue("outcome", "success");
            recordTokenUsage(provider, model, tokenUsage);

            log.info("inference.complete requestId={} provider={} model={} inputTokens={} outputTokens={} totalTokens={}",
                    requestId,
                    provider,
                    model,
                    countOf(tokenUsage == null ? null : tokenUsage.inputTokenCount()),
                    countOf(tokenUsage == null ? null : tokenUsage.outputTokenCount()),
                    countOf(tokenUsage == null ? null : tokenUsage.totalTokenCount()));
        } finally {
            observation.stop();
        }
    }

    @Override
    public void onError(ChatModelErrorContext context) {
        Observation observation = observationFrom(context.attributes(), context.modelProvider(), context.chatRequest().modelName());
        String provider = normalizeProvider(context.modelProvider());
        String model = normalizeModel(context.chatRequest().modelName());
        String requestId = RequestCorrelation.currentRequestId();

        try (Observation.Scope ignored = observation.openScope()) {
            observation.lowCardinalityKeyValue("provider", provider);
            observation.lowCardinalityKeyValue("model", model);
            observation.lowCardinalityKeyValue("outcome", "error");
            observation.error(context.error());

            Counter.builder("store.assistant.inference.errors")
                    .tag("provider", provider)
                    .tag("model", model)
                    .register(meterRegistry)
                    .increment();

            log.warn("inference.error requestId={} provider={} model={}",
                    requestId,
                    provider,
                    model,
                    context.error());
        } finally {
            observation.stop();
        }
    }

    private Observation observationFrom(
            java.util.Map<Object, Object> attributes,
            ModelProvider modelProvider,
            String requestedModel) {
        Object observation = attributes.get(OBSERVATION_KEY);
        if (observation instanceof Observation existingObservation) {
            return existingObservation;
        }

        return Observation.createNotStarted("store.assistant.inference.latency", observationRegistry)
                .contextualName("assistant inference")
                .lowCardinalityKeyValue("provider", normalizeProvider(modelProvider))
                .lowCardinalityKeyValue("model", normalizeModel(requestedModel))
                .start();
    }

    private void recordTokenUsage(String provider, String model, TokenUsage tokenUsage) {
        if (tokenUsage == null) {
            return;
        }

        recordTokens(provider, model, "input", tokenUsage.inputTokenCount());
        recordTokens(provider, model, "output", tokenUsage.outputTokenCount());
        recordTokens(provider, model, "total", tokenUsage.totalTokenCount());
    }

    private void recordTokens(String provider, String model, String type, Integer count) {
        if (count == null) {
            return;
        }

        DistributionSummary.builder("store.assistant.tokens")
                .baseUnit("tokens")
                .tag("provider", provider)
                .tag("model", model)
                .tag("type", type)
                .register(meterRegistry)
                .record(count);
    }

    private String normalizeProvider(ModelProvider modelProvider) {
        return modelProvider == null ? "unknown" : modelProvider.name().toLowerCase();
    }

    private String normalizeModel(String model) {
        return StringUtils.hasText(model) ? model : "unknown";
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private int countOf(Integer value) {
        return value == null ? 0 : value;
    }
}
