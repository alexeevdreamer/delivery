package microarch.delivery.adapters.out.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;
import microarch.delivery.core.application.command.CompleteOrderCommand;
import microarch.delivery.core.application.handler.AssignOrderHandler;
import microarch.delivery.core.application.handler.CompleteOrderHandler;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.model.order.Volume;
import microarch.delivery.core.domain.repository.CourierRepository;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import queues.order.events.OrderEventsProto;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "delivery.assignment-job.enabled=false", "spring.kafka.listener.auto-startup=false",
        "logging.level.org.apache.kafka=WARN", "logging.level.kafka=WARN", "logging.level.state.change.logger=WARN",
        "app.kafka.order-events-topic=test.order.events",
        "spring.datasource.url=jdbc:h2:mem:delivery-output;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect" })
@EmbeddedKafka(partitions = 1, topics = "test.order.events", kraft = true, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@DirtiesContext
class OrderEventsKafkaProducerIntegrationTest {

    private static final String TOPIC = "test.order.events";

    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private CourierRepository couriers;
    @Autowired
    private AssignOrderHandler assignOrder;
    @Autowired
    private CompleteOrderHandler completeOrder;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private JdbcTemplate jdbc;
    private Consumer<String, byte[]> consumer;

    @BeforeEach
    void prepare() {
        jdbc.update("DELETE FROM assignments");
        jdbc.update("DELETE FROM couriers");
        jdbc.update("DELETE FROM orders");
        consumer = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps(UUID.randomUUID().toString(), "false", broker), new StringDeserializer(),
                new ByteArrayDeserializer()).createConsumer();
        broker.consumeFromAnEmbeddedTopic(consumer, true, TOPIC);
    }

    @AfterEach
    void closeConsumer() {
        consumer.close();
    }

    @Test
    void publishesAssignedAndCompletedProtobufEventsOnlyAfterTransactionCommits() throws Exception {
        Order order = createOrder();
        Courier courier = createCourier();

        new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
            assertThat(assignOrder.handle().getValue()).isEqualTo(courier.getId());
            assertThat(completeOrder.handle(new CompleteOrderCommand(courier.getId(), order.getId())).isSuccess())
                    .isTrue();
            assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200))).isEmpty();
        });

        List<ConsumerRecord<String, byte[]>> records = StreamSupport
                .stream(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(10), 2).spliterator(), false).toList();
        assertThat(records).hasSize(2);
        var assigned = records.getFirst();
        var completed = records.getLast();
        assertThat(header(assigned, "event_type")).isEqualTo("OrderAssignedIntegrationEvent");
        assertThat(header(completed, "event_type")).isEqualTo("OrderCompletedIntegrationEvent");
        assertThat(assigned.key()).isEqualTo(order.getId().toString());
        assertThat(completed.key()).isEqualTo(order.getId().toString());
        assertThat(OrderEventsProto.OrderAssignedIntegrationEvent.parseFrom(assigned.value()).getOrderId())
                .isEqualTo(order.getId().toString());
        assertThat(OrderEventsProto.OrderCompletedIntegrationEvent.parseFrom(completed.value()).getOrderId())
                .isEqualTo(order.getId().toString());
        assertThat(UUID.fromString(header(assigned, "event_id")))
                .isNotEqualTo(UUID.fromString(header(completed, "event_id")));
        assertThat(Instant.parse(header(assigned, "occurred_at"))).isBeforeOrEqualTo(Instant.now());
        assertThat(header(completed, "json")).contains(order.getId().toString());
        Order saved = orders.findById(order.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(saved.getDomainEvents()).isEmpty();
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200))).isEmpty();
    }

    @Test
    void rolledBackAssignmentAndCompletionDoNotPublishKafkaMessages() {
        Order order = createOrder();
        Courier courier = createCourier();

        new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
            assertThat(assignOrder.handle().isSuccess()).isTrue();
            assertThat(completeOrder.handle(new CompleteOrderCommand(courier.getId(), order.getId())).isSuccess())
                    .isTrue();
            transaction.setRollbackOnly();
        });

        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(couriers.findById(courier.getId()).orElseThrow().getAssignments()).isEmpty();
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofMillis(500))).isEmpty();
    }

    private Order createOrder() {
        Order order = Order.create(UUID.randomUUID(), Location.create(1, 1).getValue(), Volume.create(3).getValue())
                .getValue();
        orders.add(order);
        return order;
    }

    private Courier createCourier() {
        Courier courier = Courier.create("Alex", Location.create(1, 1).getValue()).getValue();
        couriers.add(courier);
        return courier;
    }

    private static String header(ConsumerRecord<String, byte[]> record, String name) {
        return new String(record.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }
}
