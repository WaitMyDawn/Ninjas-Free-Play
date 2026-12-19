package yagen.waitmydawn.ninjas_free_play;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import yagen.waitmydawn.ninjas_free_play.api.attribute.NAttributes;
import yagen.waitmydawn.ninjas_free_play.camera.BowProjection;
import yagen.waitmydawn.ninjas_free_play.api.movement.ContactDamageContext;
import yagen.waitmydawn.ninjas_free_play.core.*;
import yagen.waitmydawn.ninjas_free_play.player.*;
import yagen.waitmydawn.ninjas_free_play.network.MovementStatePayload;
import yagen.waitmydawn.ninjas_free_play.network.MovementInputPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

public final class ParkourGameTests implements FabricGameTest {
    private static Player air(GameTestHelper helper) {
        var player=helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(2.5,12,2.5)));
        player.setOnGround(false);player.setDeltaMovement(Vec3.ZERO);
        return player;
    }
    private static MovementInput input(long seq,boolean crouch,boolean jump,boolean aim) {
        return new MovementInput(seq,crouch,jump,0,-45,false,false,0,1,aim);
    }
    private static void kick(Player player) {
        player.setDeltaMovement(0,0,.5);
        ParkourPhysics.runtime(player).displacement=new Vec3(0,0,.5);
        MovementPhysics.controller(player).accept(input(0,true,false,false),true,false,true,true,0,NAttributes.read(player),
                new ParkourFrame(0,.5,0,0,.5,WallContact.NONE));
    }
    private static void wall(GameTestHelper helper,boolean upper) {
        helper.setBlock(2,12,3,Blocks.STONE);
        helper.setBlock(2,13,3,upper?Blocks.STONE:Blocks.AIR);
        helper.setBlock(2,14,3,upper?Blocks.STONE:Blocks.AIR);
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void bowPreviewTracksDrawMotionAndTheFirstSolidFace(GameTestHelper helper) {
        var player = air(helper);
        player.setYRot(0);
        player.setXRot(0);
        var preview = new BowProjection();
        helper.assertTrue(preview.sample(player, Vec3.ZERO, 32) == null
                && preview.project(player, Vec3.ZERO, 1, 32) == null, "No bow or insufficient draw");
        for (int x = 1; x <= 4; x++) helper.setBlock(x, 13, 8, Blocks.STONE);
        helper.setBlock(2, 13, 10, Blocks.STONE);
        var full = preview.project(player, Vec3.ZERO, 20, 32);
        var partial = preview.project(player, Vec3.ZERO, 12, 32);
        var moving = preview.project(player, new Vec3(.35, 0, 0), 20, 32);
        helper.assertTrue(full.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                && Math.abs(full.getLocation().z - player.getZ() - 5.5) < .001, "Nearest wall must occlude the back wall");
        helper.assertTrue(partial.getLocation().y < full.getLocation().y && full.getLocation().y < player.getEyeY() - .1,
                "Draw time must change the vertical projection");
        helper.assertTrue(moving.getLocation().x > full.getLocation().x + .5, "Inherited motion must invalidate cached hits");
        helper.assertTrue(player.getDeltaMovement().equals(Vec3.ZERO) && player.getYRot() == 0 && player.getXRot() == 0,
                "Projection must not change input or movement");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void slideKeepsNativeDamageAndKnockbackThroughAirborneTravel(GameTestHelper helper) {
        var player=air(helper);
        for(int x=0;x<=5;x++) for(int z=0;z<=15;z++) helper.setBlock(x,11,z,Blocks.STONE);
        player.setOnGround(true);player.setDeltaMovement(0,-.08,.5);
        ParkourPhysics.runtime(player).displacement=new Vec3(0,0,.5);
        var controller=MovementPhysics.controller(player);var values=NAttributes.read(player);
        var frame=ParkourPhysics.frame(player,false);
        controller.accept(input(0,true,false,false),true,true,true,true,0,values,frame);
        ParkourPhysics.applySlide(player,frame,values);MovementPhysics.applyCrouch(player);
        long instance=controller.snapshot(0).parkour().instance();
        player.hurt(player.damageSources().fall(),4);
        helper.assertTrue(player.getHealth()==16,"Sliding must retain ordinary fall damage");
        player.knockback(.4,-1,0);
        helper.assertTrue(player.getDeltaMovement().x>0 && player.getDeltaMovement().y>0,
                "Native knockback must still deflect and lift the sliding player");
        double initialY=player.getY();
        boolean airborne=false;
        for(int tick=1;tick<=5;tick++) {
            player.tickCount=tick;player.aiStep();
            airborne |= !player.onGround();
            helper.assertTrue(controller.parkour().mode()==ParkourMode.SLIDE
                    && controller.snapshot(tick).parkour().instance()==instance,
                    "Damage and a real knockback lift must preserve the same slide instance");
        }
        helper.assertTrue(airborne && player.getY()>initialY,"Knockback must affect the actual travel trajectory");
        controller.accept(input(1,false,false,false),true,MovementPhysics.grounded(player),true,true,6,values,ParkourPhysics.frame(player,false));
        helper.assertTrue(controller.parkour().mode()==ParkourMode.NONE,"Releasing C must still stop an airborne slide");
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void expiredKickRetainsSynchronizedLandingIntentAndBoostsOnlyOnce(GameTestHelper helper) {
        var player=air(helper);kick(player);
        var controller=MovementPhysics.controller(player);var values=NAttributes.read(player);
        player.tickCount=25;ParkourPhysics.update(player);
        helper.assertTrue(controller.parkour().mode()==ParkourMode.NONE && controller.snapshot(25).parkour().landingSlide(),
                "The kick clip may finish while its held-C landing intent remains active");
        var payload=new MovementStatePayload(player.getUUID(),controller.snapshot(25),false,player.getDeltaMovement());
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try {
            MovementStatePayload.STREAM_CODEC.encode(buffer,payload);
            var decoded=MovementStatePayload.STREAM_CODEC.decode(buffer);
            helper.assertTrue(payload.equals(decoded),"Landing intent must round-trip even after the kick mode ends");
            controller.restore(decoded.state(),25);
        } finally {buffer.release();}
        helper.setBlock(2,11,2,Blocks.STONE);player.setOnGround(true);player.tickCount=26;
        ParkourPhysics.update(player);ParkourPhysics.update(player);
        helper.assertTrue(controller.parkour().mode()==ParkourMode.SLIDE && Math.abs(player.getDeltaMovement().z-.75)<1e-6,
                "A fast held-C landing must start one boosted slide after the kick clip has ended");
        controller.accept(input(1,false,false,false),true,true,true,true,27,values,ParkourPhysics.frame(player,false));
        helper.assertTrue(controller.parkour().mode()==ParkourMode.NONE && !controller.snapshot(27).parkour().landingSlide(),
                "Releasing C must clear the slide and its continuation intent");
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void ordinaryJumpImmediatelyGlidingRisesOneBlockThenDescends(GameTestHelper helper) {
        var player=air(helper);
        helper.setBlock(2,11,2,Blocks.STONE);
        player.setOnGround(true);
        var controller=MovementPhysics.controller(player);
        var jump=new MovementInput(0,false,true,0,0,false,false,0,0,true);
        var decision=controller.accept(jump,true,true,true,true,0,NAttributes.read(player),ParkourFrame.EMPTY);
        MovementPhysics.applyJump(player,decision.jump(),jump,NAttributes.read(player));
        controller.accept(new MovementInput(1,false,false,0,0,false,false,0,0,true),true,false,true,true,0,NAttributes.read(player),ParkourFrame.EMPTY);
        double initial=player.getY(),peak=initial;
        for(int tick=0;tick<20;tick++) {
            player.tickCount=tick;player.aiStep();peak=Math.max(peak,player.getY());
        }
        helper.assertTrue(Math.abs(peak-initial-1)<.015,"An ordinary default jump immediately gliding must rise about one block; actual="+(peak-initial));
        helper.assertTrue(player.getY()<peak && player.getDeltaMovement().y<0,"The player must descend after the apex instead of gaining indefinite height");
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void latchStopsFallingAndWallRemovalContinuesTheSameBudget(GameTestHelper helper) {
        var player=air(helper);wall(helper,true);
        player.setDeltaMovement(0,-.6,0);player.fallDistance=12;
        var controller=MovementPhysics.controller(player);
        controller.accept(input(0,false,false,true),true,false,true,true,0,NAttributes.read(player),ParkourPhysics.frame(player,true));
        double y=player.getY();player.travel(Vec3.ZERO);
        helper.assertTrue(controller.parkour().mode()==ParkourMode.WALL_LATCH&&Math.abs(player.getY()-y)<1e-6,"A supported latch must hold altitude");
        helper.assertTrue(player.fallDistance==0,"A valid latch must reset accumulated falling");
        double spent=controller.resources().assistedSecondsUsed();
        for(int height=12;height<=14;height++) helper.setBlock(2,height,3,Blocks.AIR);
        player.tickCount=1;player.travel(Vec3.ZERO);
        helper.assertTrue(controller.parkour().mode()==ParkourMode.AIM_GLIDE,"Removing the wall must transition into glide while aim remains held");
        helper.assertTrue(controller.resources().assistedSecondsUsed()>spent,"Losing support must not reset the shared duration");
        helper.succeed();
    }
    private static Player restingPlayer(GameTestHelper helper) {
        var player = air(helper);
        // A zero-displacement step alone cannot establish ground contact. Let gravity settle first.
        player.aiStep();
        player.aiStep();
        helper.assertTrue(MovementPhysics.grounded(player), "The launch must start on the runway");
        return player;
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void defaultBulletJumpRangesOnLevelGround(GameTestHelper helper) {
        for (int z = 1; z <= 15; z++) helper.setBlock(2, 11, z, Blocks.STONE);
        for (int angle : new int[]{30, 45}) {
            var player = restingPlayer(helper);
            var start = player.position();
            var input = new MovementInput(0, true, true, 0, -angle);
            var values = NAttributes.read(player);
            var result = MovementPhysics.controller(player).accept(input, true, MovementPhysics.grounded(player), true, 0, values);
            helper.assertTrue(result.jump() == JumpKind.BULLET, "C + jump must trigger a bullet jump");
            MovementPhysics.applyCrouch(player);
            MovementPhysics.applyJump(player, result.jump(), input, values);
            int ticks = 0;
            double peak = 0;
            while (!player.onGround() && ticks < 40) {
                player.tickCount = ticks++;
                player.aiStep();
                peak = Math.max(peak, player.getY() - start.y);
            }
            double range = player.getZ() - start.z;
            // At 45 degrees vanilla zeros the sub-0.003 vertical speed near the apex.
            helper.assertTrue(player.onGround() && ticks == (angle == 30 ? 20 : 24)
                            && Math.abs(range - (angle == 30 ? 7.347 : 6.336)) < .005
                            && Math.abs(peak - (angle == 30 ? 3.894 : 5.681)) < .005,
                    "Launch " + angle + " degrees, ticks=" + ticks + ", range=" + range + ", rise=" + peak);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void directionalRollsShareDriveAndCoastOnStone(GameTestHelper helper) {
        for (int z = 1; z <= 15; z++) helper.setBlock(2, 11, z, Blocks.STONE);
        for (var kind : RollKind.values()) {
            checkRollRange(helper, kind, false);
            checkRollRange(helper, kind, true);
        }
        helper.succeed();
    }

    private static void checkRollRange(GameTestHelper helper, RollKind kind, boolean firstTickInput) {
        var player = restingPlayer(helper);
        // Rotate the player so every direction travels along the same +Z runway.
        player.setYRot(kind.bodyYaw(0));
        var start = player.position();
        float side = kind == RollKind.LEFT ? 1 : kind == RollKind.RIGHT ? -1 : 0;
        float forward = kind == RollKind.BACKWARD ? -1 : kind == RollKind.FORWARD && firstTickInput ? 1 : 0;
        var input = new MovementInput(0, false, false, player.getYRot(), 0, true, false, side, forward);
        var controller = MovementPhysics.controller(player);
        var values = NAttributes.read(player);
        var result = controller.accept(input, true, MovementPhysics.grounded(player), true,
                MovementPhysics.canRoll(player, input), 0, values);
        helper.assertTrue(result.rollStarted() && controller.snapshot(0).posture().rollKind() == kind, "Expected " + kind);
        MovementPhysics.applyCrouch(player);
        MovementPhysics.applyRoll(player);
        for (int tick = 0; tick < 32; tick++) {
            player.tickCount = tick;
            MovementPhysics.applyCrouch(player);
            // The client can sample a direction before the roll starts suppressing movement input.
            player.xxa = firstTickInput && tick == 0 ? side : 0;
            player.zza = firstTickInput && tick == 0 ? forward : 0;
            player.aiStep();
            if (tick == values.rollTicks() - 1) {
                double distance = player.getZ() - start.z;
                helper.assertTrue(Math.abs(distance - (firstTickInput ? 6.282 : 5.4)) < .005, kind + " roll range=" + distance);
            }
        }
        double total = player.getZ() - start.z;
        helper.assertTrue(Math.abs(total - (firstTickInput ? 7.43 : 6.387)) < .005 && player.getDeltaMovement().horizontalDistance() < 1e-6,
                kind + " roll including coasting=" + total);
        player.discard();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void bulletGlideRollAddsOneImpulseAndKeepsGliding(GameTestHelper helper) {
        var player = air(helper);
        helper.setBlock(2, 11, 2, Blocks.STONE);
        player.setOnGround(true);
        player.setDeltaMovement(0, -.0784, 0);
        var controller = MovementPhysics.controller(player);
        var values = NAttributes.read(player);
        var jump = new MovementInput(0, true, true, 0, -30);
        var launch = controller.accept(jump, true, MovementPhysics.grounded(player), true, 0, values);
        helper.assertTrue(launch.jump() == JumpKind.BULLET, "The chain must start with a bullet jump");
        MovementPhysics.applyCrouch(player);
        MovementPhysics.applyJump(player, launch.jump(), jump, values);
        player.aiStep();
        player.tickCount = 1;
        controller.accept(input(1, false, false, true), true, false, true, 1, values);
        MovementPhysics.applyCrouch(player);
        player.aiStep();
        Vec3 before = player.getDeltaMovement();
        helper.assertTrue(controller.parkour().gliding() && before.z > .7, "The glide must carry the launch");
        player.tickCount = 2;
        var roll = new MovementInput(2, false, false, 0, 0, true, false, 0, 1, true);
        var start = controller.accept(roll, true, false, true, 2, values);
        helper.assertTrue(start.rollStarted(), "A glide must allow an airborne forward roll");
        MovementPhysics.applyCrouch(player);
        MovementPhysics.applyRoll(player);
        helper.assertTrue(player.getDeltaMovement().y == before.y, "Rolling must leave vertical momentum intact");
        double expected = before.z + values.rollPerTick();
        MovementPhysics.applyRoll(player);
        for (int step = 0; step <= values.rollTicks(); step++) {
            player.tickCount = 2 + step;
            player.aiStep();
            helper.assertTrue(controller.parkour().gliding() && Math.abs(player.getDeltaMovement().z - expected) < 1e-5,
                    "Glide must retain a single roll boost through recovery, step=" + step + ", motion=" + player.getDeltaMovement());
        }
        helper.assertTrue(!controller.posture().rolling(player.tickCount) && controller.resources().jumpsUsed() == 1
                        && controller.resources().assistedSecondsUsed() > .6,
                "Roll recovery must not spend a jump or reset glide time");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void oneBlockLedgeKeepsAirJumpAndCannotRefreshResources(GameTestHelper helper) {
        var player = air(helper);
        wall(helper, false);
        helper.setBlock(2, 11, 2, Blocks.STONE);
        helper.setBlock(2, 11, 3, Blocks.STONE);
        player.setPos(player.position().add(0, .1, 0));
        var frame = ParkourPhysics.frame(player, true);
        helper.assertFalse(frame.wall().present(), "One block above the floor cannot support a dash or latch");
        var controller = MovementPhysics.controller(player);
        var values = NAttributes.read(player);
        controller.resources().consumeBulletJump(values);
        controller.resources().consumeAssistedSeconds(values, 1);
        var result = controller.accept(input(0, false, true, false), true, false, true, true, 0, values, frame);
        helper.assertTrue(result.jump() == JumpKind.AIR && controller.resources().jumpsUsed() == 2
                        && controller.resources().bulletJumpUsed() && controller.resources().assistedSecondsUsed() == 1,
                "A ledge must leave the ordinary air jump and its resource costs intact");
        controller.accept(input(1, false, false, false), true, false, true, true, 1, values, frame);
        var spent = controller.accept(input(2, false, true, false), true, false, true, true, 2, values, frame);
        helper.assertTrue(spent.jump() == JumpKind.NONE, "A ledge cannot grant extra jumps");
        helper.setBlock(2, 13, 3, Blocks.STONE);
        var full = WallProbe.find(player);
        helper.assertTrue(full.latchable() && full.z() == -1, "Two stacked blocks must support a dash and latch");
        helper.setBlock(2, 13, 3, Blocks.AIR);
        helper.setBlock(2, 14, 3, Blocks.STONE);
        helper.assertFalse(WallProbe.find(player).present(), "A gap must break vertical support");
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void wallDashRefreshesResourcesAndResetsFallDistance(GameTestHelper helper) {
        var player=air(helper);wall(helper,true);
        var values=NAttributes.read(player);var controller=MovementPhysics.controller(player);
        controller.resources().consumeBulletJump(values);controller.resources().consumeJump(values);controller.resources().consumeAssistedSeconds(values,4);
        player.fallDistance=15;
        var input=input(0,false,true,false);
        var result=controller.accept(input,true,false,true,true,0,values,ParkourPhysics.frame(player,true));
        helper.assertTrue(result.jump()==JumpKind.WALL,"A jump near an actual wall must select wall dash even after ordinary resources are exhausted");
        MovementPhysics.applyJump(player,result.jump(),input,values);
        helper.assertTrue(controller.resources().jumpsUsed()==1&&!controller.resources().bulletJumpUsed()&&controller.resources().assistedSecondsUsed()==0,
                "Wall dash must refill resources and then charge its own jump");
        helper.assertTrue(player.fallDistance==0&&player.getDeltaMovement().y>0,"Wall dash must propel the player and clear falling");
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void walkingIntoSlideCarriesActualSpeedThroughTwentyFullPhysicsSteps(GameTestHelper helper) {
        var player=air(helper);
        for(int z=1;z<=15;z++) helper.setBlock(2,11,z,Blocks.STONE);
        player.setOnGround(true);player.setDeltaMovement(0,-.08,0);
        for(int tick=0;tick<18;tick++) {player.tickCount=tick;player.zza=1;player.aiStep();}
        var frame=ParkourPhysics.frame(player,false);
        helper.assertTrue(frame.speed()>.2157 && player.getDeltaMovement().horizontalDistance()<.13,
                "Walking must expose the real distinction between measured movement and post-drag velocity");
        var controller=MovementPhysics.controller(player);
        var entry=controller.accept(input(0,true,false,false),true,true,true,true,18,NAttributes.read(player),frame);
        if(entry.slideStarted()) ParkourPhysics.applySlide(player,frame,NAttributes.read(player));
        MovementPhysics.applyCrouch(player);
        double start=player.getZ(),speed=frame.speed();
        for(int step=0;step<20;step++) {
            player.tickCount=18+step;player.zza=0;
            if(step==5) {
                var held=controller.accept(input(1,true,false,false),true,true,true,true,player.tickCount,NAttributes.read(player),ParkourPhysics.frame(player,false));
                helper.assertFalse(held.slideStarted(),"Held crouch must not reapply the entry boost");
            }
            double before=player.getZ();player.aiStep();
            helper.assertTrue(controller.parkour().mode()==ParkourMode.SLIDE,"The slide must not fall below its threshold immediately after entry");
            helper.assertTrue(Math.abs(player.getZ()-before-speed*1.5*Math.pow(.97,step))<.001,
                    "Each full step must carry the one-shot 1.5 boost and configured friction: step="+step+" actual="+(player.getZ()-before));
        }
        helper.assertTrue(player.getZ()-start>4.8,"The real walking-to-slide path must retain useful travel distance");
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void kickAddsImpactVelocityWithNativeResistanceWithoutOverwritingCarriedMotion(GameTestHelper helper) {
        var player=air(helper);kick(player);
        for(Vec3 velocity:new Vec3[]{new Vec3(.3,.4,.5),new Vec3(-.4,-.2,.6),new Vec3(0,.5,0),Vec3.ZERO}) {
            for(double multiplier:new double[]{0,.5,1}) for(double resistance:new double[]{0,.5,1}) {
                player.setDeltaMovement(velocity);
                player.getAttribute(NAttributes.FLYING_KICK_KNOCKBACK_MULTIPLIER).setBaseValue(multiplier);
                var victim=helper.makeMockPlayer(GameType.SURVIVAL);victim.setPos(player.position().add(0,0,.4));
                victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(resistance);
                Vec3 carried=new Vec3(.12,.07,-.03);victim.setDeltaMovement(carried);
                helper.assertTrue(ParkourCombat.hit(player,victim),"A new target must accept its strike");
                Vec3 expected=carried.add(velocity.scale(multiplier*(1-resistance)));
                helper.assertTrue(victim.getDeltaMovement().distanceTo(expected)<1e-6,
                        "Impact velocity must add once with native resistance: "+victim.getDeltaMovement()+" expected "+expected);
                ParkourCombat.hit(player,victim);
                helper.assertTrue(victim.getDeltaMovement().distanceTo(expected)<1e-6,"Repeated collision must not apply another impulse");
            }
        }
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void contactGuardOnlyCoversTheActualTouchedTargetInsideTheCollisionCallback(GameTestHelper helper) throws Exception {
        var player=air(helper);kick(player);
        Slime slime=helper.spawn(EntityType.SLIME,new Vec3(2.5,12,2.8));slime.setSize(3,true);
        var touch=Player.class.getDeclaredMethod("touch",Entity.class);touch.setAccessible(true);
        touch.invoke(player,slime);
        helper.assertTrue(player.getHealth()==20&&ParkourPhysics.runtime(player).hitTargets.contains(slime.getUUID()),
                "The actual playerTouch callback must apply the kick before suppressing its contact damage");
        player.invulnerableTime=0;slime.playerTouch(player);
        helper.assertTrue(player.getHealth()<20,"The same entity's melee damage outside the collision scope must remain effective");
        player.setHealth(20);player.invulnerableTime=0;
        try(var scope=ContactDamageContext.collision(player,slime)) {
            player.hurt(player.damageSources().thorns(slime),2);
        }
        helper.assertTrue(player.getHealth()<20,"Thorns and other damage types must not become contact invulnerability");
        player.setHealth(20);player.invulnerableTime=0;
        var other=helper.spawn(EntityType.ZOMBIE,new Vec3(3.5,12,2.5));
        try(var scope=ContactDamageContext.collision(player,slime)) {
            player.hurt(player.damageSources().mobAttack(other),2);
        }
        helper.assertTrue(player.getHealth()<20,"Another entity's attack must not be suppressed by the touched target's scope");
        player.setHealth(20);player.invulnerableTime=0;
        var arrow=EntityType.ARROW.create(helper.getLevel());
        try(var scope=ContactDamageContext.collision(player,slime)) { player.hurt(player.damageSources().arrow(arrow,slime),2); }
        helper.assertTrue(player.getHealth()<20,"The touched entity's projectile must retain its independent damage source");
        helper.succeed();
    }
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void bulletJumpProtectsOnlyTheFirstLanding(GameTestHelper helper) {
        helper.setBlock(2, 11, 2, Blocks.STONE);
        var player = air(helper);
        var movement = MovementPhysics.controller(player);
        var values = NAttributes.read(player);
        var launch = new MovementInput(0, true, true, 0, -90);
        var jump = movement.accept(launch, true, true, true, player.tickCount, values);
        MovementPhysics.applyJump(player, jump.jump(), launch, values);
        helper.assertTrue(Math.abs(player.getDeltaMovement().y - 1.32) < 1e-5, "Unexpected vertical launch speed");
        movement.observe(true, false, true, player.tickCount + 1);
        player.tickCount += 30;
        // ServerPlayer can report contact to the movement tick before processing the landing packet.
        movement.update(true, true, true, player.tickCount, values, ParkourFrame.EMPTY);
        helper.assertTrue(movement.bulletSafeFallBonus(player.tickCount) == 7, "Contact must not consume the landing bonus");
        player.fallDistance = 10;
        player.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, -0.2, 0));
        helper.assertTrue(player.onGround() && player.getHealth() == 20, "Ten blocks must be safe after a bullet jump");
        helper.assertTrue(movement.bulletSafeFallBonus(player.tickCount) == 0, "Landing must consume protection");
        player.causeFallDamage(10, 1, player.damageSources().fall());
        helper.assertTrue(player.getHealth() == 13, "The next fall must deal normal damage");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void bulletJumpOnlyReducesExcessFallDamageDuringRollOrGlide(GameTestHelper helper) {
        for (int mode = 0; mode < 3; mode++) {
            var player = air(helper);
            var movement = MovementPhysics.controller(player);
            var values = NAttributes.read(player);
            movement.accept(new MovementInput(0, true, true, 0, 0), true, true, true, player.tickCount, values);
            player.tickCount += 20;
            var input = new MovementInput(1, false, false, 0, 0, mode == 1, false, 0, 1, mode == 2);
            movement.accept(input, true, false, true, player.tickCount, values);
            player.causeFallDamage(18, 1, player.damageSources().fall());
            helper.assertTrue(player.getHealth() == (mode == 0 ? 12 : 18), "Only excess fall damage should reach roll or glide mitigation");
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public static void rollingAndGlidingReduceFallDamageByExactlySeventyFivePercent(GameTestHelper helper) {
        for(boolean roll:new boolean[]{false,true}) {
            var player=air(helper);
            var input=new MovementInput(0,false,false,0,0,roll,false,0,1,!roll);
            MovementPhysics.controller(player).accept(input,true,false,true,true,0,NAttributes.read(player),ParkourFrame.EMPTY);
            player.hurt(player.damageSources().fall(),8);
            helper.assertTrue(Math.abs(player.getHealth()-18)<1e-6,"Roll or glide must reduce eight fall-damage points to two");
        }
        var ordinary=air(helper);ordinary.hurt(ordinary.damageSources().fall(),8);
        helper.assertTrue(ordinary.getHealth()==12,"Ordinary falling must retain normal damage");
        helper.succeed();
    }
}
