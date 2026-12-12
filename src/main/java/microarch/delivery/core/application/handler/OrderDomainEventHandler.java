package microarch.delivery.core.application.handler;

import microarch.delivery.core.application.port.OrderEventsPublisher;
import microarch.delivery.core.domain.event.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.event.OrderCompletedDomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.context.event.EventListener;

@Component
public class OrderDomainEventHandler {

    private final OrderEventsPublisher publisher;

    public OrderDomainEventHandler(OrderEventsPublisher publisher) {
        this.publisher = publisher;
    }

    @EventListener
    public void onAssigned(OrderAssignedDomainEvent event) {
        publisher.publishAssigned(event.getOrderId(), event.getEventId(), event.getOccurredOnUtc());
    }

    @EventListener
    public void onCompleted(OrderCompletedDomainEvent event) {
        publisher.publishCompleted(event.getOrderId(), event.getEventId(), event.getOccurredOnUtc());
    }
}
