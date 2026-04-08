package ca.bazlur.storeassistant.domain.bootstrap;

import ca.bazlur.storeassistant.domain.order.OrderStatus;
import java.math.BigDecimal;
import java.util.List;

public record StoreSeedData(
        List<ProductSeed> products,
        List<InventorySeed> inventory,
        List<PriceSeed> prices,
        List<OrderSeed> orders) {

    public record ProductSeed(
            String sku,
            String name,
            String category,
            String description) {
    }

    public record InventorySeed(
            String sku,
            String region,
            int availableQuantity) {
    }

    public record PriceSeed(
            String sku,
            String region,
            BigDecimal amount,
            String currency) {
    }

    public record OrderSeed(
            long id,
            String sku,
            int quantity,
            String region,
            OrderStatus status,
            String summary) {
    }
}
