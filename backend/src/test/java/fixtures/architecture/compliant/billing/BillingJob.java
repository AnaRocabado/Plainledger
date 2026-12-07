package fixtures.architecture.compliant.billing;

import fixtures.architecture.compliant.billing.service.BillingService;
import fixtures.architecture.compliant.orders.service.OrderService;

/** A class at a feature's root may use another feature's service. */
public class BillingJob {

    private final OrderService orders;
    private final BillingService billing;

    public BillingJob(OrderService orders, BillingService billing) {
        this.orders = orders;
        this.billing = billing;
    }

    public String run(String id) {
        return billing.bill(orders.get(id));
    }
}
