package microarch.delivery.adapters.out.postgres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import microarch.delivery.core.application.OrderAssignmentPersistenceService;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.model.order.Volume;
import microarch.delivery.core.domain.repository.CourierRepository;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest(properties = { "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect" })
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({ JpaOrderRepositoryAdapter.class, JpaCourierRepositoryAdapter.class, OrderAssignmentPersistenceService.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RepositoryIntegrationTest {

    @Autowired
    private OrderRepository orders;

    @Autowired
    private CourierRepository couriers;

    @Autowired
    private OrderAssignmentPersistenceService persistenceService;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clearDatabase() {
        jdbc.update("DELETE FROM assignments");
        jdbc.update("DELETE FROM couriers");
        jdbc.update("DELETE FROM orders");
    }

    @Test
    void savesRestoresAndQueriesOrdersByStatus() {
        Order created = order(1, 1, 2);
        Order assigned = order(2, 2, 3);
        Order completed = order(3, 3, 4);
        assigned.assign().getOrElseThrow();
        completed.assign().getOrElseThrow();
        completed.complete().getOrElseThrow();

        orders.add(created);
        orders.add(assigned);
        orders.add(completed);

        assertThat(orders.findById(created.getId()).orElseThrow().getLocation()).isEqualTo(location(1, 1));
        assertThat(orders.findById(assigned.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(orders.findById(completed.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(orders.findAnyCreated().orElseThrow().getId()).isEqualTo(created.getId());
        assertThat(orders.findAllAssigned()).extracting(Order::getId).containsExactly(assigned.getId());
        assertThat(orders.findAllNotCompleted()).extracting(Order::getId).containsExactlyInAnyOrder(created.getId(),
                assigned.getId());
        assertThat(orders.findById(UUID.randomUUID())).isEmpty();

        created.assign().getOrElseThrow();
        orders.update(created);
        assertThat(orders.findAnyCreated()).isEmpty();
        assertThat(orders.findAllAssigned()).extracting(Order::getId).containsExactlyInAnyOrder(created.getId(),
                assigned.getId());
    }

    @Test
    void savesRestoresCourierLocationAndAssignmentHistory() {
        Courier courier = courier(2, 2);
        couriers.add(courier);
        assertThat(couriers.findById(courier.getId()).orElseThrow().getAssignments()).isEmpty();

        UUID orderId = UUID.randomUUID();
        UUID assignmentId = courier.assignOrder(orderId, volume(5), location(2, 3)).getValue().getId();
        couriers.update(courier);
        Courier assigned = couriers.findById(courier.getId()).orElseThrow();
        assertThat(assigned.getAssignments().getFirst().getStatus()).isEqualTo(AssignmentStatus.ASSIGNED);

        assigned.completeAssignment(orderId).getOrElseThrow();
        assigned.move(location(3, 2)).getOrElseThrow();
        assigned.move(location(4, 2)).getOrElseThrow();
        couriers.update(assigned);

        Courier restored = couriers.findById(courier.getId()).orElseThrow();
        assertThat(restored.getId()).isEqualTo(courier.getId());
        assertThat(restored.getLocation()).isEqualTo(location(4, 2));
        assertThat(restored.getMaxVolume()).isEqualTo(volume(20));
        assertThat(restored.getAssignments()).hasSize(1);
        assertThat(restored.getAssignments().getFirst().getId()).isEqualTo(assignmentId);
        assertThat(restored.getAssignments().getFirst().getOrderId()).isEqualTo(orderId);
        assertThat(restored.getAssignments().getFirst().getStatus()).isEqualTo(AssignmentStatus.COMPLETED);
        assertThat(restored.canTakeOrder(volume(20))).isTrue();
        assertThat(couriers.findAll()).extracting(Courier::getId).containsExactly(courier.getId());
    }

    @Test
    void addAndUpdateRemainDistinctOperations() {
        Order order = order(1, 1, 1);
        Courier courier = courier(1, 1);

        assertThatThrownBy(() -> orders.update(order)).isInstanceOf(java.util.NoSuchElementException.class);
        assertThatThrownBy(() -> couriers.update(courier)).isInstanceOf(java.util.NoSuchElementException.class);
        orders.add(order);
        couriers.add(courier);
        assertThatThrownBy(() -> orders.add(order)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> couriers.add(courier)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void savesBothAggregatesTogetherAndRollsBackIfSecondUpdateFails() {
        Order order = order(3, 3, 2);
        Courier courier = courier(3, 2);
        orders.add(order);
        couriers.add(courier);
        courier.assignOrder(order.getId(), order.getVolume(), order.getLocation()).getValue();
        order.assign().getOrElseThrow();

        persistenceService.saveBoth(order, courier);
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(couriers.findById(courier.getId()).orElseThrow().getAssignments()).hasSize(1);

        Order rollbackOrder = order(4, 4, 1);
        Courier missingCourier = courier(4, 3);
        orders.add(rollbackOrder);
        rollbackOrder.assign().getOrElseThrow();
        assertThatThrownBy(() -> persistenceService.saveBoth(rollbackOrder, missingCourier))
                .isInstanceOf(java.util.NoSuchElementException.class);
        assertThat(orders.findById(rollbackOrder.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    private static Order order(int x, int y, int volume) {
        return Order.create(UUID.randomUUID(), location(x, y), volume(volume)).getValue();
    }

    private static Courier courier(int x, int y) {
        return Courier.create("Alex", location(x, y)).getValue();
    }

    private static Location location(int x, int y) {
        return Location.create(x, y).getValue();
    }

    private static Volume volume(int value) {
        return Volume.create(value).getValue();
    }
}
