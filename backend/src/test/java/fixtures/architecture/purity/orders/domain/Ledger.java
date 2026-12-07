package fixtures.architecture.purity.orders.domain;

import fixtures.architecture.purity.orders.repository.OrderRepository;

/** Violation: the domain must not depend on a repository. */
public class Ledger {

    private final OrderRepository repository = new OrderRepository();

    public String find(String id) {
        return repository.findById(id);
    }
}
