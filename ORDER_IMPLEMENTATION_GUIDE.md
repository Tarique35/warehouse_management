# Step-by-Step Order Management Implementation Guide

This guide describes how to implement the **Order Management** system yourself from scratch, using **Java 8 features**, **Java Collections**, and **Spring Boot**.

---

## Step 1: Order Repository (`OrderRepository.java`)

You have already created the template. Now, implement the methods inside `OrderRepository` using `EntityManager`.

### Implementation Steps:

1. **`save(Order order)`**: If `order.getId() == null`, use `entityManager.persist(order)`. Otherwise, use `entityManager.merge(order)`.
2. **`findById(Long id)`**: Use `Optional.ofNullable(entityManager.find(Order.class, id))`.
3. **`findAll()`**: Use JPQL: `SELECT o FROM Order o`.
4. **`findPendingOrders()`**: Use JPQL to fetch orders where status is `PENDING` or `PROCESSING` (needed to warm up your processing queue on startup).
   - Query: `SELECT o FROM Order o WHERE o.status IN (:statuses)`

---

## Step 2: Create DTOs (Data Transfer Objects)

To accept orders from clients, you should not expose the database entities directly. Create a package `com.example.fulfillment.dto` with two requests:

### 1. `OrderItemRequest.java`

```java
package com.example.fulfillment.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OrderItemRequest {
    @NotNull(message = "Product SKU is required")
    private String sku;

    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;
}
```

### 2. `OrderRequest.java`

```java
package com.example.fulfillment.dto;

import com.example.fulfillment.model.CustomerTier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

@Data
public class OrderRequest {
    @NotBlank(message = "Customer name is required")
    private String customerName;

    @Email(message = "Invalid email format")
    @NotBlank(message = "Email is required")
    private String customerEmail;

    @NotNull(message = "Customer tier is required")
    private CustomerTier customerTier;

    private String discountCode;

    @NotBlank(message = "Shipping address is required")
    private String shippingAddress;

    @NotEmpty(message = "Order must contain at least one item")
    @Valid
    private List<OrderItemRequest> items;
}
```

---

## Step 3: Priority Queue Processor (`OrderFulfillmentQueue.java`)

This component uses a **`PriorityQueue`** to manage order processing. VIP and older orders are handled first.

Create a class `com.example.fulfillment.service.OrderFulfillmentQueue`:

```java
package com.example.fulfillment.service;

import com.example.fulfillment.model.Order;
import org.springframework.stereotype.Component;
import java.util.Comparator;
import java.util.PriorityQueue;

@Component
public class OrderFulfillmentQueue {

    // Custom Comparator: Compare by CustomerTier priority (descending), 
    // then by OrderTime (ascending/FIFO for same tier)
    private final Comparator<Order> orderComparator = Comparator
            .comparingInt((Order o) -> o.getCustomerTier().getPriority()).reversed()
            .thenComparing(Order::getOrderTime);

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
```

---

## Step 4: Core Logic inside `OrderService.java`

The `OrderService` binds everything together. Here is how you should structure it to demonstrate the Java 8 & Spring Boot features:

### 1. Constructor & Injection

Use constructor injection for `OrderRepository`, `ProductService`, and `OrderFulfillmentQueue`.

### 2. Place Order (`placeOrder(OrderRequest request)`)

This method handles calculations and DB persistence.

* **Streams API**: Calculate the sum of the order.
  ```java
  double total = reque                                                       st.getItems().stream()
      .mapToDouble(itemReq -> {
          Product p = productService.getProductBySku(itemReq.getSku())
              .orElseThrow(() -> new IllegalArgumentException("Product not found: " + itemReq.getSku()));
          return p.getPrice() * itemReq.getQuantity();
      })
      .sum();
  ```
* **Optional & Functional Interfaces**: Apply discount logic.
  - Define a map of discount codes: `Map<String, Function<Double, Double>> discountRules = Map.of("SAVE10", totalAmt -> totalAmt * 0.10);`
  - Wrap the optional discount code:
    ```java
    double discount = Optional.ofNullable(request.getDiscountCode())
        .map(code -> discountRules.getOrDefault(code, totalAmt -> 0.0).apply(total))
        .orElse(0.0);
    ```
* **Date/Time API**: Set the `orderTime` to `LocalDateTime.now()` and set a deadline (`slaBreachTime`) by adding a duration (e.g. `2 minutes` for testing):
  ```java
  LocalDateTime orderTime = LocalDateTime.now();
  LocalDateTime slaBreachTime = orderTime.plusMinutes(2); // 2 minute SLA window
  ```
* **Inventory Deduction**: Call `productService.updateStock(sku, -quantity)` for each item.
* **Persist & Queue**: Save the `Order` entity using your repository, and offer it to the `OrderFulfillmentQueue`.

### 3. Asynchronous Order Processing (Java 8 `CompletableFuture`)

Add a method `processNextOrder()` to process items from the queue:

```java
public void processNextOrder() {
    Order order = orderQueue.pollOrder();
    if (order == null) return;

    order.setStatus(OrderStatus.PROCESSING);
    orderRepository.save(order);

    // Run parallel asynchronous operations
    CompletableFuture<Void> paymentTask = CompletableFuture.runAsync(() -> simulatePayment(order));
    CompletableFuture<Void> shippingTask = CompletableFuture.runAsync(() -> simulateWarehouseNotification(order));

    // Combine tasks and update DB status when done
    CompletableFuture.allOf(paymentTask, shippingTask)
        .thenRun(() -> {
            order.setStatus(OrderStatus.COMPLETED);
            orderRepository.save(order);
            System.out.println("Order " + order.getId() + " processed successfully!");
        })
        .exceptionally(ex -> {
            order.setStatus(OrderStatus.FAILED);
            orderRepository.save(order);
            System.out.println("Processing failed for order: " + order.getId());
            return null;
        });
}

private void simulatePayment(Order order) {
    try { Thread.sleep(2000); } catch (InterruptedException ignored) {} // Simulates 2s wait
}
private void simulateWarehouseNotification(Order order) {
    try { Thread.sleep(1500); } catch (InterruptedException ignored) {} // Simulates 1.5s wait
}
```

---

## Step 5: SLA Monitoring Scheduler (`SLAScheduler.java`)

Create a background scheduler `com.example.fulfillment.scheduler.SLAScheduler` that runs every 30 seconds to check for SLA breaches.

```java
package com.example.fulfillment.scheduler;

import com.example.fulfillment.model.Order;
import com.example.fulfillment.model.OrderStatus;
import com.example.fulfillment.repository.OrderRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class SLAScheduler {

    private final OrderRepository orderRepository;

    public SLAScheduler(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Scheduled(fixedRate = 30000) // Runs every 30 seconds
    public void checkSLABreaches() {
        List<Order> activeOrders = orderRepository.findAll().stream()
            .filter(o -> o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PROCESSING)
            .toList();

        LocalDateTime now = LocalDateTime.now();

        activeOrders.forEach(order -> {
            if (now.isAfter(order.getSlaBreachTime())) {
                order.setStatus(OrderStatus.SLA_BREACHED);
                orderRepository.save(order);
                long delaySeconds = Duration.between(order.getSlaBreachTime(), now).getSeconds();
                System.out.println("⚠️ SLA BREACHED! Order #" + order.getId() + " delayed by " + delaySeconds + "s");
            }
        });
    }
}
```

---

## Step 6: Order Controller (`OrderController.java`)

Expose the endpoints so you can test them:

1. `POST /api/orders`: Submits an order (processes inventory deduction, calculates price, persists order, adds it to PriorityQueue).
2. `POST /api/orders/process`: Triggers `processNextOrder()` to pull the next VIP order from the queue and run parallel task simulations.
3. `GET /api/orders`: Retrieves all orders to observe status changes and SLA breaches.
