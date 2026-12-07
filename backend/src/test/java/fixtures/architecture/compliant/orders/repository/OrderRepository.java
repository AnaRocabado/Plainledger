package fixtures.architecture.compliant.orders.repository;

import fixtures.architecture.compliant.orders.domain.Order;
import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface OrderRepository extends Repository<Order, String> {

    Optional<Order> findById(String id);
}
