# Entity Operations & Feature Mapping Guide

This document defines each entity in the **Smart Retail Order Fulfillment & Notification Engine** and specifies exactly how they will interact with **Java 8 features**, **Java Collections**, and **Spring Boot capabilities**.

---

## 1. Entity: `Product`
Represents physical items in inventory with details like pricing, categories, and stock quantities.

### Operations & Logic:
- **In-Memory Cache (Java Collections - `Map`/`ConcurrentHashMap`)**: 
  - Frequently accessed products are cached in a thread-safe memory map.
  - Used to verify stock availability instantly before touching the database.
- **Stock Deductions (Optional & Exceptions)**:
  - Inventory updates will use `Optional<Product>` to check if the product exists.
  - Custom exceptions (`OutOfStockException`) are thrown if requesting more than `stockQuantity`.
- **Classification (Java 8 Streams)**:
  - Products will be categorized dynamically for analytical reports.

---

## 2. Entity: `Order`
Represents a customer's purchase request. It holds customer information, pricing, status, order metadata, and time-tracking stamps.

### Operations & Logic:
- **Priority Queue Processing (Java Collections - `PriorityQueue`)**:
  - Unprocessed orders are placed into a queue sorted by `CustomerTier` priority (`VIP` > `PREMIUM` > `REGULAR`) and order age (`orderTime`).
- **SLA Breach Monitoring (Java 8 Date/Time API)**:
  - The difference between current time and `slaBreachTime` will be calculated using `java.time.Duration`.
  - A Spring `@Scheduled` task queries orders to mark items as `SLA_BREACHED` if they exceed deadlines.
- **Streams, Sorting, and Grouping (Java 8 Streams)**:
  - **Revenue Analytics**: Summarize total revenue and average order value using `Collectors.summarizingDouble()`.
  - **Tier Partitioning**: Partition orders into priority groups using `Collectors.partitioningBy(order -> order.getCustomerTier() == CustomerTier.VIP)`.
  - **Category Grouping**: Group order transactions by the categories of items they contain using nested stream grouping.
- **Discount Calculations (Java 8 Optional)**:
  - `discountCode` is wrapped in an `Optional` block. If present, the corresponding custom functional interface (`Function<Double, Double>`) calculates the discounted amount.

---

## 3. Entity: `OrderItem`
Represents an individual product line item inside an `Order`, tracking its volume and purchase price.

### Operations & Logic:
- **Line Item Operations (Java 8 Streams)**:
  - Streams are used to calculate the subtotal of an order: `items.stream().mapToDouble(item -> item.getQuantity() * item.getPrice()).sum()`.
  - Checking product inventory requirements across multiple ordered SKUs concurrently using stream-based checks.

---

## 4. Enums: `CustomerTier` & `OrderStatus`
- **`CustomerTier`**: Used as the primary key configuration for the `PriorityQueue` comparator. Higher tiers receive immediate processing.
- **`OrderStatus`**: Tracks lifecycle changes (`PENDING` -> `PROCESSING` -> `COMPLETED`/`FAILED`). Status transitions are processed asynchronously using `CompletableFuture`.
