package ca.bazlur.storeassistant.domain.inventory;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryRepository extends JpaRepository<InventoryEntity, Long> {

    Optional<InventoryEntity> findBySkuAndRegion(String sku, String region);
}
