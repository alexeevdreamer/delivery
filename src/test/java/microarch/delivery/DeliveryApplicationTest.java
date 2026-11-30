package microarch.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import microarch.delivery.core.application.OrderAssignmentPersistenceService;
import microarch.delivery.core.domain.repository.CourierRepository;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "delivery.assignment-job.enabled=false", "spring.datasource.url=jdbc:h2:mem:delivery-smoke;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect" })
class DeliveryApplicationTest {

    @Autowired
    private OrderRepository orders;

    @Autowired
    private CourierRepository couriers;

    @Autowired
    private OrderAssignmentPersistenceService persistenceService;

    @Test
    void startsWithRepositoriesAndTransactionService() {
        assertThat(orders).isNotNull();
        assertThat(couriers).isNotNull();
        assertThat(persistenceService).isNotNull();
    }
}
