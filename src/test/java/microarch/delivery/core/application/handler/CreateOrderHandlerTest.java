package microarch.delivery.core.application.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.UUID;
import microarch.delivery.core.application.OrderLocationProvider;
import microarch.delivery.core.application.command.CreateOrderCommand;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.junit.jupiter.api.Test;

class CreateOrderHandlerTest {

    private final OrderRepository orders = mock(OrderRepository.class);
    private final OrderLocationProvider locations = mock(OrderLocationProvider.class);
    private final CreateOrderHandler handler = new CreateOrderHandler(orders, locations);

    @Test
    void rejectsMissingAddressBeforeUsingRepositoryOrLocationProvider() {
        var result = handler.handle(new CreateOrderCommand(UUID.randomUUID(), "Russia", "Moscow", "", "1", "2", 3));

        assertThat(result.isFailure()).isTrue();
        verifyNoInteractions(orders, locations);
    }

    @Test
    void rejectsInvalidVolumeBeforeUsingRepositoryOrLocationProvider() {
        var result = handler
                .handle(new CreateOrderCommand(UUID.randomUUID(), "Russia", "Moscow", "Tverskaya", "1", "2", 0));

        assertThat(result.isFailure()).isTrue();
        verifyNoInteractions(orders, locations);
    }
}
