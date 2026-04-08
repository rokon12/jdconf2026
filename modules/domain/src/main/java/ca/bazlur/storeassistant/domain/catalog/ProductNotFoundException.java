package ca.bazlur.storeassistant.domain.catalog;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(String message) {
        super(message);
    }
}
