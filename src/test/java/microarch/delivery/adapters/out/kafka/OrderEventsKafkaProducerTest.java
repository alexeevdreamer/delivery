package microarch.delivery.adapters.out.kafka;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import microarch.delivery.ApplicationProperties;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

class OrderEventsKafkaProducerTest {

    @Test
    @SuppressWarnings("unchecked")
    void reportsFailedBrokerAcknowledgementInsteadOfSilentlyIgnoringIt() {
        KafkaTemplate<String, byte[]> kafka = mock(KafkaTemplate.class);
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Broker unavailable")));
        ApplicationProperties properties = new ApplicationProperties();
        properties.getKafka().setOrderEventsTopic("order.events");
        OrderEventsKafkaProducer producer = new OrderEventsKafkaProducer(kafka, properties);

        assertThatThrownBy(() -> producer.publishCompleted(UUID.randomUUID(), UUID.randomUUID(), Instant.now()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Failed to publish order event");
    }
}
