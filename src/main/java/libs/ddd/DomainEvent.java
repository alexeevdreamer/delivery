package libs.ddd;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.Instant;
import java.util.UUID;
import java.util.Objects;

@Getter
public abstract class DomainEvent extends ApplicationEvent {
    private final UUID eventId;
    private final Instant occurredOnUtc;

    public DomainEvent(Object source) {
        this(source, UUID.randomUUID(), Instant.now());
    }

    protected DomainEvent(Object source, UUID eventId, Instant occurredOnUtc) {
        super(source);
        this.eventId = Objects.requireNonNull(eventId, "eventId");
        this.occurredOnUtc = Objects.requireNonNull(occurredOnUtc, "occurredOnUtc");
    }

    // Fake Ctr for Jackson / JPA
    protected DomainEvent() {
        this("default");
    }

    @JsonIgnore
    @Override
    public Object getSource() {
        return super.getSource();
    }
}
