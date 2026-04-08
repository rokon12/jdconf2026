package ca.bazlur.storeassistant.domain.catalog;

public record ProductView(
        String sku,
        String name,
        String category,
        String description) {
}
