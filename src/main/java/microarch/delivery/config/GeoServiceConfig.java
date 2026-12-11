package microarch.delivery.config;

import clients.geo.GeoGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import microarch.delivery.ApplicationProperties;
import microarch.delivery.adapters.out.grpc.GeoGrpcAdapter;
import microarch.delivery.core.application.port.GeoService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GeoServiceConfig {

    @Bean(destroyMethod = "shutdownNow")
    public ManagedChannel geoChannel(ApplicationProperties properties) {
        var geo = properties.getGrpc().getGeoService();
        return ManagedChannelBuilder.forAddress(geo.getHost(), geo.getPort()).usePlaintext().build();
    }

    @Bean
    public GeoService geoService(ManagedChannel geoChannel, ApplicationProperties properties) {
        return new GeoGrpcAdapter(GeoGrpc.newBlockingStub(geoChannel),
                properties.getGrpc().getGeoService().getTimeoutMillis());
    }
}
