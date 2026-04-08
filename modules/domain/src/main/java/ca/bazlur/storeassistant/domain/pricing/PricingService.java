package ca.bazlur.storeassistant.domain.pricing;

public interface PricingService {

    PriceQuoteView getCurrentPrice(String sku, String region);
}
