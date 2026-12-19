package yagen.waitmydawn.ninjas_free_play.camera.core;

import yagen.waitmydawn.ninjas_free_play.animation.core.Vector3;

/** Evaluates shoulder room at simulation rate, independently of the rendered perspective. */
public final class SurvivalCamera {
    private static final int ENTER_TICKS = 3;
    private static final int EXIT_TICKS = 7;
    private Vector3 previousEye;
    private int lastTick;
    private int since;
    private boolean pending;
    private boolean firstPerson;
    private boolean feetObscureTarget;
    private Vector3 adjustment = Vector3.ZERO;

    public void reset() {
        previousEye = null;
        pending = firstPerson = false;
        feetObscureTarget = false;
        adjustment = Vector3.ZERO;
    }

    public boolean firstPerson() {
        return firstPerson;
    }

    public Vector3 adjustment() {
        return adjustment;
    }

    /** Only suppress the camera entity when the camera clips its head or the target is under its feet. */
    public boolean hideBody(Vector3 cameraFromEye, Vector3 blockFromFeet, double scale, double width) {
        double radius = width * (feetObscureTarget ? .6 : .45);
        feetObscureTarget = blockFromFeet != null && Math.abs(blockFromFeet.y()) <= .12 * scale
                && Math.hypot(blockFromFeet.x(), blockFromFeet.z()) < radius;
        return feetObscureTarget || CameraGeometry.length(cameraFromEye) < .42 * scale;
    }

    public void update(int tick, Vector3 eye, double yaw, double pitch, double scale, CameraSettings settings,
                       double aimDistance, boolean allowFirstPerson, CameraRig.Sweep sweep) {
        if (previousEye != null && (tick < lastTick || tick > lastTick + 1
                || CameraGeometry.length(eye.add(previousEye.scale(-1))) > 8 * scale)) reset();
        lastTick = tick;
        previousEye = eye;
        var basis = CameraGeometry.basis(yaw, pitch);
        var requested = new Vector3(settings.distance(), settings.horizontal(), settings.vertical());
        // Near work needs more separation between the sight line and the player's silhouette.
        double steep = clamp((Math.abs(pitch) - 40) / 40);
        double near = clamp((2.5 - aimDistance / scale) / 1.5);
        double work = Math.max(steep, near);
        var normal = new Vector3(requested.x() * (1 - .22 * work), requested.y(),
                requested.z() + .35 * work * (1 - steep));
        double radius = settings.radius() * scale;
        double free = clearance(eye, basis, scale, radius, normal, sweep);
        var best = normal;
        double depth = free * normal.x();
        if (free < .98) {
            // Use the remaining shoulder width while keeping the camera well behind the head.
            var tucked = new Vector3(normal.x(), normal.y() * free * .86, normal.z() * free * .86);
            double tuckedDepth = tucked.x() * clearance(eye, basis, scale, radius, tucked, sweep);
            if (tuckedDepth > depth + .08) {
                best = tucked;
                depth = tuckedDepth;
            }
            if (depth < normal.x() * .75) {
                var center = new Vector3(normal.x(), 0, 0);
                double centerDepth = center.x() * clearance(eye, basis, scale, radius, center, sweep);
                if (centerDepth > depth + .08) {
                    best = center;
                    depth = centerDepth;
                }
            }
        }
        if (Math.abs(best.y()) < .55 && Math.abs(normal.y()) >= .55 && steep < .5) {
            var raised = new Vector3(best.x(), best.y(), Math.max(1.1, best.z()));
            double raisedDepth = raised.x() * clearance(eye, basis, scale, radius, raised, sweep);
            if (raisedDepth >= depth - .08) {
                best = raised;
                depth = raisedDepth;
            }
        }
        adjustment = best.add(requested.scale(-1));
        if (!allowFirstPerson) {
            pending = firstPerson = false;
            return;
        }
        // Look for enclosure at the eye, even when the rear ray runs the length of a tunnel.
        double margin = firstPerson ? .16 : 0;
        double side = (.78 + margin) * scale;
        boolean confined = depth < Math.min(.72 + margin, normal.x() * .65)
                || (blocked(eye, basis.right().scale(side), radius, sweep)
                && blocked(eye, basis.right().scale(-side), radius, sweep)
                && blocked(eye, new Vector3(0, (.75 + margin) * scale, 0), radius, sweep));
        if (confined == firstPerson) {
            pending = false;
        } else {
            if (!pending) since = tick;
            pending = true;
            if (tick - since >= (firstPerson ? EXIT_TICKS : ENTER_TICKS)) {
                firstPerson = confined;
                pending = false;
            }
        }
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static double clearance(Vector3 eye, CameraGeometry.Basis basis, double scale, double radius,
                                    Vector3 offsets, CameraRig.Sweep sweep) {
        var offset = CameraGeometry.offset(basis, offsets.x(), offsets.y(), offsets.z());
        return sweep.fraction(eye, eye.add(offset.scale(scale)), radius);
    }

    private static boolean blocked(Vector3 eye, Vector3 offset, double radius, CameraRig.Sweep sweep) {
        return sweep.fraction(eye, eye.add(offset), radius) < 1;
    }
}
