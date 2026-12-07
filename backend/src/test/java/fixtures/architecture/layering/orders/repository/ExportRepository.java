package fixtures.architecture.layering.orders.repository;

import fixtures.architecture.layering.orders.controller.OrderController;

/** Violation: a repository uses a controller. */
public class ExportRepository {

    private final OrderController controller = new OrderController();

    public String export(String id) {
        return controller.get(id);
    }
}
