package microarch.delivery.core.application.handler;

import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.UnitResult;
import microarch.delivery.core.application.command.MoveCourierCommand;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.repository.CourierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MoveCourierHandler {

    private final CourierRepository couriers;

    public MoveCourierHandler(CourierRepository couriers) {
        this.couriers = couriers;
    }

    @Transactional
    public UnitResult<Error> handle(MoveCourierCommand command) {
        if (command == null) {
            return UnitResult.failure(GeneralErrors.valueIsRequired("command"));
        }
        Courier courier = couriers.findById(command.courierId()).orElse(null);
        if (courier == null) {
            return UnitResult.failure(GeneralErrors.notFound("courier", command.courierId()));
        }
        UnitResult<Error> movement = courier.move(command.location());
        if (movement.isFailure()) {
            return movement;
        }
        couriers.update(courier);
        return UnitResult.success();
    }
}
