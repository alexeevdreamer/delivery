package microarch.delivery.adapters.in.job;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import libs.errs.Result;
import microarch.delivery.core.application.handler.AssignOrderHandler;
import org.junit.jupiter.api.Test;

class AssignOrderJobTest {

    @Test
    void delegatesEachRunToAssignOrderUseCase() {
        AssignOrderHandler handler = mock(AssignOrderHandler.class);
        when(handler.handle()).thenReturn(Result.success(UUID.randomUUID()));

        new AssignOrderJob(handler).assign();

        verify(handler).handle();
    }
}
