package yagen.waitmydawn.ninjas_free_play.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AirSteeringTest {
    private final MovementValues defaults = new MovementValues(MovementAttribute::defaultValue);
    private final AirSteering steering = new AirSteering();

    private void input(int tick, int left, int forward) {
        steering.sample(tick, new InputGate.Buttons(false, false, false, false, left, forward, true));
    }

    @Test void mirrorsAtAnyCarriedSpeedAndSpendsOneBudgetPerTick() {
        int tick = 0;
        for (int sign : new int[]{-1, 1}) for (double speed : new double[]{.22, .729, 1.179, 4}) {
            double x = 0, z = speed;
            for (int i = 0; i < 15; i++) {
                input(++tick, sign, 0);
                var v = steering.turn(tick, x, z, 0, PostureSnapshot.EMPTY, defaults);
                x = v.x();
                z = v.z();
                assertEquals(speed, Math.hypot(x, z), 1e-12);
                input(tick, -sign, 0);
                assertNull(steering.turn(tick, x, z, 0, PostureSnapshot.EMPTY, defaults));
            }
            assertEquals(sign * 30, Math.toDegrees(Math.atan2(x, z)), 1e-9);
        }
    }

    @Test void targetDoesNotOvershootAcrossYawSeam() {
        input(1, 0, 1);
        var v = steering.turn(1, 0, -1, -179, PostureSnapshot.EMPTY, defaults);
        assertEquals(Math.sin(Math.toRadians(1)), v.x(), 1e-10);
        assertEquals(-Math.cos(Math.toRadians(1)), v.z(), 1e-10);
    }

    @Test void rollStartsLockedThenUsesItsOwnRatio() {
        for (int tick = 0; tick <= 3; tick++) {
            input(tick, 1, 0);
            var roll = new PostureSnapshot(false,false,false,true,true,1,0,tick,10-tick,10,10);
            var v = steering.turn(tick, 0, 1, 0, roll, defaults);
            if (tick < 3) assertNull(v);
            else assertEquals(.5, Math.toDegrees(Math.atan2(v.x(), v.z())), 1e-9);
        }
    }

    @Test void legacyInputHandlesBrakingLowSpeedAndDisabledControl() {
        input(1, 0, 0);
        assertNull(steering.turn(1, 0, 1, 0, PostureSnapshot.EMPTY, defaults));
        input(2, 0, -1);
        assertNull(steering.turn(2, 0, 1, 1, PostureSnapshot.EMPTY, defaults));
        input(3, 1, 0);
        assertNull(steering.turn(3, 0, .01, 0, PostureSnapshot.EMPTY, defaults));
        for (var key : new MovementAttribute[]{MovementAttribute.AIR_TURN_RATE, MovementAttribute.GLIDE_CONTROL_MULTIPLIER}) {
            var disabled = new MovementValues(k -> k == key ? 0 : k.defaultValue());
            assertNull(steering.turn(3, 0, 1, 0, PostureSnapshot.EMPTY, disabled));
        }
        assertNull(steering.turn(4, 0, 1, 0, PostureSnapshot.EMPTY, defaults));
        steering.reset();
        assertNull(steering.turn(3, 0, 1, 0, PostureSnapshot.EMPTY, defaults));
    }
}
