package ca.bazlur.storeassistant.domain.catalog;

public interface ProductCatalogService {

    java.util.List<ProductView> listProducts();

    ProductView getProduct(String sku);
}
