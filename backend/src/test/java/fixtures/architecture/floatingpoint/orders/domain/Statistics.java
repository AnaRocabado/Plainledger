package fixtures.architecture.floatingpoint.orders.domain;

import java.util.DoubleSummaryStatistics;
import java.util.OptionalDouble;

/** Violations: JDK types built on double. */
public class Statistics {

    private final DoubleSummaryStatistics summary = new DoubleSummaryStatistics();

    public OptionalDouble mean() {
        return OptionalDouble.empty();
    }

    public long count() {
        return summary.getCount();
    }
}
