package microarch.delivery.adapters.in.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import microarch.delivery.adapters.in.http.model.Address;
import microarch.delivery.adapters.in.http.model.CreateCourierResponse;
import microarch.delivery.adapters.in.http.model.CreateOrderResponse;
import microarch.delivery.adapters.in.http.model.Courier;
import microarch.delivery.adapters.in.http.model.Error;
import microarch.delivery.adapters.in.http.model.Location;
import microarch.delivery.adapters.in.http.model.NewCourier;
import microarch.delivery.adapters.in.http.model.NewOrder;
import microarch.delivery.adapters.in.http.model.Order;
import microarch.delivery.core.application.handler.AssignOrderHandler;
import microarch.delivery.core.application.port.OrderEventsPublisher;
import microarch.delivery.support.TestGeoServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "delivery.outbox.enabled=false", "spring.kafka.listener.auto-startup=false",
        "delivery.assignment-job.enabled=false", "spring.datasource.url=jdbc:h2:mem:delivery-http;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect" })
class DeliveryHttpIntegrationTest {

    @MockitoBean
    private OrderEventsPublisher orderEventsPublisher;

    private static TestGeoServer geoServer;

    @DynamicPropertySource
    static void configureGeo(DynamicPropertyRegistry registry) throws java.io.IOException {
        geoServer = new TestGeoServer();
        registry.add("app.grpc.geo-service.host", () -> "localhost");
        registry.add("app.grpc.geo-service.port", geoServer::getPort);
    }

    @AfterAll
    static void stopGeo() throws InterruptedException {
        geoServer.close();
    }

    @Autowired
    private TestRestTemplate http;
    @Autowired
    private AssignOrderHandler assignOrder;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clearDatabase() {
        jdbc.update("DELETE FROM assignments");
        jdbc.update("DELETE FROM couriers");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM outbox");
    }

    @Test
    void servesCreateListMoveAndCompleteEndpoints() {
        ResponseEntity<CreateCourierResponse> courierResponse = http.postForEntity("/api/v1/couriers",
                new NewCourier("Alex"), CreateCourierResponse.class);
        assertThat(courierResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID courierId = courierResponse.getBody().getCourierId();

        UUID orderId = UUID.randomUUID();
        NewOrder newOrder = new NewOrder(orderId, new Address("Russia", "Moscow", "Тестировочная", "1", "2"), 3);
        ResponseEntity<CreateOrderResponse> orderResponse = http.postForEntity("/api/v1/orders", newOrder,
                CreateOrderResponse.class);
        assertThat(orderResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(orderResponse.getBody().getOrderId()).isEqualTo(orderId);

        assertThat(http.getForObject("/api/v1/orders/active", Order[].class))
                .containsExactly(new Order(orderId, new Location(1, 1)));
        assertThat(http.getForObject("/api/v1/couriers", Courier[].class))
                .containsExactly(new Courier(courierId, "Alex", new Location(1, 1)));

        assertThat(http.postForEntity("/api/v1/couriers/" + courierId + "/move", new Location(2, 1), Void.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.getForObject("/api/v1/couriers", Courier[].class))
                .containsExactly(new Courier(courierId, "Alex", new Location(2, 1)));

        assertThat(assignOrder.handle().isSuccess()).isTrue();
        assertThat(http
                .postForEntity("/api/v1/couriers/" + courierId + "/orders/" + orderId + "/complete", null, Void.class)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.getForObject("/api/v1/orders/active", Order[].class)).isEmpty();
    }

    @Test
    void returnsContractErrorsForInvalidInputAndConflicts() {
        ResponseEntity<Error> invalid = http.postForEntity("/api/v1/orders",
                new NewOrder(UUID.randomUUID(), new Address("Russia", "Moscow", "Тестировочная", "1", "2"), null),
                Error.class);
        assertThat(invalid.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(invalid.getBody().getCode()).isEqualTo(400);

        UUID orderId = UUID.randomUUID();
        NewOrder order = new NewOrder(orderId, new Address("Russia", "Moscow", "Тестировочная", "1", "2"), 2);
        assertThat(http.postForEntity("/api/v1/orders", order, CreateOrderResponse.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        ResponseEntity<Error> duplicate = http.postForEntity("/api/v1/orders", order, Error.class);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody().getCode()).isEqualTo(409);

        UUID courierId = http.postForObject("/api/v1/couriers", new NewCourier("Alex"), CreateCourierResponse.class)
                .getCourierId();
        ResponseEntity<Error> tooFar = http.postForEntity("/api/v1/couriers/" + courierId + "/move", new Location(5, 5),
                Error.class);
        assertThat(tooFar.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(http.getForObject("/api/v1/couriers", Courier[].class))
                .containsExactly(new Courier(courierId, "Alex", new Location(1, 1)));
    }

    @Test
    void rejectsInvalidCoordinatesWithoutMovingCourier() {
        UUID courierId = http.postForObject("/api/v1/couriers", new NewCourier("Alex"), CreateCourierResponse.class)
                .getCourierId();

        for (Location location : List.of(new Location(0, 1), new Location(11, 1), new Location(1, 0),
                new Location(1, 11), new Location(null, 1), new Location(1, null))) {
            ResponseEntity<Error> response = http.postForEntity("/api/v1/couriers/" + courierId + "/move", location,
                    Error.class);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody().getCode()).isEqualTo(400);
            assertThat(http.getForObject("/api/v1/couriers", Courier[].class))
                    .containsExactly(new Courier(courierId, "Alex", new Location(1, 1)));
        }
    }

    @Test
    void createsOrderAtLocationReturnedByGeoForTheRequestedStreet() {
        UUID orderId = UUID.randomUUID();
        NewOrder order = new NewOrder(orderId, new Address("Russia", "Moscow", "Серверная", "1", "2"), 2);

        assertThat(http.postForEntity("/api/v1/orders", order, CreateOrderResponse.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(http.getForObject("/api/v1/orders/active", Order[].class))
                .containsExactly(new Order(orderId, new Location(6, 6)));
    }

    @Test
    void doesNotSaveOrderWhenGeoFailsOrReturnsInvalidLocation() {
        for (String street : List.of("unavailable", "missing", "invalid")) {
            NewOrder order = new NewOrder(UUID.randomUUID(), new Address("Russia", "Moscow", street, "1", "2"), 2);

            ResponseEntity<Error> response = http.postForEntity("/api/v1/orders", order, Error.class);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getBody().getCode()).isEqualTo(500);
            assertThat(http.getForObject("/api/v1/orders/active", Order[].class)).isEmpty();
        }
    }
}
