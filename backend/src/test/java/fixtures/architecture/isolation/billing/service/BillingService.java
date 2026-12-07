package fixtures.architecture.isolation.billing.service;

import fixtures.architecture.isolation.orders.controller.OrderController;
import fixtures.architecture.isolation.orders.repository.OrderRepository;

/** Violations: uses another feature's repository and controller instead of its service. */
public class BillingService {

    private final OrderRepository orders = new OrderRepository();
    private final OrderController controller = new OrderController();

    public String bill(String id) {
        return orders.findById(id) + controller.get(id);
    }
}
