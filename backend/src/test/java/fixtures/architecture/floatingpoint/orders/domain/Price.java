package fixtures.architecture.floatingpoint.orders.domain;

/** Violations: double and float fields. */
public class Price {

    private final double amount;
    private final float discount;

    public Price(long amount, int discount) {
        this.amount = amount;
        this.discount = discount;
    }

    public String format() {
        return amount + " - " + discount;
    }
}
