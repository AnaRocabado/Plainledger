package fixtures.architecture.compliant.orders.controller;

import fixtures.architecture.compliant.orders.domain.Order;
import fixtures.architecture.compliant.orders.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping("/orders/{id}")
    public Order get(@PathVariable String id) {
        return service.get(id);
    }
}
