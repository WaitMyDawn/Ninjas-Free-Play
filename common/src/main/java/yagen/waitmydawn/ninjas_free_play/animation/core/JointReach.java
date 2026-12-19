package yagen.waitmydawn.ninjas_free_play.animation.core;

/** Bounded local IK using the same bend band as the rendered skin, including its rigid end sections. */
public final class JointReach {
    private JointReach() {
    }

    public static BonePose solve(Bone bone, BonePose source, HumanoidRig.Frame frame, Rotation parent,
                                 Vector3 anchor, Vector3 displacement) {
        double center = HumanoidRig.bendCenter(bone);
        if (center == 0 || length(displacement) < 1e-5) return source;
        Vector3 end = frame.rotation().apply(endpoint(source.bend(), center, anchor));
        Vector3 target = end.add(displacement);
        double distance = length(target);
        if (distance < 1e-5) return source;
        double sign = Math.abs(source.bend()) > .001 ? Math.signum(source.bend()) :
                (HumanoidRig.parent(bone) == Bone.BODY ? -1 : 1);
        double low = Math.max(0, Math.abs(source.bend()) - .52);
        double high = Math.min(BonePose.MAX_BEND, Math.abs(source.bend()) + .52);
        // The centerline shortens monotonically across the supported bend range.
        for (int i = 0; i < 10; i++) {
            double mid = (low + high) / 2;
            if (length(endpoint(sign * mid, center, anchor)) > distance) low = mid;
            else high = mid;
        }
        double bend = sign * (low + high) / 2;
        var bentEnd = frame.rotation().apply(endpoint(bend, center, anchor));
        var correction = Rotation.between(bentEnd, target).rotationVector();
        double angle = length(correction);
        if (angle > .35) correction = correction.scale(.35 / angle);
        Rotation local = parent.inverse().multiply(Rotation.fromRotationVector(correction)).multiply(frame.rotation());
        return new BonePose(source.position(), local.toEuler(), bend);
    }

    private static Vector3 endpoint(double bend, double center, Vector3 anchor) {
        return new LimbDeformer(bend, center, 10).position(anchor);
    }

    private static double length(Vector3 p) {
        return Math.sqrt(p.x() * p.x() + p.y() * p.y() + p.z() * p.z());
    }
}
