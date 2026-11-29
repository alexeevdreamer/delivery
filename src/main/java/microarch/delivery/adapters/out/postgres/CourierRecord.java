package microarch.delivery.adapters.out.postgres;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import microarch.delivery.core.domain.model.Location;
import microarch.delivery.core.domain.model.courier.Assignment;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.model.order.Volume;

@Entity
@Table(name = "couriers")
class CourierRecord {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int locationX;

    @Column(nullable = false)
    private int locationY;

    @Column(nullable = false)
    private int maxVolume;

    @OneToMany(mappedBy = "courier", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AssignmentRecord> assignments = new ArrayList<>();

    protected CourierRecord() {
    }

    CourierRecord(Courier courier) {
        id = courier.getId();
        update(courier);
    }

    void update(Courier courier) {
        name = courier.getName();
        locationX = courier.getLocation().getX();
        locationY = courier.getLocation().getY();
        maxVolume = courier.getMaxVolume().getValue();

        Map<UUID, AssignmentRecord> existing = assignments.stream()
                .collect(Collectors.toMap(AssignmentRecord::getId, Function.identity()));
        assignments.removeIf(record -> courier.getAssignments().stream()
                .noneMatch(assignment -> assignment.getId().equals(record.getId())));
        for (Assignment assignment : courier.getAssignments()) {
            AssignmentRecord record = existing.get(assignment.getId());
            if (record == null) {
                assignments.add(new AssignmentRecord(this, assignment));
            } else {
                record.update(assignment);
            }
        }
    }

    Courier toDomain() {
        Location location = Location.create(locationX, locationY).getValueOrThrow();
        Volume restoredMaxVolume = Volume.create(maxVolume).getValueOrThrow();
        List<Assignment> restoredAssignments = assignments.stream().map(AssignmentRecord::toDomain).toList();
        return Courier.restore(id, name, location, restoredMaxVolume, restoredAssignments).getValueOrThrow();
    }
}
