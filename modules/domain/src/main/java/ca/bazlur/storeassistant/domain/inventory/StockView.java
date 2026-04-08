package ca.bazlur.storeassistant.domain.inventory;

public record StockView(
        String sku,
        String productName,
        String region,
        boolean inStock,
        int availableQuantity) {
}
