package yagen.waitmydawn.ninjas_free_play.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import yagen.waitmydawn.ninjas_free_play.animation.core.HumanoidRig.Frame;
import yagen.waitmydawn.ninjas_free_play.animation.core.Rotation;
import yagen.waitmydawn.ninjas_free_play.animation.core.Vector3;
import yagen.waitmydawn.ninjas_free_play.render.BendablePart;
import yagen.waitmydawn.ninjas_free_play.core.ParkourMode;
import yagen.waitmydawn.ninjas_free_play.player.MovementPhysics;
import yagen.waitmydawn.ninjas_free_play.render.PlayerAnimationContext;

@Pseudo
@Mixin(targets = "dev.kosmx.playerAnim.impl.animation.AnimationApplier", remap = false)
public abstract class PlayerAnimatorArmMixin {
    // Player Animator writes absolute standing pivots after NFP has already posed the torso.
    // Feed it torso-local channels so partial overrides and fades retain the untouched axes.
    @WrapMethod(method = "updatePart(Ljava/lang/String;Lnet/minecraft/client/model/geom/ModelPart;)V", require = 0)
    private void ninjas$localArmPose(String name, ModelPart part, Operation<Void> original) {
        var context = PlayerAnimationContext.current();
        if (context == null || (part != context.model.leftArm && part != context.model.rightArm)) {
            original.call(name, part);
            return;
        }
        Frame body = ninjas$frame(context.model.body);
        Frame modelArm = ninjas$frame(part);
        Frame local = body.toLocal(modelArm);
        ninjas$write(part, local);
        original.call(name, part);
        Frame adjusted = ninjas$frame(part);
        Vector3 delta = adjusted.position().add(local.position().scale(-1));
        double distance = Math.sqrt(delta.x() * delta.x() + delta.y() * delta.y() + delta.z() * delta.z());
        double angle = 2 * Math.acos(Math.min(1, Math.abs(local.rotation().dot(adjusted.rotation()))));
        if (distance < 1e-5 && angle < 1e-5) {
            ninjas$write(part, modelArm);
            return;
        }
        double influence = Math.min(1, Math.max(distance, angle / Math.toRadians(15)));
        boolean sliding = MovementPhysics.controller(context.entity).parkour().mode() == ParkourMode.SLIDE;
        ninjas$write(part, body.supportedGrip(adjusted, sliding ? influence * context.sample.weight() : 0));
        // The held item uses the elbow transform too. Fade the extra bend out with the grip.
        BendablePart arm = (BendablePart) (Object) part;
        double retained = 1 - influence;
        arm.ninjas$setBend(arm.ninjas$getBend() * retained, arm.ninjas$getBendCenter());
    }

    @Unique
    private static Frame ninjas$frame(ModelPart part) {
        return new Frame(new Vector3(part.x, part.y, part.z),
                Rotation.fromEuler(new Vector3(part.xRot, part.yRot, part.zRot)));
    }

    @Unique
    private static void ninjas$write(ModelPart part, Frame frame) {
        Vector3 rotation = frame.rotation().toEuler();
        part.setPos((float) frame.position().x(), (float) frame.position().y(), (float) frame.position().z());
        part.setRotation((float) rotation.x(), (float) rotation.y(), (float) rotation.z());
    }
}
