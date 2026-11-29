package microarch.delivery.core.domain.model.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VolumeTest {

    @Test
    void requiresPositiveVolume() {
        assertThat(Volume.create(0).isFailure()).isTrue();
        assertThat(Volume.create(-1).isFailure()).isTrue();
        assertThat(Volume.create(1).getValue().getValue()).isEqualTo(1);
    }

    @Test
    void comparesByValue() {
        Volume first = Volume.create(3).getValue();
        Volume sameValue = Volume.create(3).getValue();

        assertThat(first).isEqualTo(sameValue).hasSameHashCodeAs(sameValue);
        assertThat(first).isNotEqualTo(Volume.create(4).getValue());
    }

    @Test
    void addsVolumesWithoutChangingOperands() {
        Volume first = Volume.create(12).getValue();
        Volume second = Volume.create(8).getValue();

        assertThat(first.add(second).getValue()).isEqualTo(Volume.create(20).getValue());
        assertThat(first.getValue()).isEqualTo(12);
        assertThat(second.getValue()).isEqualTo(8);
    }

    @Test
    void comparesVolumesAtTheBoundary() {
        Volume twenty = Volume.create(20).getValue();

        assertThat(Volume.create(19).getValue().isLessThanOrEqualTo(twenty)).isTrue();
        assertThat(twenty.isLessThanOrEqualTo(twenty)).isTrue();
        assertThat(Volume.create(21).getValue().isLessThanOrEqualTo(twenty)).isFalse();
    }

    @Test
    void rejectsMissingOperandAndArithmeticOverflow() {
        Volume maximum = Volume.create(Integer.MAX_VALUE).getValue();

        assertThat(maximum.add(null).getError().getCode()).isEqualTo("value.is.required");
        assertThat(maximum.add(Volume.create(1).getValue()).getError().getCode()).isEqualTo("volume.overflow");
        assertThat(maximum.getValue()).isEqualTo(Integer.MAX_VALUE);
    }
}
