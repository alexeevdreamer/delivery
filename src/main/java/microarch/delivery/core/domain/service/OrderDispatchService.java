package microarch.delivery.core.domain.service;

import java.util.Comparator;
import java.util.List;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import libs.errs.UnitResult;
import microarch.delivery.core.domain.model.courier.Assignment;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;

/** Selects a courier for one order using the current position and available capacity. */
public final class OrderDispatchService {

    public Result<Courier, Error> dispatch(Order order, List<Courier> couriers) {
        if (order == null) {
            return Result.failure(GeneralErrors.valueIsRequired("order"));
        }
        if (couriers == null) {
            return Result.failure(GeneralErrors.valueIsRequired("couriers"));
        }
        if (order.getStatus() != OrderStatus.CREATED) {
            return Result.failure(Error.of("dispatch.order.not.created", "Only a created order can be dispatched"));
        }
        if (couriers.stream().anyMatch(courier -> courier == null)) {
            return Result.failure(GeneralErrors.valueIsRequired("courier"));
        }
        if (couriers.stream().anyMatch(courier -> courier.hasActiveAssignmentFor(order.getId()))) {
            return Result.failure(
                    Error.of("dispatch.order.already.assigned", "Order already has an active courier assignment"));
        }

        List<Courier> eligible = couriers.stream().filter(courier -> courier.canTakeOrder(order.getVolume()))
                .sorted(Comparator.comparingInt(courier -> courier.getLocation().distanceTo(order.getLocation())))
                .toList();

        for (Courier courier : eligible) {
            Result<Assignment, Error> assignment = courier.assignOrder(order.getId(), order.getVolume(),
                    order.getLocation());
            if (assignment.isFailure()) {
                if ("courier.capacity.exceeded".equals(assignment.getError().getCode())) {
                    continue;
                }
                return Result.failure(assignment.getError());
            }

            UnitResult<Error> orderAssignment = order.assign();
            if (orderAssignment.isFailure()) {
                return Result.failure(orderAssignment.getError());
            }
            return Result.success(courier);
        }
        return Result.failure(Error.of("dispatch.no.available.courier", "No courier can take this order"));
    }
}
