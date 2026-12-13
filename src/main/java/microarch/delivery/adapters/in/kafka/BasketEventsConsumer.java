package microarch.delivery.adapters.in.kafka;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import com.google.protobuf.InvalidProtocolBufferException;
import microarch.delivery.core.application.command.CreateOrderCommand;
import microarch.delivery.core.application.handler.CreateOrderHandler;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import queues.basket.events.BasketEventsProto;

@Component
public class BasketEventsConsumer {

    private static final Logger log = LoggerFactory.getLogger(BasketEventsConsumer.class);
    private static final String EVENT_TYPE = "BasketConfirmedIntegrationEvent";
    private final CreateOrderHandler createOrder;

    public BasketEventsConsumer(CreateOrderHandler createOrder) {
        this.createOrder = createOrder;
    }

    @KafkaListener(id = "basket-events", topics = "${app.kafka.basket-events-topic}", groupId = "${spring.kafka.consumer.group-id}")
    public void consume(ConsumerRecord<String, byte[]> record) {
        Header eventType = record.headers().lastHeader("event_type");
        if (eventType != null && eventType.value() != null
                && !EVENT_TYPE.equals(new String(eventType.value(), StandardCharsets.UTF_8))) {
            log.debug("Skipping unrelated basket event at {}-{}:{}", record.topic(), record.partition(),
                    record.offset());
            return;
        }
        if (record.value() == null || record.value().length == 0) {
            throw new InvalidBasketEventException("Basket event body is required");
        }
        BasketEventsProto.BasketConfirmedIntegrationEvent event;
        try {
            event = BasketEventsProto.BasketConfirmedIntegrationEvent.parseFrom(record.value());
        } catch (InvalidProtocolBufferException ex) {
            throw new InvalidBasketEventException("Invalid basket event Protobuf", ex);
        }
        UUID orderId;
        try {
            orderId = UUID.fromString(event.getBasketId());
        } catch (IllegalArgumentException ex) {
            throw new InvalidBasketEventException("Basket ID must be a UUID", ex);
        }
        if (!event.hasAddress()) {
            throw new InvalidBasketEventException("Basket address is required");
        }
        var address = event.getAddress();
        var command = CreateOrderCommand.create(orderId, address.getCountry(), address.getCity(), address.getStreet(),
                address.getHouse(), address.getApartment(), event.getVolume());
        if (command.isFailure()) {
            throw new InvalidBasketEventException("Invalid basket event: " + command.getError().getCode());
        }
        var result = createOrder.handle(command.getValue());
        if (result.isFailure()) {
            if ("order.already.exists".equals(result.getError().getCode())) {
                log.debug("Order {} already exists; basket event acknowledged", orderId);
                return;
            }
            // Throw so the container retries instead of acknowledging an unsaved order.
            throw new IllegalStateException("Basket order creation failed: " + result.getError().getCode());
        }
        log.info("Created order {} from basket event", result.getValue());
    }
}
