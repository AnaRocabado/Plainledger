package fixtures.architecture.floatingpoint.orders.domain;

import java.math.BigDecimal;
import java.util.List;

/** Violation: the only floating point use is a method reference. */
public class Halves {

    public long count(List<BigDecimal> values) {
        return values.stream().map(BigDecimal::doubleValue).count();
    }
}
