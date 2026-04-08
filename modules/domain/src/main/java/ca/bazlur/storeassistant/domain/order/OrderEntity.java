package ca.bazlur.storeassistant.domain.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    private Long id;

    @Column(nullable = false, length = 32)
    private String sku;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, length = 8)
    private String region;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(nullable = false, length = 255)
    private String summary;

    protected OrderEntity() {
    }

    public OrderEntity(Long id, String sku, int quantity, String region, OrderStatus status, String summary) {
        this.id = id;
        this.sku = sku;
        this.quantity = quantity;
        this.region = region;
        this.status = status;
        this.summary = summary;
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getRegion() {
        return region;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getSummary() {
        return summary;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }
}
