package microarch.delivery.core.domain.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import microarch.delivery.core.domain.model.courier.Courier;

public interface CourierRepository {

    void add(Courier courier);

    void update(Courier courier);

    Optional<Courier> findById(UUID id);

    List<Courier> findAll();
}
