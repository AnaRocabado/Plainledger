package fixtures.architecture.placement.shared.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Violation: shared controllers live in a controller package too. */
@RestController
public class SharedEndpoint {

    @GetMapping("/status")
    public String status() {
        return "ok";
    }
}
