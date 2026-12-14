package microarch.delivery.core.application.port;

import java.util.Optional;
import java.util.UUID;
import libs.ddd.DomainEvent;

/** Durable domain events; all operations participate in the caller's database transaction. */
public interface OutboxStore {

    void append(DomainEvent event);

    Optional<DomainEvent> lockNext();

    void remove(UUID eventId);
}
