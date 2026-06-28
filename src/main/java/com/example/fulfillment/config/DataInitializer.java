package com.example.fulfillment.config;

import com.example.fulfillment.model.Product;
import com.example.fulfillment.service.ProductService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private final ProductService productService;

    public DataInitializer(ProductService productService) {
        this.productService = productService;
    }

    @Override
    public void run(String... args) throws Exception {
        // Only seed if there are no products in the database
        if (productService.getAllProducts().isEmpty()) {
            System.out.println("No products found in DB. Seeding default inventory products...");

            productService.createProduct(Product.builder()
                    .sku("ELE-001")
                    .name("Wireless Mouse")
                    .price(29.99)
                    .stockQuantity(50)
                    .category("Electronics")
                    .build());

            productService.createProduct(Product.builder()
                    .sku("ELE-002")
                    .name("Mechanical Keyboard")
                    .price(89.99)
                    .stockQuantity(20)
                    .category("Electronics")
                    .build());

            productService.createProduct(Product.builder()
                    .sku("APP-001")
                    .name("Cotton T-Shirt")
                    .price(19.99)
                    .stockQuantity(100)
                    .category("Apparel")
                    .build());

            productService.createProduct(Product.builder()
                    .sku("BOK-001")
                    .name("Java Design Patterns")
                    .price(49.99)
                    .stockQuantity(15)
                    .category("Books")
                    .build());

            System.out.println("Default inventory products successfully seeded!");
        } else {
            System.out.println("Inventory products database already contains data. Skipping seeding.");
        }
    }
}
