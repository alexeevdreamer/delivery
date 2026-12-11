package microarch.delivery.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.UUID;
import libs.errs.Result;
import microarch.delivery.core.application.command.CompleteOrderCommand;
import microarch.delivery.core.application.command.CreateCourierCommand;
import microarch.delivery.core.application.command.CreateOrderCommand;
import microarch.delivery.core.application.command.MoveCourierCommand;
import microarch.delivery.core.application.handler.AssignOrderHandler;
import microarch.delivery.core.application.handler.CompleteOrderHandler;
import microarch.delivery.core.application.handler.CreateCourierHandler;
import microarch.delivery.core.application.handler.CreateOrderHandler;
import microarch.delivery.core.application.handler.GetAllCouriersHandler;
import microarch.delivery.core.application.handler.GetNotCompletedOrdersHandler;
import microarch.delivery.core.application.handler.MoveCourierHandler;
import microarch.delivery.core.application.port.GeoService;
import microarch.delivery.core.application.port.OrderEventsPublisher;
import microarch.delivery.core.application.query.CourierDto;
import microarch.delivery.core.application.query.LocationDto;
import microarch.delivery.core.application.query.OrderDto;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.model.order.Volume;
import microarch.delivery.core.domain.repository.CourierRepository;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = { "delivery.outbox.enabled=false",
        "spring.kafka.listener.auto-startup=false", "delivery.assignment-job.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:delivery-use-cases;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect" })
class UseCaseIntegrationTest {

    @MockitoBean
    private GeoService geoService;

    @MockitoBean
    private OrderEventsPublisher orderEventsPublisher;

    @Autowired
    private CreateOrderHandler createOrder;
    @Autowired
    private CreateCourierHandler createCourier;
    @Autowired
    private MoveCourierHandler moveCourier;
    @Autowired
    private AssignOrderHandler assignOrder;
    @Autowired
    private CompleteOrderHandler completeOrder;
    @Autowired
    private GetAllCouriersHandler getAllCouriers;
    @Autowired
    private GetNotCompletedOrdersHandler getNotCompletedOrders;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private CourierRepository couriers;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clearDatabase() {
        when(geoService.getLocation(any())).thenReturn(Result.success(location(4, 5)));
        jdbc.update("DELETE FROM assignments");
        jdbc.update("DELETE FROM couriers");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM outbox");
    }

    @Test
    void createsOrdersAndCouriersAndReturnsMapData() {
        UUID orderId = UUID.randomUUID();
        assertThat(createOrder.handle(orderCommand(orderId, 3)).getValue()).isEqualTo(orderId);
        UUID courierId = createCourier.handle(courierCommand("Alex")).getValue();

        Order savedOrder = orders.findById(orderId).orElseThrow();
        assertThat(savedOrder.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(savedOrder.getLocation()).isEqualTo(location(4, 5));
        assertThat(getNotCompletedOrders.handle()).containsExactly(new OrderDto(orderId,
                new LocationDto(savedOrder.getLocation().getX(), savedOrder.getLocation().getY())));
        assertThat(getAllCouriers.handle()).containsExactly(new CourierDto(courierId, "Alex", new LocationDto(1, 1)));

        assertThat(createOrder.handle(orderCommand(orderId, 3)).getError().getCode()).isEqualTo("order.already.exists");
        assertThat(orders.findById(orderId).orElseThrow().getLocation()).isEqualTo(savedOrder.getLocation());
    }

    @Test
    void assignsThenCompletesOrderAndPersistsBothAggregates() {
        UUID courierId = createCourier.handle(courierCommand("Alex")).getValue();
        UUID orderId = UUID.randomUUID();
        orders.add(Order.create(orderId, location(1, 1), Volume.create(3).getValue()).getValue());

        assertThat(assignOrder.handle().getValue()).isEqualTo(courierId);
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(couriers.findById(courierId).orElseThrow().getAssignments()).hasSize(1);
        assertThat(getNotCompletedOrders.handle()).containsExactly(new OrderDto(orderId, new LocationDto(1, 1)));

        assertThat(completeOrder.handle(new CompleteOrderCommand(courierId, orderId)).isSuccess()).isTrue();
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(couriers.findById(courierId).orElseThrow().getAssignments().getFirst().getStatus())
                .isEqualTo(AssignmentStatus.COMPLETED);
        assertThat(getNotCompletedOrders.handle()).isEmpty();
    }

    @Test
    void rejectsInvalidMovementAndPrematureCompletionWithoutSavingChanges() {
        UUID courierId = createCourier.handle(courierCommand("Alex")).getValue();
        UUID orderId = UUID.randomUUID();
        orders.add(Order.create(orderId, location(3, 1), Volume.create(2).getValue()).getValue());

        assertThat(moveCourier.handle(MoveCourierCommand.create(courierId, 3, 1).getValue()).isFailure()).isTrue();
        assertThat(couriers.findById(courierId).orElseThrow().getLocation()).isEqualTo(location(1, 1));
        assertThat(moveCourier.handle(MoveCourierCommand.create(courierId, 2, 1).getValue()).isSuccess()).isTrue();
        assertThat(couriers.findById(courierId).orElseThrow().getLocation()).isEqualTo(location(2, 1));

        assertThat(assignOrder.handle().isSuccess()).isTrue();
        assertThat(moveCourier.handle(MoveCourierCommand.create(courierId, 1, 1).getValue()).isSuccess()).isTrue();
        assertThat(completeOrder.handle(new CompleteOrderCommand(courierId, orderId)).isFailure()).isTrue();
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(couriers.findById(courierId).orElseThrow().getAssignments().getFirst().getStatus())
                .isEqualTo(AssignmentStatus.ASSIGNED);
    }

    private static Location location(int x, int y) {
        return Location.create(x, y).getValue();
    }

    private static CreateOrderCommand orderCommand(UUID id, int volume) {
        return CreateOrderCommand.create(id, "Russia", "Moscow", "Tverskaya", "1", "2", volume).getValue();
    }

    private static CreateCourierCommand courierCommand(String name) {
        return CreateCourierCommand.create(name).getValue();
    }
}
