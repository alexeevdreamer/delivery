package microarch.delivery.adapters.out.postgres;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class JpaOrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository records;

    public JpaOrderRepositoryAdapter(OrderJpaRepository records) {
        this.records = records;
    }

    @Override
    @Transactional
    public void add(Order order) {
        Objects.requireNonNull(order, "order");
        if (records.existsById(order.getId())) {
            throw new IllegalStateException("Order already exists: " + order.getId());
        }
        records.save(new OrderRecord(order));
    }

    @Override
    @Transactional
    public void update(Order order) {
        Objects.requireNonNull(order, "order");
        OrderRecord record = records.findById(order.getId())
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + order.getId()));
        record.update(order);
    }

    @Override
    public Optional<Order> findById(UUID id) {
        Objects.requireNonNull(id, "id");
        return records.findById(id).map(OrderRecord::toDomain);
    }

    @Override
    public Optional<Order> findAnyCreated() {
        return records.findFirstByStatusOrderByIdAsc(OrderStatus.CREATED).map(OrderRecord::toDomain);
    }

    @Override
    public List<Order> findAllAssigned() {
        return records.findAllByStatus(OrderStatus.ASSIGNED).stream().map(OrderRecord::toDomain).toList();
    }

    @Override
    public List<Order> findAllNotCompleted() {
        return records.findAllByStatusIn(List.of(OrderStatus.CREATED, OrderStatus.ASSIGNED)).stream()
                .map(OrderRecord::toDomain).toList();
    }
}
