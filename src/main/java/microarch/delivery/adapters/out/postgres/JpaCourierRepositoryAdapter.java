package microarch.delivery.adapters.out.postgres;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import microarch.delivery.core.domain.model.courier.Courier;
import microarch.delivery.core.domain.repository.CourierRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class JpaCourierRepositoryAdapter implements CourierRepository {

    private final CourierJpaRepository records;

    public JpaCourierRepositoryAdapter(CourierJpaRepository records) {
        this.records = records;
    }

    @Override
    @Transactional
    public void add(Courier courier) {
        Objects.requireNonNull(courier, "courier");
        if (records.existsById(courier.getId())) {
            throw new IllegalStateException("Courier already exists: " + courier.getId());
        }
        records.save(new CourierRecord(courier));
    }

    @Override
    @Transactional
    public void update(Courier courier) {
        Objects.requireNonNull(courier, "courier");
        CourierRecord record = records.findById(courier.getId())
                .orElseThrow(() -> new NoSuchElementException("Courier not found: " + courier.getId()));
        record.update(courier);
    }

    @Override
    public Optional<Courier> findById(UUID id) {
        Objects.requireNonNull(id, "id");
        return records.findById(id).map(CourierRecord::toDomain);
    }

    @Override
    public List<Courier> findAll() {
        return records.findAll().stream().map(CourierRecord::toDomain).toList();
    }
}
