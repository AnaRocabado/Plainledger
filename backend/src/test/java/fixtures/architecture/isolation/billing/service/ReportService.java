package fixtures.architecture.isolation.billing.service;

import fixtures.architecture.isolation.orders.OrderJob;
import fixtures.architecture.isolation.orders.config.OrderSettings;

/** Violations: uses another feature's root class and a package that is neither service nor domain. */
public class ReportService {

    private final OrderSettings settings = new OrderSettings();
    private final OrderJob job = new OrderJob();

    public String report() {
        return settings.prefix() + job.run();
    }
}
