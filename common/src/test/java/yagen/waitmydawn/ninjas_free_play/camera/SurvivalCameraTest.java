package yagen.waitmydawn.ninjas_free_play.camera;

import org.junit.jupiter.api.Test;
import yagen.waitmydawn.ninjas_free_play.animation.core.Vector3;
import yagen.waitmydawn.ninjas_free_play.camera.core.*;

import static org.junit.jupiter.api.Assertions.*;

class SurvivalCameraTest {
    private static final Vector3 EYE = new Vector3(0, 1.62, 0);
    private static final Vector3 BACK = new Vector3(0, 0, -4);
    private static final CameraSettings DEFAULT = CameraSettings.DEFAULT;
    private static final CameraRig.Sweep OPEN = (a, b, r) -> 1;
    private static final CameraRig.Sweep WALL = room(.5, 20, 20, 20);
    private static final CameraRig.Sweep MINE = room(.5, .5, 2, 20);

    // Distances to the two walls, ceiling height and distance to the rear wall.
    private static CameraRig.Sweep room(double left, double right, double top, double back) {
        return (a, b, radius) -> {
            var d = b.add(a.scale(-1));
            double t = 1;
            if (d.x() < 0) t = Math.min(t, (a.x() + left - radius) / -d.x());
            if (d.x() > 0) t = Math.min(t, (right - radius - a.x()) / d.x());
            if (d.y() > 0) t = Math.min(t, (top - radius - a.y()) / d.y());
            if (d.y() < 0) t = Math.min(t, (a.y() - radius) / -d.y());
            if (d.z() < 0) t = Math.min(t, (a.z() + back - radius) / -d.z());
            return Math.max(0, t);
        };
    }

    @Test void uniformContractionLosesDepthEvenWithOnlyOneWall() {
        for (var scene : new CameraRig.Sweep[]{WALL, MINE}) {
            var rig = new CameraRig();
            rig.sample(0, EYE, 0, 0, BACK, 1, DEFAULT, scene);
            var baseline = rig.sample(1, EYE, 0, 0, BACK, 1, DEFAULT, scene);
            assertEquals(3.2 * (.5 - .12) / 1.75, -baseline.position().z(), 1e-6);
        }
    }

    private static void step(SurvivalCamera camera, int tick, CameraRig.Sweep scene) {
        camera.update(tick, EYE, 0, 0, 1, DEFAULT, 8, true, scene);
    }

    @Test void eitherShoulderCanKeepRearDepthAtASideWall() {
        for (int sign : new int[]{1, -1}) {
            var view = new SurvivalCamera();
            var rig = new CameraRig();
            var settings = new CameraSettings(3.2, sign * 1.75, .25, .08, .2, .12, .12);
            var wall = sign == 1 ? WALL : room(20, .5, 20, 20);
            for (int tick = 0; tick <= 40; tick++) {
                view.update(tick, EYE, 0, 0, 1, settings, 8, true, wall);
                var frame = rig.sample(tick / 20., EYE, 0, 0, BACK, 1, settings, wall, view.adjustment());
                assertFalse(view.firstPerson());
                assertTrue(Math.abs(frame.position().x()) <= .38 + 1e-6);
                if (tick == 40) {
                    assertEquals(-3.2, frame.position().z(), 1e-6);
                    assertTrue(frame.position().y() > EYE.y() + .9);
                    assertTrue(frame.position().x() * sign < 0);
                }
            }
        }
    }

    @Test void crossingDoorAndPausingDoNotTriggerFirstPerson() {
        var view = new SurvivalCamera();
        for (int i = 0; i < 120; i++) step(view, i / 40, MINE);
        step(view, 3, OPEN);
        assertFalse(view.firstPerson());
    }

    @Test void tunnelEntersOnceAndBriefGapDoesNotRestore() {
        var view = new SurvivalCamera();
        for (int tick = 0; tick < 3; tick++) {
            step(view, tick, MINE);
            assertFalse(view.firstPerson());
        }
        step(view, 3, MINE);
        assertTrue(view.firstPerson());
        for (int tick = 4; tick < 10; tick++) step(view, tick, OPEN);
        step(view, 10, MINE);
        for (int tick = 11; tick < 18; tick++) {
            step(view, tick, OPEN);
            assertTrue(view.firstPerson());
        }
        step(view, 18, OPEN);
        assertFalse(view.firstPerson());
        assertEquals(Vector3.ZERO, view.adjustment());
    }

    @Test void disablingOrResettingReleasesTheTemporaryView() {
        var view = new SurvivalCamera();
        for (int tick = 0; tick <= 3; tick++) step(view, tick, MINE);
        view.update(4, EYE, 0, 0, 1, DEFAULT, 8, false, MINE);
        assertFalse(view.firstPerson());
        for (int tick = 5; tick <= 8; tick++) step(view, tick, MINE);
        assertTrue(view.firstPerson());
        view.reset();
        assertFalse(view.firstPerson());
        assertEquals(Vector3.ZERO, view.adjustment());
    }

    @Test void teleportAndWorldClockChangeClearStaleProbes() {
        var view = new SurvivalCamera();
        for (int tick = 0; tick <= 3; tick++) step(view, tick, MINE);
        view.update(4, new Vector3(16, 2, 2), 0, 0, 1, DEFAULT, 5, true, OPEN);
        assertFalse(view.firstPerson());
        for (int tick = 5; tick <= 8; tick++) step(view, tick, MINE);
        step(view, 0, OPEN);
        assertFalse(view.firstPerson());
    }

    @Test void closeWorkDoesNotChangeAimOrForcePerspective() {
        for (double pitch : new double[]{-90, 0, 90}) {
            var view = new SurvivalCamera();
            var rig = new CameraRig();
            for (int tick = 0; tick <= 12; tick++) {
                view.update(tick, EYE, 25, pitch, 1, DEFAULT, 1, true, OPEN);
                var frame = rig.sample(tick / 20., EYE, 25, pitch, BACK, 1, DEFAULT, OPEN, view.adjustment());
                assertEquals(new CameraGeometry.Angles(25, pitch), frame.angles());
                assertTrue(view.adjustment().x() < 0);
                assertFalse(view.firstPerson());
            }
        }
    }

    @Test void customCloseViewIsNotAConfinedSpace() {
        var view = new SurvivalCamera();
        var close = new CameraSettings(.5, 0, 0, .08, .2, .12, .12);
        for (int tick = 0; tick < 12; tick++)
            view.update(tick, EYE, 0, 0, .5, close, 8, true, OPEN);
        assertFalse(view.firstPerson());
    }

    @Test void feetOnlyHideAtTheWorkedSurfaceAndReleaseWithHysteresis() {
        var view = new SurvivalCamera();
        assertFalse(view.hideBody(BACK, new Vector3(.31, 0, 0), 1, .6));
        assertTrue(view.hideBody(BACK, Vector3.ZERO, 1, .6));
        assertTrue(view.hideBody(BACK, new Vector3(.31, 0, 0), 1, .6));
        assertFalse(view.hideBody(BACK, new Vector3(0, -.8, 0), 1, .6));
        assertFalse(view.hideBody(BACK, null, 1, .6));
        assertTrue(view.hideBody(new Vector3(.25, .05, .05), null, 1, .6));
        assertFalse(view.firstPerson());
    }
}
