package yagen.waitmydawn.ninjas_free_play.animation.core;

/** Independent grip transitions allow an off-hand use and a main-hand swing to overlap. */
public final class ArmChannels {
    public record Weights(double left, double right) {
        public static final Weights NONE = new Weights(0, 0);

        public double weight(Bone arm) {
            return switch (arm) {
                case LEFT_ARM -> left;
                case RIGHT_ARM -> right;
                default -> throw new IllegalArgumentException("Expected arm");
            };
        }
    }

    private static final class Channel {
        double start, from, target;

        void update(boolean active, double time, double duration) {
            double next = active ? 1 : 0;
            if (target == next) return;
            from = value(time, duration);
            target = next;
            start = time;
        }

        double value(double time, double duration) {
            double t = duration <= 0 ? 1 : Math.max(0, Math.min(1, (time - start) / duration));
            return from + (target - from) * t * t * (3 - 2 * t);
        }
    }

    private final Channel left = new Channel(), right = new Channel();

    public void update(double time, double duration, Bone use, Bone swing, boolean paired) {
        left.update(paired || use == Bone.LEFT_ARM || swing == Bone.LEFT_ARM, time, duration);
        right.update(paired || use == Bone.RIGHT_ARM || swing == Bone.RIGHT_ARM, time, duration);
    }

    public Weights sample(double time, double duration) {
        return new Weights(left.value(time, duration), right.value(time, duration));
    }
}
