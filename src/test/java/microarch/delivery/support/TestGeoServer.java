package microarch.delivery.support;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import clients.geo.GeoGrpc;
import clients.geo.GeoProto;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

/** Runs the generated Geo contract over a real local gRPC connection in tests. */
public final class TestGeoServer implements AutoCloseable {

    private final Server server;

    public TestGeoServer() throws IOException {
        server = ServerBuilder.forPort(0).addService(new GeoGrpc.GeoImplBase() {
            @Override
            public void getGeolocation(GeoProto.GetGeolocationRequest request,
                    StreamObserver<GeoProto.GetGeolocationReply> response) {
                switch (request.getStreet()) {
                case "Тестировочная" -> reply(response, 1, 1);
                case "Серверная" -> reply(response, 6, 6);
                case "invalid" -> reply(response, 0, 11);
                case "missing" -> {
                    response.onNext(GeoProto.GetGeolocationReply.getDefaultInstance());
                    response.onCompleted();
                }
                case "slow" -> {
                    // Leave the call open so the client's deadline expires.
                }
                default -> response.onError(Status.UNAVAILABLE.asRuntimeException());
                }
            }
        }).build().start();
    }

    public int getPort() {
        return server.getPort();
    }

    private static void reply(StreamObserver<GeoProto.GetGeolocationReply> response, int x, int y) {
        response.onNext(GeoProto.GetGeolocationReply.newBuilder()
                .setLocation(GeoProto.Location.newBuilder().setX(x).setY(y)).build());
        response.onCompleted();
    }

    @Override
    public void close() throws InterruptedException {
        server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }
}
