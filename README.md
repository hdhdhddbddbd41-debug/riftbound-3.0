# Riftborn 1.3.0 — Bound Rift Focus Update

## Current player flow
- Each player receives an owner-tagged **Riftbound** focus item.
- The focus is restored on join/respawn and is protected from dropping, inventory movement, and death drops.
- Rift abilities only activate while the player's own focus is held in the main hand or off hand.
- The default ability actions remain the Minecraft Off Hand action; crouching selects the second ability.
- The default ultimate requires a crouching critical melee hit while holding the focus.
- `/riftbind` can bind supported Minecraft actions to commands. Paper cannot listen for arbitrary new keyboard keys without a companion client mod.

## Rift Tear capture
- A tear is a real capture zone with a four-block capture radius.
- One player standing in the zone builds capture progress.
- Multiple players contest it and pause progress; leaving resets progress.
- Players nearby see capture status and a boss-bar progress display.
- Successful capture awards a shard and the shared reroller/upgrader reward drop.
- The server broadcast includes world and X/Y/Z coordinates.

## Build
This is a Maven Paper plugin project. Use the included GitHub Actions workflow to build it. Upload the generated JAR to the server's `plugins` folder, not the source ZIP.

## Compatibility note
The project currently targets the Paper API and Java version declared in `pom.xml`. Set the Minehut server version to a compatible Paper release. A custom resource pack is needed for fully bespoke weapon textures/models; the plugin's item names, lore, glint and effects alone do not replace vanilla item textures. A resource pack must match the Minecraft client version.
