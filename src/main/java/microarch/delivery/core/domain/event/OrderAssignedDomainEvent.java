package microarch.delivery.core.domain.event;

import java.util.UUID;
import java.time.Instant;
import libs.ddd.DomainEvent;

public final class OrderAssignedDomainEvent extends DomainEvent {

    private final UUID orderId;

    public OrderAssignedDomainEvent(UUID orderId) {
        super(orderId);
        this.orderId = orderId;
    }

    public OrderAssignedDomainEvent(UUID orderId, UUID eventId, Instant occurredAt) {
        super(orderId, eventId, occurredAt);
        this.orderId = orderId;
    }

    public UUID getOrderId() {
        return orderId;
    }
}
