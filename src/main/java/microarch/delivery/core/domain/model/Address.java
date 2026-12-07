package microarch.delivery.core.domain.model;

import java.util.List;
import libs.ddd.ValueObject;
import libs.errs.Error;
import libs.errs.Guard;
import libs.errs.Result;

/** A validated postal address supplied when creating a delivery order. */
public final class Address extends ValueObject<Address> {

    private final String country;
    private final String city;
    private final String street;
    private final String house;
    private final String apartment;

    private Address(String country, String city, String street, String house, String apartment) {
        this.country = country;
        this.city = city;
        this.street = street;
        this.house = house;
        this.apartment = apartment;
    }

    public static Result<Address, Error> create(String country, String city, String street, String house,
            String apartment) {
        Error error = Guard.combine(Guard.againstNullOrEmpty(country, "country"),
                Guard.againstNullOrEmpty(city, "city"), Guard.againstNullOrEmpty(street, "street"),
                Guard.againstNullOrEmpty(house, "house"), Guard.againstNullOrEmpty(apartment, "apartment"));
        if (error != null) {
            return Result.failure(error);
        }
        return Result.success(new Address(country, city, street, house, apartment));
    }

    public String getStreet() {
        return street;
    }

    @Override
    protected Iterable<Object> equalityComponents() {
        return List.of(country, city, street, house, apartment);
    }
}
