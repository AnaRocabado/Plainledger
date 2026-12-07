package fixtures.architecture.isolation.billing;

import fixtures.architecture.isolation.orders.repository.OrderRepository;

/** Violation: a class at a feature's root uses another feature's repository. */
public class BillingJob {

    private final OrderRepository repository = new OrderRepository();

    public String run(String id) {
        return repository.findById(id);
    }
}
