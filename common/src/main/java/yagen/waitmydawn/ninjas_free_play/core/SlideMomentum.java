package yagen.waitmydawn.ninjas_free_play.core;

import yagen.waitmydawn.ninjas_free_play.animation.core.Vector3;

/**
 * Repeated entries share an unboosted reference until ordinary grounded movement ends the chain.
 */
public final class SlideMomentum {
    public static final int RECOVERY_TICKS = 6;
    private boolean active;
    private double referenceSpeed;
    private int recoveryTicks;
    private long lastRecoveryTick = Long.MIN_VALUE;

    public Vector3 launch(ParkourFrame frame, Vector3 current, MovementValues values) {
        boolean first = !active;
        Vector3 entry = resolveEntry(frame, current, first);
        if (first) {
            active = true;
            referenceSpeed = Math.hypot(entry.x(), entry.z());
        }
        recoveryTicks = 0;
        return scaleEntry(entry, values, first);
    }

    // The server snapshot already reserved this slide. Resolve motion from the pre-acknowledgement
    // chain without mutating the restored ledger or granting a second boost on re-entry.
    public static Vector3 confirmedLanding(SlideBoostSnapshot before, ParkourFrame frame, Vector3 current, MovementValues values) {
        boolean first = !before.active();
        return scaleEntry(resolveEntry(frame, current, first), values, first);
    }

    private static Vector3 scaleEntry(Vector3 entry, MovementValues values, boolean first) {
        double multiplier = values.get(MovementAttribute.SLIDE_SPEED_MULTIPLIER);
        double scale = first ? multiplier : Math.min(1, multiplier);
        return new Vector3(entry.x() * scale, entry.y(), entry.z() * scale);
    }

    private static Vector3 resolveEntry(ParkourFrame frame, Vector3 current, boolean first) {
        double speed = Math.hypot(current.x(), current.z()), actual = frame.speed();
        double dot = current.x() * frame.speedX() + current.z() * frame.speedZ();
        // Previous displacement contains the release tick's input before vanilla drag. Only a fresh
        // chain may restore all of it. A running chain may recover ordinary walking or sprint speed.
        double history = first ? actual : Math.min(actual, frame.ordinaryGroundSpeed());
        boolean aligned = speed > 1e-8 && dot >= speed * actual * .999;
        double x = current.x(), z = current.z();
        if (history > speed && (aligned || first && speed < 1e-8)) {
            if (first) {
                x = frame.speedX();
                z = frame.speedZ();
            } else {
                // Preserve the collision-resolved direction, especially an axis zeroed by a wall.
                x *= history / speed;
                z *= history / speed;
            }
        }
        return new Vector3(x, current.y(), z);
    }

    public void observe(boolean eligible, boolean ordinaryGround, long tick, ParkourFrame frame) {
        if (!eligible) {
            reset();
            return;
        }
        if (!active) return;
        boolean normal = ordinaryGround && frame.speed() <= frame.ordinaryGroundSpeed() + 1e-4;
        if (!normal) {
            recoveryTicks = 0;
            lastRecoveryTick = tick;
            return;
        }
        if (tick == lastRecoveryTick) return;
        // Missing simulation samples cannot certify a continuous period of ordinary movement.
        recoveryTicks = tick == lastRecoveryTick + 1 ? recoveryTicks + 1 : 1;
        lastRecoveryTick = tick;
        if (recoveryTicks >= RECOVERY_TICKS) reset();
    }

    public void reset() {
        active = false;
        referenceSpeed = 0;
        recoveryTicks = 0;
        lastRecoveryTick = Long.MIN_VALUE;
    }

    public SlideBoostSnapshot snapshot() {
        return new SlideBoostSnapshot(active, referenceSpeed, recoveryTicks);
    }

    public void restore(SlideBoostSnapshot state, long tick) {
        active = state.active();
        referenceSpeed = state.referenceSpeed();
        recoveryTicks = state.recoveryTicks();
        lastRecoveryTick = tick;
    }
}
