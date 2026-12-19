package yagen.waitmydawn.ninjas_free_play.camera.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.HitResult;
import yagen.waitmydawn.ninjas_free_play.animation.core.Vector3;
import yagen.waitmydawn.ninjas_free_play.camera.CameraCollision;
import yagen.waitmydawn.ninjas_free_play.camera.RangedUse;
import yagen.waitmydawn.ninjas_free_play.camera.core.CameraOrbit;
import yagen.waitmydawn.ninjas_free_play.camera.core.CameraSettings;
import yagen.waitmydawn.ninjas_free_play.camera.core.SurvivalCamera;
import yagen.waitmydawn.ninjas_free_play.config.ClientConfigs;

/** Owns only the temporary first-person excursion. Explicit view changes cancel ownership. */
final class SurvivalPerspective {
    private final SurvivalCamera solver = new SurvivalCamera();
    private Entity lastPlayer;
    private BlockGetter lastLevel;
    private boolean returning;
    private RangedUse aiming;

    private CameraOrbit.Resume resume;

    void initialize(CameraOrbit orbit, Entity entity) {
        if (resume != null && entity == lastPlayer && entity.level() == lastLevel)
            resume.apply(orbit, entity.getYRot(), entity.getXRot());
        else orbit.initialize(entity.getYRot(), entity.getXRot());
        resume = null;
    }

    boolean consumeAimClick(Minecraft client, CameraOrbit fixedOrbit) {
        if (!ClientConfigs.AIM_FIRST_PERSON.get()) return false;
        var attack = client.options.keyAttack;
        var use = RangedUse.current(client.player);
        if (use == null || !attack.consumeClick()) return false;
        // Drain the captured press including held mining, without cancelling the parallel use binding.
        while (attack.consumeClick()) {}
        attack.setDown(false);
        if (fixedOrbit != null && fixedOrbit.initialized())
            resume = fixedOrbit.suspend(client.player.getYRot(), client.player.getXRot());
        lastPlayer = client.player;
        lastLevel = client.level;
        aiming = use;
        return true;
    }

    void cancel() {
        aiming = null;
        resume = null;
        lastPlayer = null;
        lastLevel = null;
        returning = false;
        solver.reset();
    }

    boolean temporary() {
        return aiming != null || solver.firstPerson();
    }

    Vector3 adjustment() {
        return solver.adjustment();
    }

    Vector3 entryOffset(Vector3 vanillaOffset) {
        if (!returning) return vanillaOffset;
        // Vanilla already moved its camera four blocks back. Begin the recovery at the eye.
        returning = false;
        return Vector3.ZERO;
    }

    boolean obstructsPlayer(Minecraft client, Vector3 camera, Vector3 eye) {
        var player = client.player;
        var hit = client.hitResult;
        Vector3 offset = null;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            var delta = hit.getLocation().subtract(player.position());
            offset = new Vector3(delta.x, delta.y, delta.z);
        }
        return solver.hideBody(camera.add(eye.scale(-1)), offset, player.getScale(), player.getBbWidth());
    }

    CameraType update(Minecraft client, CameraSettings settings, boolean fixed) {
        var type = client.options.getCameraType();
        boolean owned = temporary() && type == CameraType.FIRST_PERSON;
        var player = client.player;
        var level = client.level;
        if ((!fixed && settings == null) || player == null || level == null || (!owned && type != CameraType.THIRD_PERSON_BACK)) {
            cancel();
            return owned ? CameraType.THIRD_PERSON_BACK : type;
        }
        if (lastPlayer != player || lastLevel != level) {
            cancel();
            lastPlayer = player;
            lastLevel = level;
        }
        if (aiming != null && (!owned || !ClientConfigs.AIM_FIRST_PERSON.get() || !aiming.continues(player)))
            aiming = null;
        if (fixed) return aiming != null ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK;
        var eye = player.getEyePosition();
        var hit = client.hitResult;
        double distance = hit == null || hit.getType() == HitResult.Type.MISS
                ? Double.POSITIVE_INFINITY : eye.distanceTo(hit.getLocation());
        solver.update(player.tickCount, new Vector3(eye.x, eye.y, eye.z), player.getYRot(), player.getXRot(),
                player.getScale(), settings, distance, ClientConfigs.AUTO_FIRST_PERSON.get(),
                (from, to, radius) -> CameraCollision.fraction(level, player, from, to, radius));
        if (owned && !temporary()) returning = true;
        return temporary() ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK;
    }
}
