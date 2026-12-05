package microarch.delivery.core.application.handler;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.UUID;
import microarch.delivery.core.application.command.CreateOrderCommand;
import org.junit.jupiter.api.Test;

class CreateOrderHandlerTest {

    @Test
    void rejectsMissingAddressWhileCreatingCommand() {
        var result = CreateOrderCommand.create(UUID.randomUUID(), "Russia", "Moscow", "", "1", "2", 3);

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    void rejectsInvalidVolumeWhileCreatingCommand() {
        var result = CreateOrderCommand.create(UUID.randomUUID(), "Russia", "Moscow", "Tverskaya", "1", "2", 0);

        assertThat(result.isFailure()).isTrue();
    }
}
