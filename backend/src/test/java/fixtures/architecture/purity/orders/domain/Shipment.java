package fixtures.architecture.purity.orders.domain;

import fixtures.architecture.purity.orders.service.ShippingService;

/** Violation: the domain must not depend on another layer. */
public class Shipment {

    private final ShippingService shipping = new ShippingService();

    public String ship(String id) {
        return shipping.ship(id);
    }
}
