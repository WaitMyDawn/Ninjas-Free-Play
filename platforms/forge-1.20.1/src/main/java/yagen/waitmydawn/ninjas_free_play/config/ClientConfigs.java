package yagen.waitmydawn.ninjas_free_play.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import yagen.waitmydawn.ninjas_free_play.camera.core.CameraSettings;
import yagen.waitmydawn.ninjas_free_play.camera.core.ViewCycle;

public class ClientConfigs {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ENABLE_PLAYER_ANIMATIONS;
    public static final ForgeConfigSpec.DoubleValue ANIMATION_TRANSITION_SECONDS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_SHOULDER_CAMERA;
    public static final ForgeConfigSpec.BooleanValue AUTO_FIRST_PERSON;
    public static final ForgeConfigSpec.ConfigValue<String> CAMERA_VIEW_CYCLE;
    public static final ForgeConfigSpec.DoubleValue CAMERA_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue CAMERA_HORIZONTAL_OFFSET;
    public static final ForgeConfigSpec.DoubleValue CAMERA_FIXED_HORIZONTAL_OFFSET;
    public static final ForgeConfigSpec.DoubleValue CAMERA_VERTICAL_OFFSET;
    public static final ForgeConfigSpec.DoubleValue CAMERA_FOLLOW_SECONDS;
    public static final ForgeConfigSpec.DoubleValue CAMERA_TRANSITION_SECONDS;
    public static final ForgeConfigSpec.DoubleValue CAMERA_RECOVERY_SECONDS;
    public static final ForgeConfigSpec.DoubleValue CAMERA_COLLISION_RADIUS;
    public static final ForgeConfigSpec.DoubleValue CAMERA_AIM_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue BOW_PREDICTION;
    public static final ForgeConfigSpec.BooleanValue AIM_FIRST_PERSON;
    public static final ForgeConfigSpec.DoubleValue BOW_PREDICTION_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue BOW_SHOW_TRAJECTORY_END;
    private static final ForgeConfigSpec.IntValue CAMERA_DEFAULT_SCHEMA;

    static {
        BUILDER.push("Animation");
        ENABLE_PLAYER_ANIMATIONS = BUILDER.comment("Enable custom third-person player animations.")
                .define("Enable_Player_Animations", true);
        ANIMATION_TRANSITION_SECONDS = BUILDER.comment("Maximum transition duration in seconds; zero cuts immediately. Weight-bound constraints may shorten a fade.")
                .defineInRange("Transition_Seconds", 0.15, 0.0, 1.0);
        BUILDER.pop();
        BUILDER.push("ShoulderCamera");
        CAMERA_DEFAULT_SCHEMA = BUILDER.comment("Camera default-value migration schema; preserve custom values after migration.")
                .defineInRange("Default_Schema", 0, 0, 2);
        ENABLE_SHOULDER_CAMERA = BUILDER.comment("Add NFP automatic and fixed views after the vanilla back view in the perspective-key cycle.")
                .define("Enabled", true);
        AUTO_FIRST_PERSON = BUILDER.comment("Use first person temporarily when the automatic shoulder view is obstructed in confined spaces.")
                .define("Auto_First_Person", true);
        CAMERA_VIEW_CYCLE = BUILDER.comment("F5 cycle mask: first person, vanilla back, NFP automatic, NFP fixed, vanilla front; at least one view must be enabled.")
                .define("View_Cycle", ViewCycle.ALL.mask(), value -> value instanceof String mask && ViewCycle.valid(mask));
        CAMERA_DISTANCE = BUILDER.comment("Camera distance behind the physical eye in unscaled blocks.")
                .defineInRange("Distance", CameraSettings.DEFAULT.distance(), .5, 12);
        CAMERA_HORIZONTAL_OFFSET = BUILDER.comment("Screen-right camera displacement in unscaled blocks; positive places the player on the left.")
                .defineInRange("Horizontal_Offset", CameraSettings.DEFAULT.horizontal(), -3, 3);
        CAMERA_FIXED_HORIZONTAL_OFFSET = BUILDER.comment("Screen-right displacement for the centered-crosshair fixed view, independent of the automatic view.")
                .defineInRange("Fixed_Horizontal_Offset", CameraSettings.FIXED_HORIZONTAL_DEFAULT, -3, 3);
        CAMERA_VERTICAL_OFFSET = BUILDER.comment("Screen-up camera displacement in unscaled blocks; positive places the player lower.")
                .defineInRange("Vertical_Offset", CameraSettings.DEFAULT.vertical(), -2, 3);
        CAMERA_FOLLOW_SECONDS = BUILDER.comment("Position follow time constant in seconds; zero follows immediately, independent of frame rate.")
                .defineInRange("Follow_Seconds", CameraSettings.DEFAULT.followSeconds(), 0, 1);
        CAMERA_TRANSITION_SECONDS = BUILDER.comment("Seconds to blend into shoulder composition; vanilla first/front perspective cuts remain immediate.")
                .defineInRange("Transition_Seconds", CameraSettings.DEFAULT.transitionSeconds(), 0, 1);
        CAMERA_RECOVERY_SECONDS = BUILDER.comment("Time constant for returning to the intended distance after an obstruction clears; retraction is immediate.")
                .defineInRange("Collision_Recovery_Seconds", CameraSettings.DEFAULT.recoverySeconds(), 0, 1);
        CAMERA_COLLISION_RADIUS = BUILDER.comment("Minimum unscaled camera clearance radius; the viewport near-plane footprint can increase it.")
                .defineInRange("Collision_Radius", CameraSettings.DEFAULT.radius(), .03, .5);
        CAMERA_AIM_DISTANCE = BUILDER.comment("Automatic view visual-query distance; fixed view virtual-target distance ahead of the eye, ignoring world hits and camera retraction. Does not extend interaction reach.")
                .defineInRange("Aim_Distance", 64.0, 16, 128);
        AIM_FIRST_PERSON = BUILDER.comment("Press Attack during ranged aim to use first person until release, firing or cancellation.")
                .define("Aim_First_Person", true);
        BOW_PREDICTION = BUILDER.comment("Preview bows, throwable tridents and loaded crossbows in both NFP views.")
                .define("Bow_Prediction", true);
        BOW_PREDICTION_DISTANCE = BUILDER.comment("Maximum total distance along the predicted path in blocks (default 256). Legacy value 0 also uses 256. Prediction stops at unloaded chunks.")
                .defineInRange("Bow_Prediction_Distance", 256.0, 0, 512);
        BOW_SHOW_TRAJECTORY_END = BUILDER.comment("Show the end of the simulated path if no block or entity is hit. Disable to hide the marker on a miss.")
                .define("Bow_Show_Trajectory_End", true);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    public static void onLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) migrateDefaults();
    }

    public static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) migrateDefaults();
    }

    private static void migrateDefaults() {
        int schema = CAMERA_DEFAULT_SCHEMA.get();
        if (schema >= 2) return;
        CAMERA_HORIZONTAL_OFFSET.set(CameraSettings.migrateHorizontal(CAMERA_HORIZONTAL_OFFSET.get(), schema));
        CAMERA_DEFAULT_SCHEMA.set(2);
        SPEC.save();
    }
}
