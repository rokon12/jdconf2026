package ca.bazlur.storeassistant.domain.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory_items")
public class InventoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String sku;

    @Column(nullable = false, length = 8)
    private String region;

    @Column(nullable = false)
    private int availableQuantity;

    protected InventoryEntity() {
    }

    public InventoryEntity(String sku, String region, int availableQuantity) {
        this.sku = sku;
        this.region = region;
        this.availableQuantity = availableQuantity;
    }

    public String getSku() {
        return sku;
    }

    public String getRegion() {
        return region;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }
}
