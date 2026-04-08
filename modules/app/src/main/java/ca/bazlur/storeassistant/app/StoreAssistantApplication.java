package ca.bazlur.storeassistant.app;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "ca.bazlur.storeassistant")
@ConfigurationPropertiesScan(basePackages = "ca.bazlur.storeassistant")
@EntityScan(basePackages = "ca.bazlur.storeassistant.domain")
@EnableJpaRepositories(basePackages = "ca.bazlur.storeassistant.domain")
public class StoreAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(StoreAssistantApplication.class, args);
    }
}
