package com.example.fulfillment.controller;

import com.example.fulfillment.dto.OrderRequest;
import com.example.fulfillment.model.Order;
import com.example.fulfillment.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<Order> placeOrder(@RequestBody OrderRequest request) {
        Order order = orderService.placeOrder(request);
        return ResponseEntity.ok(order);
    }

    @PostMapping("/process")
    public ResponseEntity<String> processNextOrder() {
        orderService.processNextOrder();
        return ResponseEntity.ok("Triggered next order processing in the background.");
    }

    @GetMapping
    public ResponseEntity<List<Order>> getAllOrders() {
        List<Order> orders = orderService.getAllOrders();
        return ResponseEntity.ok(orders);
    }
}
