package microarch.delivery.config;

import microarch.delivery.adapters.in.kafka.InvalidBasketEventException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class BasketKafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(BasketKafkaConfig.class);

    @Bean
    public DefaultErrorHandler basketKafkaErrorHandler() {
        DefaultErrorHandler handler = new DefaultErrorHandler(
                (record, exception) -> log.error("Rejected invalid basket event at {}-{}:{}", record.topic(),
                        record.partition(), record.offset(), exception),
                new FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS));
        handler.addNotRetryableExceptions(InvalidBasketEventException.class);
        return handler;
    }
}
