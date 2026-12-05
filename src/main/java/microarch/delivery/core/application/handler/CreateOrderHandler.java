package microarch.delivery.core.application.handler;

import java.util.UUID;
import libs.errs.Error;
import libs.errs.GeneralErrors;
import libs.errs.Result;
import microarch.delivery.core.application.OrderLocationProvider;
import microarch.delivery.core.application.command.CreateOrderCommand;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreateOrderHandler {

    private final OrderRepository orders;
    private final OrderLocationProvider locations;

    public CreateOrderHandler(OrderRepository orders, OrderLocationProvider locations) {
        this.orders = orders;
        this.locations = locations;
    }

    @Transactional
    public Result<UUID, Error> handle(CreateOrderCommand command) {
        if (command == null) {
            return Result.failure(GeneralErrors.valueIsRequired("command"));
        }
        if (orders.findById(command.orderId()).isPresent()) {
            return Result.failure(Error.of("order.already.exists", "Order already exists"));
        }
        Result<Order, Error> order = Order.create(command.orderId(), locations.nextLocation(), command.volume());
        if (order.isFailure()) {
            return Result.failure(order.getError());
        }
        orders.add(order.getValue());
        return Result.success(order.getValue().getId());
    }
}
