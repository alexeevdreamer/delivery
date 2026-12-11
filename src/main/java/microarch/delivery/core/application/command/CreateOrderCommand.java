package microarch.delivery.core.application.command;

import java.util.UUID;
import libs.errs.Error;
import libs.errs.Guard;
import libs.errs.Result;
import microarch.delivery.core.domain.model.Address;
import microarch.delivery.core.domain.model.order.Volume;

public final class CreateOrderCommand {

    private final UUID orderId;
    private final Address address;
    private final Volume volume;

    private CreateOrderCommand(UUID orderId, Address address, Volume volume) {
        this.orderId = orderId;
        this.address = address;
        this.volume = volume;
    }

    public static Result<CreateOrderCommand, Error> create(UUID orderId, String country, String city, String street,
            String house, String apartment, int volume) {
        Error idError = Guard.againstNullOrEmpty(orderId, "orderId");
        if (idError != null) {
            return Result.failure(idError);
        }
        Result<Address, Error> addressResult = Address.create(country, city, street, house, apartment);
        if (addressResult.isFailure()) {
            return Result.failure(addressResult.getError());
        }
        Result<Volume, Error> volumeResult = Volume.create(volume);
        if (volumeResult.isFailure()) {
            return Result.failure(volumeResult.getError());
        }
        return Result.success(new CreateOrderCommand(orderId, addressResult.getValue(), volumeResult.getValue()));
    }

    public UUID orderId() {
        return orderId;
    }

    public Address address() {
        return address;
    }

    public Volume volume() {
        return volume;
    }
}
