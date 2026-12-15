package yagen.waitmydawn.ninjas_free_play.core;

/**
 * Preserves faster incoming horizontal vectors; low-speed rolls supply the missing along-path drive.
 */
public final class RollDrive {
    private static final double FULL_INPUT_SPEED = 12;
    private static final double AIR_SPEED_LIMIT_FACTOR = 3;

    public record Velocity(double x, double z) {
    }

    private RollDrive() {
    }

    /**
     * Vanilla samples the direction keys before the roll suppresses movement input.
     * Scale that first grounded step with the drive, without scaling carried velocity.
     */
    public static double inputScale(PostureSnapshot state) {
        if (state.rollRemaining() == 0) return 1;
        if (state.airRollUsed() || state.rollAge() > 0) return 0;
        return Math.min(1, state.rollSpeed() * MovementValues.TICKS_PER_SECOND / FULL_INPUT_SPEED);
    }

    /** Only the accepted airborne start can add speed. Later travel ticks use sustain. */
    public static Velocity launchAir(double x, double z, double yawDegrees, double speedPerTick) {
        validate(x, z, yawDegrees, speedPerTick);
        double yaw = Math.toRadians(yawDegrees), dx = -Math.sin(yaw), dz = Math.cos(yaw);
        double speed = Math.hypot(x, z);
        // Remove only the braking component, so a drift across the roll axis cannot disable a side flip.
        double along = x * dx + z * dz;
        if (along < 0 && speed > 0) {
            if (speed < speedPerTick) return sustain(x, z, yawDegrees, speedPerTick, 0);
            dx -= along * x / (speed * speed);
            dz -= along * z / (speed * speed);
        }
        double boost = Math.min(speedPerTick, Math.max(0, AIR_SPEED_LIMIT_FACTOR * speedPerTick - speed));
        return new Velocity(x + dx * boost, z + dz * boost);
    }

    private static void validate(double x, double z, double yawDegrees, double speedPerTick) {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(yawDegrees)
                || !Double.isFinite(speedPerTick) || speedPerTick < 0) {
            throw new IllegalArgumentException("Invalid roll drive state");
        }
    }

    public static Velocity sustain(double x, double z, double yawDegrees, double speedPerTick, double phase) {
        validate(x, z, yawDegrees, speedPerTick);
        if (!Double.isFinite(phase)) throw new IllegalArgumentException("Invalid roll phase");
        double yaw = Math.toRadians(yawDegrees), dx = -Math.sin(yaw), dz = Math.cos(yaw);
        double finish = Math.max(0, Math.min(1, (phase - 0.75) / 0.25));
        double target = speedPerTick * (1 - 0.7 * finish * finish * (3 - 2 * finish));
        // A fast incoming movement keeps its vector even when the animation rolls in another direction.
        if (Math.hypot(x, z) >= target) return new Velocity(x, z);
        double addition = Math.max(0, target - x * dx - z * dz);
        return new Velocity(x + dx * addition, z + dz * addition);
    }
}
