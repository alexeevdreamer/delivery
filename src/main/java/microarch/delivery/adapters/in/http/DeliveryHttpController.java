package microarch.delivery.adapters.in.http;

import java.util.List;
import java.util.UUID;
import microarch.delivery.adapters.in.http.api.CompleteOrderApi;
import microarch.delivery.adapters.in.http.api.CreateCourierApi;
import microarch.delivery.adapters.in.http.api.CreateOrderApi;
import microarch.delivery.adapters.in.http.api.GetCouriersApi;
import microarch.delivery.adapters.in.http.api.GetOrdersApi;
import microarch.delivery.adapters.in.http.api.MoveCourierApi;
import microarch.delivery.adapters.in.http.model.Address;
import microarch.delivery.adapters.in.http.model.CreateCourierResponse;
import microarch.delivery.adapters.in.http.model.CreateOrderResponse;
import microarch.delivery.adapters.in.http.model.NewCourier;
import microarch.delivery.adapters.in.http.model.NewOrder;
import microarch.delivery.core.application.command.CompleteOrderCommand;
import microarch.delivery.core.application.command.CreateCourierCommand;
import microarch.delivery.core.application.command.CreateOrderCommand;
import microarch.delivery.core.application.command.MoveCourierCommand;
import microarch.delivery.core.application.handler.CompleteOrderHandler;
import microarch.delivery.core.application.handler.CreateCourierHandler;
import microarch.delivery.core.application.handler.CreateOrderHandler;
import microarch.delivery.core.application.handler.GetAllCouriersHandler;
import microarch.delivery.core.application.handler.GetNotCompletedOrdersHandler;
import microarch.delivery.core.application.handler.MoveCourierHandler;
import microarch.delivery.core.application.query.LocationDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeliveryHttpController
        implements CreateOrderApi, CreateCourierApi, MoveCourierApi, CompleteOrderApi, GetCouriersApi, GetOrdersApi {

    private final CreateOrderHandler createOrder;
    private final CreateCourierHandler createCourier;
    private final MoveCourierHandler moveCourier;
    private final CompleteOrderHandler completeOrder;
    private final GetAllCouriersHandler getAllCouriers;
    private final GetNotCompletedOrdersHandler getNotCompletedOrders;

    public DeliveryHttpController(CreateOrderHandler createOrder, CreateCourierHandler createCourier,
            MoveCourierHandler moveCourier, CompleteOrderHandler completeOrder, GetAllCouriersHandler getAllCouriers,
            GetNotCompletedOrdersHandler getNotCompletedOrders) {
        this.createOrder = createOrder;
        this.createCourier = createCourier;
        this.moveCourier = moveCourier;
        this.completeOrder = completeOrder;
        this.getAllCouriers = getAllCouriers;
        this.getNotCompletedOrders = getNotCompletedOrders;
    }

    @Override
    public ResponseEntity<CreateOrderResponse> createOrder(NewOrder body) {
        if (body == null || body.getAddress() == null || body.getVolume() == null) {
            throw HttpUseCaseException.badRequest("Order address and volume are required");
        }
        Address address = body.getAddress();
        if (address.getApartment() == null) {
            throw HttpUseCaseException.badRequest("Apartment is required");
        }
        var command = CreateOrderCommand.create(body.getId(), address.getCountry(), address.getCity(),
                address.getStreet(), address.getHouse(), address.getApartment(), body.getVolume());
        if (command.isFailure()) {
            throw HttpUseCaseException.from(command.getError());
        }
        var result = createOrder.handle(command.getValue());
        if (result.isFailure()) {
            throw HttpUseCaseException.from(result.getError());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreateOrderResponse(result.getValue()));
    }

    @Override
    public ResponseEntity<CreateCourierResponse> createCourier(NewCourier body) {
        if (body == null) {
            throw HttpUseCaseException.badRequest("Courier is required");
        }
        var command = CreateCourierCommand.create(body.getName());
        if (command.isFailure()) {
            throw HttpUseCaseException.from(command.getError());
        }
        var result = createCourier.handle(command.getValue());
        if (result.isFailure()) {
            throw HttpUseCaseException.from(result.getError());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreateCourierResponse(result.getValue()));
    }

    @Override
    public ResponseEntity<Void> moveCourier(UUID courierId, microarch.delivery.adapters.in.http.model.Location body) {
        if (body == null || body.getX() == null || body.getY() == null) {
            throw HttpUseCaseException.badRequest("Location coordinates are required");
        }
        var location = microarch.delivery.core.domain.model.Location.create(body.getX(), body.getY());
        if (location.isFailure()) {
            throw HttpUseCaseException.from(location.getError());
        }
        var result = moveCourier.handle(new MoveCourierCommand(courierId, location.getValue()));
        if (result.isFailure()) {
            throw HttpUseCaseException.from(result.getError());
        }
        return ResponseEntity.ok().build();
    }

    @Override
    public ResponseEntity<Void> completeOrder(UUID courierId, UUID orderId) {
        var result = completeOrder.handle(new CompleteOrderCommand(courierId, orderId));
        if (result.isFailure()) {
            throw HttpUseCaseException.from(result.getError());
        }
        return ResponseEntity.ok().build();
    }

    @Override
    public ResponseEntity<List<microarch.delivery.adapters.in.http.model.Courier>> getCouriers() {
        var response = getAllCouriers.handle().stream()
                .map(courier -> new microarch.delivery.adapters.in.http.model.Courier(courier.id(), courier.name(),
                        toHttpLocation(courier.location())))
                .toList();
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<List<microarch.delivery.adapters.in.http.model.Order>> getOrders() {
        var response = getNotCompletedOrders.handle().stream()
                .map(order -> new microarch.delivery.adapters.in.http.model.Order(order.id(),
                        toHttpLocation(order.location())))
                .toList();
        return ResponseEntity.ok(response);
    }

    private static microarch.delivery.adapters.in.http.model.Location toHttpLocation(LocationDto location) {
        return new microarch.delivery.adapters.in.http.model.Location(location.x(), location.y());
    }
}
