package ca.bazlur.storeassistant.tools;

import ca.bazlur.storeassistant.domain.order.OrderService;
import ca.bazlur.storeassistant.domain.order.OrderStatusView;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class StoreWriteTools {

    private static final Logger log = LoggerFactory.getLogger(StoreWriteTools.class);

    private final OrderService orderService;

    public StoreWriteTools(OrderService orderService) {
        this.orderService = orderService;
    }

    @Tool(name = "cancelOrder", value = """
            Cancel an existing customer order by order ID.
            Only use this tool when the customer has explicitly confirmed
            they want to cancel. Never call this tool speculatively.
            """)
    public OrderStatusView cancelOrder(
            @P("Numeric order ID to cancel, for example 100045") long orderId) {
        log.info("tool.invoke name=cancelOrder orderId={}", orderId);
        OrderStatusView result = orderService.cancelOrder(orderId);
        log.info("tool.result name=cancelOrder orderId={} status={}", orderId, result.status());
        return result;
    }
}
