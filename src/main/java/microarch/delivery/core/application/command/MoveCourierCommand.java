package microarch.delivery.core.application.command;

import java.util.UUID;
import libs.errs.Error;
import libs.errs.Guard;
import libs.errs.Result;
import microarch.delivery.core.domain.model.Location;

public final class MoveCourierCommand {

    private final UUID courierId;
    private final Location location;

    private MoveCourierCommand(UUID courierId, Location location) {
        this.courierId = courierId;
        this.location = location;
    }

    public static Result<MoveCourierCommand, Error> create(UUID courierId, int x, int y) {
        Error error = Guard.againstNullOrEmpty(courierId, "courierId");
        if (error != null) {
            return Result.failure(error);
        }
        return Location.create(x, y).map(location -> new MoveCourierCommand(courierId, location));
    }

    public UUID courierId() {
        return courierId;
    }

    public Location location() {
        return location;
    }
}
