package com.kaif.rediscache.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kaif.rediscache.dto.ProductRequest;
import com.kaif.rediscache.dto.ProductResponse;
import com.kaif.rediscache.entity.Product;
import com.kaif.rediscache.exception.ProductNotFoundException;
import com.kaif.rediscache.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CacheService cacheService;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, cacheService);
    }

    @Test
    void getProductByIdReturnsCachedProductOnCacheHit() {
        ProductResponse cached = productResponse(1L);
        when(cacheService.getProduct(1L)).thenReturn(Optional.of(cached));

        ProductResponse result = productService.getProductById(1L);

        assertThat(result).isEqualTo(cached);
        verify(cacheService).getProduct(1L);
        verify(productRepository, never()).findById(1L);
    }

    @Test
    void getProductByIdFallsBackToDatabaseAndPopulatesCacheOnMiss() {
        Product product = product(1L);
        when(cacheService.getProduct(1L)).thenReturn(Optional.empty());
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        ProductResponse result = productService.getProductById(1L);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Keyboard");
        verify(cacheService).getProduct(1L);
        verify(productRepository).findById(1L);
        verify(cacheService).cacheProduct(result);
    }

    @Test
    void getProductByIdThrowsWhenProductDoesNotExist() {
        when(cacheService.getProduct(99L)).thenReturn(Optional.empty());
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getProductById(99L))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining("Product with id 99 not found");
    }

    @Test
    void createProductSavesDatabaseAndCachesSavedProduct() {
        Product saved = product(1L);
        when(productRepository.save(org.mockito.ArgumentMatchers.any(Product.class))).thenReturn(saved);

        ProductResponse result = productService.createProduct(productRequest());

        assertThat(result.id()).isEqualTo(1L);
        verify(productRepository).save(org.mockito.ArgumentMatchers.any(Product.class));
        verify(cacheService).cacheProduct(result);
    }

    @Test
    void updateProductUpdatesDatabaseAndRefreshesCache() {
        Product existing = product(1L);
        ProductRequest request = new ProductRequest("Mouse", "Wireless mouse", BigDecimal.valueOf(799), "Accessories", 8);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.save(existing)).thenReturn(existing);

        ProductResponse result = productService.updateProduct(1L, request);

        assertThat(result.name()).isEqualTo("Mouse");
        assertThat(result.stock()).isEqualTo(8);
        verify(cacheService).cacheProduct(result);
    }

    @Test
    void deleteProductDeletesDatabaseRecordAndInvalidatesCache() {
        when(productRepository.existsById(1L)).thenReturn(true);

        productService.deleteProduct(1L);

        verify(productRepository).deleteById(1L);
        verify(cacheService).deleteProduct(1L);
    }

    private ProductRequest productRequest() {
        return new ProductRequest("Keyboard", "Mechanical keyboard", BigDecimal.valueOf(2499), "Accessories", 10);
    }

    private Product product(Long id) {
        Product product = new Product();
        product.setId(id);
        product.setName("Keyboard");
        product.setDescription("Mechanical keyboard");
        product.setPrice(BigDecimal.valueOf(2499));
        product.setCategory("Accessories");
        product.setStock(10);
        product.setCreatedAt(LocalDateTime.now());
        product.setUpdatedAt(LocalDateTime.now());
        return product;
    }

    private ProductResponse productResponse(Long id) {
        return ProductResponse.from(product(id));
    }
}
