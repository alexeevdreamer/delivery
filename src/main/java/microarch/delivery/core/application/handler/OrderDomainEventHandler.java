package microarch.delivery.core.application.handler;

import microarch.delivery.core.application.port.OrderEventsPublisher;
import microarch.delivery.core.domain.event.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.event.OrderCompletedDomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OrderDomainEventHandler {

    private final OrderEventsPublisher publisher;

    public OrderDomainEventHandler(OrderEventsPublisher publisher) {
        this.publisher = publisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAssigned(OrderAssignedDomainEvent event) {
        publisher.publishAssigned(event.getOrderId(), event.getEventId(), event.getOccurredOnUtc());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCompleted(OrderCompletedDomainEvent event) {
        publisher.publishCompleted(event.getOrderId(), event.getEventId(), event.getOccurredOnUtc());
    }
}
