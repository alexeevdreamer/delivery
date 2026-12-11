package microarch.delivery.adapters.out.grpc;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import clients.geo.GeoGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import microarch.delivery.core.domain.model.Address;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.support.TestGeoServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GeoGrpcAdapterTest {

    private TestGeoServer server;
    private ManagedChannel channel;
    private GeoGrpcAdapter adapter;

    @BeforeEach
    void startGeo() throws IOException {
        server = new TestGeoServer();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        adapter = new GeoGrpcAdapter(GeoGrpc.newBlockingStub(channel), 2000);
    }

    @AfterEach
    void stopGeo() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        server.close();
    }

    @Test
    void sendsStreetAndMapsGeoCoordinatesToDomainLocation() {
        assertThat(adapter.getLocation(address("Серверная")).getValue()).isEqualTo(Location.create(6, 6).getValue());
        assertThat(adapter.getLocation(address("Тестировочная")).getValue())
                .isEqualTo(Location.create(1, 1).getValue());
    }

    @Test
    void returnsErrorWhenGeoIsUnavailable() {
        var result = adapter.getLocation(address("unavailable"));

        assertThat(result.getError().getCode()).isEqualTo("geo.request.failed");
        assertThat(result.getError().getMessage()).contains("UNAVAILABLE");
    }

    @Test
    void rejectsMissingLocationAndOutOfRangeCoordinates() {
        assertThat(adapter.getLocation(address("missing")).getError().getCode()).isEqualTo("geo.invalid.response");
        assertThat(adapter.getLocation(address("invalid")).getError().getCode()).isEqualTo("geo.invalid.response");
    }

    @Test
    void limitsRequestDurationWhenGeoDoesNotReply() {
        // Establish the connection before testing the server's missing response.
        adapter.getLocation(address("Тестировочная")).getValueOrThrow();
        GeoGrpcAdapter shortDeadline = new GeoGrpcAdapter(GeoGrpc.newBlockingStub(channel), 100);

        var result = shortDeadline.getLocation(address("slow"));

        assertThat(result.getError().getCode()).isEqualTo("geo.request.failed");
        assertThat(result.getError().getMessage()).contains("DEADLINE_EXCEEDED");
    }

    private static Address address(String street) {
        return Address.create("Россия", "Москва", street, "1", "2").getValueOrThrow();
    }
}
