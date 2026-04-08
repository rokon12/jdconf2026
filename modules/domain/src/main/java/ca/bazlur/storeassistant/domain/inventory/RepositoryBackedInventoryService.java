package ca.bazlur.storeassistant.domain.inventory;

import ca.bazlur.storeassistant.domain.catalog.ProductCatalogService;
import ca.bazlur.storeassistant.domain.catalog.ProductView;
import org.springframework.stereotype.Service;

@Service
public class RepositoryBackedInventoryService implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductCatalogService productCatalogService;

    public RepositoryBackedInventoryService(
            InventoryRepository inventoryRepository,
            ProductCatalogService productCatalogService) {
        this.inventoryRepository = inventoryRepository;
        this.productCatalogService = productCatalogService;
    }

    @Override
    public StockView getStock(String sku, String region) {
        String normalizedSku = sku.trim().toUpperCase();
        String normalizedRegion = normalizeRegion(region);
        ProductView product = productCatalogService.getProduct(normalizedSku);
        InventoryEntity inventory = inventoryRepository.findBySkuAndRegion(normalizedSku, normalizedRegion)
                .orElse(new InventoryEntity(normalizedSku, normalizedRegion, 0));
        return new StockView(
                normalizedSku,
                product.name(),
                normalizedRegion,
                inventory.getAvailableQuantity() > 0,
                inventory.getAvailableQuantity());
    }

    private String normalizeRegion(String region) {
        return region.trim().toUpperCase();
    }
}
