package microarch.delivery.core.application.handler;

import java.util.List;
import microarch.delivery.core.application.query.LocationDto;
import microarch.delivery.core.application.query.OrderDto;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetNotCompletedOrdersHandler {

    private final OrderRepository orders;

    public GetNotCompletedOrdersHandler(OrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public List<OrderDto> handle() {
        return orders.findAllNotCompleted().stream().map(order -> new OrderDto(order.getId(),
                new LocationDto(order.getLocation().getX(), order.getLocation().getY()))).toList();
    }
}
