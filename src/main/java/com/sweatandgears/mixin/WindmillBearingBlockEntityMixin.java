package com.sweatandgears.mixin;

import com.sweatandgears.content.kinetics.WindmillRotor;
import com.sweatandgears.content.kinetics.WindmillRotor.Check;
import com.sweatandgears.content.kinetics.WindmillRotor.Status;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = WindmillBearingBlockEntity.class, remap = false)
public abstract class WindmillBearingBlockEntityMixin extends MechanicalBearingBlockEntity {
    @Unique private WindmillRotor sweatandgears$rotor;
    @Unique private Check sweatandgears$wind = Check.CLEAR;

    protected WindmillBearingBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // Create calls this after removing the assembled blocks and before driving the shaft.
    @Inject(method = "updateGeneratedRotation", at = @At("HEAD"))
    private void sweatandgears$onAssembly(CallbackInfo ci) {
        if (!running) {
            sweatandgears$rotor = null;
            sweatandgears$wind = Check.CLEAR;
        } else if (sweatandgears$rotor == null) {
            sweatandgears$sampleWind();
        }
    }

    @Override
    public void lazyTick() {
        if (running && sweatandgears$sampleWind()) updateGeneratedRotation();
        super.lazyTick();
    }

    @Unique
    private boolean sweatandgears$sampleWind() {
        // On chunk load, Create restores the saved source before it attaches the rotor.
        if (isVirtual() || !(level instanceof ServerLevel server) || movedContraption == null
                || !(movedContraption.getContraption() instanceof BearingContraption rotor)) return false;
        boolean attached = sweatandgears$rotor == null || !sweatandgears$rotor.matches(rotor);
        if (attached) sweatandgears$rotor = new WindmillRotor(rotor, worldPosition);
        Check next = sweatandgears$rotor.inspect(server);
        Check previous = sweatandgears$wind;
        sweatandgears$wind = next;
        if (!next.equals(previous)) setChanged();
        // Changes between stop reasons only need the bearing's usual data packet.
        return attached || (previous.status() == Status.CLEAR) != (next.status() == Status.CLEAR);
    }

    @Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true)
    private void sweatandgears$stopRotor(CallbackInfoReturnable<Float> cir) {
        if (!isVirtual() && sweatandgears$wind.status() != Status.CLEAR) cir.setReturnValue(0f);
    }

    @Override
    public float calculateAddedStressCapacity() {
        float base = super.calculateAddedStressCapacity();
        if (isVirtual() || level == null) return base;
        lastCapacityProvided = sweatandgears$wind.status() == Status.CLEAR
                ? base * WindmillRotor.capacityFactor(level, worldPosition.getY()) : 0;
        return lastCapacityProvided;
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void sweatandgears$writeWind(CompoundTag tag, HolderLookup.Provider registries,
                                      boolean clientPacket, CallbackInfo ci) {
        if (sweatandgears$wind.status() == Status.CLEAR) return;
        tag.putString("sweatandgears:wind_state", sweatandgears$wind.status().name());
        if (sweatandgears$wind.obstacle() != null)
            tag.putLong("sweatandgears:wind_obstacle", sweatandgears$wind.obstacle().asLong());
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void sweatandgears$readWind(CompoundTag tag, HolderLookup.Provider registries,
                                     boolean clientPacket, CallbackInfo ci) {
        sweatandgears$wind = switch (tag.getString("sweatandgears:wind_state")) {
            case "NO_SUPPORT" -> Check.NO_SUPPORT;
            case "UNGROUNDED" -> Check.UNGROUNDED;
            case "SHELTERED" -> Check.SHELTERED;
            case "UNLOADED" -> Check.UNLOADED;
            case "OBSTRUCTED" -> new Check(Status.OBSTRUCTED, BlockPos.of(tag.getLong("sweatandgears:wind_obstacle")));
            default -> Check.CLEAR;
        };
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        boolean added = super.addToGoggleTooltip(tooltip, sneaking);
        if (!running || isVirtual() || level == null) return added;
        final String prefix = "gui.sweatandgears.windmill.";
        if (!added)
            CreateLang.builder().add(Component.translatable(prefix + "title")).style(ChatFormatting.WHITE).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable(prefix + "wind", worldPosition.getY()))
                .style(ChatFormatting.GRAY).forGoggles(tooltip);
        Component info = switch (sweatandgears$wind.status()) {
            case CLEAR -> Component.translatable(prefix + "capacity",
                    Math.round(WindmillRotor.capacityFactor(level, worldPosition.getY()) * 100) + "%");
            case NO_SUPPORT -> Component.translatable(prefix + "support");
            case UNGROUNDED -> Component.translatable(prefix + "ground");
            case SHELTERED -> Component.translatable(prefix + "sheltered");
            case OBSTRUCTED -> Component.translatable(prefix + "obstacle", sweatandgears$wind.obstacle().toShortString());
            case UNLOADED -> Component.translatable(prefix + "unloaded");
        };
        CreateLang.builder().add(info).style(sweatandgears$wind.status() == Status.CLEAR
                ? ChatFormatting.AQUA : ChatFormatting.YELLOW).forGoggles(tooltip, 1);
        return true;
    }
}
