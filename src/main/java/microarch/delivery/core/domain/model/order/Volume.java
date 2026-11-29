package microarch.delivery.core.domain.model.order;

import java.util.List;
import libs.ddd.ValueObject;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Guard;
import libs.errs.Result;

/** The positive amount of space occupied by an order. */
public final class Volume extends ValueObject<Volume> {

    private final int value;

    private Volume(int value) {
        this.value = value;
    }

    public static Result<Volume, Error> create(int value) {
        Error error = Guard.againstOutOfRange(value, 1, Integer.MAX_VALUE, "volume");
        if (error != null) {
            return Result.failure(error);
        }
        return Result.success(new Volume(value));
    }

    public int getValue() {
        return value;
    }

    public Result<Volume, Error> add(Volume other) {
        if (other == null) {
            return Result.failure(GeneralErrors.valueIsRequired("other volume"));
        }
        long sum = (long) value + other.value;
        if (sum > Integer.MAX_VALUE) {
            return Result.failure(Error.of("volume.overflow", "Combined volume exceeds the supported range"));
        }
        return Result.success(new Volume((int) sum));
    }

    public boolean isLessThanOrEqualTo(Volume other) {
        if (other == null) {
            throw new IllegalArgumentException("Other volume is required");
        }
        return value <= other.value;
    }

    @Override
    protected Iterable<Object> equalityComponents() {
        return List.of(value);
    }
}
