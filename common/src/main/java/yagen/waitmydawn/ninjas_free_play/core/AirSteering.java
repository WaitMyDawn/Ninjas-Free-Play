package yagen.waitmydawn.ninjas_free_play.core;

/** Local travel owns the angle budget. Replaying action packets must never rotate velocity again. */
public final class AirSteering {
    private long sampled = Long.MIN_VALUE, used = Long.MIN_VALUE;
    private float strafe, forward;

    public record Velocity(double x, double z) {}

    public void sample(long tick, InputGate.Buttons buttons) {
        sampled = tick;
        strafe = buttons.strafe();
        forward = buttons.forward();
    }

    public void reset() {
        sampled = used = Long.MIN_VALUE;
    }

    /** A null result preserves the existing travel input, including low-speed acceleration and braking. */
    public Velocity turn(long tick, double x, double z, float yaw, PostureSnapshot posture, MovementValues values) {
        if (sampled != tick || used == tick || strafe == 0 && forward == 0
                || Math.hypot(x, z) < MovementValues.SLIDE_ENTER_BLOCKS_PER_TICK
                || values.get(MovementAttribute.GLIDE_CONTROL_MULTIPLIER) == 0) return null;
        double rate = values.get(MovementAttribute.AIR_TURN_RATE);
        if (posture.rollRemaining() > 0) {
            if (posture.rollAge() < 3) return null;
            rate *= values.get(MovementAttribute.AIR_ROLL_TURN_RATIO);
        }
        if (rate == 0) return null;

        double heading = Math.toRadians(yaw);
        double dx = strafe * Math.cos(heading) - forward * Math.sin(heading);
        double dz = forward * Math.cos(heading) + strafe * Math.sin(heading);
        double angle = Math.atan2(x * dz - z * dx, x * dx + z * dz);
        // Leave a narrow dead zone around reverse so tiny mouse movements cannot select a U-turn.
        if (!Double.isFinite(angle) || Math.abs(angle) >= Math.toRadians(175)) return null;
        used = tick;
        double limit = Math.toRadians(rate);
        double turn = Math.max(-limit, Math.min(limit, angle));
        double sin = Math.sin(turn), cos = Math.cos(turn);
        return new Velocity(x * cos - z * sin, x * sin + z * cos);
    }
}
