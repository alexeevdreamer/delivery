package microarch.delivery.adapters.in.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.model.order.Volume;
import microarch.delivery.core.domain.repository.OrderRepository;
import microarch.delivery.support.TestGeoServer;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import queues.basket.events.BasketEventsProto;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = { "delivery.outbox.enabled=false",
        "delivery.assignment-job.enabled=false", "spring.kafka.listener.auto-startup=true",
        "logging.level.org.apache.kafka=WARN", "logging.level.kafka=WARN", "logging.level.state.change.logger=WARN",
        "spring.kafka.consumer.group-id=delivery-module10-test", "app.kafka.basket-events-topic=basket.events",
        "spring.datasource.url=jdbc:h2:mem:delivery-basket;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect" })
@EmbeddedKafka(partitions = 1, topics = "basket.events", kraft = true, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@DirtiesContext
class BasketEventsConsumerIntegrationTest {

    private static final String TOPIC = "basket.events";
    private static TestGeoServer geoServer;

    @Autowired
    private KafkaTemplate<String, byte[]> kafka;
    @Autowired
    private KafkaListenerEndpointRegistry listeners;
    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configureGeo(DynamicPropertyRegistry registry) throws IOException {
        geoServer = new TestGeoServer();
        registry.add("app.grpc.geo-service.host", () -> "localhost");
        registry.add("app.grpc.geo-service.port", geoServer::getPort);
    }

    @AfterAll
    static void stopGeo() throws InterruptedException {
        geoServer.close();
    }

    @BeforeEach
    void prepare() {
        ContainerTestUtils.waitForAssignment(listeners.getListenerContainer("basket-events"), 1);
        jdbc.update("DELETE FROM assignments");
        jdbc.update("DELETE FROM couriers");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM outbox");
        geoServer.failNextRequests(0);
    }

    @Test
    void createsOrderThroughGeoAndAcknowledgesRedeliveryWithoutCreatingDuplicate() throws Exception {
        UUID basketId = UUID.randomUUID();
        byte[] payload = event(basketId).toByteArray();

        awaitCommitted(send(payload, "BasketConfirmedIntegrationEvent"));

        var order = orders.findById(basketId).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getLocation()).isEqualTo(Location.create(6, 6).getValue());
        assertThat(order.getVolume()).isEqualTo(Volume.create(3).getValue());
        int geoRequests = geoServer.getRequestCount();

        awaitCommitted(send(payload, "BasketConfirmedIntegrationEvent"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isEqualTo(1);
        assertThat(geoServer.getRequestCount()).isEqualTo(geoRequests);
    }

    @Test
    void retriesTransientGeoFailureAndCommitsAfterOrderIsSaved() throws Exception {
        UUID basketId = UUID.randomUUID();
        int geoRequests = geoServer.getRequestCount();
        geoServer.failNextRequests(1);

        awaitCommitted(send(event(basketId).toByteArray(), "BasketConfirmedIntegrationEvent"));

        assertThat(orders.findById(basketId).orElseThrow().getLocation()).isEqualTo(Location.create(6, 6).getValue());
        assertThat(geoServer.getRequestCount()).isEqualTo(geoRequests + 2);
    }

    @Test
    void skipsInvalidAndUnrelatedEventsThenProcessesTheNextValidBasket() throws Exception {
        var valid = event(UUID.randomUUID());
        for (byte[] payload : List.of(new byte[] { (byte) 0xff },
                valid.toBuilder().setBasketId("not-a-uuid").build().toByteArray(),
                valid.toBuilder().clearAddress().build().toByteArray(),
                valid.toBuilder().setVolume(0).build().toByteArray(),
                valid.toBuilder().setAddress(valid.getAddress().toBuilder().setStreet("")).build().toByteArray())) {
            send(payload, "BasketConfirmedIntegrationEvent");
        }
        send(new byte[] { (byte) 0xff }, "AnotherIntegrationEvent");
        UUID basketId = UUID.randomUUID();

        awaitCommitted(send(event(basketId).toByteArray(), "BasketConfirmedIntegrationEvent"));

        assertThat(orders.findById(basketId)).isPresent();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isEqualTo(1);
    }

    private RecordMetadata send(byte[] payload, String eventType) throws Exception {
        ProducerRecord<String, byte[]> record = new ProducerRecord<>(TOPIC, UUID.randomUUID().toString(), payload);
        record.headers().add("event_type", eventType.getBytes(StandardCharsets.UTF_8));
        return kafka.send(record).get(10, TimeUnit.SECONDS).getRecordMetadata();
    }

    private void awaitCommitted(RecordMetadata record) {
        try (AdminClient admin = AdminClient
                .create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString()))) {
            await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
                var offsets = admin.listConsumerGroupOffsets("delivery-module10-test").partitionsToOffsetAndMetadata()
                        .get(5, TimeUnit.SECONDS);
                var offset = offsets.get(new TopicPartition(record.topic(), record.partition()));
                assertThat(offset).isNotNull();
                assertThat(offset.offset()).isGreaterThanOrEqualTo(record.offset() + 1);
            });
        }
    }

    private static BasketEventsProto.BasketConfirmedIntegrationEvent event(UUID basketId) {
        return BasketEventsProto.BasketConfirmedIntegrationEvent
                .newBuilder().setBasketId(basketId.toString()).setAddress(BasketEventsProto.Address.newBuilder()
                        .setCountry("Россия").setCity("Москва").setStreet("Серверная").setHouse("1").setApartment("2"))
                .setVolume(3).build();
    }
}
