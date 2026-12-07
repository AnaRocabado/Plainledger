package fixtures.architecture.floatingpoint.orders.domain;

import java.math.BigDecimal;

/** Violation: no floating point in the signature, but the arithmetic goes through a double. */
public class Ratio {

    public BigDecimal half(BigDecimal value) {
        return new BigDecimal(Double.toString(value.doubleValue() / 2));
    }
}
