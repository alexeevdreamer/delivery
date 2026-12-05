package microarch.delivery.core.application.command;

import libs.errs.Error;
import libs.errs.Guard;
import libs.errs.Result;

public final class CreateCourierCommand {

    private final String name;

    private CreateCourierCommand(String name) {
        this.name = name;
    }

    public static Result<CreateCourierCommand, Error> create(String name) {
        Error error = Guard.againstNullOrEmpty(name, "name");
        if (error != null) {
            return Result.failure(error);
        }
        return Result.success(new CreateCourierCommand(name));
    }

    public String name() {
        return name;
    }
}
