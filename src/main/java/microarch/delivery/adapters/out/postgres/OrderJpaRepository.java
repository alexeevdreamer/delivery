package microarch.delivery.adapters.out.postgres;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import microarch.delivery.core.domain.model.order.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

interface OrderJpaRepository extends JpaRepository<OrderRecord, UUID> {

    Optional<OrderRecord> findFirstByStatusOrderByIdAsc(OrderStatus status);

    List<OrderRecord> findAllByStatus(OrderStatus status);

    List<OrderRecord> findAllByStatusIn(Collection<OrderStatus> statuses);
}
