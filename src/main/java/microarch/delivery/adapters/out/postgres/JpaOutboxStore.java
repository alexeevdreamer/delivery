package microarch.delivery.adapters.out.postgres;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import libs.ddd.DomainEvent;
import microarch.delivery.core.application.port.OutboxStore;
import microarch.delivery.core.domain.event.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.event.OrderCompletedDomainEvent;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class JpaOutboxStore implements OutboxStore {

    private final OutboxJpaRepository records;
    private final ObjectMapper json;

    public JpaOutboxStore(OutboxJpaRepository records, ObjectMapper json) {
        this.records = records;
        this.json = json;
    }

    @Override
    public void append(DomainEvent event) {
        String type;
        UUID orderId;
        if (event instanceof OrderAssignedDomainEvent assigned) {
            type = "order.assigned.v1";
            orderId = assigned.getOrderId();
        } else if (event instanceof OrderCompletedDomainEvent completed) {
            type = "order.completed.v1";
            orderId = completed.getOrderId();
        } else {
            throw new IllegalArgumentException("Unsupported outbox domain event: " + event.getClass().getName());
        }
        try {
            String payload = json
                    .writeValueAsString(new EventPayload(event.getEventId(), event.getOccurredOnUtc(), orderId));
            records.save(new OutboxRecord(event.getEventId(), type, payload, event.getOccurredOnUtc()));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize outbox event", ex);
        }
    }

    @Override
    public Optional<DomainEvent> lockNext() {
        return records.findFirstByOrderBySequenceAsc().map(this::restore);
    }

    @Override
    public void remove(UUID eventId) {
        if (records.deleteByEventId(eventId) != 1) {
            throw new IllegalStateException("Outbox event not found: " + eventId);
        }
    }

    private DomainEvent restore(OutboxRecord record) {
        try {
            EventPayload payload = json.readValue(record.getPayload(), EventPayload.class);
            if (!record.getEventId().equals(payload.eventId())) {
                throw new IllegalStateException("Outbox event identity does not match payload");
            }
            // Only known versioned event types are deserialized; no class names from persisted data are loaded.
            return switch (record.getEventType()) {
            case "order.assigned.v1" -> new OrderAssignedDomainEvent(payload.orderId(), payload.eventId(),
                    payload.occurredAt());
            case "order.completed.v1" -> new OrderCompletedDomainEvent(payload.orderId(), payload.eventId(),
                    payload.occurredAt());
            default -> throw new IllegalStateException("Unknown outbox event type: " + record.getEventType());
            };
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot deserialize outbox event " + record.getEventId(), ex);
        }
    }

    private record EventPayload(UUID eventId, Instant occurredAt, UUID orderId) {
        private EventPayload {
            Objects.requireNonNull(eventId, "eventId");
            Objects.requireNonNull(occurredAt, "occurredAt");
            Objects.requireNonNull(orderId, "orderId");
        }
    }
}
