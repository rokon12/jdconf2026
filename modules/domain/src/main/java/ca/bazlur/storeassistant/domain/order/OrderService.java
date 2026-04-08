package ca.bazlur.storeassistant.domain.order;

public interface OrderService {

    OrderStatusView getStatus(long orderId);

    OrderStatusView cancelOrder(long orderId);
}
