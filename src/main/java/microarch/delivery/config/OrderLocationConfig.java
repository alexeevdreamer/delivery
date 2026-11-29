package microarch.delivery.config;

import java.util.concurrent.ThreadLocalRandom;
import microarch.delivery.core.application.OrderLocationProvider;
import microarch.delivery.core.domain.model.Location;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OrderLocationConfig {

    @Bean
    public OrderLocationProvider orderLocationProvider() {
        return () -> Location
                .create(ThreadLocalRandom.current().nextInt(1, 11), ThreadLocalRandom.current().nextInt(1, 11))
                .getValueOrThrow();
    }
}
