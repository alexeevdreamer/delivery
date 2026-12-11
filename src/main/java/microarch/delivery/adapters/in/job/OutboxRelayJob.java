package microarch.delivery.adapters.in.job;

import microarch.delivery.core.application.OutboxDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "delivery.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelayJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayJob.class);
    private final OutboxDispatcher dispatcher;
    private final int batchSize;

    public OutboxRelayJob(OutboxDispatcher dispatcher, @Value("${delivery.outbox.batch-size:100}") int batchSize) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("Outbox batch size must be positive");
        }
        this.dispatcher = dispatcher;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${delivery.outbox.fixed-delay-millis:1000}")
    public void relay() {
        try {
            for (int sent = 0; sent < batchSize; sent++) {
                if (!dispatcher.dispatchNext()) {
                    return;
                }
            }
        } catch (RuntimeException ex) {
            log.error("Outbox delivery failed; pending event will be retried on the next run", ex);
        }
    }
}
