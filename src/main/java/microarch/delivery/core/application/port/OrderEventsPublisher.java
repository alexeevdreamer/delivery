package microarch.delivery.core.application.port;

import java.time.Instant;
import java.util.UUID;

/** Sends committed order notifications without exposing Kafka to application handlers. */
public interface OrderEventsPublisher {

    void publishAssigned(UUID orderId, UUID eventId, Instant occurredAt);

    void publishCompleted(UUID orderId, UUID eventId, Instant occurredAt);
}
