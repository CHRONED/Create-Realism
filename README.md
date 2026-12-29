# Create: Sweat & Gears

[Report a bug](https://github.com/CHRONED/Create-Sweat-and-Gears/issues/new/choose) [License](LICENSE.md)

Create: Sweat & Gears is an unofficial add-on for [Create](https://modrinth.com/mod/create). It makes early power generation more challenging. Where you build a mill, how you support its axle and which gears you use all affect the machines you can run.

## Install

Install the mod and its dependencies on both the client and the server.

| Component | Version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| NeoForge | 21.1.219 |
| [Create](https://modrinth.com/mod/create) | 6.0.10 |
| Streams Reflowing (includes Reflowing Core) | [3.0.0-pre218](https://modrinth.com/mod/streams-reflowing/version/qAtzf8W8) (minimum) or [3.0.0-pre339](https://modrinth.com/mod/streams-reflowing/version/hm5G9EGY) (recommended) |

Put `CreateSweatAndGears-1.21.1-NeoForge-0.2.0.jar` in the `mods` folder. Keep only one version of the add-on installed.

**Existing worlds** — Version 0.2.0 changes the mod ID from `createrealism` to `sweatandgears`. Back up your world and the old JAR. Migrate the save offline before opening it with 0.2.0 or start a new world. Loading an unconverted save can remove blocks and items.

## Getting started

The Hand Crank provides up to 64 SU at 8 RPM. Watch your stamina bar and take breaks to recover. Use a Mechanical Press to make iron sheets. A Windmill Bearing now needs six, three on each side of the original recipe.

## Build your first mill

1. Find a river and place the axle across the current. Build a solid foundation under the Water Drive.
2. Place a horizontal shaft next to the drive. Support it with a pile that reaches the riverbed, topped with a stripped log or stripped wood. Right-click the shaft with a Pillow Block Bearing.
3. Fit up to three wheels. You can run up to eight straight shafts between the first bearing and the first wheel.
4. Right-click the drive with an empty hand to toggle the preview. Use a Create wrench to assemble or disconnect it.

A fourth wheel in a row breaks the shaft. Add a new pile and bearing after each trio to extend the axle to eight sections, up to 24 wheels per drive. A Brass Speed Multiplier increases output RPM while the wheels keep turning at their normal speed.

## Windmills and gearing

A windmill needs a support connected to the ground, access to the sky and room for a full turn. A roof connected to a wall or column works. Check obstructions with Engineer’s Goggles. Capacity starts at 50% of the rated value at sea level and reaches 100% 64 blocks higher. Sail count sets the RPM.

Small wooden cogwheels, including encased ones, handle 128 RPM. Large wooden cogwheels and small Brass Cogwheels handle 256 RPM.

Hold **W** over supported items for Ponder tutorials in English or Russian.

## Troubleshooting

- `/cr debug wheel` inspects the wheel under the crosshair. Append `full` for a detailed report.
- `/cr locate waterfall [radius]` searches the Streams Reflowing plan. The default radius is 2048 blocks.
- Include your mod versions, block layout and reproduction steps in [bug reports](https://github.com/CHRONED/Create-Sweat-and-Gears/issues).

## Build from source

Use JDK 21. Run `./gradlew build` on Linux or macOS, or `.\gradlew.bat build` in Windows PowerShell. The JAR appears in `build/libs/`.

Development builds and test runs use Streams Reflowing pre339 (API 15) by default. To check compilation against pre218 (API 14), run `./gradlew -Pstreams_version=qAtzf8W8 compileJava`. Use the same flag with `runClient` to test the older version.

After changing recipes, registrations or Ponder text, run `./gradlew runData` and commit the updated files in `src/generated/resources/`. The JAR includes seven textures adapted by CHRONED for this add-on. Models load unchanged textures directly from the installed Create mod. No separate resource pack is needed.

## License and credits

Original code is available under MIT. Separate terms cover artwork and modpack redistribution. See the [Create: Sweat & Gears License](LICENSE.md) for the full terms and third-party credits.
