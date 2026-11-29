package microarch.delivery.adapters.out.postgres;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.courier.Assignment;
import microarch.delivery.core.domain.model.courier.AssignmentStatus;
import microarch.delivery.core.domain.model.order.Volume;

@Entity
@Table(name = "assignments", uniqueConstraints = @UniqueConstraint(columnNames = { "courier_id", "order_id" }))
class AssignmentRecord {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "courier_id", nullable = false)
    private CourierRecord courier;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(nullable = false)
    private int volume;

    @Column(nullable = false)
    private int locationX;

    @Column(nullable = false)
    private int locationY;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AssignmentStatus status;

    protected AssignmentRecord() {
    }

    AssignmentRecord(CourierRecord courier, Assignment assignment) {
        id = assignment.getId();
        this.courier = courier;
        update(assignment);
    }

    UUID getId() {
        return id;
    }

    void update(Assignment assignment) {
        orderId = assignment.getOrderId();
        volume = assignment.getVolume().getValue();
        locationX = assignment.getLocation().getX();
        locationY = assignment.getLocation().getY();
        status = assignment.getStatus();
    }

    Assignment toDomain() {
        Location location = Location.create(locationX, locationY).getValueOrThrow();
        Volume restoredVolume = Volume.create(volume).getValueOrThrow();
        return Assignment.restore(id, orderId, restoredVolume, location, status).getValueOrThrow();
    }
}
