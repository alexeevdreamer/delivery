package microarch.delivery.core.application.handler;

import java.util.List;
import microarch.delivery.core.application.query.CourierDto;
import microarch.delivery.core.application.query.LocationDto;
import microarch.delivery.core.domain.repository.CourierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetAllCouriersHandler {

    private final CourierRepository couriers;

    public GetAllCouriersHandler(CourierRepository couriers) {
        this.couriers = couriers;
    }

    @Transactional(readOnly = true)
    public List<CourierDto> handle() {
        return couriers.findAll().stream().map(courier -> new CourierDto(courier.getId(), courier.getName(),
                new LocationDto(courier.getLocation().getX(), courier.getLocation().getY()))).toList();
    }
}
