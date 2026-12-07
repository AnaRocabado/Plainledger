package fixtures.architecture.compliant.orders.service;

import fixtures.architecture.compliant.billing.service.BillingService;
import fixtures.architecture.compliant.orders.domain.Order;
import fixtures.architecture.compliant.orders.repository.OrderRepository;
import fixtures.architecture.compliant.shared.Ids;
import org.springframework.stereotype.Service;

/** Uses its own repository, another feature's service, and shared code: all allowed. */
@Service
public class OrderService {

    private final OrderRepository orders;
    private final BillingService billing;

    public OrderService(OrderRepository orders, BillingService billing) {
        this.orders = orders;
        this.billing = billing;
    }

    public Order get(String id) {
        Order order = orders.findById(Ids.normalize(id)).orElseThrow();
        billing.bill(order);
        return order;
    }
}
