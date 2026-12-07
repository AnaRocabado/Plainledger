package fixtures.architecture.bigdecimal.orders.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleFunction;

/** Violations: every way of creating a BigDecimal from a double, outside the domain too. */
public class PriceParser {

    public BigDecimal fromConstructor(double value) {
        return new BigDecimal(value);
    }

    public BigDecimal fromConstructorWithContext(double value) {
        return new BigDecimal(value, MathContext.DECIMAL64);
    }

    public BigDecimal fromValueOf(double value) {
        return BigDecimal.valueOf(value);
    }

    public List<BigDecimal> fromMethodReference(double[] values) {
        return Arrays.stream(values).mapToObj(BigDecimal::valueOf).toList();
    }

    public BigDecimal fromConstructorReference(double value) {
        DoubleFunction<BigDecimal> create = BigDecimal::new;
        return create.apply(value);
    }

    /** Exact and allowed: must not be reported. */
    public BigDecimal fromLong(long value) {
        return BigDecimal.valueOf(value);
    }
}
