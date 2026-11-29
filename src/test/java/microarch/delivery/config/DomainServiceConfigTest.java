package microarch.delivery.config;

import static org.assertj.core.api.Assertions.assertThat;

import microarch.delivery.core.domain.service.OrderDispatchService;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class DomainServiceConfigTest {

    @Test
    void registersDispatchServiceForDependencyInjection() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                DomainServiceConfig.class)) {
            assertThat(context.getBean(OrderDispatchService.class)).isNotNull();
        }
    }
}
