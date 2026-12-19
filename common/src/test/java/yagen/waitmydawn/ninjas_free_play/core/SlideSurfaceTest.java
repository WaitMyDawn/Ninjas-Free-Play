package yagen.waitmydawn.ninjas_free_play.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SlideSurfaceTest {
    private static MovementValues values(double friction, double influence) {
        return new MovementValues(k -> switch (k) {
            case SLIDE_FRICTION -> friction;
            case SLIDE_SURFACE_INFLUENCE -> influence;
            default -> k.defaultValue();
        });
    }

    @Test void optInBlendsAtBoundariesAndLeavesStandardFrictionUntouched() {
        var defaults = new MovementValues(MovementAttribute::defaultValue);
        assertEquals(.97, defaults.slideRetention(.989f));
        for (double mix : new double[]{0, .5, 1}) {
            var settings = values(.03, mix);
            assertEquals(.97, settings.slideRetention(.6f));
            assertEquals(.97 + .0225 * mix, settings.slideRetention(.989f), 1e-9);
            assertEquals(.97, settings.slideRetention(.6f));
            assertEquals(.97, settings.slideRetention(Float.NaN));
        }
    }

    @Test void extremeSurfacesCannotReverseOrAccelerateASlide() {
        assertEquals(0, values(1, 1).slideRetention(-1));
        assertEquals(1, values(0, 1).slideRetention(5));
        assertEquals(.955, values(.03, 1).slideRetention(0), 1e-9);
        assertEquals(.9925, values(.03, 1).slideRetention(1), 1e-9);
    }
}
