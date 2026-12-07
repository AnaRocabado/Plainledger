package fixtures.architecture.compliant.orders.domain;

import java.math.BigDecimal;

public record Order(String id, BigDecimal amount) {

    public static Order of(String id, String amount) {
        return new Order(id, new BigDecimal(amount));
    }

    /** BigDecimal.valueOf(long) is exact and allowed. */
    public BigDecimal total(long quantity) {
        return amount.multiply(BigDecimal.valueOf(quantity));
    }
}
