package com.example.fulfillment.service;

import com.example.fulfillment.dto.OrderRequest;
import com.example.fulfillment.model.*;
import com.example.fulfillment.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

@Service
public class OrderService {

        private final ProductService productService;
        private final OrderRepository orderRepository;
        private final OrderFullfillmentQueue orderQueue;

        private final Map<String, Function<Double, Double>> discountRule = Map.of(
                        "SAVE10", totalAmt -> totalAmt * 0.10,
                        "SAVE20", totalAmt -> totalAmt * 0.20);

        // Constructor Injection (Industry Best Practice)
        public OrderService(ProductService productService,
                        OrderRepository orderRepository,
                        OrderFullfillmentQueue orderQueue) {
                this.productService = productService;
                this.orderRepository = orderRepository;
                this.orderQueue = orderQueue;
        }

        /**
         * Calculates the gross total for all items in the request.
         */
        public double calculateTotal(OrderRequest request) {
                return request.getItems().stream()
                                .mapToDouble(item -> {
                                        Product p = productService.getProductBySku(item.getSku())
                                                        .orElseThrow(() -> new IllegalArgumentException(
                                                                        "Product not found with SKU: "
                                                                                        + item.getSku()));
                                        return p.getPrice() * item.getQuantity();
                                })
                                .sum();
        }

        /**
         * Calculates discount based on the gross total and discount code.
         */
        public double calculateDiscount(double total, String discountCode) {
                return Optional.ofNullable(discountCode)
                                .map(String::toUpperCase)
                                .map(code -> discountRule.getOrDefault(code, totalAmt -> 0.0).apply(total))
                                .orElse(0.0);
        }

        /**
         * Places a new order, deducts stock, persists it in DB, and adds it to the
         * PriorityQueue.
         */
        @Transactional
        public Order placeOrder(OrderRequest request) {
                // 1. Calculate Gross Total
                double grossTotal = calculateTotal(request);

                // 2. Calculate Discount
                double discountAmount = calculateDiscount(grossTotal, request.getDiscountCode());
                double netTotal = grossTotal - discountAmount;

                // 3. Build the Order Entity
                LocalDateTime now = LocalDateTime.now();
                Order order = Order.builder()
                                .customerName(request.getCustomerName())
                                .customerEmail(request.getCustomerEmail())
                                .customerTier(request.getCustomerTier())
                                .status(OrderStatus.PENDING)
                                .totalAmount(netTotal)
                                .discountCode(request.getDiscountCode())
                                .discountAmount(discountAmount)
                                .orderTime(now)
                                .slaBreachTime(now.plusMinutes(2)) // 2-minute SLA for demo purposes
                                .shippingAddress(request.getShippingAddress())
                                .build();

                System.out.println("order = " + order);
                // 4. Link items, deduct inventory stock
                for (var itemReq : request.getItems()) {
                        Product product = productService.getProductBySku(itemReq.getSku())
                                        .orElseThrow(() -> new IllegalArgumentException(
                                                        "Product not found with SKU: " + itemReq.getSku()));

                        // Deduct stock
                        productService.updateStock(itemReq.getSku(), -itemReq.getQuantity());

                        // Build OrderItem
                        OrderItem orderItem = OrderItem.builder()
                                        .product(product)
                                        .quantity(itemReq.getQuantity())
                                        .price(product.getPrice()) // Store historical price at the time of purchase
                                        .build();

                        System.out.println("order before adding item = " + order);
                        // Add to order (bidirectional link)
                        order.addOrderItem(orderItem);
                        System.out.println("order after adding item = " + order);
                }

                // 5. Persist to MySQL
                Order savedOrder = orderRepository.save(order);

                // 6. Push to Priority Queue (In-Memory Processing Queue)
                orderQueue.addOrder(savedOrder);

                return savedOrder;
        }

        public List<Order> getAllOrders() {
                return orderRepository.findAll();
        }

        public void processNextOrder() {
                Order order = orderQueue.pollOrder();
                if (order == null) {
                        return;
                }

                order.setStatus(OrderStatus.PROCESSING);
                orderRepository.save(order);

                // Run parallel asynchronous operations
                CompletableFuture<Void> paymentTask = CompletableFuture.runAsync(() -> simulatePayment(order));
                CompletableFuture<Void> shippingTask = CompletableFuture
                                .runAsync(() -> simulateWarehouseNotification(order));

                // Combine tasks and update DB status when done
                CompletableFuture.allOf(paymentTask, shippingTask)
                                .thenRun(() -> {
                                        order.setStatus(OrderStatus.COMPLETED);
                                        orderRepository.save(order);
                                })
                                .exceptionally(ex -> {
                                        order.setStatus(OrderStatus.FAILED);
                                        orderRepository.save(order);
                                        return null;
                                });
        }

        private void simulatePayment(Order order) {
                try {
                        Thread.sleep(2000);
                } catch (InterruptedException ignored) {
                } // Simulates 2s wait
        }

        private void simulateWarehouseNotification(Order order) {
                try {
                        Thread.sleep(1500);
                } catch (InterruptedException ignored) {
                } // Simulates 1.5s wait
        }
}
