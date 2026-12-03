package microarch.delivery.core.domain.model.courier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import libs.ddd.Aggregate;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.Result;
import libs.errs.UnitResult;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.order.Volume;

/** A courier controls movement, capacity, and its assignments. */
public final class Courier extends Aggregate<UUID> {

    private static final int MAX_VOLUME = 20;

    private final String name;
    private Location location;
    private final Volume maxVolume;
    private final List<Assignment> assignments = new ArrayList<>();

    private Courier(UUID id, String name, Location location, Volume maxVolume) {
        super(id);
        this.name = name;
        this.location = location;
        this.maxVolume = maxVolume;
    }

    public static Result<Courier, Error> create(String name, Location location) {
        Error error = Guard.combine(Guard.againstNullOrEmpty(name, "name"),
                location == null ? GeneralErrors.valueIsRequired("location") : null);
        if (error != null) {
            return Result.failure(error);
        }
        return Result
                .success(new Courier(UUID.randomUUID(), name, location, Volume.create(MAX_VOLUME).getValueOrThrow()));
    }

    /** Restores the aggregate with its original identity and child entities. */
    public static Result<Courier, Error> restore(UUID id, String name, Location location, Volume maxVolume,
            List<Assignment> assignments) {
        Error error = Guard.combine(Guard.againstNullOrEmpty(id, "id"), Guard.againstNullOrEmpty(name, "name"),
                location == null ? GeneralErrors.valueIsRequired("location") : null,
                maxVolume == null ? GeneralErrors.valueIsRequired("maxVolume") : null,
                assignments == null ? GeneralErrors.valueIsRequired("assignments") : null);
        if (error != null) {
            return Result.failure(error);
        }
        if (!maxVolume.equals(Volume.create(MAX_VOLUME).getValueOrThrow())) {
            return Result.failure(Error.of("courier.invalid.max.volume", "Courier maximum volume must be 20"));
        }
        Courier courier = new Courier(id, name, location, maxVolume);
        for (Assignment assignment : assignments) {
            if (assignment == null) {
                return Result.failure(GeneralErrors.valueIsRequired("assignment"));
            }
            if (courier.assignments.stream()
                    .anyMatch(existing -> existing.getOrderId().equals(assignment.getOrderId()))) {
                return Result.failure(
                        Error.of("courier.order.already.assigned", "Order is already assigned to this courier"));
            }
            if (assignment.getStatus() == AssignmentStatus.ASSIGNED && !courier.canTakeOrder(assignment.getVolume())) {
                return Result.failure(Error.of("courier.capacity.exceeded", "Order exceeds courier capacity"));
            }
            courier.assignments.add(assignment);
        }
        return Result.success(courier);
    }

    public String getName() {
        return name;
    }

    public Location getLocation() {
        return location;
    }

    public Volume getMaxVolume() {
        return maxVolume;
    }

    public List<Assignment> getAssignments() {
        return List.copyOf(assignments);
    }

    public boolean hasActiveAssignmentFor(UUID orderId) {
        if (orderId == null) {
            return false;
        }
        return assignments.stream().anyMatch(assignment -> assignment.getOrderId().equals(orderId)
                && assignment.getStatus() == AssignmentStatus.ASSIGNED);
    }

    public boolean canTakeOrder(Volume volume) {
        if (volume == null) {
            return false;
        }
        Volume total = volume;
        for (Assignment assignment : assignments) {
            if (assignment.getStatus() == AssignmentStatus.ASSIGNED) {
                Result<Volume, Error> sum = total.add(assignment.getVolume());
                if (sum.isFailure()) {
                    return false;
                }
                total = sum.getValue();
            }
        }
        return total.isLessThanOrEqualTo(maxVolume);
    }

    public Result<Assignment, Error> assignOrder(UUID orderId, Volume volume, Location orderLocation) {
        Error error = Guard.combine(Guard.againstNullOrEmpty(orderId, "orderId"),
                volume == null ? GeneralErrors.valueIsRequired("volume") : null,
                orderLocation == null ? GeneralErrors.valueIsRequired("orderLocation") : null);
        if (error != null) {
            return Result.failure(error);
        }
        if (assignments.stream().anyMatch(assignment -> assignment.getOrderId().equals(orderId))) {
            return Result
                    .failure(Error.of("courier.order.already.assigned", "Order is already assigned to this courier"));
        }
        if (!canTakeOrder(volume)) {
            return Result.failure(Error.of("courier.capacity.exceeded", "Order exceeds courier capacity"));
        }

        Assignment assignment = Assignment.create(UUID.randomUUID(), orderId, volume, orderLocation).getValueOrThrow();
        assignments.add(assignment);
        return Result.success(assignment);
    }

    public UnitResult<Error> completeAssignment(UUID orderId) {
        Error error = Guard.againstNullOrEmpty(orderId, "orderId");
        if (error != null) {
            return UnitResult.failure(error);
        }
        for (Assignment assignment : assignments) {
            if (assignment.getOrderId().equals(orderId)) {
                return assignment.complete(location);
            }
        }
        return UnitResult.failure(GeneralErrors.notFound("assignment for order", orderId));
    }

    public UnitResult<Error> move(Location destination) {
        if (destination == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("destination"));
        }
        if (location.distanceTo(destination) > 1) {
            return UnitResult.failure(Error.of("courier.move.too.far", "Courier can move at most one step"));
        }
        location = destination;
        return UnitResult.success();
    }
}
