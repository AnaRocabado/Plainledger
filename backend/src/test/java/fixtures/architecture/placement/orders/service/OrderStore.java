package fixtures.architecture.placement.orders.service;

import org.springframework.data.repository.Repository;

/** Violation: a Spring Data repository outside a repository package. */
public interface OrderStore extends Repository<String, String> {}
