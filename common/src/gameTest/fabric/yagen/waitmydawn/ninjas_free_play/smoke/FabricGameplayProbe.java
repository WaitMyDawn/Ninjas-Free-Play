package yagen.waitmydawn.ninjas_free_play.smoke;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import yagen.waitmydawn.ninjas_free_play.render.BendablePart;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import yagen.waitmydawn.ninjas_free_play.NinjasFreePlay;
import yagen.waitmydawn.ninjas_free_play.camera.client.ShoulderCamera;
import yagen.waitmydawn.ninjas_free_play.core.JumpKind;
import yagen.waitmydawn.ninjas_free_play.core.ParkourMode;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import yagen.waitmydawn.ninjas_free_play.network.MovementStatePayload;
import yagen.waitmydawn.ninjas_free_play.render.AnimationResources;
import yagen.waitmydawn.ninjas_free_play.player.ClientMovementEvents;
import yagen.waitmydawn.ninjas_free_play.player.KeyMappings;
import yagen.waitmydawn.ninjas_free_play.player.MovementPhysics;
import yagen.waitmydawn.ninjas_free_play.player.ParkourPhysics;

public final class FabricGameplayProbe implements ClientModInitializer {
    private static final boolean INTEGRATED = Boolean.getBoolean("nfp.gameplay.integrated");
    private static final boolean RECONNECT = Boolean.getBoolean("nfp.gameplay.reconnect");
    private static final int GLIDE_TICKS = Integer.getInteger("nfp.gameplay.glideTicks", RECONNECT ? 16 : 5);
    private static boolean rejoined, reconnectCrouch, reconnectRelease;
    private static long previousAck = -1;
    private static final boolean SERVER_FIRST_LANDING = Boolean.getBoolean("nfp.gameplay.serverFirstLanding");

    @Override
    public void onInitializeClient() {
        if (!INTEGRATED && System.getProperty("nfp.loopback.port") == null) return;
        LevelRenderEvents.END_MAIN.register(context -> render());
        ClientTickEvents.END_CLIENT_TICK.register(FabricGameplayProbe::tick);
    }

    private static boolean connecting, finished, crouch, bullet, roll, glide, clientGlide;
    private static boolean autoReticle, fixedReticle, bentSkin, equipped, serverSlide, serverKick, kickLandedSlide, serverFirstLanding;
    private static int corrections, ticks, phase, phaseTick;
    private static double slideStartZ;
    private static long acknowledged = -1;
    private static double startY, startZ, rollSpeed;
    private static double kickSpeed, landingSlideSpeed;
    private static int connectionAttempts, landedAt = -1;

    private static void render() {
        if (finished || !ShoulderCamera.active()) return;
        var reticle = ShoulderCamera.reticle();
        boolean centered = reticle.x() == 0 && reticle.y() == 0;
        if (phase >= 4) fixedReticle |= reticle.visible() && centered;
        else autoReticle |= reticle.visible() && !centered;
        Minecraft minecraft = Minecraft.getInstance();
        if (phase == 1 && minecraft.player != null
                && minecraft.getEntityRenderDispatcher().getRenderer(minecraft.player) instanceof AvatarRenderer<?> renderer) {
            equipped |= !minecraft.player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                    && !minecraft.player.getMainHandItem().isEmpty();
            var model = renderer.getModel();
            double left = bend(model.leftLeg);
            double right = bend(model.rightLeg);
            bentSkin |= Math.max(Math.abs(left), Math.abs(right)) > .2
                    && left == bend(model.leftPants) && right == bend(model.rightPants);
        }
    }
    private static double bend(ModelPart part) {
        return ((BendablePart) (Object) part).ninjas$getBend();
    }

    private static void tick(Minecraft minecraft) {
        if (finished) return;
        minecraft.options.pauseOnLostFocus = false;
        ticks++;
        try {
            if (ticks > 2400 || connecting && ticks - phaseTick > (phase == 0 ? 1200 : 250))
                throw new IllegalStateException("Gameplay phase timed out: " + phase);
            if (!connecting) {
                if (minecraft.gui.overlay() != null) return;
                if (minecraft.gui.screen() instanceof AccessibilityOnboardingScreen onboarding) {
                    onboarding.onClose();
                    return;
                }
                if (!(minecraft.gui.screen() instanceof TitleScreen)) return;
                connecting = true;
                phaseTick = ticks;
                if (AnimationResources.INSTANCE.ids().size() != 20)
                    throw new IllegalStateException("The client did not load all shared animation clips");
                ClientPlayNetworking.unregisterGlobalReceiver(MovementStatePayload.TYPE.id());
                ClientPlayNetworking.registerGlobalReceiver(MovementStatePayload.TYPE, (payload, context) -> {
                    var local = minecraft.player;
                    boolean self = local != null && payload.player().equals(local.getUUID());
                    var state = payload.state();
                    if (self && phase == 11 && state.parkour().mode() == ParkourMode.SLIDE) {
                        serverFirstLanding |= MovementPhysics.controller(local).snapshot(local.tickCount).parkour().landingSlide();
                    }
                    ClientMovementEvents.receive(payload);
                    if (!self) return;
                    if (phase == 16 && state.posture().crouching()) reconnectCrouch = true;
                    if (phase == 17 && !state.posture().crouching()) reconnectRelease = true;
                    if (phase >= 7 && phase <= 13) {
                        serverSlide |= state.parkour().mode() == ParkourMode.SLIDE;
                        if (payload.correctMotion()) corrections++;
                    }
                    if (phase >= 11 && phase <= 13) {
                        serverKick |= state.parkour().mode() == ParkourMode.FLYING_KICK;
                        kickLandedSlide |= serverKick && state.parkour().mode() == ParkourMode.SLIDE;
                        NinjasFreePlay.LOGGER.info("KICK_LANDING_SERVER mode={} intent={} grounded={} ack={}",
                                state.parkour().mode(),state.parkour().landingSlide(),state.grounded(),state.acknowledgedSequence());
                    }
                    acknowledged = Math.max(acknowledged, state.acknowledgedSequence());
                    crouch |= state.posture().crouching();
                    bullet |= state.action() == JumpKind.BULLET;
                    roll |= state.posture().rollRemaining() > 0;
                    glide |= state.parkour().glide().active();
                });
                if (INTEGRATED) createTestWorld(minecraft);
                else connect(minecraft);
                return;
            }
            if (INTEGRATED && phase == 0 && minecraft.gui.screen() instanceof ConfirmScreen warning
                    && warning.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))) {
                warning.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .filter(button -> button.active && button.getMessage().equals(CommonComponents.GUI_YES))
                        .findFirst().orElseThrow().onPress(new InputWithModifiers() {
                            public int input() { return 257; }
                            public int modifiers() { return 0; }
                        });
                return;
            }
            var player = minecraft.player;
            if (player == null || minecraft.level == null) {
                if (phase == 14 && minecraft.gui.screen() instanceof DisconnectedScreen && ticks - phaseTick > 20) {
                    next();
                    acknowledged = -1;
                    connect(minecraft);
                    return;
                }
                if (!INTEGRATED && phase == 0 && minecraft.gui.screen() instanceof DisconnectedScreen && connectionAttempts < 3) {
                    phaseTick = ticks;
                    connect(minecraft);
                }
                if (ticks % 100 == 0) NinjasFreePlay.LOGGER.info("FABRIC_GAMEPLAY_CONNECTING: screen={}",
                        minecraft.gui.screen() == null ? "none" : minecraft.gui.screen().getClass().getSimpleName());
                return;
            }
            clientGlide |= MovementPhysics.controller(player).parkour().gliding();
            int age = ticks - phaseTick;
            switch (phase) {
                case 0 -> {
                    if (player.tickCount < 20 || !player.onGround() || minecraft.gui.screen() != null) return;
                    player.setYRot(0);
                    // The level launch reaches the ground just as the roll ends.
                    player.setXRot(RECONNECT && GLIDE_TICKS > 5 ? -30 : 0);
                    minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    KeyMapping.click(KeyMappingHelper.getBoundKeyOf(minecraft.options.keyTogglePerspective));
                    KeyMappings.CROUCH.setDown(true);
                    next();
                }
                case 1 -> {
                    if (age < 12 || !autoReticle || !bentSkin || !crouch || !MovementPhysics.low(player)) return;
                    startY = player.getY();
                    startZ = player.getZ();
                    minecraft.options.keyJump.setDown(true);
                    next();
                }
                case 2 -> {
                    if (age < 5 || !bullet || player.getY() < startY + .1) return;
                    minecraft.options.keyJump.setDown(false);
                    KeyMappings.CROUCH.setDown(false);
                    rollSpeed = player.getDeltaMovement().horizontalDistance();
                    KeyMappings.ROLL.setDown(true);
                    next();
                }
                case 3 -> {
                    if (age < 4 || !roll) return;
                    if (player.getDeltaMovement().horizontalDistance() < rollSpeed * .75)
                        throw new IllegalStateException("The air roll lost carried momentum");
                    KeyMappings.ROLL.setDown(false);
                    KeyMapping.click(KeyMappingHelper.getBoundKeyOf(minecraft.options.keyTogglePerspective));
                    minecraft.options.keyUse.setDown(true);
                    next();
                }
                case 4 -> {
                    if (age < GLIDE_TICKS || !glide || !clientGlide) return;
                    minecraft.options.keyUse.setDown(false);
                    player.setXRot(0);
                    next();
                }
                case 5 -> {
                    if (age < 20 || !player.onGround()) return;
                    if (acknowledged < 4 || player.getZ() - startZ < 2)
                        throw new IllegalStateException("Authoritative input acknowledgements or real travel are missing");
                    minecraft.options.keyUp.setDown(true);
                    next();
                }
                case 6 -> {
                    if (age < 35) return;
                    if (!player.onGround() || ParkourPhysics.frame(player,false).speed() < .2157)
                        throw new IllegalStateException("Walking did not reach the slide entry speed");
                    slideStartZ = player.getZ();
                    KeyMappings.CROUCH.setDown(true);
                    next();
                }
                case 7 -> {
                    if (age >= 2 && MovementPhysics.controller(player).parkour().mode() != ParkourMode.SLIDE)
                        throw new IllegalStateException("Walking-to-slide lost its action at age " + age);
                    if (age < 12 || !serverSlide) return;
                    if (player.getZ()-slideStartZ < 2 || corrections > 1)
                        throw new IllegalStateException("Slide travel stalled or required repeated corrections: " + corrections);
                    KeyMappings.CROUCH.setDown(false);
                    minecraft.options.keyUp.setDown(false);
                    next();
                }
                case 8 -> {
                    if (age < 5) return;
                    if (MovementPhysics.controller(player).parkour().mode() == ParkourMode.SLIDE || !autoReticle || !fixedReticle)
                        throw new IllegalStateException("Slide release or actual camera reticle rendering failed");
                    minecraft.options.keyUp.setDown(true);
                    minecraft.options.keySprint.setDown(true);
                    next();
                }
                case 9 -> {
                    if (age < 25 || !player.onGround()) return;
                    minecraft.options.keyJump.setDown(true);
                    next();
                }
                case 10 -> {
                    if (age < 2 || player.onGround()) return;
                    minecraft.options.keyJump.setDown(false);
                    KeyMappings.CROUCH.setDown(true);
                    next();
                }
                case 11 -> {
                    double speed = ParkourPhysics.frame(player, false).speed();
                    if (!player.onGround()) kickSpeed = speed;
                    NinjasFreePlay.LOGGER.info("KICK_LANDING_CLIENT age={} mode={} intent={} grounded={} speed={}",
                            age,MovementPhysics.controller(player).parkour().mode(),
                            MovementPhysics.controller(player).snapshot(player.tickCount).parkour().landingSlide(),
                            player.onGround(),speed);
                    if (!serverKick || !player.onGround()) return;
                    if (SERVER_FIRST_LANDING && !kickLandedSlide) {
                        // The ground position packet has already been sent. Defer the local transition until its acknowledgement.
                        player.setOnGround(false);
                        return;
                    }
                    if (landedAt < 0) landedAt = ticks;
                    if (ticks == landedAt) return;
                    if (MovementPhysics.controller(player).parkour().mode() != ParkourMode.SLIDE)
                        throw new IllegalStateException("Held-C flying kick did not become a slide on landing");
                    next();
                }
                case 12 -> {
                    if (MovementPhysics.controller(player).parkour().mode() != ParkourMode.SLIDE)
                        throw new IllegalStateException("The flying-kick landing slide was interrupted");
                    landingSlideSpeed = Math.max(landingSlideSpeed,
                            ParkourPhysics.frame(player, false).speed());
                    if (age < 10 || !kickLandedSlide) return;
                    if (SERVER_FIRST_LANDING && !serverFirstLanding)
                        throw new IllegalStateException("The server did not confirm landing before prediction");
                    if (kickSpeed <= 0 || landingSlideSpeed < kickSpeed * 1.25 || landingSlideSpeed > kickSpeed * 1.55)
                        throw new IllegalStateException("Landing slide did not apply a single boost: " + kickSpeed + " -> " + landingSlideSpeed);
                    KeyMappings.CROUCH.setDown(false);
                    minecraft.options.keyUp.setDown(false);
                    next();
                }
                case 13 -> {
                    if (age < 5) return;
                    if (MovementPhysics.controller(player).parkour().mode() == ParkourMode.SLIDE)
                        throw new IllegalStateException("The landing slide ignored C release");
                    if (!INTEGRATED && RECONNECT) {
                        previousAck = acknowledged;
                        next();
                        minecraft.getConnection().getConnection().disconnect(Component.literal("NFP reconnect test"));
                    } else {
                        finish(true, "Authoritative action chain, walking-to-slide, kick-to-slide, releases, and both rendered reticles passed");
                    }
                }
                case 14 -> {
                    // Wait for the disconnect screen before opening a new play connection.
                }
                case 15 -> {
                    if (player.tickCount < 25 || !player.onGround() || minecraft.gui.screen() != null) return;
                    if (MovementPhysics.low(player) || MovementPhysics.controller(player).parkour().gliding())
                        throw new IllegalStateException("Stale movement on reconnect");
                    if (equipped && (player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() || player.getMainHandItem().isEmpty()))
                        throw new IllegalStateException("Lost equipment on reconnect");
                    rejoined = true;
                    KeyMappings.CROUCH.setDown(true);
                    next();
                }
                case 16 -> {
                    if (age < 15 || !reconnectCrouch || !MovementPhysics.low(player)) return;
                    KeyMappings.CROUCH.setDown(false);
                    next();
                }
                case 17 -> {
                    if (age < 20 || !reconnectRelease || MovementPhysics.low(player)) return;
                    finish(true, "Movement chain, reconnect, new crouch and release passed");
                }
                default -> throw new IllegalStateException("Unknown phase");
            }
        } catch (Throwable failure) {
            NinjasFreePlay.LOGGER.error("FABRIC_GAMEPLAY_SMOKE_FAILURE", failure);
            finish(false, failure.toString());
        }
    }

    private static void createTestWorld(Minecraft minecraft) {
        var settings = new LevelSettings("NFP smoke", GameType.SURVIVAL,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true,
                WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel("nfp-smoke-" + System.currentTimeMillis(),
                settings, new WorldOptions(17, false, false), registry -> {
                    var flat = FlatLevelGeneratorSettings.getDefault(registry.lookupOrThrow(Registries.BIOME),
                            registry.lookupOrThrow(Registries.STRUCTURE_SET), registry.lookupOrThrow(Registries.PLACED_FEATURE));
                    return WorldPresets.createNormalWorldDimensions(registry)
                            .replaceOverworldGenerator(registry, new FlatLevelSource(flat));
                }, minecraft.gui.screen());
    }

    private static void connect(Minecraft minecraft) {
        connectionAttempts++;
        String address = "127.0.0.1:" + System.getProperty("nfp.loopback.port");
        ConnectScreen.startConnecting(minecraft.gui.screen(), minecraft, ServerAddress.parseString(address),
                new ServerData("NFP loopback", address, ServerData.Type.OTHER), false, null);
    }

    private static void next() {
        phase++;
        phaseTick = ticks;
        NinjasFreePlay.LOGGER.info("FABRIC_GAMEPLAY_PHASE: {} ack={}", phase, acknowledged);
    }

    private static void finish(boolean passed, String reason) {
        finished = true;
        var minecraft = Minecraft.getInstance();
        KeyMappings.CROUCH.setDown(false);
        KeyMappings.ROLL.setDown(false);
        minecraft.options.keyJump.setDown(false);
        minecraft.options.keyUse.setDown(false);
        minecraft.options.keyUp.setDown(false);
        minecraft.options.keySprint.setDown(false);
        try {
            var report = new LinkedHashMap<String,Object>();
            report.put("passed",passed);report.put("phase",phase);report.put("acknowledged",acknowledged);
            report.put("reason",reason);report.put("serverCrouch",crouch);report.put("serverBullet",bullet);
            report.put("serverRoll",roll);report.put("serverGlide",glide);report.put("clientGlide",clientGlide);
            report.put("autoReticle",autoReticle);report.put("fixedReticle",fixedReticle);report.put("bentSkin",bentSkin);report.put("equipped",equipped);
            report.put("serverSlide",serverSlide);report.put("slideCorrections",corrections);
            report.put("serverKick",serverKick);report.put("kickLandedSlide",kickLandedSlide);
            report.put("kickSpeed",kickSpeed);report.put("landingSlideSpeed",landingSlideSpeed);
            report.put("serverFirstLanding",serverFirstLanding);
            report.put("integrated", INTEGRATED);
            report.put("glideTicks", GLIDE_TICKS);
            if (RECONNECT) {
                report.put("beforeDisconnectAck", previousAck);
                report.put("rejoined", rejoined);
                report.put("reconnectCrouch", reconnectCrouch);
                report.put("reconnectRelease", reconnectRelease);
            }
            report.put("connectionAttempts",connectionAttempts);
            Files.writeString(Path.of(System.getProperty("nfp.gameplay.result")), new Gson().toJson(report));
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        } finally {
            if (passed) NinjasFreePlay.LOGGER.info("FABRIC_GAMEPLAY_SMOKE_PASS: {}", reason);
            minecraft.stop();
        }
    }
}
