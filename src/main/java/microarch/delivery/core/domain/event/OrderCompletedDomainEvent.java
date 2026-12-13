package microarch.delivery.core.domain.event;

import java.util.UUID;
import libs.ddd.DomainEvent;

public final class OrderCompletedDomainEvent extends DomainEvent {

    private final UUID orderId;

    public OrderCompletedDomainEvent(UUID orderId) {
        super(orderId);
        this.orderId = orderId;
    }

    public UUID getOrderId() {
        return orderId;
    }
}
