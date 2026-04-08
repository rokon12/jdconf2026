package ca.bazlur.storeassistant.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bazlur.storeassistant.domain.catalog.ProductCatalogService;
import ca.bazlur.storeassistant.domain.inventory.InventoryService;
import ca.bazlur.storeassistant.domain.inventory.StockView;
import ca.bazlur.storeassistant.domain.order.OrderService;
import ca.bazlur.storeassistant.domain.order.OrderStatus;
import ca.bazlur.storeassistant.domain.order.OrderStatusView;
import ca.bazlur.storeassistant.domain.pricing.PriceQuoteView;
import ca.bazlur.storeassistant.domain.pricing.PricingService;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StoreReadToolsTest {

    @Mock
    private ProductCatalogService productCatalogService;

    @Mock
    private OrderService orderService;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private PricingService pricingService;

    @Test
    void orderStatusToolDelegatesToDomainService() {
        StoreReadTools tools = new StoreReadTools(productCatalogService, orderService, inventoryService, pricingService);
        OrderStatusView expected = new OrderStatusView(
                100045L,
                "HDPH-100",
                1,
                "CA",
                OrderStatus.IN_TRANSIT,
                "Order is moving through the Toronto carrier network.");
        when(orderService.getStatus(100045L)).thenReturn(expected);

        OrderStatusView actual = tools.getOrderStatus(100045L);

        assertThat(actual).isEqualTo(expected);
        verify(orderService).getStatus(100045L);
    }

    @Test
    void inventoryToolNormalizesRegionBeforeDelegating() {
        StoreReadTools tools = new StoreReadTools(productCatalogService, orderService, inventoryService, pricingService);
        StockView expected = new StockView("HDPH-100", "True North QuietComfort", "CA", true, 18);
        when(inventoryService.getStock("HDPH-100", "CA")).thenReturn(expected);

        StockView actual = tools.getInventory("HDPH-100", "ca");

        assertThat(actual).isEqualTo(expected);
        verify(inventoryService).getStock("HDPH-100", "CA");
    }

    @Test
    void priceToolDefaultsBlankRegionToUk() {
        StoreReadTools tools = new StoreReadTools(productCatalogService, orderService, inventoryService, pricingService);
        PriceQuoteView expected = new PriceQuoteView(
                "HDPH-100",
                "True North QuietComfort",
                "UK",
                new BigDecimal("199.99"),
                "GBP");
        when(pricingService.getCurrentPrice("HDPH-100", "UK")).thenReturn(expected);

        PriceQuoteView actual = tools.getPrice("HDPH-100", " ");

        assertThat(actual).isEqualTo(expected);
        verify(pricingService).getCurrentPrice("HDPH-100", "UK");
    }
}
