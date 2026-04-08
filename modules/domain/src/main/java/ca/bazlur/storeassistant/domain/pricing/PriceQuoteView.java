package ca.bazlur.storeassistant.domain.pricing;

import java.math.BigDecimal;

public record PriceQuoteView(
        String sku,
        String productName,
        String region,
        BigDecimal price,
        String currency) {
}
