package microarch.delivery.core.application.query;

/** Coordinates exposed to read adapters without leaking the domain value object. */
public record LocationDto(int x, int y) {
}
