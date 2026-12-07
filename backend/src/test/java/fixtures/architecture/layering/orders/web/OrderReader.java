package fixtures.architecture.layering.orders.web;

import fixtures.architecture.layering.orders.repository.OrderRepository;

/** Violation: not a service, yet uses a repository (a controller could reach it through here). */
public class OrderReader {

    private final OrderRepository repository = new OrderRepository();

    public String read(String id) {
        return repository.findById(id);
    }
}
