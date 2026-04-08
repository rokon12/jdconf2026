package ca.bazlur.storeassistant.rag;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RagFallbackConfiguration {

    @Bean
    @ConditionalOnMissingBean(RetrievalService.class)
    RetrievalService noopRetrievalService() {
        return new NoopRetrievalService();
    }
}
