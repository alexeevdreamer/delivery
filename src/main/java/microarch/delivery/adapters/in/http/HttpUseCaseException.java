package microarch.delivery.adapters.in.http;

import libs.errs.Error;
import org.springframework.http.HttpStatus;

/** Translates a rejected use case into the HTTP status declared by the API. */
public final class HttpUseCaseException extends RuntimeException {

    private final HttpStatus status;

    private HttpUseCaseException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static HttpUseCaseException badRequest(String message) {
        return new HttpUseCaseException(HttpStatus.BAD_REQUEST, message);
    }

    public static HttpUseCaseException from(Error error) {
        HttpStatus status = switch (error.getCode()) {
        case "geo.request.failed", "geo.invalid.response" -> HttpStatus.INTERNAL_SERVER_ERROR;
        case "order.already.exists", "courier.move.too.far", "assignment.courier.too.far", "assignment.already.completed", "order.cannot.complete" -> HttpStatus.CONFLICT;
        default -> HttpStatus.BAD_REQUEST;
        };
        return new HttpUseCaseException(status, error.getMessage());
    }

    public HttpStatus getStatus() {
        return status;
    }
}
