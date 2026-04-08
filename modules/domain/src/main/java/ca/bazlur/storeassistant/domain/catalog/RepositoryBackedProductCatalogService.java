package ca.bazlur.storeassistant.domain.catalog;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RepositoryBackedProductCatalogService implements ProductCatalogService {

    private final ProductRepository productRepository;

    public RepositoryBackedProductCatalogService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public List<ProductView> listProducts() {
        return productRepository.findAll().stream()
                .map(entity -> new ProductView(
                        entity.getSku(),
                        entity.getName(),
                        entity.getCategory(),
                        entity.getDescription()))
                .toList();
    }

    @Override
    public ProductView getProduct(String sku) {
        ProductEntity entity = productRepository.findById(normalizeSku(sku))
                .orElseThrow(() -> new ProductNotFoundException("Product " + sku + " was not found"));
        return new ProductView(
                entity.getSku(),
                entity.getName(),
                entity.getCategory(),
                entity.getDescription());
    }

    private String normalizeSku(String sku) {
        return sku.trim().toUpperCase();
    }
}
