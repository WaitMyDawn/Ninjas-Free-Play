package yagen.waitmydawn.ninjas_free_play.camera;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Client-only preview of vanilla ranged item use. Never changes picking or player rotation. */
public final class BowProjection {
    private record Key(int tick, int entity, Vec3 origin, Vec3 look, Vec3 movement, Flight flight, double range) {}

    private record Flight(double speed, double waterDrag, boolean inheritsMotion, int rocketTicks) {
        boolean rocket() { return rocketTicks > 0; }
    }

    private Key previous;
    private HitResult result;

    public HitResult sample(LivingEntity player, Vec3 movement, double range) {
        var use = RangedUse.current(player);
        if (use == null) {
            reset();
            return null;
        }
        return sample(player, use, movement, range);
    }

    public HitResult sample(LivingEntity player, RangedUse use, Vec3 movement, double range) {
        return switch (use.kind()) {
            case BOW -> project(player, movement, player.getTicksUsingItem(), range);
            case TRIDENT -> player.getTicksUsingItem() < 10 ? null :
                    project(player, movement, new Flight(2.5, .99f, true, 0), range);
            case CROSSBOW -> {
                int duration = RangedComponents.rocketFlight(use.stack());
                // A multishot preview follows the central projectile. The client cannot know the random fuse.
                var flight = duration < 0 ? new Flight(3.15f, .6f, false, 0)
                        : new Flight(1.6f, 1, false, 10 * (1 + duration) + 6);
                yield project(player, movement, flight, range);
            }
        };
    }

    /** Returns null until the draw can launch an arrow, or a MISS at the simulation horizon. */
    public HitResult project(LivingEntity player, Vec3 movement, int drawTicks, double range) {
        if (drawTicks <= 0) return null;
        float power = BowItem.getPowerForTime(drawTicks);
        return power < .1f ? null : project(player, movement, new Flight(3 * power, .6f, true, 0), range);
    }

    private HitResult project(LivingEntity player, Vec3 movement, Flight flight, double range) {
        if (!Double.isFinite(range) || range <= 0) return null;
        Vec3 inherited = !flight.inheritsMotion() ? Vec3.ZERO :
                player.onGround() ? movement.multiply(1, 0, 1) : movement;
        var key = new Key(player.tickCount, player.getId(), player.getEyePosition().add(0, flight.rocket() ? -.15 : -.1, 0),
                player.getLookAngle(), inherited, flight, range);
        if (!key.equals(previous)) {
            result = trace(player, key);
            previous = key;
        }
        return result;
    }

    public void reset() {
        previous = null;
        result = null;
    }

    private static HitResult trace(LivingEntity player, Key key) {
        var level = player.level();
        Vec3 start = key.origin();
        Vec3 velocity = key.look().normalize().scale(key.flight().speed()).add(key.movement());
        double remaining = key.range();
        HitResult last = null;
        // Bound work for steep, low-speed arcs. Use game ticks, independent of render FPS.
        int limitTicks = key.flight().rocket() ? Math.min(200, key.flight().rocketTicks()) : 200;
        for (int tick = 0; tick < limitTicks && remaining > 1e-6; tick++) {
            double length = velocity.length();
            Vec3 end = start.add(velocity.scale(length > remaining ? remaining / length : 1));
            // Unknown terrain cannot establish a hit behind the client chunk boundary.
            if (!level.hasChunkAt(BlockPos.containing(end))) break;
            var block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 limit = block.getLocation();
            double nearest = start.distanceToSqr(limit);
            EntityHitResult hit = null;
            for (Entity other : level.getEntities(player, new AABB(start, limit).inflate(1),
                    e -> e.isPickable() && !e.isSpectator() && !e.isPassengerOfSameVehicle(player))) {
                var bounds = other.getBoundingBox().inflate(.3);
                Vec3 point = bounds.contains(start) ? start : bounds.clip(start, limit).orElse(null);
                if (point != null && start.distanceToSqr(point) < nearest) {
                    nearest = start.distanceToSqr(point);
                    hit = new EntityHitResult(other, point);
                }
            }
            if (hit != null) return hit;
            if (block.getType() != HitResult.Type.MISS) return block;
            last = block;
            if (!key.flight().rocket()) {
                boolean water = level.getFluidState(BlockPos.containing(start)).is(FluidTags.WATER);
                velocity = velocity.scale(water ? key.flight().waterDrag() : .99f).add(0, -.05, 0);
            }
            remaining -= length;
            start = end;
        }
        return last;
    }
}
