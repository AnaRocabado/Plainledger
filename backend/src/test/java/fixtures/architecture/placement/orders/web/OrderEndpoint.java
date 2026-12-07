package fixtures.architecture.placement.orders.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Violation: a controller outside a controller package would escape the layer rules. */
@RestController
public class OrderEndpoint {

    @GetMapping("/orders")
    public String list() {
        return "[]";
    }
}
