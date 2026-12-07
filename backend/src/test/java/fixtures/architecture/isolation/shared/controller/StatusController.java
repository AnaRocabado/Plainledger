package fixtures.architecture.isolation.shared.controller;

import fixtures.architecture.isolation.orders.repository.OrderRepository;

/** Violation: shared code uses a feature's repository instead of its service. */
public class StatusController {

    private final OrderRepository orders = new OrderRepository();

    public String status(String id) {
        return orders.findById(id);
    }
}
