package ca.bazlur.storeassistant.domain.pricing;

import ca.bazlur.storeassistant.domain.catalog.ProductCatalogService;
import ca.bazlur.storeassistant.domain.catalog.ProductNotFoundException;
import ca.bazlur.storeassistant.domain.catalog.ProductView;
import org.springframework.stereotype.Service;

@Service
public class RepositoryBackedPricingService implements PricingService {

    private final PriceRepository priceRepository;
    private final ProductCatalogService productCatalogService;

    public RepositoryBackedPricingService(
            PriceRepository priceRepository,
            ProductCatalogService productCatalogService) {
        this.priceRepository = priceRepository;
        this.productCatalogService = productCatalogService;
    }

    @Override
    public PriceQuoteView getCurrentPrice(String sku, String region) {
        String normalizedSku = sku.trim().toUpperCase();
        String normalizedRegion = region.trim().toUpperCase();
        ProductView product = productCatalogService.getProduct(normalizedSku);
        PriceEntity price = priceRepository.findBySkuAndRegion(normalizedSku, normalizedRegion)
                .orElseThrow(() -> new ProductNotFoundException(
                        "Price for product " + normalizedSku + " in region " + normalizedRegion + " was not found"));
        return new PriceQuoteView(
                normalizedSku,
                product.name(),
                normalizedRegion,
                price.getAmount(),
                price.getCurrency());
    }
}
