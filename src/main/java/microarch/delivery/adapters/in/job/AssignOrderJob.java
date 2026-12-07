package microarch.delivery.adapters.in.job;

import microarch.delivery.core.application.handler.AssignOrderHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "delivery.assignment-job.enabled", havingValue = "true", matchIfMissing = true)
public class AssignOrderJob {

    private static final Logger log = LoggerFactory.getLogger(AssignOrderJob.class);
    private final AssignOrderHandler assignOrder;

    public AssignOrderJob(AssignOrderHandler assignOrder) {
        this.assignOrder = assignOrder;
    }

    @Scheduled(fixedRate = 1_000)
    public void assign() {
        var result = assignOrder.handle();
        if (result.isSuccess()) {
            log.info("Assigned order to courier {}", result.getValue());
        } else if (!"order.none.created".equals(result.getError().getCode())) {
            log.debug("Order assignment skipped: {}", result.getError());
        }
    }
}
