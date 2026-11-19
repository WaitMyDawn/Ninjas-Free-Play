package yagen.waitmydawn.ninjas_free_play.showcase;

import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import yagen.waitmydawn.ninjas_free_play.NinjasFreePlay;
import yagen.waitmydawn.ninjas_free_play.camera.client.CameraAccess;
import yagen.waitmydawn.ninjas_free_play.camera.client.ShoulderCamera;
import yagen.waitmydawn.ninjas_free_play.config.ClientConfigs;
import yagen.waitmydawn.ninjas_free_play.player.KeyMappings;
import yagen.waitmydawn.ninjas_free_play.player.MovementPhysics;
import yagen.waitmydawn.ninjas_free_play.core.JumpKind;

/** Isolated capture source set: record actual inputs, physics, skin and framebuffer together. */
@EventBusSubscriber(modid = NinjasFreePlay.MODID, value = Dist.CLIENT)
public final class ShowcaseCapture {
    private record Shot(String id, int duration, boolean wall, boolean raised, boolean roll, double laneX) {
        Shot(String id,int duration,boolean wall,boolean raised) { this(id,duration,wall,raised,false,4); }
        Shot(String id,int duration,boolean wall,boolean raised,boolean roll) { this(id,duration,wall,raised,roll,12); }
    }
    private record Take(Shot shot, String view) {}
    private static final List<Shot> SHOTS = List.of(
            new Shot("crouch-walk", 100, false, false), new Shot("slide", 110, false, false),
            new Shot("bullet-jump", 100, false, false), new Shot("double-jump", 100, false, false),
            new Shot("roll-forward", 90, false, false,true,6), new Shot("roll-left", 90, false, false,true),
            new Shot("roll-right", 90, false, false,true), new Shot("roll-back", 90, false, false,true,6),
            new Shot("aim-glide", 120, false, true), new Shot("glide-bow", 120, false, true),
            new Shot("wall-latch", 100, true, false), new Shot("wall-dash", 130, true, false),
            new Shot("flying-kick", 120, false, false), new Shot("combo-flow", 150, false, false),
            new Shot("combo-wall", 150, true, false));
    private static final List<Take> takes = new ArrayList<>();
    private static final List<Map<String, Object>> results = new ArrayList<>();
    private static final Set<String> observed = new TreeSet<>();
    private static final List<Integer> frameTicks = new ArrayList<>();
    private static final Path OUTPUT = Path.of(System.getProperty("nfp.showcase.output")).resolve(System.getProperty("nfp.showcase.run"));
    private static CompletableFuture<Void> preparation;
    private static boolean opening, configured, finished, recording;
    private static int ticks, index = -1, age, frames, lastFrame = -1, warmup;
    private static Villager dummy;
    private static Vec3 start, end;
    private static Path directory;

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        // A void world's safe spawn must exist before the first player is admitted.
        build(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tick(ClientTickEvent.Pre event) {
        if (finished) return;
        var mc = Minecraft.getInstance();
        mc.setWindowActive(true);
        mc.options.pauseOnLostFocus = false;
        if (++ticks > 20000) { fail(new IllegalStateException("Capture timeout")); return; }
        try {
            if (!opening) {
                if (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) return;
                opening = true;
                NinjasFreePlay.LOGGER.info("SHOWCASE_PID {}", ProcessHandle.current().pid());
                if (!System.getProperty("nfp.showcase.run").matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}"))
                    throw new IllegalArgumentException("Run name must be a single portable directory name");
                if (Files.exists(OUTPUT)) try(var existing=Files.list(OUTPUT)) {
                    if(existing.findAny().isPresent()) throw new IllegalStateException("Choose a new capture run name");
                }
                Files.createDirectories(OUTPUT);
                String filter = System.getProperty("nfp.showcase.filter", "");
                for (var shot : SHOTS) if (filter.isBlank() || Arrays.asList(filter.split(",")).contains(shot.id()))
                    for (String view : System.getProperty("nfp.showcase.views").split(",")) takes.add(new Take(shot, view));
                if (takes.isEmpty()) throw new IllegalArgumentException("No selected takes");
                mc.getWindow().setWindowed(960, 540);
                mc.options.fov().set(70);
                mc.options.framerateLimit().set(60);
                mc.options.renderDistance().set(8);
                mc.options.hideGui = true;
                mc.options.bobView().set(false);
                // The version-locked capture source set replaces only this disposable instance's camera.
                var cameraField = GameRenderer.class.getDeclaredField("mainCamera");
                cameraField.setAccessible(true);
                cameraField.set(mc.gameRenderer, new RecordingCamera());
                mc.createWorldOpenFlows().createFreshLevel("NFP-Filming-" + System.getProperty("nfp.showcase.run"),
                        new LevelSettings("Delphinium Dojo", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
                                new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(20261119, false, false), registry -> {
                            var flat = FlatLevelGeneratorSettings.getDefault(registry.lookupOrThrow(Registries.BIOME),
                                    registry.lookupOrThrow(Registries.STRUCTURE_SET), registry.lookupOrThrow(Registries.PLACED_FEATURE));
                            flat.getLayersInfo().clear(); flat.updateLayers();
                            return WorldPresets.createNormalWorldDimensions(registry).replaceOverworldGenerator(registry, new FlatLevelSource(flat));
                        }, mc.screen);
                return;
            }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.screen != null) return;
            mc.mouseHandler.releaseMouse();
            if (!configured) {
                configured = true;
                var skinField = PlayerInfo.class.getDeclaredField("skinLookup");
                skinField.setAccessible(true);
                skinField.set(mc.getConnection().getPlayerInfo(mc.player.getUUID()),
                        (java.util.function.Supplier<PlayerSkin>) () -> new PlayerSkin(
                                ResourceLocation.fromNamespaceAndPath("nfp_showcase","textures/delphinium-alex.png"),
                                null,null,null,PlayerSkin.Model.SLIM,false));
                ClientConfigs.CAMERA_VIEW_CYCLE.set("11111");
                preparation = CompletableFuture.runAsync(() -> build(mc.getSingleplayerServer()), mc.getSingleplayerServer());
                warmup = 80;
                return;
            }
            if (!preparation.isDone()) return;
            preparation.join();
            if (warmup > 0) { release(); warmup--; return; }
            if (index < 0 || age >= takes.get(index).shot().duration()) {
                if (index >= 0) complete();
                if (++index >= takes.size()) { finish(); return; }
                prepare(takes.get(index));
                return;
            }
            recording = true;
            inputs(takes.get(index).shot().id(), age++);
        } catch (Throwable error) { fail(error); }
    }

    private static void release() {
        var mc = Minecraft.getInstance();
        for (var key : List.of(mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight,
                mc.options.keyJump, mc.options.keyUse, mc.options.keySprint, KeyMappings.CROUCH, KeyMappings.ROLL)) key.setDown(false);
    }

    private static void inputs(String id, int t) {
        release();
        var mc = Minecraft.getInstance();
        boolean forward = false, jump = false, crouch = false, roll = false, aim = false, left = false, right = false, back = false;
        switch (id) {
            case "crouch-walk" -> { crouch = t >= 10 && t < 85; forward = t >= 30 && t < 75; }
            case "slide" -> { forward = t >= 5 && t < 85; crouch = t >= 32 && t < 86; }
            case "bullet-jump" -> { crouch = t >= 10 && t < 23; jump = t >= 18 && t < 21; forward = t >= 10 && t < 65; }
            case "double-jump" -> { forward = t >= 5 && t < 65; jump = t >= 18 && t < 21 || t >= 29 && t < 32; }
            case "roll-forward" -> { forward = t >= 8 && t < 65; roll = t >= 28 && t < 30; }
            case "roll-left" -> { left = t >= 20 && t < 46; roll = t >= 28 && t < 30; }
            case "roll-right" -> { right = t >= 20 && t < 46; roll = t >= 28 && t < 30; }
            case "roll-back" -> { back = t >= 20 && t < 46; roll = t >= 28 && t < 30; }
            case "aim-glide", "glide-bow" -> { forward = t >= 5 && t < 75; jump = t >= 18 && t < 21; aim = t >= 24 && t < 95; }
            case "wall-latch" -> { forward = t >= 5 && t < 28; jump = t >= 18 && t < 21; aim = t >= 22 && t < 78; }
            case "wall-dash" -> {
                jump = t >= 18 && t < 21 || t >= 28 && t < 83;
                forward = t >= 5 && t < 48;
                right = t >= 48 && t < 67;
                back = t >= 67 && t < 85;
                aim = t >= 85 && t < 118;
            }
            case "combo-wall" -> {
                crouch = t >= 10 && t < 22;
                jump = t >= 18 && t < 21 || t >= 50 && t < 91;
                forward = t >= 5 && t < 70;
                right = t >= 70 && t < 82;
                back = t >= 82 && t < 93;
                aim = t >= 24 && t < 48 || t >= 93 && t < 125;
            }
            case "flying-kick" -> { forward = t >= 5 && t < 90; jump = t >= 28 && t < 31; crouch = t >= 33 && t < 100; }
            case "combo-flow" -> {
                forward = t >= 5 && t < 120;
                crouch = t >= 32 && t < 44 || t >= 101 && t < 135;
                jump = t >= 40 && t < 43 || t >= 89 && t < 92;
                roll = t >= 49 && t < 51;
                aim = t >= 56 && t < 82;
            }
        }
        mc.options.keyUp.setDown(forward); mc.options.keyDown.setDown(back);
        mc.options.keyLeft.setDown(left); mc.options.keyRight.setDown(right);
        mc.options.keyJump.setDown(jump); mc.options.keyUse.setDown(aim);
        mc.options.keySprint.setDown(id.equals("flying-kick") && forward);
        KeyMappings.CROUCH.setDown(crouch); KeyMappings.ROLL.setDown(roll);
        if (id.equals("bullet-jump") || id.equals("combo-wall") && t < 22) mc.player.setXRot(-25);
    }

    private static void prepare(Take take) throws Exception {
        release(); recording = false; age = 0; frames = 0; lastFrame = -1; observed.clear(); frameTicks.clear();
        directory = OUTPUT.resolve(take.shot().id()).resolve(take.view());
        Files.createDirectories(directory);
        if (Files.exists(directory.resolve("00000.png"))) throw new IllegalStateException("Take already exists: " + directory);
        var mc = Minecraft.getInstance();
        mc.options.fov().set(take.view().equals("cinematic") ? 60 : 70);
        ClientConfigs.CAMERA_DISTANCE.set(4.5);
        ClientConfigs.CAMERA_VERTICAL_OFFSET.set(0.0);
        double x = take.shot().wall() ? -1.65 : take.shot().laneX();
        double y = take.shot().raised() ? 72 : 64;
        float yaw = take.shot().wall() ? 90 : 0;
        float pitch = take.shot().id().equals("combo-flow") ? -40 : 0;
        mc.player.setYRot(yaw); mc.player.setXRot(pitch); mc.player.setYHeadRot(yaw);
        mc.player.setSprinting(false);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        ClientConfigs.CAMERA_VIEW_CYCLE.set(switch(take.view()) {
            case "auto" -> "00100"; case "fixed" -> "00010"; case "cinematic" -> "01000";
            default -> throw new IllegalArgumentException("Unknown camera " + take.view());
        });
        ShoulderCamera.refreshCycle();
        // Reset takes on the authoritative thread; no position or impulse is injected while recording.
        preparation = CompletableFuture.runAsync(() -> {
            var server = mc.getSingleplayerServer();
            var player = server.getPlayerList().getPlayer(mc.player.getUUID());
            var level = server.overworld();
            boolean openBay=take.shot().wall() || take.shot().roll();
            fill(level,-1,71,-6,9,71,3,(openBay ? Blocks.AIR : Blocks.SMOOTH_QUARTZ).defaultBlockState());
            for(int pillarX:new int[]{-1,9})
                fill(level,pillarX,64,-5,pillarX,70,-5,(openBay ? Blocks.AIR : Blocks.QUARTZ_PILLAR).defaultBlockState());
            if (dummy != null) dummy.discard();
            player.getInventory().clearContent();
            if (take.shot().id().equals("glide-bow")) {
                player.getInventory().setItem(0, new ItemStack(Items.BOW));
                player.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
            }
            player.getAbilities().invulnerable = true; player.getAbilities().flying = false; player.onUpdateAbilities();
            player.setHealth(20); player.getFoodData().setFoodLevel(20);
            MovementPhysics.controller(player).observe(false, true, true, player.tickCount);
            player.setSprinting(false); player.connection.teleport(x, y, 0, yaw, pitch);
            player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
            if (take.shot().id().equals("flying-kick")) {
                dummy = EntityType.VILLAGER.create(server.overworld());
                dummy.setPos(4, 64, 9); dummy.setNoAi(true); dummy.setSilent(true);
                server.overworld().addFreshEntity(dummy);
            }
        }, mc.getSingleplayerServer());
        warmup = 35;
        NinjasFreePlay.LOGGER.info("SHOWCASE_BEGIN {} {}", take.shot().id(), take.view());
    }

    private static void build(MinecraftServer server) {
        var level = server.overworld();
        level.setDayTime(3500);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
        fill(level, -14, 62, -40, 40, 62, 135, Blocks.DEEPSLATE_TILES.defaultBlockState());
        fill(level, -14, 63, -40, 40, 63, 135, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        for (int z = -40; z <= 135; z++) {
            set(level, 1, 63, z, Blocks.CYAN_CONCRETE.defaultBlockState());
            set(level, 7, 63, z, Blocks.CYAN_CONCRETE.defaultBlockState());
            if (z % 6 == 0) for (int x : new int[]{-13, 0, 8, 21}) set(level, x, 63, z, Blocks.SEA_LANTERN.defaultBlockState());
        }
        fill(level, -4, 64, -30, -3, 88, 65, Blocks.POLISHED_ANDESITE.defaultBlockState());
        for (int z = -24; z <= 65; z += 8) fill(level, -3, 64, z, -3, 88, z, Blocks.CYAN_CONCRETE.defaultBlockState());
        for (int y : new int[]{64, 72, 80, 88}) fill(level, -3, y, -30, -3, y, 65, Blocks.SEA_LANTERN.defaultBlockState());
        fill(level, -1, 71, -6, 9, 71, 3, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        for (int x : new int[]{-1, 9}) fill(level, x, 64, -5, x, 70, -5, Blocks.QUARTZ_PILLAR.defaultBlockState());
        for (int z = -8; z <= 130; z += 16) {
            for (int x : new int[]{12, 20}) {
                fill(level, x, 64, z, x, 70, z, Blocks.QUARTZ_PILLAR.defaultBlockState());
                fill(level, x-1, 64, z-2, x+1, 64, z+2, Blocks.GRASS_BLOCK.defaultBlockState());
                for (int dz : new int[]{-2, 2}) set(level, x, 65, z+dz, Blocks.BLUE_ORCHID.defaultBlockState());
            }
            fill(level, 12, 71, z, 20, 71, z, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        }
        fill(level, -14, 64, -40, 40, 65, -40, Blocks.BLUE_TERRACOTTA.defaultBlockState());
        level.setDefaultSpawnPos(new BlockPos(4,64,0),0);
    }

    private static void fill(net.minecraft.server.level.ServerLevel level, int x, int y, int z, int a, int b, int c, BlockState state) {
        for (int i=x;i<=a;i++) for(int j=y;j<=b;j++) for(int k=z;k<=c;k++) set(level,i,j,k,state);
    }
    private static void set(net.minecraft.server.level.ServerLevel level,int x,int y,int z,BlockState state) {
        level.setBlock(new BlockPos(x,y,z),state,2);
    }

    public static void camera(Camera camera, float partial) {
        if (index < 0 || index >= takes.size() || !takes.get(index).view().equals("cinematic")) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 subject = mc.player.getPosition(partial).add(0,.9,0);
        double arc = Math.sin(age / 50.0) * .8;
        Vec3 position = subject.add(3.0 + arc*.5, 1.4, 3.4 - arc*.5);
        Vec3 direction = subject.subtract(position);
        float yaw = (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance()));
        ((CameraAccess)camera).ninjas$setCameraPosition(position);
        ((CameraAccess)camera).ninjas$setCameraRotation(yaw,pitch,0);
    }

    @SubscribeEvent
    public static void render(RenderFrameEvent.Post event) {
        if (!recording || finished || lastFrame == age || index < 0) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        lastFrame = age;
        try {
            var state = MovementPhysics.controller(mc.player).snapshot(mc.player.tickCount);
            if (state.action() != JumpKind.NONE) observed.add(state.action().name());
            observed.add(state.parkour().mode().name());
            if (state.posture().crouching()) observed.add("CROUCH");
            if (state.posture().rollRemaining() > 0) observed.add("ROLL");
            if (state.parkour().glide().active()) observed.add("GLIDE");
            if (state.action() == JumpKind.WALL) observed.add("WALL_" + state.parkour().wallDash().kind().name());
            if (frames == 0) start = mc.player.position();
            end = mc.player.position();
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(directory.resolve(String.format("%05d.png", frames++)));
            }
            frameTicks.add(age);
        } catch (Throwable error) { fail(error); }
    }

    private static void complete() throws Exception {
        recording = false;
        var result = new LinkedHashMap<String,Object>();
        result.put("shot",takes.get(index).shot().id()); result.put("view",takes.get(index).view());
        result.put("frames",frames); result.put("ticks",takes.get(index).shot().duration()); result.put("actions",new ArrayList<>(observed));
        result.put("frameTicks",new ArrayList<>(frameTicks));
        result.put("start", List.of(start.x,start.y,start.z)); result.put("end",List.of(end.x,end.y,end.z));
        if (dummy != null && takes.get(index).shot().id().equals("flying-kick")) result.put("targetHealth",dummy.getHealth());
        results.add(result);
        Files.writeString(OUTPUT.resolve("takes.json"),new GsonBuilder().setPrettyPrinting().create().toJson(results));
        NinjasFreePlay.LOGGER.info("SHOWCASE_COMPLETE {}",result);
    }

    private static void finish() throws Exception {
        finished = true; release();
        NinjasFreePlay.LOGGER.info("SHOWCASE_FINISHED takes={}",results.size());
        Minecraft.getInstance().stop();
    }
    private static void fail(Throwable error) {
        finished=true; release();
        NinjasFreePlay.LOGGER.error("SHOWCASE_FAILED",error);
        Minecraft.getInstance().stop();
    }

    private static final class RecordingCamera extends Camera {
        @Override
        public void setup(BlockGetter level, net.minecraft.world.entity.Entity entity, boolean detached, boolean mirrored, float partial) {
            super.setup(level, entity, detached, mirrored, partial);
            ShowcaseCapture.camera(this,partial);
        }
    }
}
