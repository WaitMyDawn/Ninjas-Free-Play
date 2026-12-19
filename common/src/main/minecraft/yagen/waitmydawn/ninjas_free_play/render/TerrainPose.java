package yagen.waitmydawn.ninjas_free_play.render;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import yagen.waitmydawn.ninjas_free_play.animation.core.*;
import yagen.waitmydawn.ninjas_free_play.config.ClientConfigs;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

final class TerrainPose {
    private record History(PoseCorrectionSmoother smoother, int tick) {}
    private static final Map<AbstractClientPlayer, History> HISTORY = new WeakHashMap<>();
    private static final Bone[] LIMBS = {Bone.LEFT_ARM, Bone.RIGHT_ARM, Bone.LEFT_LEG, Bone.RIGHT_LEG};

    private TerrainPose() {
    }

    static void clear() {
        HISTORY.clear();
    }

    static AnimationPlayer.Sample apply(PlayerAnimationContext context, AnimationPlayer.Sample sample,
                                         float partial, boolean slim) {
        var player = context.entity;
        if (AnimationPreviewController.isActive(player, partial)) return sample;
        boolean feet = player.onGround() && MovementAnimations.footSupport(player, partial);
        var hands = PlayerAnimations.contacts(player, partial);
        boolean contact = feet || hands.left() > 0 || hands.right() > 0;
        History history = HISTORY.get(player);
        if (history != null && (player.tickCount < history.tick() || player.tickCount - history.tick() > 8)) {
            HISTORY.remove(player);
            history = null;
        }
        if (!contact && history == null) return sample;
        var source = sample.pose();
        var target = source;
        if (contact) {
            var frames = HumanoidRig.evaluateBody(source, slim);
            var bones = new EnumMap<Bone, BonePose>(Bone.class);
            for (Bone bone : Bone.values()) bones.put(bone, source.bone(bone));
            Vec3 origin = player.getPosition(partial);
            double scale = player.getScale();
            var up = context.rootWorldRotation.inverse().apply(new Vector3(0, 1, 0));
            for (Bone bone : LIMBS) {
                boolean hand = HumanoidRig.parent(bone) == Bone.BODY;
                double weight = hand ? (bone == Bone.LEFT_ARM ? hands.left() : hands.right())
                        * (1 - context.armUseWeight.weight(bone)) : feet ? 1 : 0;
                if (weight <= 0) continue;
                var frame = frames.get(bone);
                var anchor = hand ? HumanoidRig.palmAnchor(bone, slim) : new Vector3(0, 12, 0);
                var point = hand ? frame.transform(new LimbDeformer(source.bone(bone).bend(), 4, 10).position(anchor))
                        : FootSupport.point(source, bone, up, 0);
                var offset = PlayerModelSpace.offset(point, sample.weightedRoot().position(), context.rootLocalRotation,
                        context.baseRotation, context.heightScale, scale);
                var position = origin.add(offset.x(), offset.y(), offset.z());
                // A raised swing foot and a limb over a ledge must remain free.
                if (!hand && offset.y() > .14 * scale) continue;
                var hit = player.level().clip(new ClipContext(position.add(0, .32 * scale, 0),
                        position.add(0, -.22 * scale, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP) continue;
                double dy = (hit.getLocation().y - position.y) / scale + .012;
                if (Math.abs(dy) < .006 || !hand && dy < -.085) continue;
                double pixels = Math.max(-2, Math.min(3, dy * 16 / (PlayerModelSpace.RENDER_SCALE * context.heightScale)));
                var delta = up.scale(pixels * weight * sample.weight());
                bones.put(bone, JointReach.solve(bone, source.bone(bone), frame,
                        frames.get(HumanoidRig.parent(bone)).rotation(), anchor, delta));
            }
            target = new AnimationPose(bones);
            history = new History(history == null ? new PoseCorrectionSmoother() : history.smoother(), player.tickCount);
            HISTORY.put(player, history);
        }
        double duration = Math.min(.1, ClientConfigs.ANIMATION_TRANSITION_SECONDS.get());
        var pose = history.smoother().sample((player.tickCount + (double) partial) / 20, source, target, duration);
        return new AnimationPlayer.Sample(pose, sample.weight());
    }
}
