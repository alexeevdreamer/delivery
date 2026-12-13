package microarch.delivery.adapters.out.kafka;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import com.google.protobuf.Message;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.util.JsonFormat;
import microarch.delivery.ApplicationProperties;
import microarch.delivery.core.application.port.OrderEventsPublisher;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import queues.order.events.OrderEventsProto;

@Component
public class OrderEventsKafkaProducer implements OrderEventsPublisher {

    private final KafkaTemplate<String, byte[]> kafka;
    private final String topic;
    private final long timeoutMillis;

    public OrderEventsKafkaProducer(KafkaTemplate<String, byte[]> kafka, ApplicationProperties properties) {
        this.kafka = kafka;
        this.topic = properties.getKafka().getOrderEventsTopic();
        this.timeoutMillis = properties.getKafka().getPublishTimeoutMillis();
    }

    @Override
    public void publishAssigned(UUID orderId, UUID eventId, Instant occurredAt) {
        send(orderId, eventId, occurredAt,
                OrderEventsProto.OrderAssignedIntegrationEvent.newBuilder().setOrderId(orderId.toString()).build());
    }

    @Override
    public void publishCompleted(UUID orderId, UUID eventId, Instant occurredAt) {
        send(orderId, eventId, occurredAt,
                OrderEventsProto.OrderCompletedIntegrationEvent.newBuilder().setOrderId(orderId.toString()).build());
    }

    private void send(UUID orderId, UUID eventId, Instant occurredAt, Message event) {
        ProducerRecord<String, byte[]> record = new ProducerRecord<>(topic, orderId.toString(), event.toByteArray());
        addHeader(record, "event_id", eventId.toString());
        addHeader(record, "event_type", event.getDescriptorForType().getName());
        addHeader(record, "occurred_at", occurredAt.toString());
        try {
            addHeader(record, "json", JsonFormat.printer().omittingInsignificantWhitespace().print(event));
            kafka.send(record).get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing order event", ex);
        } catch (ExecutionException | TimeoutException | InvalidProtocolBufferException ex) {
            throw new IllegalStateException("Failed to publish order event " + eventId, ex);
        }
    }

    private static void addHeader(ProducerRecord<String, byte[]> record, String name, String value) {
        record.headers().add(name, value.getBytes(StandardCharsets.UTF_8));
    }
}
