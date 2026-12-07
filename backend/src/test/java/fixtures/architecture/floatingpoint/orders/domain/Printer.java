package fixtures.architecture.floatingpoint.orders.domain;

/** Violation: no floating point in the signature, but a call takes a double. */
public class Printer {

    public String print(long cents) {
        return String.valueOf(cents / 100.0);
    }
}
