package microarch.delivery.adapters.out.postgres;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.order.Order;
import microarch.delivery.core.domain.model.order.OrderStatus;
import microarch.delivery.core.domain.model.order.Volume;

@Entity
@Table(name = "orders")
class OrderRecord {

    @Id
    private UUID id;

    @Column(nullable = false)
    private int locationX;

    @Column(nullable = false)
    private int locationY;

    @Column(nullable = false)
    private int volume;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    protected OrderRecord() {
    }

    OrderRecord(Order order) {
        id = order.getId();
        update(order);
    }

    void update(Order order) {
        locationX = order.getLocation().getX();
        locationY = order.getLocation().getY();
        volume = order.getVolume().getValue();
        status = order.getStatus();
    }

    Order toDomain() {
        Location location = Location.create(locationX, locationY).getValueOrThrow();
        Volume restoredVolume = Volume.create(volume).getValueOrThrow();
        return Order.restore(id, location, restoredVolume, status).getValueOrThrow();
    }
}
