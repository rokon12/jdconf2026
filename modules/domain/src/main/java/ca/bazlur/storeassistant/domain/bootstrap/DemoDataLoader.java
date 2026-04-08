package ca.bazlur.storeassistant.domain.bootstrap;

import ca.bazlur.storeassistant.domain.bootstrap.StoreSeedData.InventorySeed;
import ca.bazlur.storeassistant.domain.bootstrap.StoreSeedData.OrderSeed;
import ca.bazlur.storeassistant.domain.bootstrap.StoreSeedData.PriceSeed;
import ca.bazlur.storeassistant.domain.bootstrap.StoreSeedData.ProductSeed;
import ca.bazlur.storeassistant.domain.catalog.ProductEntity;
import ca.bazlur.storeassistant.domain.catalog.ProductRepository;
import ca.bazlur.storeassistant.domain.inventory.InventoryEntity;
import ca.bazlur.storeassistant.domain.inventory.InventoryRepository;
import ca.bazlur.storeassistant.domain.order.OrderEntity;
import ca.bazlur.storeassistant.domain.order.OrderRepository;
import ca.bazlur.storeassistant.domain.pricing.PriceEntity;
import ca.bazlur.storeassistant.domain.pricing.PriceRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.springframework.core.io.Resource;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

@Configuration
public class DemoDataLoader {

    @Bean
    ApplicationRunner loadDemoData(
            ObjectMapper objectMapper,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            PriceRepository priceRepository,
            OrderRepository orderRepository) {
        return args -> {
            if (productRepository.count() > 0) {
                return;
            }

            StoreSeedData seedData = readSeedData(objectMapper, new ClassPathResource("demo-data/store-seed-data.json"));

            productRepository.saveAll(seedData.products().stream()
                    .map(this::toProductEntity)
                    .toList());

            inventoryRepository.saveAll(seedData.inventory().stream()
                    .map(this::toInventoryEntity)
                    .toList());

            priceRepository.saveAll(seedData.prices().stream()
                    .map(this::toPriceEntity)
                    .toList());

            orderRepository.saveAll(seedData.orders().stream()
                    .map(this::toOrderEntity)
                    .toList());
        };
    }

    private StoreSeedData readSeedData(ObjectMapper objectMapper, Resource resource) {
        try {
            return objectMapper.readValue(resource.getInputStream(), StoreSeedData.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to load demo seed data from " + resource.getDescription(), exception);
        }
    }

    private ProductEntity toProductEntity(ProductSeed product) {
        return new ProductEntity(
                product.sku(),
                product.name(),
                product.category(),
                product.description());
    }

    private InventoryEntity toInventoryEntity(InventorySeed inventory) {
        return new InventoryEntity(
                inventory.sku(),
                inventory.region(),
                inventory.availableQuantity());
    }

    private PriceEntity toPriceEntity(PriceSeed price) {
        return new PriceEntity(
                price.sku(),
                price.region(),
                price.amount(),
                price.currency());
    }

    private OrderEntity toOrderEntity(OrderSeed order) {
        return new OrderEntity(
                order.id(),
                order.sku(),
                order.quantity(),
                order.region(),
                order.status(),
                order.summary());
    }
}
