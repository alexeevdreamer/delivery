package microarch.delivery.core.application.handler;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.UnitResult;
import microarch.delivery.core.application.OrderAssignmentPersistenceService;
import microarch.delivery.core.application.command.CompleteOrderCommand;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.repository.CourierRepository;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompleteOrderHandler {

    private final CourierRepository couriers;
    private final OrderRepository orders;
    private final OrderAssignmentPersistenceService persistenceService;

    public CompleteOrderHandler(CourierRepository couriers, OrderRepository orders,
            OrderAssignmentPersistenceService persistenceService) {
        this.couriers = couriers;
        this.orders = orders;
        this.persistenceService = persistenceService;
    }

    @Transactional
    public UnitResult<Error> handle(CompleteOrderCommand command) {
        if (command == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("command"));
        }
        Error error = Guard.combine(Guard.againstNullOrEmpty(command.courierId(), "courierId"),
                Guard.againstNullOrEmpty(command.orderId(), "orderId"));
        if (error != null) {
            return UnitResult.failure(error);
        }
        Courier courier = couriers.findById(command.courierId()).orElse(null);
        if (courier == null) {
            return UnitResult.failure(GeneralErrors.notFound("courier", command.courierId()));
        }
        Order order = orders.findById(command.orderId()).orElse(null);
        if (order == null) {
            return UnitResult.failure(GeneralErrors.notFound("order", command.orderId()));
        }
        UnitResult<Error> completion = courier.completeAssignment(command.orderId());
        if (completion.isFailure()) {
            return completion;
        }
        completion = order.complete();
        if (completion.isFailure()) {
            return completion;
        }
        persistenceService.saveBoth(order, courier);
        return UnitResult.success();
    }
}
