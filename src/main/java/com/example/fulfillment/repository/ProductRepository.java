package com.example.fulfillment.repository;

import com.example.fulfillment.model.Product;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@Transactional
public class ProductRepository {

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Inserts or updates a product in the database.
     * Maps to: INSERT INTO products (...) VALUES (...) OR UPDATE products SET ...
     */
    public Product save(Product product) {
        if (product.getId() == null) {
            entityManager.persist(product);
            return product;
        } else {
            return entityManager.merge(product);
        }
    }

    /**
     * Finds a product by its primary key ID.
     * Maps to: SELECT * FROM products WHERE id = ?
     */
    public Optional<Product> findById(Long id) {
        Product product = entityManager.find(Product.class, id);
        return Optional.ofNullable(product);
    }

    /**
     * Finds a product by its unique SKU using JPQL (Java Persistence Query Language).
     * JPQL: SELECT p FROM Product p WHERE p.sku = :sku
     * Under the hood, Hibernate compiles this to SQL: SELECT * FROM products WHERE sku = ?
     */
    public Optional<Product> findBySku(String sku) {
        TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p WHERE p.sku = :sku", Product.class);
        query.setParameter("sku", sku);
        
        return query.getResultStream().findFirst();
    }

    /**
     * Retrieves all products.
     * Maps to: SELECT * FROM products
     */
    public List<Product> findAll() {
        return entityManager.createQuery("SELECT p FROM Product p", Product.class)
                .getResultList();
    }

    /**
     * Retrieves products matching a specific category.
     * Maps to: SELECT * FROM products WHERE category = ?
     */
    public List<Product> findByCategory(String category) {
        TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p WHERE p.category = :category", Product.class);
        query.setParameter("category", category);
        return query.getResultList();
    }

    /**
     * Deletes a product by ID.
     * Maps to: DELETE FROM products WHERE id = ?
     */
    public void delete(Long id) {
        findById(id).ifPresent(product -> entityManager.remove(product));
    }
}
