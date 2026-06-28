package com.example.fulfillment.service;

import java.util.Comparator;
import java.util.PriorityQueue;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import com.example.fulfillment.model.Order;

@Component
public class OrderFullfillmentQueue {

    // Custom Comparator: Compare by CustomerTier priority (descending),
    // then by OrderTime (ascending/FIFO for same tier)
    private final Comparator<Order> orderComparator = Comparator
            .comparingInt((Order o) -> o.getCustomerTier().getPriority()).reversed().thenComparing(Order::getOrderTime);

    private final PriorityQueue<Order> queue = new PriorityQueue<>(orderComparator);

    public synchronized void addOrder(Order order) {
        queue.offer(order);
        System.out.println("Order added to queue. Current queue size: " + queue.size());
    }

    public synchronized Order pollOrder() {
        return queue.poll();
    }

    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }

    public synchronized int size() {
        return queue.size();
    }
}
