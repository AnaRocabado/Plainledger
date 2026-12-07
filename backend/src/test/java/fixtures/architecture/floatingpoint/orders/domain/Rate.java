package fixtures.architecture.floatingpoint.orders.domain;

import java.math.BigDecimal;

/** Violations: floating point parameters and return types, primitive and boxed. */
public class Rate {

    public BigDecimal apply(BigDecimal amount, Double factor) {
        return amount.multiply(new BigDecimal(factor.toString()));
    }

    public BigDecimal scale(double factor) {
        return new BigDecimal(String.valueOf(factor));
    }

    public float asFloat() {
        return 0;
    }

    public Float asBoxedFloat() {
        return null;
    }
}
