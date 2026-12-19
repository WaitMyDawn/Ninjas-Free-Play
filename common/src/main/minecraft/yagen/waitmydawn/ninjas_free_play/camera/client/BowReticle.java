package yagen.waitmydawn.ninjas_free_play.camera.client;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import yagen.waitmydawn.ninjas_free_play.camera.BowProjection;
import yagen.waitmydawn.ninjas_free_play.camera.RangedUse;
import yagen.waitmydawn.ninjas_free_play.config.ClientConfigs;

/** A hidden prediction still owns the HUD until the draw ends or prediction is disabled. */
final class BowReticle {
    record Preview(boolean active, HitResult hit) {
        static final Preview NORMAL = new Preview(false, null);
        static final Preview HIDDEN = new Preview(true, null);
    }

    private final BowProjection projection = new BowProjection();

    Preview sample(LivingEntity player, Vec3 movement) {
        var use = ClientConfigs.BOW_PREDICTION.get() ? RangedUse.current(player) : null;
        if (use == null) {
            reset();
            return Preview.NORMAL;
        }
        double distance = ClientConfigs.BOW_PREDICTION_DISTANCE.get();
        var hit = projection.sample(player, use, movement, distance == 0 ? 256 : distance);
        if (hit == null || hit.getType() == HitResult.Type.MISS && !ClientConfigs.BOW_SHOW_TRAJECTORY_END.get())
            return Preview.HIDDEN;
        return new Preview(true, hit);
    }

    void reset() {
        projection.reset();
    }
}
