package yagen.waitmydawn.ninjas_free_play.animation.core;

import java.util.EnumMap;

/** One motion history per avatar. Simulation ticks drive the filter even with multiple render passes. */
public final class MotionDynamics {
    private int tick = Integer.MIN_VALUE;
    private Vector3 previous = Vector3.ZERO;
    private Vector3 from = Vector3.ZERO, to = Vector3.ZERO;
    private boolean airborneAction;
    private double impact;
    private double priorLift, lift;
    private int unsupported;
    private int landed;

    public void update(int time, Vector3 delta, boolean grounded, boolean eligible, boolean action, boolean lean) {
        update(time, delta, grounded, eligible, action, lean, false);
    }

    public void update(int time, Vector3 delta, boolean grounded, boolean eligible, boolean action, boolean lean, boolean compact) {
        if (time == tick) return;
        double speed = Math.hypot(delta.x(), delta.z());
        if (!eligible || time != tick + 1 || speed > 4 || Math.abs(delta.y()) > 5) {
            from = to = Vector3.ZERO;
            priorLift = lift = 0;
            unsupported = 0;
            airborneAction = false;
            impact = 0;
            previous = eligible && speed <= 4 && Math.abs(delta.y()) <= 5 ? delta : Vector3.ZERO;
        }
        tick = time;
        if (!eligible || speed > 4 || Math.abs(delta.y()) > 5) return;
        // Short support gaps occur between stair treads. Buffer only the visual descent, never the hitbox.
        priorLift = lift;
        boolean step = compact && speed > .025 && delta.y() <= 0 && delta.y() >= -.55 && unsupported <= 6;
        lift = step ? Math.min(.10, (priorLift - delta.y()) * .45) : 0;
        if (!grounded) {
            unsupported++;
            airborneAction |= action && (!compact || unsupported > 6 || delta.y() < -.55);
            impact = 0;
        } else if (airborneAction) {
            impact = Math.min(1, Math.max(0, (-previous.y() - .12) / .72));
            landed = time;
            airborneAction = false;
        }
        if (grounded) unsupported = 0;
        double prior = Math.hypot(previous.x(), previous.z());
        double turn = prior < .025 || speed < .025 ? 0 :
                (previous.x() * delta.z() - previous.z() * delta.x()) / (prior * speed);
        double bank = turn * Math.min(1, speed / .35);
        double pitch = Math.max(-.13, Math.min(.16, (speed - prior) * .85));
        from = to;
        to = from.lerp(lean ? new Vector3(pitch, -.13 * bank, .22 * bank) : Vector3.ZERO, .42);
        previous = delta;
    }

    public double landing(double partial) {
        if (impact == 0) return 0;
        double age = tick - landed + partial;
        double t = Math.max(0, Math.min(1, age < 2 ? age / 2 : (8 - age) / 6));
        return impact * t * t * (3 - 2 * t);
    }

    public AnimationPlayer.Sample apply(AnimationPlayer.Sample clip, double partial, boolean compact, boolean allowLanding) {
        double load = allowLanding ? landing(partial) : 0;
        Vector3 lean = from.lerp(to, partial);
        double weight = Math.max(clip.weight(), load * .72);
        double offset = compact ? (priorLift + (lift - priorLift) * partial) * 16 / PlayerModelSpace.RENDER_SCALE : 0;
        if (weight == 0 || load == 0 && offset < .0001 && Math.abs(lean.x()) + Math.abs(lean.z()) < .0001) return clip;
        double fraction = clip.weight() / weight;
        var pose = fraction == 1 ? clip.pose() : AnimationPose.IDENTITY.blend(clip.pose(), fraction);
        var bones = new EnumMap<Bone, BonePose>(Bone.class);
        for (Bone b : Bone.values()) bones.put(b, pose.bone(b));
        // The root may carry multiple unwrapped revolutions. Keep its weighted rotation exactly intact.
        var root = clip.pose().bone(Bone.ROOT);
        double compression = load / weight;
        bones.put(Bone.ROOT, new BonePose(root.position().scale(fraction)
                .add(new Vector3(0, compression * (compact ? .25 : .87) - offset, 0)), root.rotation().scale(fraction), 0));
        adjust(bones, Bone.BODY, lean.add(new Vector3(compression * .22, 0, 0)), 0);
        for (Bone arm : new Bone[]{Bone.LEFT_ARM, Bone.RIGHT_ARM}) {
            double side = arm == Bone.LEFT_ARM ? -1 : 1;
            adjust(bones, arm, new Vector3(-lean.x() * 1.4, 0, side * .15 * compression - lean.z() * .6),
                    -compression * .3);
        }
        double knee = compression * (compact ? .16 : .98);
        for (Bone leg : new Bone[]{Bone.LEFT_LEG, Bone.RIGHT_LEG}) {
            adjust(bones, leg, new Vector3(-knee / 2, 0, 0), knee);
        }
        return new AnimationPlayer.Sample(new AnimationPose(bones), weight);
    }

    private static void adjust(EnumMap<Bone, BonePose> bones, Bone bone, Vector3 angle, double bend) {
        var pose = bones.get(bone);
        bones.put(bone, new BonePose(pose.position(), pose.rotation().add(angle),
                Math.max(-BonePose.MAX_BEND, Math.min(BonePose.MAX_BEND, pose.bend() + bend))));
    }
}
