package ca.bazlur.storeassistant.observability;

import dev.langchain4j.model.chat.listener.ChatModelListener;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.aop.ObservedAspect;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
public class ObservabilityModuleConfiguration {

    @Bean
    FilterRegistrationBean<RequestCorrelationFilter> requestCorrelationFilter() {
        FilterRegistrationBean<RequestCorrelationFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new RequestCorrelationFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Bean
    StoreAssistantObservability micrometerStoreAssistantObservability(
            MeterRegistry meterRegistry,
            ObservationRegistry observationRegistry,
            @Value("${features.observability:false}") boolean verbose) {
        return new MicrometerStoreAssistantObservability(meterRegistry, observationRegistry, verbose);
    }

    @Bean
    ChatModelListener storeAssistantChatModelObservationListener(
            ObservationRegistry observationRegistry,
            MeterRegistry meterRegistry) {
        return new StoreAssistantChatModelObservationListener(observationRegistry, meterRegistry);
    }

    @Bean
    ObservedAspect observedAspect(ObservationRegistry observationRegistry) {
        return new ObservedAspect(observationRegistry);
    }
}
