package ca.bazlur.storeassistant.domain.order;

import org.springframework.stereotype.Service;

@Service
public class RepositoryBackedOrderService implements OrderService {

    private final OrderRepository orderRepository;

    public RepositoryBackedOrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public OrderStatusView getStatus(long orderId) {
        return toView(findOrder(orderId));
    }

    @Override
    public OrderStatusView cancelOrder(long orderId) {
        OrderEntity order = findOrder(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return toView(order);
        }
        if (order.getStatus() == OrderStatus.DELIVERED) {
            throw new IllegalStateException("Order " + orderId + " has already been delivered and cannot be cancelled");
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setSummary("Cancelled by customer request");
        orderRepository.save(order);
        return toView(order);
    }

    private OrderEntity findOrder(long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order " + orderId + " was not found"));
    }

    private OrderStatusView toView(OrderEntity order) {
        return new OrderStatusView(
                order.getId(),
                order.getSku(),
                order.getQuantity(),
                order.getRegion(),
                order.getStatus(),
                order.getSummary());
    }
}
