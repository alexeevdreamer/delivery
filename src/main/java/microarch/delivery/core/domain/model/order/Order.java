package microarch.delivery.core.domain.model.order;

import java.util.UUID;
import libs.ddd.Aggregate;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.Result;
import libs.errs.UnitResult;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.event.OrderAssignedDomainEvent;
import microarch.delivery.core.domain.event.OrderCompletedDomainEvent;

/** An order controls its own lifecycle. */
public final class Order extends Aggregate<UUID> {

    private final Location location;
    private final Volume volume;
    private OrderStatus status;

    private Order(UUID id, Location location, Volume volume) {
        super(id);
        this.location = location;
        this.volume = volume;
        this.status = OrderStatus.CREATED;
    }

    public static Result<Order, Error> create(UUID id, Location location, Volume volume) {
        Error error = Guard.combine(Guard.againstNullOrEmpty(id, "id"),
                location == null ? GeneralErrors.valueIsRequired("location") : null,
                volume == null ? GeneralErrors.valueIsRequired("volume") : null);
        if (error != null) {
            return Result.failure(error);
        }
        return Result.success(new Order(id, location, volume));
    }

    /** Rebuilds a persisted order using its normal status transitions. */
    public static Result<Order, Error> restore(UUID id, Location location, Volume volume, OrderStatus status) {
        if (status == null) {
            return Result.failure(GeneralErrors.valueIsRequired("status"));
        }
        Result<Order, Error> created = create(id, location, volume);
        if (created.isFailure()) {
            return created;
        }
        Order order = created.getValue();
        if (status == OrderStatus.ASSIGNED || status == OrderStatus.COMPLETED) {
            order.assign().getOrElseThrow();
        }
        if (status == OrderStatus.COMPLETED) {
            order.complete().getOrElseThrow();
        }
        // Rehydration describes persisted history, not new business actions.
        order.clearDomainEvents();
        return Result.success(order);
    }

    public Location getLocation() {
        return location;
    }

    public Volume getVolume() {
        return volume;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public UnitResult<Error> assign() {
        if (status != OrderStatus.CREATED) {
            return UnitResult.failure(Error.of("order.cannot.assign", "Only a created order can be assigned"));
        }
        status = OrderStatus.ASSIGNED;
        raiseDomainEvent(new OrderAssignedDomainEvent(getId()));
        return UnitResult.success();
    }

    public UnitResult<Error> complete() {
        if (status != OrderStatus.ASSIGNED) {
            return UnitResult.failure(Error.of("order.cannot.complete", "Only an assigned order can be completed"));
        }
        status = OrderStatus.COMPLETED;
        raiseDomainEvent(new OrderCompletedDomainEvent(getId()));
        return UnitResult.success();
    }
}
