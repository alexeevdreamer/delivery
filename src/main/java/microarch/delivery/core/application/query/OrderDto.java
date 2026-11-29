package microarch.delivery.core.application.query;

import java.util.UUID;
import microarch.delivery.core.domain.model.Location;

public record OrderDto(UUID id, Location location) {
}
