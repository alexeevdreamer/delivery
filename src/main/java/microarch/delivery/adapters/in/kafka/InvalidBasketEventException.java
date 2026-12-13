package microarch.delivery.adapters.in.kafka;

/** An event that cannot become a valid command even after redelivery. */
public final class InvalidBasketEventException extends RuntimeException {

    public InvalidBasketEventException(String message) {
        super(message);
    }

    public InvalidBasketEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
