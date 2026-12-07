package fixtures.architecture.purity.orders.domain;

import jakarta.validation.constraints.NotNull;

/** Violation: the domain must not depend on Jakarta. */
public class Invoice {

    @NotNull
    private String number = "";

    public String number() {
        return number;
    }
}
