package com.example.fulfillment.model;

public enum CustomerTier {
    VIP(3),
    PREMIUM(2),
    REGULAR(1);

    private final int priority;

    CustomerTier(int priority) {
        this.priority = priority;
    }

    public int getPriority() {
        return priority;
    }
}
