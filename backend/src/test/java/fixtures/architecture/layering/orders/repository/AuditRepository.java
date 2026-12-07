package fixtures.architecture.layering.orders.repository;

import fixtures.architecture.layering.orders.service.OrderService;

/** Violation: a repository uses a service. */
public class AuditRepository {

    private final OrderService service = new OrderService();

    public String audit(String id) {
        return service.get(id);
    }
}
