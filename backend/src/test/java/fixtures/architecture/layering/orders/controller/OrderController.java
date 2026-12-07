package fixtures.architecture.layering.orders.controller;

import fixtures.architecture.layering.orders.repository.OrderRepository;

/** Violation: a controller uses a repository, skipping the service layer. */
public class OrderController {

    private final OrderRepository repository = new OrderRepository();

    public String get(String id) {
        return repository.findById(id);
    }
}
