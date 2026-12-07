package fixtures.architecture.purity.orders.domain;

import fixtures.architecture.purity.orders.controller.OrderController;

/** Violation: the domain must not depend on a controller. */
public class Receipt {

    private final OrderController controller = new OrderController();

    public String print(String id) {
        return controller.get(id);
    }
}
