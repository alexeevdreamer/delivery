package microarch.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.util.List;
import java.util.UUID;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.Volume;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class DefaultDomainEventPublisherTest {

    @Test
    void clearsDispatchedEventsSoPublishingSameAggregateAgainDoesNotReplayHistory() {
        Order order = Order.create(UUID.randomUUID(), Location.create(1, 1).getValue(), Volume.create(3).getValue())
                .getValue();
        order.assign().getOrElseThrow();
        order.complete().getOrElseThrow();
        var events = order.getDomainEvents();
        ApplicationEventPublisher applicationEvents = mock(ApplicationEventPublisher.class);
        DefaultDomainEventPublisher publisher = new DefaultDomainEventPublisher(applicationEvents);

        publisher.publish(List.of(order));
        publisher.publish(List.of(order));

        verify(applicationEvents).publishEvent(events.getFirst());
        verify(applicationEvents).publishEvent(events.getLast());
        verifyNoMoreInteractions(applicationEvents);
        assertThat(order.getDomainEvents()).isEmpty();
    }
}
