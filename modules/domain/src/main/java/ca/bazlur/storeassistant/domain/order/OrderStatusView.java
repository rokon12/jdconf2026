package ca.bazlur.storeassistant.domain.order;

public record OrderStatusView(
        long orderId,
        String sku,
        int quantity,
        String region,
        OrderStatus status,
        String summary) {
}
