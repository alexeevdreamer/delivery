package microarch.delivery;

import microarch.delivery.adapters.in.http.HttpUseCaseException;
import microarch.delivery.adapters.in.http.model.Error;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(HttpUseCaseException.class)
    public ResponseEntity<Error> handleUseCase(HttpUseCaseException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new Error(ex.getStatus().value(), ex.getMessage()));
    }

    @ExceptionHandler({ HttpMessageNotReadableException.class, MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class })
    public ResponseEntity<Error> handleInvalidRequest(Exception ex) {
        return ResponseEntity.badRequest().body(new Error(400, "Invalid request"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Error> handleUnexpected(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new Error(500, "Internal server error"));
    }
}
