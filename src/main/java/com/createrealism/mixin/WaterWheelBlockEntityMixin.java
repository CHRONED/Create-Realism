package com.createrealism.mixin;

import com.createrealism.content.kinetics.WaterfallBonus;
import com.createrealism.content.kinetics.WheelAssembly;
import com.createrealism.content.kinetics.WheelFlow;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

// LargeWaterWheelBlockEntity inherits the flow calculation and changes getSize().
@Mixin(value = WaterWheelBlockEntity.class, remap = false)
public abstract class WaterWheelBlockEntityMixin extends GeneratingKineticBlockEntity {
    @Shadow public int flowScore;
    @Shadow protected abstract Axis getAxis();
    @Shadow protected abstract int getSize();
    @Shadow protected abstract Set<BlockPos> getOffsetsToCheck();
    @Shadow public abstract void setFlowScoreAndUpdate(int score);

    @Unique private float createrealism$riverFactor;
    @Unique private int createrealism$waterfallHeight;

    protected WaterWheelBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "determineAndApplyFlowScore", at = @At("HEAD"), cancellable = true)
    private void createrealism$measureRiver(CallbackInfo ci) {
        if (isVirtual()) return; // Keep Create's Ponder scenes working.
        ci.cancel();
        if (!(level instanceof ServerLevel server)) return;

        Axis axis = getAxis();
        if (!WheelAssembly.isAssembled(server, worldPosition, axis)) {
            createrealism$applyFlow(0, 0, 0);
            return;
        }
        var drive = WheelFlow.measure(server, worldPosition, axis, getSize(), getOffsetsToCheck());
        // No generation until river data is ready. Create retries on its normal lazy tick.
        int direction = drive.ready() ? drive.direction() : 0;
        createrealism$applyFlow(direction, direction == 0 ? 0 : drive.multiplier(),
                direction == 0 ? 0 : drive.waterfallHeight());
    }

    @Unique
    private void createrealism$applyFlow(int direction, float factor, int height) {
        boolean changed = createrealism$riverFactor != factor || createrealism$waterfallHeight != height;
        createrealism$riverFactor = factor;
        createrealism$waterfallHeight = height;

        if (direction != 0) award(AllAdvancements.WATER_WHEEL);
        if (flowScore != direction) {
            setFlowScoreAndUpdate(direction);
        } else if (changed) {
            updateGeneratedRotation();
            setChanged();
        }
    }

    @Inject(method = "getGeneratedSpeed", at = @At("RETURN"), cancellable = true)
    private void createrealism$waterfallSpeed(CallbackInfoReturnable<Float> cir) {
        float speed = cir.getReturnValueF();
        if (speed == 0 || isVirtual()) return;
        // A saved flow score can outlive a removed drive until the next water sample.
        if (level instanceof ServerLevel server && !WheelAssembly.isAssembled(server, worldPosition, getAxis())) {
            cir.setReturnValue(0f);
            return;
        }
        if (createrealism$waterfallHeight > 0)
            cir.setReturnValue(speed * WaterfallBonus.forHeight(createrealism$waterfallHeight).rpm);
    }

    @Override
    public float calculateAddedStressCapacity() {
        float base = super.calculateAddedStressCapacity();
        lastCapacityProvided = isVirtual() ? base : base * createrealism$riverFactor
                * WaterfallBonus.forHeight(createrealism$waterfallHeight).perRpm();
        return lastCapacityProvided;
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void createrealism$writeFactor(CompoundTag tag, HolderLookup.Provider registries,
                                        boolean clientPacket, CallbackInfo ci) {
        tag.putFloat("createrealism:river_factor", createrealism$riverFactor);
        tag.putInt("createrealism:waterfall_height", createrealism$waterfallHeight);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void createrealism$readFactor(CompoundTag tag, HolderLookup.Provider registries,
                                       boolean clientPacket, CallbackInfo ci) {
        createrealism$riverFactor = tag.getFloat("createrealism:river_factor");
        createrealism$waterfallHeight = tag.getInt("createrealism:waterfall_height");
    }
}
