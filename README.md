# Ninjas Free Play

If you're used to going anywhere in Warframe, Minecraft can feel a little grounded. Slide under a gate, launch across a gap, then roll in midair to reach the next rooftop. Ninjas Free Play lets you string those moves together while wearing your own skin and armor.

<p align="center">
  <img src="docs/assets-for-readme/flow-auto.gif" alt="Sliding into a bullet jump, gliding and rolling through a gate, then sliding on landing">
</p>

**Try this run.** Sprint, hold **C** to slide, then look up and press **Space**. Release **C**, hold **right-click** to glide and tap **Caps Lock** to roll. Press **C** again as you land.

Captured in **NFP Automatic View** on Minecraft Java 1.21.1 with NeoForge. **Delphinium (Alex)** is an original skin by **Yagen**.

## In motion

<details>
<summary><strong>Ground moves and jumps</strong> · Crouch, slide, double jump and roll</summary>

| Stay low | Clear the gap |
| --- | --- |
| ![Crouch walking under a beam and sliding through the next opening](docs/assets-for-readme/low-route-auto.gif) | ![Bullet jumping across a gap and flipping onto the upper platform](docs/assets-for-readme/jump-auto.gif) |
| Hold **C** to walk under the first beam. Sprint, then press **C** again to slide under the second. | Launch with **C + Space**, release both keys, then tap **Space** in midair. |

**Roll in any direction**

![Forward roll, right side flip and backward handspring](docs/assets-for-readme/rolls-auto.gif)

Tap **Caps Lock** to roll forward. Hold **A** or **D** for a side flip, or **S** for a backward handspring.

</details>

<details>
<summary><strong>Air moves and walls</strong> · Steer, wall dash and kick</summary>

| Steer in midair | Run the wall |
| --- | --- |
| ![Steering a glide through two offset gates](docs/assets-for-readme/glide-turn-auto.gif) | ![Latching onto a wall, dashing up and sideways, then pushing off onto a ledge](docs/assets-for-readme/wall-route-auto.gif) |
| Hold **right-click** and steer with **WASD**. Let go of the movement keys to keep your new heading. | Hold **right-click** beside a wall. Face it and tap **Space** with **W**, **D**, then **S** to climb, move right and push off. |

**Kick into a slide**

![Flying kick knocking a cow back before a landing slide](docs/assets-for-readme/kick-slide-auto.gif)

Release **C** after a bullet jump. Press it again to kick and keep holding it through landing.

</details>

## Movement

These are the default controls. You can rebind them in Minecraft's Controls menu. **Ctrl** remains sprint and **Shift** remains vanilla sneak. In Creative Mode, turn off flight to use these moves.

| Move | Controls | What it does |
| --- | --- | --- |
| Crouch | Hold **C** | Lower yourself to half your standing height and move in a low stance. Sprint to stand up when there is room. |
| Slide | Reach full walking speed on the ground, then press and hold **C** | Drop into a slide, gain an initial speed boost, and carry your momentum. Sprinting works during a slide. |
| Bullet jump | Hold **C** and press **Space** | Launch in the direction you're looking, with an extra upward lift. Aim upward to gain height. Your lowered hitbox lets you pass through openings one block high. |
| Double jump | Release **Space**, then press it again in the air | Jump again with a flip. You can use this after a normal jump or a bullet jump. |
| Roll | Press **Caps Lock** | Roll forward, or use **A**, **D**, or **S** to choose a side flip or backward handspring. Available on the ground and in the air. |
| Aim glide | Hold **Right Mouse Button** in the air | Keep moving while slowing your fall. You can still use bows, shields, food, and other items. |
| Wall latch | Hold **Right Mouse Button** in the air beside a wall | Plant your feet against the wall and hold your position, leaving your hands free to use items. |
| Wall dash | While airborne beside a wall, press **Space** again | Kick up, along, or away from the wall. One-block ledges won't trigger a dash. Hold Space after the first dash to keep going. |
| Flying kick | Press **C** while moving fast enough in the air | Kick along your movement direction, damaging targets and transferring your momentum into knockback. |

### Jumps and momentum

You have **two jumps** by default. Bullet jumps use the same jump allowance, with **one bullet jump before landing or wall dashing**. You can jump normally and then bullet jump, or bullet jump and then double jump. Walking off a ledge uses the first jump. Landing restores your jumps.

You can slide at full walking speed. The first slide gives a **1.5x** speed boost by default. Tapping **C** keeps your momentum without stacking the boost. Spend six ticks (0.3 seconds) back at normal ground speed to earn another boost. Taking damage or being knocked briefly into the air won't cancel your slide. Release **C** to stop. Rolling carries your existing momentum, so you can roll straight out of a fast bullet jump.

You get one air roll before landing, and it doesn't cost a jump. Try a bullet jump, hold right-click to glide, then roll forward for an extra burst of speed. Keep holding right-click to carry that speed into the rest of your glide. Forward rolls keep you low, while side flips and backward handsprings need more headroom.

### Working the walls

Jump off the ground first, then press Space again when you're close to the wall.

| Where you're looking | Movement input | Wall dash |
| --- | --- | --- |
| Toward the wall | **W** | Up the wall |
| Toward the wall | **A / D** | Left / right along the wall |
| Toward the wall | **S** | Away from the wall |
| Along the wall | **W** | Along the wall in the direction you're looking |
| Along the wall | The movement key pointing into the wall | Up the wall |
| Along the wall | The movement key pointing away from the wall | Away from the wall |

A wall dash refreshes your jumps, bullet jump, and glide/latch time, then uses one jump. Hold C with Space to bullet jump instead of wall dashing.

Wall latching needs a continuous surface beside most of your body. A lone block sticking out of a wall won't give you enough support.

### Staying airborne

Aim glide and wall latch share **4 seconds** of airtime by default. Switching between them or releasing and holding right-click again uses the same remaining time. Landing or wall dashing refreshes it.

Hold **W**, **A**, **S**, or **D** to steer a fast glide relative to your view. Release the movement keys to keep your heading. An air roll locks in its direction for the first three ticks, then lets you steer more gently while gliding.

You can glide during a roll or flying kick. Starting a glide during a bullet jump ends the bullet-jump animation while keeping your momentum.

A bullet jump adds **7 blocks** to your safe fall distance, bringing it to **10 blocks** by default. The bonus lasts until your first landing or **5 seconds**, whichever comes first.

Wall latches and wall dashes reset the fall distance you've built up. Land while gliding or rolling to reduce any remaining fall damage by **75%**.

### Flying kicks

Release C after a bullet jump, then press it again to kick. You can kick forward, upward, or downward, depending on your movement.

A kick deals **2 damage** by default and can hit several targets, once each. Faster movement gives stronger knockback, and the target's knockback resistance reduces it. During the hit, you're protected from that target's direct touch damage.

Keep holding **C** until you land to flow into a slide, provided you're still moving fast enough horizontally. This also works when the kick animation finishes before you land. Release **C** to end the slide.

### Hands and equipment

Block with an offhand shield while crouching, or draw your bow as you glide. The shield example uses Minecraft's left-handed setting.

![Crouching with a shield and drawing a bow while gliding in iron armor](docs/assets-for-readme/gear-auto.png)

## Camera

Press **F5** to cycle through the five views.

**First Person → Vanilla Rear View → NFP Automatic View → NFP Fixed View → Vanilla Front View**

Both NFP views place your character to the side, leaving the center clear. Your character's rolls and flips won't roll the camera.

- **NFP Automatic View:** the crosshair follows your actual aiming point. The camera moves in for close work and tucks closer to your shoulder along walls. In a tight tunnel it switches to first person until there's room to pull back. Press **F5** during that time to choose a different view and keep it when you leave.
- **NFP Fixed View:** the crosshair normally stays centered. Your character keeps a distant aiming direction, so nearby walls don't pull your movement sideways. Close hits can land beside the crosshair.

### Through tight spaces

![Running into a mine tunnel, switching to first person automatically and returning to shoulder view on exit](docs/assets-for-readme/tunnel-auto.gif)

In Automatic View, your character briefly disappears from your screen if the camera clips into your head or you're aiming at the block directly under your feet. You can still see where you're digging.

![Mining iron ore and placing spruce planks at the edge of a bridge](docs/assets-for-readme/workbench-auto.png)

### Ranged aiming

Draw a bow, charge a throwable trident, or hold a loaded crossbow in either NFP view to see the predicted impact point. Multishot shows the center projectile. The forecast assumes stationary targets and cannot predict random spread or the exact flight time of a firework. Riptide has no thrown projectile.

**Tap left-click** while aiming to switch to first person. Fire, cancel the draw, or put the item away to return to your previous NFP view. Press **F5** to choose a different view instead. This shortcut follows your Attack binding and works even with the preview disabled.

![Drawing a bow, switching to first person and returning to shoulder view as the arrow hits the target](docs/assets-for-readme/aim-auto.gif)

The three previews below show a drawn bow, a charged trident and a loaded crossbow, from left to right.

![Impact previews for a bow, a trident and a loaded crossbow at the same target](docs/assets-for-readme/ranged-auto.png)

Use `/nfp bow` to toggle prediction in both NFP views. With prediction off, Automatic View shows its usual interaction point and Fixed View keeps the crosshair centered.

The following settings are under `[ShoulderCamera]` in `config/ninjas_free_play/ninjas_free_play-client.toml`.

| Setting | Default | Effect |
| --- | --- | --- |
| `Aim_First_Person` | `true` | Tap Attack to aim in first person until the shot ends. |
| `Bow_Prediction` | `true` | Show the bow, trident, and loaded crossbow preview in both NFP views. |
| `Bow_Prediction_Distance` | `256` | Maximum total distance along the predicted path, in blocks. Set up to 512. The preview stops at unloaded chunks or after 200 ticks. Older configs with `0` still use 256 blocks. |
| `Bow_Show_Trajectory_End` | `true` | Show the last simulated point when the preview finds no hit. Set to `false` to hide the crosshair in that case. |

To stay in third person even in tight spaces, set `Auto_First_Person` to `false` under `[ShoulderCamera]` in the client config. The F5 view list stays the same either way.

## Commands

All commands below run locally and work without cheats or operator permissions. Camera settings are saved across worlds and restarts.

### Choose your F5 views

| Command | Effect |
| --- | --- |
| `/nfp view` | Show your current view selection and the order of its five slots. |
| `/nfp view 11111` | Include all five views. |
| `/nfp view 10110` | Include only First Person and the two NFP views. |
| `/nfp view 00010` | Use only NFP Fixed View. |

Each digit enables (`1`) or skips (`0`) a view in this order:

| Slot | 1 | 2 | 3 | 4 | 5 |
| --- | --- | --- | --- | --- | --- |
| View | First Person | Vanilla Rear | NFP Automatic | NFP Fixed | Vanilla Front |

If you disable the view you're using, you'll switch to the next enabled view. At least one must stay enabled; `00000` is rejected.

### Prediction and shoulder controls

| Command | Effect |
| --- | --- |
| `/nfp bow` | Toggle ranged prediction and save the setting on this client. |
| `/nfp bow on` or `/nfp bow off` | Turn ranged prediction on or off. |
| `/nfp reverse` | Swap left and right for both NFP views. |
| `/nfp reverse auto` | Swap shoulders for NFP Automatic View. |
| `/nfp reverse fix` | Swap shoulders for NFP Fixed View. |

Your chosen camera distance is preserved. Run the same command twice to return to the original side.

### Animation previews

Preview poses and animations locally for screenshots. Press **Tab** to browse animation names.

| Command | Effect |
| --- | --- |
| `/nfp animation play <clip>` | Play an animation. |
| `/nfp animation sample <clip> <seconds>` | Hold the pose at a chosen time in an animation. |
| `/nfp animation chain <first> <second> <interval>` | Alternate between two animations; the interval is in seconds. |
| `/nfp animation view <degrees>` | Rotate the previewed character. |
| `/nfp animation aim <pitch>` | Set the aim angle for directional previews: `-90` is straight up, `0` is level, and `90` is straight down. |
| `/nfp animation aim reset` | Use your normal look direction for the preview. |
| `/nfp animation stop` | End the preview and return to normal animations. |

For example:

```mcfunction
/nfp animation play ninjas_free_play:bullet_jump
/nfp animation stop
```

## Installation and settings

For **Minecraft 1.21.1** with **NeoForge 21.1.235 or newer**. Put the mod in the `mods` folder on your client and server. No additional animation mods are required.

Forge 1.20.1 (47.3.22+) is available as an experimental port with the same movement and camera controls.

Fabric ports are available for Minecraft 1.21.1, 1.21.11, 26.3, and 26.4. Install the mod JAR for your Minecraft version on both the client and server with Fabric Loader 0.20.1 or newer and the matching Fabric API.

| Minecraft | Fabric API | Java |
| --- | --- | --- |
| 1.21.1 | 0.116.17+1.21.1 | 21 |
| 1.21.11 | 0.141.6+1.21.11 | 21 |
| 26.3 | 0.165.2+26.3 | 25 |
| 26.4 | 0.169.3+26.4 | 25 |

Camera and animation settings are in `config/ninjas_free_play/ninjas_free_play-client.toml`. Movement defaults are in `ninjas_free_play-server.toml` under the same configuration folder, or the world's `serverconfig/ninjas_free_play` folder when overridden per world. Server settings control jump counts, movement strength, slide friction, airtime, and flying-kick damage and knockback.

| Server setting in `[MovementAttributeDefaults]` | Default | Effect |
| --- | --- | --- |
| `air_turn_rate` | `2` | Degrees per tick during a fast glide. Set to `0` for the original air controls. |
| `air_roll_turn_ratio` | `0.25` | Fraction of the glide turn rate during a roll after the first three ticks. |
| `slide_surface_influence` | `0` | At `0`, slides lose the same speed on stone and ice. Raise it toward `1` for longer slides on slippery blocks. |

## Changelog

See the [version history](docs/changelog/).

## License

Copyright © 2026 Yagen. All rights reserved. See [LICENSE.md](LICENSE.md).
