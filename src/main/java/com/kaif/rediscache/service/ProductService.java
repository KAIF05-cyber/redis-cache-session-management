package com.kaif.rediscache.service;

import com.kaif.rediscache.dto.ProductRequest;
import com.kaif.rediscache.dto.ProductResponse;
import com.kaif.rediscache.entity.Product;
import com.kaif.rediscache.exception.ProductNotFoundException;
import com.kaif.rediscache.repository.ProductRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final CacheService cacheService;

    public ProductService(ProductRepository productRepository, CacheService cacheService) {
        this.productRepository = productRepository;
        this.cacheService = cacheService;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll().stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        return cacheService.getProduct(id)
                .orElseGet(() -> loadProductFromDatabaseAndCache(id));
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        Product product = new Product();
        applyRequest(product, request);

        Product saved = productRepository.save(product);
        ProductResponse response = ProductResponse.from(saved);
        cacheService.cacheProduct(response);
        return response;
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));

        applyRequest(product, request);
        Product updated = productRepository.save(product);
        ProductResponse response = ProductResponse.from(updated);
        cacheService.cacheProduct(response);
        return response;
    }

    @Transactional
    public void deleteProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }

        productRepository.deleteById(id);
        cacheService.deleteProduct(id);
    }

    private ProductResponse loadProductFromDatabaseAndCache(Long id) {
        log.info("Loading product id={} from MySQL fallback", id);
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        ProductResponse response = ProductResponse.from(product);
        cacheService.cacheProduct(response);
        return response;
    }

    private void applyRequest(Product product, ProductRequest request) {
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setCategory(request.category());
        product.setStock(request.stock());
    }
}
