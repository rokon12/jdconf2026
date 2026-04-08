package ca.bazlur.storeassistant.tools;

import ca.bazlur.storeassistant.domain.catalog.ProductCatalogService;
import ca.bazlur.storeassistant.domain.catalog.ProductView;
import ca.bazlur.storeassistant.domain.inventory.InventoryService;
import ca.bazlur.storeassistant.domain.inventory.StockView;
import ca.bazlur.storeassistant.domain.order.OrderService;
import ca.bazlur.storeassistant.domain.order.OrderStatusView;
import ca.bazlur.storeassistant.domain.pricing.PriceQuoteView;
import ca.bazlur.storeassistant.domain.pricing.PricingService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class StoreReadTools {

    private static final Logger log = LoggerFactory.getLogger(StoreReadTools.class);

    private final ProductCatalogService productCatalogService;
    private final OrderService orderService;
    private final InventoryService inventoryService;
    private final PricingService pricingService;

    public StoreReadTools(
            ProductCatalogService productCatalogService,
            OrderService orderService,
            InventoryService inventoryService,
            PricingService pricingService) {
        this.productCatalogService = productCatalogService;
        this.orderService = orderService;
        this.inventoryService = inventoryService;
        this.pricingService = pricingService;
    }

    @Tool(name = "listProducts", value = """
            List all products available in the store catalogue.
            Returns SKU, name, category, and description for each product.
            Use this tool when the customer asks about available products
            or when you need to discover SKUs before checking stock or prices.
            """)
    public List<ProductView> listProducts() {
        log.info("tool.invoke name=listProducts");
        List<ProductView> products = productCatalogService.listProducts();
        log.info("tool.result name=listProducts count={}", products.size());
        return products;
    }

    @Tool(name = "getProduct", value = """
            Get detailed product information by SKU code.
            Use this tool when the customer asks about a specific product.
            """)
    public ProductView getProduct(
            @P("Product SKU code, e.g. HDPH-100") String sku) {
        log.info("tool.invoke name=getProduct sku={}", sku);
        ProductView product = productCatalogService.getProduct(sku);
        log.info("tool.result name=getProduct sku={} product={}", sku, product.name());
        return product;
    }

    @Tool(name = "getOrderStatus", value = """
            Look up the live status of a customer order by order ID.
            Use this tool for operational questions about an existing order.
            """)
    public OrderStatusView getOrderStatus(
            @P("Numeric order ID, for example 100045") long orderId) {
        log.info("tool.invoke name=getOrderStatus orderId={}", orderId);
        OrderStatusView status = orderService.getStatus(orderId);
        log.info("tool.result name=getOrderStatus orderId={} status={}", orderId, status.status());
        return status;
    }

    @Tool(name = "getInventory", value = """
            Check live inventory for a product SKU in a specific region.
            Use this tool for stock or availability questions.
            """)
    public StockView getInventory(
            @P("Product SKU, for example HDPH-100") String sku,
            @P("Customer region code such as CA, UK, or US") String region) {
        String normalized = normalizeRegion(region);
        log.info("tool.invoke name=getInventory sku={} region={}", sku, normalized);
        StockView stock = inventoryService.getStock(sku, normalized);
        log.info("tool.result name=getInventory sku={} region={} qty={} inStock={}", sku, normalized, stock.availableQuantity(), stock.inStock());
        return stock;
    }

    @Tool(name = "getPrice", value = """
            Get the live selling price for a product SKU in a specific region.
            Use this tool for pricing questions instead of guessing.
            """)
    public PriceQuoteView getPrice(
            @P("Product SKU, for example HDPH-100") String sku,
            @P("Customer region code such as CA, UK, or US") String region) {
        String normalized = normalizeRegion(region);
        log.info("tool.invoke name=getPrice sku={} region={}", sku, normalized);
        PriceQuoteView price = pricingService.getCurrentPrice(sku, normalized);
        log.info("tool.result name=getPrice sku={} region={} amount={} {}", sku, normalized, price.price(), price.currency());
        return price;
    }

    private String normalizeRegion(String region) {
        if (!StringUtils.hasText(region)) {
            return "UK";
        }
        return region.trim().toUpperCase(Locale.ROOT);
    }
}
