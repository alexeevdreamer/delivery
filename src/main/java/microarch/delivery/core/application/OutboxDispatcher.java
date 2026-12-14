package microarch.delivery.core.application;

import microarch.delivery.core.application.port.OutboxStore;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxDispatcher {

    private final OutboxStore outbox;
    private final ApplicationEventPublisher events;

    public OutboxDispatcher(OutboxStore outbox, ApplicationEventPublisher events) {
        this.outbox = outbox;
        this.events = events;
    }

    /** One locked event per transaction: a failed send leaves the row available for retry. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean dispatchNext() {
        var event = outbox.lockNext();
        if (event.isEmpty()) {
            return false;
        }
        events.publishEvent(event.get());
        outbox.remove(event.get().getEventId());
        return true;
    }
}
