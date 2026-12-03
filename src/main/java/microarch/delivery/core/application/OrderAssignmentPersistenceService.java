package microarch.delivery.core.application;

import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.repository.CourierRepository;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saves the two aggregates in one database transaction. */
@Service
public class OrderAssignmentPersistenceService {

    private final OrderRepository orders;
    private final CourierRepository couriers;

    public OrderAssignmentPersistenceService(OrderRepository orders, CourierRepository couriers) {
        this.orders = orders;
        this.couriers = couriers;
    }

    @Transactional
    public void saveBoth(Order order, Courier courier) {
        orders.update(order);
        couriers.update(courier);
    }
}
