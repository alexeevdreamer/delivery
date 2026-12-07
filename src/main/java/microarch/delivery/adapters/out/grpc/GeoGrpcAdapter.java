package microarch.delivery.adapters.out.grpc;

import java.util.concurrent.TimeUnit;
import clients.geo.GeoGrpc;
import clients.geo.GeoProto;
import io.grpc.StatusRuntimeException;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import microarch.delivery.core.application.port.GeoService;
import microarch.delivery.core.domain.model.Address;
import microarch.delivery.core.domain.model.Location;

/** Converts the Geo wire contract to domain values at the output boundary. */
public final class GeoGrpcAdapter implements GeoService {

    private final GeoGrpc.GeoBlockingStub client;
    private final long timeoutMillis;

    public GeoGrpcAdapter(GeoGrpc.GeoBlockingStub client, long timeoutMillis) {
        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException("Geo timeout must be positive");
        }
        this.client = client;
        this.timeoutMillis = timeoutMillis;
    }

    @Override
    public Result<Location, Error> getLocation(Address address) {
        if (address == null) {
            return Result.failure(GeneralErrors.valueIsRequired("address"));
        }
        try {
            GeoProto.GetGeolocationReply response = client.withDeadlineAfter(timeoutMillis, TimeUnit.MILLISECONDS)
                    .getGeolocation(GeoProto.GetGeolocationRequest.newBuilder().setStreet(address.getStreet()).build());
            if (!response.hasLocation()) {
                return Result.failure(Error.of("geo.invalid.response", "Geo returned no location"));
            }
            Result<Location, Error> location = Location.create(response.getLocation().getX(),
                    response.getLocation().getY());
            if (location.isFailure()) {
                return Result.failure(
                        Error.of("geo.invalid.response", "Geo returned coordinates outside the delivery area"));
            }
            return location;
        } catch (StatusRuntimeException ex) {
            return Result.failure(Error.of("geo.request.failed", "Geo request failed: " + ex.getStatus().getCode()));
        }
    }
}
