package com.example.fulfillment.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.example.fulfillment.model.Order;
import com.example.fulfillment.model.OrderStatus;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
@Transactional
public class OrderRepository {

    @PersistenceContext
    EntityManager entityManager;

    public Order save(Order order) {
        if (order.getId() == null) {
            entityManager.persist(order);
        } else {
            entityManager.merge(order);
        }
        return order;
    }

    public Optional<Order> findById(Long id) {
        Order order = entityManager.find(Order.class, id);
        return Optional.ofNullable(order);
    }

    public List<Order> findAll() {
        return entityManager.createQuery("SELECT o from Order o", Order.class).getResultList();
    }

    public List<Order> findPendingOrders(OrderStatus status) {
        return entityManager.createQuery("SELECT o from Order o WHERE o.status = :status", Order.class)
                .setParameter("status", status).getResultList();
    }
}
