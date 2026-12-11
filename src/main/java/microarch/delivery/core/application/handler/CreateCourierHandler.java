package microarch.delivery.core.application.handler;

import java.util.UUID;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import microarch.delivery.core.application.command.CreateCourierCommand;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.repository.CourierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreateCourierHandler {

    private final CourierRepository couriers;

    public CreateCourierHandler(CourierRepository couriers) {
        this.couriers = couriers;
    }

    @Transactional
    public Result<UUID, Error> handle(CreateCourierCommand command) {
        if (command == null) {
            return Result.failure(GeneralErrors.valueIsRequired("command"));
        }
        Result<Courier, Error> courier = Courier.create(command.name(), Location.create(1, 1).getValueOrThrow());
        if (courier.isFailure()) {
            return Result.failure(courier.getError());
        }
        couriers.add(courier.getValue());
        return Result.success(courier.getValue().getId());
    }
}
