package com.createrealism.content.ponder;

import com.createrealism.AllBlocks;
import com.createrealism.content.kinetics.WaterDriveBlockEntity;
import com.createrealism.content.ponder.util.PonderScene;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static net.createmod.ponder.api.PonderPalette.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** The river template has a speedometer, drive and plain shaft at x=0, 1, 2.
 *  Everything beyond the bank is built on screen, on the same axis. */
final class WaterWheelScenes {
    private static final BlockPos GAUGE = new BlockPos(0, 4, 3);
    private static final BlockPos DRIVE = GAUGE.east();
    private static final BlockPos SEAT = DRIVE.east();
    private static final BlockPos FIRST = SEAT.east();
    private static final BlockPos JOINT = FIRST.east(3);
    private static final BlockState SHAFT = com.simibubi.create.AllBlocks.SHAFT.getDefaultState()
            .setValue(AXIS, Direction.Axis.X);
    private static final BlockState BEARING = AllBlocks.PILLOW_BLOCK_BEARING.getDefaultState()
            .setValue(HORIZONTAL_AXIS, Direction.Axis.X);
    private static final BlockState BRASS = AllBlocks.WHEEL_SPEED_MULTIPLIER.getDefaultState()
            .setValue(AXIS, Direction.Axis.X);

    private final CreateSceneBuilder scene;
    private final SceneBuildingUtil util;
    private boolean large;

    private WaterWheelScenes(SceneBuilder builder, SceneBuildingUtil util, boolean large) {
        this.scene = new CreateSceneBuilder(builder);
        this.util = util;
        this.large = large;
    }

    static void smallAssembly(SceneBuilder builder, SceneBuildingUtil util) {
        new WaterWheelScenes(builder, util, false).assembly();
    }

    static void largeAssembly(SceneBuilder builder, SceneBuildingUtil util) {
        new WaterWheelScenes(builder, util, true).assembly();
    }

    static void smallSections(SceneBuilder builder, SceneBuildingUtil util) {
        new WaterWheelScenes(builder, util, false).sections();
    }

    static void largeSections(SceneBuilder builder, SceneBuildingUtil util) {
        new WaterWheelScenes(builder, util, true).sections();
    }

    private void assembly() {
        scene.title("water_assembly", "Assembling a Water Wheel");
        Selection water = riverbed(5, large ? .71f : .81f);
        outline(DRIVE.below(2), DRIVE.below(), INPUT, 72);
        note(DRIVE.below(2), INPUT, "Build a solid foundation all the way down to the riverbed.");
        if (large) scene.world().setBlock(DRIVE, BRASS, false);
        show(DRIVE);
        scene.idle(18);
        scene.overlay().showControls(util.vector().topOf(DRIVE), Pointing.DOWN, 48).rightClick();
        outline(SEAT.below(2), SEAT, INPUT, 64);
        highlightWheels(FIRST, FIRST, INPUT, 64);
        note(DRIVE, WHITE, "Right-click the drive with an empty hand to toggle the building guide.");

        scene.addKeyframe();
        showPile();
        outline(SEAT.below(2), SEAT.below(), INPUT, 68);
        note(SEAT.below(), INPUT, "Build the pile down to the bed. Use stripped wood or a stripped log on top.");
        show(SEAT);
        scene.idle(18);
        fit(SEAT);
        note(SEAT, GREEN, "Fit the bearing onto a horizontal Shaft right next to the drive.");

        scene.addKeyframe();
        scene.world().showSection(water, Direction.UP);
        scene.idle(16);
        wheel(FIRST);
        scene.idle(18);
        current(FIRST);
        splash(FIRST, 72);
        note(FIRST, INPUT, "Set the axle across the current so the water pushes the lower paddles.");
        show(GAUGE);
        wrench();
        run(1, 0, large);
        note(DRIVE, GREEN, "Right-click the drive with a Wrench to assemble. Use it again to disconnect.");
        scene.rotateCameraY(-25);
        scene.effects().rotationSpeedIndicator(GAUGE);
        note(GAUGE, OUTPUT, "Take power from the opposite face. An unassembled wheel cannot generate power.");
        scene.markAsFinished();
    }

    private void sections() {
        scene.title("wheel_sections", "Supporting More Water Wheels");
        fillRiver(11, .55f);
        if (large) scene.world().setBlock(DRIVE, BRASS, false);
        showBank();
        wheel(FIRST);
        scene.idle(18);
        run(1, 0, large);
        scene.idle(15);
        wheel(FIRST.east());
        scene.idle(12);
        wheel(FIRST.east(2));
        scene.idle(16);
        run(3, 0, large);
        highlightWheels(FIRST, FIRST.east(2), GREEN, 75);
        note(FIRST.east(), GREEN, "Three wheels in a row fill one section. They add capacity at the same speed.");

        scene.addKeyframe();
        scene.rotateCameraY(12);
        wheel(JOINT);
        scene.idle(15);
        highlightWheels(JOINT, JOINT, RED, 63);
        scene.overlay().showText(62).text("A fourth wheel in a row overloads the shaft!")
                .colored(RED).pointAt(JOINT.getCenter());
        scene.idle(24);
        stop(JOINT);
        scene.world().destroyBlock(SEAT);
        PonderScene.playSound(scene, SoundEvents.ITEM_BREAK, .7f, .7f);
        var housing = scene.world().createItemEntity(SEAT.getCenter(), new Vec3(0, .13, -.05),
                AllBlocks.PILLOW_BLOCK_BEARING.asStack());
        outline(SEAT, SEAT, RED, 105);
        scene.idle(43);
        note(SEAT, RED, "The shaft breaks inside the bearing. Only the housing can be recovered.");
        scene.world().modifyEntity(housing, Entity::discard);

        scene.addKeyframe();
        scene.world().hideSection(util.select().position(JOINT), Direction.UP);
        scene.idle(18);
        scene.world().setBlock(JOINT, Blocks.AIR.defaultBlockState(), false);
        scene.world().setBlock(SEAT, SHAFT, false);
        scene.idle(15);
        fit(SEAT);
        note(SEAT, WHITE, "Remove the fourth wheel, replace the broken shaft and refit the bearing.");

        scene.addKeyframe();
        // Cut away the water in front of the second pile while it is being built.
        var cutaway = util.select().fromTo(JOINT.below(2).north(3), JOINT.below().north());
        scene.world().hideSection(cutaway, Direction.DOWN);
        scene.idle(16);
        for (int depth = 2; depth >= 1; depth--) {
            scene.world().setBlock(JOINT.below(depth), Blocks.STRIPPED_OAK_LOG.defaultBlockState(), false);
            scene.idle(10);
        }
        outline(JOINT.below(2), JOINT.below(), INPUT, 75);
        note(JOINT.below(), INPUT, "Build another pile in the gap after the third wheel. It must reach the bed.");
        scene.world().setBlock(JOINT, SHAFT, false);
        show(JOINT);
        scene.idle(17);
        fit(JOINT);
        scene.world().showSection(cutaway, Direction.UP);
        note(JOINT, GREEN, "Mount another shaft and bearing here to start the next section.");

        scene.addKeyframe();
        scene.rotateCameraY(6);
        for (int i = 1; i <= 3; i++) {
            wheel(JOINT.east(i));
            scene.idle(12);
        }
        wrench();
        run(6, 0, large);
        highlightWheels(JOINT.east(), JOINT.east(3), GREEN, 76);
        note(JOINT.east(2), GREEN, "Fit three more wheels and reassemble. Both sections now power the same drive.");
        outline(SEAT.below(2), SEAT, INPUT, 80);
        outline(JOINT.below(2), JOINT, INPUT, 80);
        note(JOINT, WHITE, "Repeat after each full section, up to 8 sections or 24 wheels per drive.");
        scene.markAsFinished();
    }

    static void shore(SceneBuilder builder, SceneBuildingUtil util) {
        new WaterWheelScenes(builder, util, true).shore();
    }

    private void shore() {
        scene.title("wheel_shore", "Driving Machines from the Riverbank");
        fillRiver(9, .60f);
        showBank();
        note(SEAT, INPUT, "Keep the first bearing against the drive, even on a wide river.");
        scene.addKeyframe();
        for (int i = 0; i < 4; i++) {
            scene.world().setBlock(FIRST.east(i), SHAFT, false);
            show(FIRST.east(i));
            scene.idle(8);
        }
        outline(FIRST, FIRST.east(3), INPUT, 78);
        note(FIRST.east(2), INPUT, "Use up to 8 straight Shafts between this bearing and the first wheel.");
        BlockPos hub = FIRST.east(4);
        wheel(hub);
        scene.idle(18);
        wrench();
        run(1, 4, false);
        scene.effects().rotationSpeedIndicator(GAUGE);
        note(DRIVE, GREEN, "A Water Drive keeps the wheel speed. Here, 4 RPM in gives 4 RPM out.");

        scene.addKeyframe();
        wrench();
        stop(hub);
        scene.world().hideSection(util.select().position(DRIVE), Direction.UP);
        scene.idle(18);
        scene.world().setBlock(DRIVE, BRASS, false);
        show(DRIVE);
        scene.idle(18);
        note(DRIVE, OUTPUT, "Disconnect the drive and replace it with a Brass Speed Multiplier.");
        wrench();
        run(1, 4, true);
        scene.effects().rotationSpeedIndicator(GAUGE);
        note(GAUGE, OUTPUT, "The multiplier targets the speed limit. By default, 4 RPM becomes 256 RPM.");
        scene.rotateCameraY(-16);
        scene.effects().rotationSpeedIndicator(hub);
        note(hub, INPUT, "Only the output speeds up. The wheel still turns at 4 RPM.");
        scene.markAsFinished();
    }

    static void flow(SceneBuilder builder, SceneBuildingUtil util) {
        new WaterWheelScenes(builder, util, false).flow();
    }

    private void flow() {
        scene.title("wheel_flow", "Choosing a Water Wheel");
        var channel = riverbed(7, .66f);
        var shallows = util.select().fromTo(3, 2, 0, 6, 2, 6);
        scene.world().setBlocks(shallows, Blocks.GRAVEL.defaultBlockState(), false);
        scene.world().showSection(channel, Direction.UP);
        showBank();
        wheel(FIRST);
        scene.idle(16);
        wrench();
        note(FIRST, WHITE, "Look for a flowing river. Still water cannot drive the paddles.");
        scene.addKeyframe();
        current(FIRST);
        run(1, 0, false);
        scene.effects().rotationSpeedIndicator(GAUGE);
        note(FIRST, INPUT, "A small wheel can work in one block of water. Its base speed is 8 RPM.");

        scene.addKeyframe();
        wrench();
        stop(FIRST);
        scene.world().hideSection(util.select().position(FIRST), Direction.UP);
        scene.idle(18);
        scene.world().restoreBlocks(shallows);
        outline(FIRST.below(2), FIRST.below(), INPUT, 70);
        note(FIRST.below(), INPUT, "A large wheel needs at least two blocks of water depth.");
        large = true;
        wheel(FIRST);
        scene.idle(18);
        wrench();
        run(1, 0, false);
        scene.effects().rotationSpeedIndicator(GAUGE);
        note(FIRST, GREEN, "At full flow, the large wheel supplies more capacity at just 4 RPM.");

        scene.addKeyframe();
        scene.rotateCameraY(-32);
        ItemStack planks = new ItemStack(Blocks.BIRCH_PLANKS);
        PonderScene.showClickWithItemAt(scene, util, FIRST, planks, Pointing.DOWN, 44);
        scene.idle(22);
        scene.world().modifyBlockEntity(FIRST, WaterWheelBlockEntity.class, wheel -> wheel.applyMaterialIfValid(planks));
        note(FIRST, WHITE, "Right-click either wheel with planks to change its wood.");
        scene.markAsFinished();
    }

    static void bearing(SceneBuilder builder, SceneBuildingUtil util) {
        new WaterWheelScenes(builder, util, false).bearing();
    }

    private void bearing() {
        scene.title("wheel_bearing", "Fitting and Removing a Pillow Block Bearing");
        riverbed(5, .91f);
        show(DRIVE);
        showPile();
        show(SEAT);
        scene.idle(18);
        note(SEAT, WHITE, "Place a plain horizontal Shaft directly above the stripped log.");
        scene.addKeyframe();
        fit(SEAT);
        note(SEAT, GREEN, "Right-click the shaft with the bearing. They share one block.");
        scene.rotateCameraY(54);
        scene.idle(28);
        scene.addKeyframe();
        PonderScene.showClickWithItemAt(scene, util, SEAT, AllItems.WRENCH.asStack(), Pointing.DOWN, 50)
                .whileSneaking();
        scene.idle(18);
        scene.world().setBlock(SEAT, SHAFT, false);
        scene.effects().indicateSuccess(SEAT);
        note(SEAT, INPUT, "Sneak and right-click with a Wrench to recover the bearing and leave the shaft in place.");
        scene.markAsFinished();
    }

    private void fillRiver(int width, float scale) {
        Selection water = riverbed(width, scale);
        scene.world().showSection(water, Direction.UP);
    }

    // Crop the same river to the length of the lesson. The returned selection can
    // be revealed later to keep the submerged parts of the posts visible.
    private Selection riverbed(int width, float scale) {
        int inset = (7 - width) / 2;
        scene.configureBasePlate(0, inset, width);
        scene.scaleSceneView(scale);
        scene.setSceneOffsetY(-2.78f);
        scene.removeShadow();
        PonderScene.tiltCamera(scene, 14);
        scene.rotateCameraY(14);
        int edge = Math.max(0, inset);
        scene.world().showSection(util.select().fromTo(0, 1, edge, width - 1, 1, 6 - edge), Direction.UP);
        scene.idle(6);
        var bank = util.select().fromTo(0, 2, 3, 1, 3, 6 - edge);
        scene.world().showSection(bank.copy().add(util.select().fromTo(0, 4, 5, 1, 4, 5)), Direction.DOWN);
        scene.idle(22);
        return util.select().fromTo(0, 2, edge, width - 1, 3, 6 - edge).substract(bank).substract(pile());
    }

    private Selection pile() {
        return util.select().fromTo(SEAT.below(2), SEAT.below());
    }

    private void showPile() {
        scene.world().showSection(pile(), Direction.DOWN);
        scene.idle(16);
    }

    private void showBank() {
        scene.world().setBlock(SEAT, BEARING, false);
        scene.world().showSection(pile().add(util.select().fromTo(GAUGE, SEAT)), Direction.DOWN);
        scene.idle(16);
    }

    private void show(BlockPos pos) {
        scene.world().showSection(util.select().position(pos), Direction.DOWN);
    }

    private void fit(BlockPos pos) {
        PonderScene.showClickWithItemAt(scene, util, pos, AllBlocks.PILLOW_BLOCK_BEARING.asStack(), Pointing.DOWN, 44);
        scene.idle(16);
        scene.world().setBlock(pos, BEARING, false);
        PonderScene.playSound(scene, SoundEvents.METAL_PLACE, .45f, .9f);
        scene.effects().indicateSuccess(pos);
    }

    private void wheel(BlockPos hub) {
        BlockState state = large
                ? com.simibubi.create.AllBlocks.LARGE_WATER_WHEEL.getDefaultState().setValue(AXIS, Direction.Axis.X)
                : com.simibubi.create.AllBlocks.WATER_WHEEL.getDefaultState().setValue(FACING, Direction.EAST);
        scene.world().setBlock(hub, state, false);
        show(hub);
    }

    private void wrench() {
        PonderScene.showClickWithItemAt(scene, util, DRIVE, AllItems.WRENCH.asStack(), Pointing.DOWN, 44);
        scene.idle(18);
    }

    private void splash(BlockPos hub, int ticks) {
        scene.effects().emitParticles(hub.getCenter().add(0, -.55, large ? -1.7 : -.9),
                scene.effects().simpleParticleEmitter(ParticleTypes.SPLASH, new Vec3(0, .08, -.08)), .4f, ticks);
    }

    private void current(BlockPos hub) {
        Vec3 end = hub.getCenter().add(1, -.53, -2);
        scene.overlay().showBigLine(INPUT, end.add(0, 0, 4), end, 70);
        for (double offset : new double[]{-.35, .35})
            scene.overlay().showBigLine(INPUT, end.add(offset, 0, .55), end, 70);
    }

    private void highlightWheels(BlockPos first, BlockPos last, PonderPalette color, int ticks) {
        // The hub alone lies inside the model, so outline the full sweep of the paddles.
        int radius = large ? 2 : 1;
        var box = new AABB(first).minmax(new AABB(last)).inflate(0, radius, radius);
        scene.overlay().chaseBoundingBoxOutline(color, new Object(), box, ticks);
    }

    private void stop(BlockPos last) {
        scene.world().setKineticSpeed(util.select().fromTo(GAUGE, last), 0);
        scene.world().modifyBlockEntityNBT(util.select().position(DRIVE), WaterDriveBlockEntity.class, tag -> {
            tag.remove("Source");
            tag.remove("WheelSide");
            tag.putInt("WheelCount", 0);
            tag.putFloat("WheelRatio", 0);
        });
    }

    // Ponder does not propagate kinetic networks. Mirror the drive's normal client
    // data so the shafts, multiplier gear and speedometer all animate together.
    private void run(int wheels, int shafts, boolean brass) {
        float speed = large ? 4 : 8;
        float output = brass ? 256 : speed;
        BlockPos last = FIRST.east(shafts + wheels - 1 + (wheels - 1) / 3);
        scene.world().setKineticSpeed(util.select().fromTo(DRIVE, last), speed);
        scene.world().modifyBlockEntityNBT(util.select().position(DRIVE), WaterDriveBlockEntity.class, tag -> {
            tag.put("Source", NbtUtils.writeBlockPos(SEAT));
            tag.putString("WheelSide", "east");
            tag.putInt("WheelShafts", shafts);
            tag.putInt("WheelCount", wheels);
            tag.putFloat("WheelRatio", output / speed);
        });
        scene.world().setKineticSpeed(util.select().position(GAUGE), output);
        scene.effects().indicateSuccess(DRIVE);
        splash(last, 75);
    }

    private void outline(BlockPos from, BlockPos to, PonderPalette color, int ticks) {
        scene.overlay().showOutline(color, new Object(), util.select().fromTo(from, to), ticks);
    }

    private void note(BlockPos target, PonderPalette color, String text) {
        scene.overlay().showText(76).text(text).pointAt(target.getCenter()).colored(color);
        scene.idle(82);
    }
}
