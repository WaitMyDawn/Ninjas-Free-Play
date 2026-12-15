package yagen.waitmydawn.ninjas_free_play.core;

public final class SlidePrediction {
    private SlidePrediction() {}

    // A server correction already carries velocity. A local landing already consumed the kick intent.
    public static boolean serverLandedFirst(boolean correction, MovementSnapshot incoming, ParkourSnapshot local) {
        return !correction && incoming.grounded() && incoming.parkour().mode() == ParkourMode.SLIDE
                && local.landingSlide();
    }

    public static boolean sameSlide(ParkourSnapshot incoming, ParkourSnapshot replayed) {
        return incoming.mode() == ParkourMode.SLIDE && replayed.mode() == ParkourMode.SLIDE
                && incoming.instance() == replayed.instance();
    }

    public static boolean needsVelocityCorrection(double predicted, double authoritative) {
        if (!Double.isFinite(predicted) || predicted < 0 || !Double.isFinite(authoritative) || authoritative < 0)
            throw new IllegalArgumentException("Invalid slide velocity");
        // Displacement and input packets are sampled on different simulation boundaries.
        return Math.abs(predicted - authoritative) > Math.max(.02, authoritative * .1);
    }
}
