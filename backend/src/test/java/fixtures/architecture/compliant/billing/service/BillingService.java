package fixtures.architecture.compliant.billing.service;

import fixtures.architecture.compliant.orders.domain.Order;

/** Uses another feature's domain type: allowed. */
public class BillingService {

    public String bill(Order order) {
        return order.id();
    }
}
