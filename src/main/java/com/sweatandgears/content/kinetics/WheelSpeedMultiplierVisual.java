package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGearsClient;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.foundation.render.AllInstanceTypes;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.core.Direction;

import java.util.function.Consumer;

public class WheelSpeedMultiplierVisual extends KineticBlockEntityVisual<WheelSpeedMultiplierBlockEntity> {
    private final Direction positive;
    private final RotatingInstance front;
    private final RotatingInstance back;
    private final RotatingInstance cog;

    public WheelSpeedMultiplierVisual(VisualizationContext context, WheelSpeedMultiplierBlockEntity be, float partialTick) {
        super(context, be, partialTick);
        positive = Direction.get(Direction.AxisDirection.POSITIVE, rotationAxis());
        front = create(SweatAndGearsClient.MULTIPLIER_SHAFT_HALF, positive);
        back = create(SweatAndGearsClient.MULTIPLIER_SHAFT_HALF, positive.getOpposite());
        cog = create(SweatAndGearsClient.MULTIPLIER_COG, positive);
        update(partialTick);
    }

    private RotatingInstance create(PartialModel model, Direction facing) {
        return instancerProvider().instancer(AllInstanceTypes.ROTATING, Models.partial(model))
                .createInstance()
                .setPosition(getVisualPosition())
                .rotateToFace(Direction.SOUTH, facing);
    }

    @Override
    public void update(float partialTick) {
        float speed = blockEntity.getSpeed();
        front.setup(blockEntity, speed * blockEntity.getRotationSpeedModifier(positive)).setChanged();
        back.setup(blockEntity, speed * blockEntity.getRotationSpeedModifier(positive.getOpposite())).setChanged();
        cog.setup(blockEntity, blockEntity.getOutputSpeed()).setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(front, back, cog);
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(front);
        consumer.accept(back);
        consumer.accept(cog);
    }

    @Override
    protected void _delete() {
        front.delete();
        back.delete();
        cog.delete();
    }
}
