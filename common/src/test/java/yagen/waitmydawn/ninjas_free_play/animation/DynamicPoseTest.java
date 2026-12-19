package yagen.waitmydawn.ninjas_free_play.animation;

import org.junit.jupiter.api.Test;
import yagen.waitmydawn.ninjas_free_play.animation.core.*;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DynamicPoseTest {
    private static final AnimationPlayer.Sample STANDING = new AnimationPlayer.Sample(AnimationPose.IDENTITY, 1);

    @Test void turnsMirrorAndRepeatedRenderPassesDoNotAccumulate() {
        for (int sign : new int[]{1, -1}) {
            var motion = new MotionDynamics();
            motion.update(1, new Vector3(.3, 0, 0), false, true, true, true);
            motion.update(2, new Vector3(0, 0, .5 * sign), false, true, true, true);
            var body = motion.apply(STANDING, .5, false, true).pose().bone(Bone.BODY);
            assertTrue(body.rotation().z() * sign > 0);
            assertTrue(body.rotation().x() > 0);
            motion.update(2, Vector3.ZERO, true, true, false, false);
            assertEquals(body, motion.apply(STANDING, .5, false, true).pose().bone(Bone.BODY));
            motion.update(3, new Vector3(10, 0, 0), true, true, false, false);
            assertSame(STANDING, motion.apply(STANDING, .5, false, true));
        }
    }

    @Test void landingRequiresAnAirborneActionAndFadesAfterEightTicks() {
        for (boolean action : new boolean[]{true, false}) {
            var motion = new MotionDynamics();
            motion.update(1, new Vector3(0, -.9, 0), false, true, action, false);
            for (int t = 2; t <= 10; t++) {
                motion.update(t, Vector3.ZERO, true, true, false, false);
                var sample = motion.apply(AnimationPlayer.Sample.EMPTY, 0, false, true);
                if (action && t > 2 && t < 10) {
                    assertTrue(sample.pose().bone(Bone.LEFT_LEG).bend() > 0);
                    assertTrue(sample.weight() > 0 && sample.weight() < 1);
                } else assertSame(AnimationPlayer.Sample.EMPTY, sample);
            }
        }
    }

    @Test void compactDescentBuffersShortSupportGapsWithoutRepeatedLandings() {
        var motion = new MotionDynamics();
        for (int t = 1; t <= 6; t++) {
            motion.update(t, new Vector3(.3, -.25, 0), false, true, true, true, true);
            var pose = motion.apply(STANDING, 1, true, true).pose();
            double lift = -pose.bone(Bone.ROOT).position().y() * PlayerModelSpace.RENDER_SCALE / 16;
            assertTrue(lift > 0 && lift <= .100001);
            assertSame(STANDING, motion.apply(STANDING, 1, false, false));
        }
        for (int t = 7; t < 20; t++) {
            motion.update(t, new Vector3(.3, 0, 0), true, true, true, true, true);
            assertEquals(0, motion.landing(1));
        }
        assertSame(STANDING, motion.apply(STANDING, 1, true, true));
        motion.update(20, new Vector3(.3, -.7, 0), false, true, true, true, true);
        motion.update(21, new Vector3(.3, 0, 0), true, true, true, true, true);
        assertTrue(motion.landing(1) > 0);
    }

    @Test void aFadingSpinKeepsItsRootWindingDuringAbsorption() {
        var motion = new MotionDynamics();
        motion.update(1, new Vector3(0, -.9, 0), false, true, true, false);
        for (int t = 2; t <= 4; t++) motion.update(t, Vector3.ZERO, true, true, false, false);
        var root = new BonePose(Vector3.ZERO, new Vector3(4 * Math.PI, 0, 0), 0);
        var clip = new AnimationPlayer.Sample(new AnimationPose(Map.of(Bone.ROOT, root)), .2);
        assertEquals(clip.weightedRoot().rotation().x(), motion.apply(clip, 0, false, true).weightedRoot().rotation().x(), 1e-8);
        assertSame(clip, motion.apply(clip, 0, false, false));
    }

    @Test void gripHandOffAndConcurrentUseHaveIndependentFades() {
        var arms = new ArmChannels();
        arms.update(0, .2, Bone.RIGHT_ARM, null, false);
        var midpoint = arms.sample(.1, .2);
        assertEquals(new ArmChannels.Weights(0, .5), midpoint);
        arms.update(.1, .2, Bone.LEFT_ARM, null, false);
        assertEquals(midpoint, arms.sample(.1, .2));
        assertEquals(new ArmChannels.Weights(.5, .25), arms.sample(.2, .2));
        arms.update(.2, 0, Bone.LEFT_ARM, Bone.RIGHT_ARM, false);
        assertEquals(new ArmChannels.Weights(1, 1), arms.sample(.2, 0));
        arms.update(.3, 0, null, null, false);
        assertEquals(ArmChannels.Weights.NONE, arms.sample(.3, 0));
        arms.update(.4, 0, Bone.LEFT_ARM, null, true);
        assertEquals(new ArmChannels.Weights(1, 1), arms.sample(.4, 0));
    }

    @Test void backwardLeanKeepsTheGripRigidAroundTheShoulderLine() {
        var tilt = Rotation.fromEuler(new Vector3(-.52, 0, 0));
        var body = new HumanoidRig.Frame(new Vector3(0, 5, -3), tilt);
        var a = new HumanoidRig.Frame(new Vector3(5, 2, -2), Rotation.IDENTITY);
        var b = new HumanoidRig.Frame(new Vector3(-5, 3, 1), Rotation.fromEuler(new Vector3(.7, .3, .2)));
        var first = body.supportedGrip(a, 1);
        var second = body.supportedGrip(b, 1);
        assertEquals(1, first.rotation().dot(Rotation.IDENTITY), 1e-8);
        var before = a.toLocal(b);
        var after = first.toLocal(second);
        for (int i = 0; i < 3; i++) assertEquals(before.position().component(i), after.position().component(i), 1e-8);
        assertEquals(1, before.rotation().dot(after.rotation()), 1e-8);
        assertEquals(body.toModel(a), body.supportedGrip(a, 0));
        var forward = new HumanoidRig.Frame(Vector3.ZERO, tilt.inverse());
        assertEquals(forward.toModel(a), forward.supportedGrip(a, 1));
    }

    @Test void contactMatchesTheDeformedMeshThroughRotatedParentsAndBothSkinWidths() {
        for (boolean slim : new boolean[]{false, true}) {
            for (Bone limb : new Bone[]{Bone.LEFT_ARM, Bone.RIGHT_ARM, Bone.LEFT_LEG, Bone.RIGHT_LEG}) {
                boolean arm = HumanoidRig.parent(limb) == Bone.BODY;
                var body = new BonePose(Vector3.ZERO, new Vector3(.7, -.5, .1), 0);
                var pose = new AnimationPose(Map.of(Bone.BODY, body));
                var frames = HumanoidRig.evaluateBody(pose, slim);
                var frame = frames.get(limb);
                var parent = frames.get(HumanoidRig.parent(limb)).rotation();
                var anchor = arm ? HumanoidRig.palmAnchor(limb, slim) : new Vector3(0, 12, 0);
                var delta = frame.rotation().apply(new Vector3(0, -.08, 0));
                var solved = JointReach.solve(limb, BonePose.IDENTITY, frame, parent, anchor, delta);
                assertTrue(arm ? solved.bend() < 0 : solved.bend() > 0);
                var actual = parent.multiply(Rotation.fromEuler(solved.rotation())).apply(
                        new LimbDeformer(solved.bend(), HumanoidRig.bendCenter(limb), 10).position(anchor));
                var expected = frame.rotation().apply(anchor).add(delta);
                for (int i = 0; i < 3; i++) assertEquals(expected.component(i), actual.component(i), .001);
                var far = JointReach.solve(limb, BonePose.IDENTITY, frame, parent, anchor, new Vector3(30, -30, 0));
                assertTrue(Math.abs(far.bend()) <= .52);
                assertTrue(Math.abs(Rotation.fromEuler(far.rotation()).w()) >= Math.cos(.35 / 2) - 1e-8);
            }
        }
    }
}
