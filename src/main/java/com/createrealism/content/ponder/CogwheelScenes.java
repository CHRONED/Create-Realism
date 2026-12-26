package com.createrealism.content.ponder;

import com.createrealism.content.kinetics.CogwheelSpeedLimit;
import com.createrealism.content.ponder.util.PonderScene;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import static com.createrealism.AllBlocks.BRASS_COGWHEEL;
import static net.createmod.ponder.api.PonderPalette.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;

final class CogwheelScenes {
    private CogwheelScenes() {}

    static void brass(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        scene.title("brass_cogwheel", "Brass Cogwheels");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(.85f);
        scene.setSceneOffsetY(-.65f);
        scene.rotateCameraY(20);
        scene.showBasePlate();
        scene.idle(8);

        BlockPos depot = util.grid().at(2, 1, 3);
        BlockPos hand = depot.above(2);
        Selection press = util.select().fromTo(depot, hand.east());
        scene.world().showSection(util.select().position(depot), Direction.DOWN);
        scene.idle(16);
        scene.world().createItemOnBeltLike(depot, Direction.UP, AllBlocks.COGWHEEL.asStack());
        scene.overlay().showControls(util.vector().topOf(depot).add(0, .35, 0), Pointing.DOWN, 56)
                .withItem(AllItems.BRASS_INGOT.asStack());
        explain(scene, depot, WHITE, "Craft one small wooden cogwheel with one brass ingot.");

        scene.addKeyframe();
        scene.world().showSection(press.copy().substract(util.select().position(depot)), Direction.DOWN);
        scene.world().setKineticSpeed(press, -32);
        scene.idle(18);
        heldItem(scene, util, hand, AllItems.BRASS_INGOT.asStack());
        scene.overlay().showText(86).pointAt(hand.getCenter()).colored(INPUT)
                .text("For automatic production, give the ingot to a Deployer above the cogwheel.");
        scene.idle(26);
        scene.world().moveDeployer(hand, 1, 16);
        scene.idle(17);
        scene.world().removeItemsFromBelt(depot);
        scene.world().createItemOnBeltLike(depot, Direction.UP, BRASS_COGWHEEL.asStack());
        heldItem(scene, util, hand, ItemStack.EMPTY);
        scene.world().moveDeployer(hand, -1, 16);
        PonderScene.playSound(scene, SoundEvents.METAL_PLACE, .45f, 1.15f);
        scene.effects().indicateSuccess(depot.above());
        scene.idle(48);
        scene.overlay().showControls(util.vector().topOf(depot), Pointing.DOWN, 32).withItem(BRASS_COGWHEEL.asStack());
        scene.idle(35);
        scene.world().hideSection(press, Direction.UP);
        scene.idle(18);

        scene.addKeyframe();
        BlockPos middle = util.grid().at(2, 2, 1);
        BlockPos input = middle.east();
        BlockPos output = middle.west();
        scene.rotateCameraY(32);
        PonderScene.tiltCamera(scene, -13);
        scene.world().showSection(util.select().fromTo(output.below(), input.below()), Direction.UP);
        scene.idle(12);
        scene.world().showSection(util.select().position(input).add(util.select().position(output)), Direction.DOWN);
        motor(scene, util, input, 32);
        scene.idle(18);
        scene.world().showSection(util.select().position(middle), Direction.DOWN);
        scene.idle(14);
        drive(scene, util, middle, -32);
        drive(scene, util, output, 32);
        scene.effects().rotationDirectionIndicator(middle);
        explain(scene, middle, OUTPUT, "The brass cog links the wooden cogs and spins in the opposite direction.");
        scene.addKeyframe();
        scene.effects().rotationSpeedIndicator(output.below());
        explain(scene, output.below(), GREEN, "All three turn at 32 RPM. Brass raises the speed limit without changing the ratio.");
        scene.markAsFinished();
    }

    static void limits(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        scene.title("cogwheel_limits", "Cogwheel Speed Limits");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(.88f);
        scene.setSceneOffsetY(-.6f);
        scene.rotateCameraY(35);
        scene.showBasePlate();
        scene.idle(8);

        BlockPos large = util.grid().at(2, 2, 2);
        BlockPos wood = large.north().east();
        BlockPos brass = large.north().west();
        int woodLimit = CogwheelSpeedLimit.forBlock(AllBlocks.COGWHEEL.get());
        int brassLimit = CogwheelSpeedLimit.forBlock(BRASS_COGWHEEL.get());
        int largeLimit = CogwheelSpeedLimit.forBlock(AllBlocks.LARGE_COGWHEEL.get());

        scene.world().showSection(util.select().fromTo(large.below(), large), Direction.DOWN);
        motor(scene, util, large, largeLimit);
        scene.idle(18);
        scene.effects().rotationSpeedIndicator(large);
        explain(scene, large, INPUT, "A large wooden cogwheel can handle %s RPM.", largeLimit);

        // Both outputs mesh diagonally with the same large cog, so the input
        // is half the speed of either small cog. Each gauge is directly below it.
        scene.addKeyframe();
        motor(scene, util, large, woodLimit / 2);
        PonderScene.tiltCamera(scene, -17);
        scene.world().showSection(util.select().position(wood.below()).add(util.select().position(brass.below())), Direction.UP);
        scene.idle(15);
        scene.world().showSection(util.select().position(wood).add(util.select().position(brass)), Direction.DOWN);
        drive(scene, util, wood, -woodLimit);
        drive(scene, util, brass, -woodLimit);
        scene.idle(18);
        explain(scene, large, INPUT, "At %1$s RPM on the large cog, both small cogs turn at %2$s RPM.", woodLimit / 2, woodLimit);
        scene.overlay().showOutline(GREEN, wood, util.select().position(wood), 75);
        explain(scene, wood, GREEN, "The small wooden cogwheel is at its limit of %s RPM.", woodLimit);

        scene.addKeyframe();
        PonderScene.tiltCamera(scene, 18);
        scene.overlay().showText(70).pointAt(large.getCenter()).colored(OUTPUT)
                .text("Raise the input to %1$s RPM. Both outputs now need to handle %2$s RPM.", brassLimit / 2, brassLimit);
        scene.idle(45);
        motor(scene, util, large, brassLimit / 2);
        drive(scene, util, brass, -brassLimit);
        scene.world().destroyBlock(wood);
        scene.world().setKineticSpeed(util.select().position(wood.below()), 0);
        PonderScene.playSound(scene, SoundEvents.ITEM_BREAK, .65f, .85f);
        scene.overlay().showOutline(RED, wood, util.select().position(wood), 96);
        scene.idle(30);
        explain(scene, wood, RED, "Above %s RPM the wooden cog breaks and its output stops.", woodLimit);
        scene.overlay().showOutline(GREEN, brass, util.select().position(brass), 75);
        scene.effects().rotationSpeedIndicator(brass);
        explain(scene, brass, GREEN, "The brass cogwheel keeps transmitting %s RPM.", brassLimit);

        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(wood.below()), Pointing.DOWN, 45)
                .rightClick().withItem(BRASS_COGWHEEL.asStack());
        scene.idle(22);
        scene.world().setBlock(wood, BRASS_COGWHEEL.getDefaultState().setValue(AXIS, Direction.Axis.Y), false);
        drive(scene, util, wood, -brassLimit);
        scene.effects().indicateSuccess(wood);
        scene.rotateCameraY(-24);
        explain(scene, wood, OUTPUT, "Replace the broken gear with a brass one. Both outputs now deliver %s RPM.", brassLimit);
        scene.markAsFinished();
    }

    private static void heldItem(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos hand, ItemStack item) {
        scene.world().modifyBlockEntityNBT(util.select().position(hand), DeployerBlockEntity.class,
                tag -> tag.put("HeldItem", item.saveOptional(scene.world().getHolderLookupProvider())));
    }

    private static void motor(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos gear, int rpm) {
        scene.world().modifyBlockEntity(gear.below(), CreativeMotorBlockEntity.class, motor -> motor.generatedSpeed.value = rpm);
        drive(scene, util, gear, rpm);
    }

    private static void drive(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos gear, int rpm) {
        scene.world().setKineticSpeed(util.select().fromTo(gear.below(), gear), rpm);
    }

    private static void explain(CreateSceneBuilder scene, BlockPos target, PonderPalette color, String text, Object... args) {
        scene.overlay().showText(76).text(text, args).pointAt(target.getCenter()).colored(color);
        scene.idle(82);
    }
}
