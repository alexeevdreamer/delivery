package microarch.delivery.core.application.handler;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import libs.ddd.DomainEventPublisher;
import libs.errs.Error;
import libs.errs.Result;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.repository.CourierRepository;
import microarch.delivery.core.domain.repository.OrderRepository;
import microarch.delivery.core.domain.service.OrderDispatchService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssignOrderHandler {

    private final OrderRepository orders;
    private final CourierRepository couriers;
    private final OrderDispatchService dispatchService;
    private final DomainEventPublisher events;

    public AssignOrderHandler(OrderRepository orders, CourierRepository couriers, OrderDispatchService dispatchService,
            DomainEventPublisher events) {
        this.orders = orders;
        this.couriers = couriers;
        this.dispatchService = dispatchService;
        this.events = events;
    }

    @Transactional
    public Result<UUID, Error> handle() {
        Optional<Order> order = orders.findAnyCreated();
        if (order.isEmpty()) {
            return Result.failure(Error.of("order.none.created", "No created order is available"));
        }
        List<Courier> availableCouriers = couriers.findAll();
        Result<Courier, Error> assignment = dispatchService.dispatch(order.get(), availableCouriers);
        if (assignment.isFailure()) {
            return Result.failure(assignment.getError());
        }
        orders.update(order.get());
        couriers.update(assignment.getValue());
        events.publish(List.of(order.get()));
        return Result.success(assignment.getValue().getId());
    }
}
