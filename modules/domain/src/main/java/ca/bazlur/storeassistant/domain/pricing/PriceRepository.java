package ca.bazlur.storeassistant.domain.pricing;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceRepository extends JpaRepository<PriceEntity, Long> {

    Optional<PriceEntity> findBySkuAndRegion(String sku, String region);
}
