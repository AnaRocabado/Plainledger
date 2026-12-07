package fixtures.architecture.floatingpoint.orders.domain;

import java.util.List;

/** Violation: floating point as a type argument. */
public class Basket {

    private final List<Double> weights = List.of();

    public int size() {
        return weights.size();
    }
}
