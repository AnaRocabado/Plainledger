package fixtures.architecture.layering.orders.service;

import fixtures.architecture.layering.orders.controller.OrderController;

/** Violation: a service uses a controller. */
public class OrderService {

    private final OrderController controller = new OrderController();

    public String get(String id) {
        return controller.get(id);
    }
}
