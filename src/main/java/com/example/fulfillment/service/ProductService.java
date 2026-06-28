package com.example.fulfillment.service;

import com.example.fulfillment.model.Product;
import com.example.fulfillment.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    // In-memory cache for fast product lookup (demonstrates Collections +
    // Concurrency)
    private final Map<String, Product> productCache = new ConcurrentHashMap<>();

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Saves a product to the database and updates the cache.
     */
    @Transactional
    public Product createProduct(Product product) {
        Product savedProduct = productRepository.save(product);
        productCache.put(savedProduct.getSku(), savedProduct);
        return savedProduct;
    }

    /**
     * Retrieves a product by SKU, checking the cache first before querying the DB.
     * Demonstrates Java 8 Optional usage.
     */
    public Optional<Product> getProductBySku(String sku) {
        return Optional.ofNullable(productCache.get(sku))
                .map(product -> {
                    System.out.println("Product found in cache for SKU: " + sku + " -> " + product);
                    return product;
                })
                .or(() -> {
                    System.out.println("Cache miss for SKU: " + sku + ". Fetching from Database...");
                    Optional<Product> dbProduct = productRepository.findBySku(sku);
                    dbProduct.ifPresent(product -> {
                        System.out.println("Fetched from DB and cached: " + product);
                        productCache.put(sku, product);
                    });
                    return dbProduct;
                });
    }

    /**
     * Updates product stock. Throws Exception if insufficient stock.
     */
    @Transactional
    public Product updateStock(String sku, int quantityChange) {
        Product product = getProductBySku(sku)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with SKU: " + sku));

        int newStock = product.getStockQuantity() + quantityChange;
        if (newStock < 0) {
            throw new IllegalStateException(
                    "Insufficient stock for SKU: " + sku + ". Available: " + product.getStockQuantity());
        }

        product.setStockQuantity(newStock);
        Product updatedProduct = productRepository.save(product);
        productCache.put(sku, updatedProduct); // Update cache
        return updatedProduct;
    }

    /**
     * Retrieves all products. Warm up cache with results.
     */
    public List<Product> getAllProducts() {
        List<Product> products = productRepository.findAll();
        // Warm up cache using Java 8 Stream & Lambdas
        products.forEach(p -> productCache.put(p.getSku(), p));
        return products;
    }

    /**
     * Filters products by category using Streams.
     */
    public List<Product> getProductsByCategory(String category) {
        // Demonstrate Java 8 Stream filtering
        return getAllProducts().stream()
                .filter(p -> p.getCategory().equalsIgnoreCase(category))
                .collect(Collectors.toList());
    }

    /**
     * Evicts cache. Useful if DB updates happen outside this service instance.
     */
    public void clearCache() {
        productCache.clear();
    }
}
