package microarch.delivery.core.application;

import microarch.delivery.core.domain.model.Location;

/** Temporary source of locations until the Geo service is integrated. */
@FunctionalInterface
public interface OrderLocationProvider {

    Location nextLocation();
}
