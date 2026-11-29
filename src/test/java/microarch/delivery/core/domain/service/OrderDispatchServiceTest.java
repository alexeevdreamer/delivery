package microarch.delivery.core.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import libs.errs.Error;
import libs.errs.Result;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.model.order.Volume;
import org.junit.jupiter.api.Test;

class OrderDispatchServiceTest {

    private final OrderDispatchService service = new OrderDispatchService();

    @Test
    void assignsOneCreatedOrderToNearestCourierAndUpdatesBothAggregates() {
        Order order = order(3, 2, 4);
        Courier far = courier(8, 8);
        Courier near = courier(2, 2);

        Result<Courier, Error> result = service.dispatch(order, List.of(far, near));

        assertThat(result.getValue()).isSameAs(near);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(near.getAssignments()).hasSize(1);
        assertThat(near.getAssignments().getFirst().getOrderId()).isEqualTo(order.getId());
        assertThat(near.getAssignments().getFirst().getVolume()).isEqualTo(order.getVolume());
        assertThat(near.getAssignments().getFirst().getLocation()).isEqualTo(order.getLocation());
        assertThat(near.getAssignments().getFirst().getStatus()).isEqualTo(AssignmentStatus.ASSIGNED);
        assertThat(far.getAssignments()).isEmpty();
    }

    @Test
    void ignoresFullCourierEvenWhenItIsCloser() {
        Order order = order(2, 1, 2);
        Courier full = courier(2, 1);
        Courier available = courier(8, 8);
        full.assignOrder(UUID.randomUUID(), volume(20), location(2, 1)).getValue();

        assertThat(service.dispatch(order, List.of(full, available)).getValue()).isSameAs(available);
        assertThat(full.getAssignments()).hasSize(1);
        assertThat(available.getAssignments()).hasSize(1);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.ASSIGNED);
    }

    @Test
    void usesCurrentCourierLocationAndKeepsInputOrderOnDistanceTie() {
        Order order = order(3, 3, 1);
        Courier moved = courier(1, 1);
        Courier sameDistance = courier(4, 4);
        assertThat(moved.move(location(2, 1)).isSuccess()).isTrue();
        assertThat(moved.move(location(2, 2)).isSuccess()).isTrue();

        assertThat(service.dispatch(order, List.of(moved, sameDistance)).getValue()).isSameAs(moved);
    }

    @Test
    void canAssignAtExactCapacityBoundary() {
        Order order = order(2, 2, 1);
        Courier courier = courier(2, 1);
        courier.assignOrder(UUID.randomUUID(), volume(19), location(2, 2)).getValue();

        assertThat(service.dispatch(order, List.of(courier)).getValue()).isSameAs(courier);
        assertThat(courier.getAssignments()).hasSize(2);
        assertThat(courier.canTakeOrder(volume(1))).isFalse();
    }

    @Test
    void rejectsOrderAlreadyAssignedToAnyCourierBeforeCapacityFiltering() {
        Order order = order(3, 3, 2);
        Courier available = courier(3, 3);
        Courier alreadyAssigned = courier(8, 8);
        alreadyAssigned.assignOrder(order.getId(), volume(20), order.getLocation()).getValue();

        Result<Courier, Error> result = service.dispatch(order, List.of(available, alreadyAssigned));

        assertThat(result.getError().getCode()).isEqualTo("dispatch.order.already.assigned");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(available.getAssignments()).isEmpty();
        assertThat(alreadyAssigned.getAssignments()).hasSize(1);
    }

    @Test
    void reportsBusinessErrorWhenNoCourierExistsOrAllAreFull() {
        Order withoutCouriers = order(2, 2, 2);
        assertThat(service.dispatch(withoutCouriers, List.of()).getError().getCode())
                .isEqualTo("dispatch.no.available.courier");
        assertThat(withoutCouriers.getStatus()).isEqualTo(OrderStatus.CREATED);

        Order withFullCourier = order(2, 2, 2);
        Courier full = courier(2, 2);
        full.assignOrder(UUID.randomUUID(), volume(20), location(2, 2)).getValue();
        assertThat(service.dispatch(withFullCourier, List.of(full)).getError().getCode())
                .isEqualTo("dispatch.no.available.courier");
        assertThat(withFullCourier.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(full.getAssignments()).hasSize(1);
    }

    @Test
    void rejectsOrderThatIsNotCreatedWithoutChangingCourier() {
        Order order = order(2, 2, 2);
        Courier courier = courier(2, 2);
        assertThat(order.assign().isSuccess()).isTrue();

        assertThat(service.dispatch(order, List.of(courier)).getError().getCode())
                .isEqualTo("dispatch.order.not.created");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(courier.getAssignments()).isEmpty();
    }

    @Test
    void rejectsMissingArguments() {
        Order order = order(2, 2, 2);

        assertThat(service.dispatch(null, List.of()).getError().getCode()).isEqualTo("value.is.required");
        assertThat(service.dispatch(order, null).getError().getCode()).isEqualTo("value.is.required");
        assertThat(service.dispatch(order, java.util.Arrays.asList(courier(1, 1), null)).getError().getCode())
                .isEqualTo("value.is.required");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    private static Order order(int x, int y, int volume) {
        return Order.create(UUID.randomUUID(), location(x, y), volume(volume)).getValue();
    }

    private static Courier courier(int x, int y) {
        return Courier.create("Alex", location(x, y)).getValue();
    }

    private static Location location(int x, int y) {
        return Location.create(x, y).getValue();
    }

    private static Volume volume(int value) {
        return Volume.create(value).getValue();
    }
}
