package microarch.delivery.core.application.port;

import libs.errs.Error;
import libs.errs.Result;
import microarch.delivery.core.domain.model.Address;
import microarch.delivery.core.domain.model.Location;

/** Resolves an order address without exposing the external service protocol. */
public interface GeoService {

    Result<Location, Error> getLocation(Address address);
}
