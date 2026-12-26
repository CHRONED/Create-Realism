package com.createrealism.content.ponder;

import com.createrealism.content.ponder.util.PonderScene;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static net.createmod.ponder.api.PonderPalette.*;

final class WindmillScenes {
    private static final BlockPos HUB = new BlockPos(5, 5, 5);
    private static final BlockPos BEARING = HUB.south();
    private static final BlockPos OBSTACLE = HUB.east(2).above(2);
    private static final int RPM = 2; // 16 sails at Create's default 8 sails per RPM
    private final CreateSceneBuilder scene;
    private final SceneBuildingUtil util;
    private final Selection posts;
    private final Selection roof;
    private final Selection output;
    private ElementLink<WorldSectionElement> head;
    private ElementLink<WorldSectionElement> blades;

    private WindmillScenes(SceneBuilder builder, SceneBuildingUtil util) {
        this.scene = new CreateSceneBuilder(builder);
        this.util = util;
        posts = util.select().fromTo(2, 1, 6, 8, 3, 8);
        roof = util.select().fromTo(1, 4, 6, 9, 4, 8);
        output = util.select().fromTo(BEARING, BEARING.south(2));
    }

    static void site(SceneBuilder builder, SceneBuildingUtil util) {
        new WindmillScenes(builder, util).site();
    }

    static void clearance(SceneBuilder builder, SceneBuildingUtil util) {
        new WindmillScenes(builder, util).clearance();
    }

    private void start(int yaw, int tilt, float offset) {
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.42f);
        scene.setSceneOffsetY(offset);
        PonderScene.tiltCamera(scene, tilt);
        scene.rotateCameraY(yaw);
        scene.showBasePlate();
        scene.idle(8);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 10, 1, 10).substract(posts), Direction.UP);
    }

    private void buildRotor() {
        head = scene.world().showIndependentSection(output, Direction.DOWN);
        scene.idle(12);
        Selection rotor = util.select().fromTo(2, 2, 5, 8, 8, 5).substract(util.select().position(OBSTACLE));
        blades = scene.world().showIndependentSection(rotor, Direction.SOUTH);
        scene.world().configureCenterOfRotation(blades, HUB.getCenter());
        scene.idle(18);
    }

    private void spin(int ticks) {
        float angle = KineticBlockEntity.convertToAngular(RPM) * ticks;
        scene.world().setKineticSpeed(output, RPM);
        scene.world().rotateBearing(BEARING, angle, ticks);
        scene.world().rotateSection(blades, 0, 0, angle, ticks);
    }

    private void note(BlockPos at, PonderPalette color, String text, Object... args) {
        scene.overlay().showText(84).pointAt(at.getCenter()).colored(color).text(text, args);
        scene.idle(90);
    }

    private void site() {
        scene.title("windmill_site", "Windmill Supports and Height");
        start(-78, 23, -4.15f);
        buildRotor();
        scene.overlay().showOutline(RED, BEARING, util.select().position(BEARING.below()), 84);
        note(BEARING.below(), RED, "Place a solid block directly under the Windmill Bearing.");

        scene.world().showSection(roof, Direction.UP);
        scene.idle(16);
        scene.overlay().showOutline(RED, roof, roof, 84);
        note(BEARING.below(), RED, "A floating roof cannot support a windmill. Connect it to the ground.");

        scene.addKeyframe();
        scene.world().showSection(posts, Direction.UP);
        scene.idle(16);
        spin(440);
        scene.effects().indicateSuccess(BEARING);
        scene.overlay().showOutline(GREEN, posts, util.select().fromTo(2, 1, 8, 2, 3, 8), 84);
        note(new BlockPos(2, 4, 8), GREEN, "A wall or column is enough. The room below can stay open.");
        scene.rotateCameraY(93);
        scene.idle(36);

        scene.addKeyframe();
        note(HUB, INPUT, "At sea level the windmill supplies %s of its rated stress capacity.", "50%");
        Vec3 rise = new Vec3(0, 2, 0);
        scene.world().moveSection(head, rise, 20);
        scene.world().moveSection(blades, rise, 20);
        var mast = scene.world().showIndependentSection(util.select().fromTo(5, 6, 6, 5, 7, 6), Direction.UP);
        scene.world().moveSection(mast, new Vec3(0, -1, 0), 0);
        scene.idle(24);
        note(BEARING.above(2), GREEN, "Raise the bearing to catch stronger winds. At 64 blocks above sea level it reaches full capacity.");
        note(HUB.above(2), OUTPUT, "Going higher adds no more SU. With the same sails the speed stays at %s RPM.", RPM);
        scene.markAsFinished();
    }

    private void clearance() {
        scene.title("windmill_clearance", "Wind Access and Blade Clearance");
        start(-8, 30, -5.35f);
        scene.world().showSection(posts, Direction.UP);
        scene.idle(8);
        scene.world().showSection(roof, Direction.DOWN);
        scene.idle(8);
        buildRotor();
        Selection beam = util.select().fromTo(0, 10, 5, 10, 10, 5);
        Selection ceiling = util.select().fromTo(1, 10, 0, 9, 10, 10).substract(beam);
        spin(150);
        scene.idle(26);
        scene.world().showSection(beam, Direction.DOWN);
        scene.idle(18);
        for (int y = 4; y <= 6; y++) {
            Vec3 end = new BlockPos(6, y, 4).getCenter();
            scene.overlay().showLine(INPUT, end.add(0, 0, -4), end, 80);
            scene.overlay().showLine(INPUT, end.add(0, .25, -.5), end, 80);
            scene.overlay().showLine(INPUT, end.add(0, -.25, -.5), end, 80);
        }
        note(HUB.north(2), INPUT, "A beam above the sails is fine if wind can reach them from the side.");

        scene.addKeyframe();
        scene.world().showSection(ceiling, Direction.DOWN);
        scene.idle(16);
        scene.world().setKineticSpeed(output, 0);
        scene.overlay().showOutline(RED, ceiling, ceiling, 84);
        note(HUB.above(5), RED, "A low, wide ceiling cuts off the wind. The sails also stop inside a cave.");
        scene.world().hideSection(ceiling, Direction.UP);
        scene.idle(18);
        spin(150);
        scene.effects().indicateSuccess(HUB);
        note(HUB, GREEN, "Open a clear path to the sky above or beside the sails. The windmill restarts on its own.");
        scene.world().hideSection(beam, Direction.UP);
        scene.rotateCameraY(43);
        scene.idle(60);

        scene.addKeyframe();
        BlockPos obstacle = OBSTACLE;
        scene.world().setBlock(obstacle, Blocks.STONE_BRICKS.defaultBlockState(), false);
        scene.world().showSection(util.select().position(obstacle), Direction.DOWN);
        scene.world().setKineticSpeed(output, 0);
        scene.overlay().showOutline(RED, obstacle, util.select().position(obstacle), 90);
        note(obstacle, RED, "Leave room for a full turn. Even a block between the blades can stop the windmill.");
        scene.rotateCameraY(-64);
        scene.idle(22);
        scene.overlay().showControls(util.vector().topOf(BEARING), Pointing.DOWN, 76)
                .withItem(AllItems.GOGGLES.asStack());
        scene.overlay().showOutline(RED, obstacle, util.select().position(obstacle), 84);
        note(BEARING, OUTPUT, "Look at the bearing with Engineer's Goggles to locate the obstruction.");
        scene.world().destroyBlock(obstacle);
        scene.idle(8);
        spin(110);
        scene.rotateCameraY(38);
        scene.effects().indicateSuccess(HUB);
        note(HUB, GREEN, "Remove the obstruction to restore rotation and stress capacity.");
        scene.markAsFinished();
    }
}
