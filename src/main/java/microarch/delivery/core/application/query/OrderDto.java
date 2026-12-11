package microarch.delivery.core.application.query;

import java.util.UUID;

public record OrderDto(UUID id, LocationDto location) {
}
