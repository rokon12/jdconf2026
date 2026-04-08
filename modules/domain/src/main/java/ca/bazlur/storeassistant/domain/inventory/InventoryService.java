package ca.bazlur.storeassistant.domain.inventory;

public interface InventoryService {

    StockView getStock(String sku, String region);
}
