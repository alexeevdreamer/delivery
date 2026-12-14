package microarch.delivery.adapters.out.postgres;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface OutboxJpaRepository extends JpaRepository<OutboxRecord, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OutboxRecord> findFirstByOrderBySequenceAsc();

    long deleteByEventId(UUID eventId);
}
