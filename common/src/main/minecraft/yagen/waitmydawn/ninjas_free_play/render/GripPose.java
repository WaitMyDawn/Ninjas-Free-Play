package yagen.waitmydawn.ninjas_free_play.render;

import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import yagen.waitmydawn.ninjas_free_play.animation.core.*;

/** Resolves declared item poses at the end of humanoid setup, before sleeves and equipment copy the arms. */
final class GripPose {
    private GripPose() {
    }

    static BonePose compose(PlayerAnimationContext context, Bone arm, ArmPose own, ArmPose other, ModelPart head,
                            boolean slim, BonePose original, BonePose animated) {
        boolean declared = own != ArmPose.EMPTY && own != ArmPose.ITEM || other != null && other.isTwoHanded();
        double weight = declared ? 1 : context.armUseWeight.weight(arm);
        if (weight <= 0) return animated;
        Rotation equipment = context.rootLocalRotation.inverse().multiply(Rotation.fromEuler(original.rotation()));
        double bend = 0;
        if (context.consumptionWeight > 0 && arm == context.consumingArm && !declared) {
            var look = Rotation.fromEuler(new Vector3(head.xRot, head.yRot, head.zRot));
            var food = ConsumptionArmPose.solve(context.sample.pose(), arm, look, slim, context.consumptionMotion);
            equipment = blend(equipment, Rotation.fromEuler(food.rotation()), context.consumptionWeight);
            bend = food.bend() * context.consumptionWeight;
        }
        var rotation = blend(Rotation.fromEuler(animated.rotation()), equipment, weight);
        // Preserve a pose provider's pivot displacement relative to the moving shoulder.
        Vector3 position = animated.position();
        if (declared) {
            var offset = original.position().add(HumanoidRig.bindAnchor(arm, false, slim).scale(-1));
            var torso = Rotation.fromEuler(context.sample.pose().bone(Bone.BODY).rotation());
            position = position.add(torso.apply(offset).scale(context.sample.weight()));
        }
        return new BonePose(position, rotation.toEuler(), animated.bend() + (bend - animated.bend()) * weight);
    }

    private static Rotation blend(Rotation from, Rotation to, double weight) {
        Rotation delta = to.multiply(from.inverse());
        if (delta.w() < 0) delta = delta.negated();
        return Rotation.fromRotationVector(delta.rotationVector().scale(weight)).multiply(from);
    }
}
