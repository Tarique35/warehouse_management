package com.example.fulfillment.controller;

import com.example.fulfillment.model.Product;
import com.example.fulfillment.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<Product> createProduct(@Valid @RequestBody Product product) {
        Product savedProduct = productService.createProduct(product);
        return new ResponseEntity<>(savedProduct, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<Product>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/{sku}")
    public ResponseEntity<Product> getProductBySku(@PathVariable String sku) {
        return productService.getProductBySku(sku)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/category/{category}")
    public ResponseEntity<List<Product>> getProductsByCategory(@PathVariable String category) {
        return ResponseEntity.ok(productService.getProductsByCategory(category));
    }

    @PatchMapping("/{sku}/stock")
    public ResponseEntity<Product> updateStock(
            @PathVariable String sku,
            @RequestParam int quantityChange) {
        Product updatedProduct = productService.updateStock(sku, quantityChange);
        return ResponseEntity.ok(updatedProduct);
    }

    @DeleteMapping("/cache")
    public ResponseEntity<Void> clearCache() {
        productService.clearCache();
        return ResponseEntity.noContent().build();
    }
}
