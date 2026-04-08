package ca.bazlur.storeassistant.app.store;

import ca.bazlur.storeassistant.domain.catalog.ProductCatalogService;
import ca.bazlur.storeassistant.domain.catalog.ProductView;
import ca.bazlur.storeassistant.domain.inventory.InventoryService;
import ca.bazlur.storeassistant.domain.inventory.StockView;
import ca.bazlur.storeassistant.domain.order.OrderService;
import ca.bazlur.storeassistant.domain.order.OrderStatusView;
import ca.bazlur.storeassistant.domain.pricing.PriceQuoteView;
import ca.bazlur.storeassistant.domain.pricing.PricingService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/store")
public class StoreOperationsController {

    private final ProductCatalogService productCatalogService;
    private final OrderService orderService;
    private final InventoryService inventoryService;
    private final PricingService pricingService;

    public StoreOperationsController(
            ProductCatalogService productCatalogService,
            OrderService orderService,
            InventoryService inventoryService,
            PricingService pricingService) {
        this.productCatalogService = productCatalogService;
        this.orderService = orderService;
        this.inventoryService = inventoryService;
        this.pricingService = pricingService;
    }

    @GetMapping("/products/{sku}")
    public ProductView product(@PathVariable @NotBlank String sku) {
        return productCatalogService.getProduct(sku);
    }

    @GetMapping("/orders/{orderId}")
    public OrderStatusView order(@PathVariable @Min(1) long orderId) {
        return orderService.getStatus(orderId);
    }

    @GetMapping("/inventory/{sku}")
    public StockView inventory(
            @PathVariable @NotBlank String sku,
            @RequestParam(defaultValue = "UK") String region) {
        return inventoryService.getStock(sku, region);
    }

    @GetMapping("/prices/{sku}")
    public PriceQuoteView price(
            @PathVariable @NotBlank String sku,
            @RequestParam(defaultValue = "UK") String region) {
        return pricingService.getCurrentPrice(sku, region);
    }
}
