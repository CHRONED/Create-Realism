package com.sweatandgears.content.kinetics;

import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

public class WaterDriveBlockEntity extends SplitShaftBlockEntity {
    private float ratio;
    // The chosen input is independent of Create's source, which disappears when the water stops.
    private WheelAssembly.Axle axle;
    private int wheels;

    public WaterDriveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(10);
    }

    static Component message(String key) {
        return Component.translatable("gui.sweatandgears.water_drive." + key);
    }

    boolean isAssembled() {
        return axle != null;
    }

    private boolean isAssembledToward(Direction side) {
        return axle != null && axle.side() == side && getBlockState().getValue(BlockStateProperties.AXIS) == side.getAxis();
    }

    boolean matchesAxle(Direction side, int shafts) {
        return isAssembledToward(side) && axle.shafts() == shafts;
    }

    int wheelCount() {
        return wheels;
    }

    void assemble(WheelAssembly.Axle input, int count) {
        axle = input;
        wheels = count;
        recheckWheels(input, 0, wheels);
        updateRatio();
        notifyUpdate();
    }

    void disassemble() {
        if (axle == null) return;
        var old = axle;
        axle = null;
        int previous = wheels;
        wheels = 0;
        recheckWheels(old, 0, previous);
        updateRatio();
        notifyUpdate();
    }

    void validateAssembly() {
        if (axle == null) return;
        var current = WheelAssembly.findAxle(level, worldPosition, axle.side());
        var result = WheelAssembly.inspect(level, worldPosition, current);
        // A chunk boundary must not turn a temporary unload into a permanent disassembly.
        if (result.status() == WheelAssembly.Check.UNLOADED) return;
        if (!matchesAxle(current.side(), current.shafts())) {
            disassemble();
            return;
        }
        // Keep the sections on the drive side running if a distant support fails.
        int count = result.wheels();
        if (count == 0) {
            disassemble();
        } else if (count != wheels) {
            int previous = wheels;
            wheels = count;
            recheckWheels(current, Math.min(count, previous), Math.max(count, previous));
            updateRatio();
            notifyUpdate();
        }
        if (result.status() == WheelAssembly.Check.OVERLOAD)
            breakShaft(result.overloadedBearing(worldPosition, current));
    }

    void breakShaft(BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PillowBlockBearingBlock)) return;
        // A mounted bearing normally drops two items. Only the housing survives overload.
        if (level.destroyBlock(pos, false)) {
            Block.popResource(level, pos, new ItemStack(state.getBlock()));
            level.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1, 0.7f);
        }
    }

    private void recheckWheels(WheelAssembly.Axle input, int first, int end) {
        for (int i = first; i < end; i++) {
            BlockPos hub = input.wheel(worldPosition, i);
            if (!level.isLoaded(hub)) break;
            if (level.getBlockEntity(hub) instanceof WaterWheelBlockEntity wheel)
                wheel.determineAndApplyFlowScore();
        }
    }

    @Override
    public void destroy() {
        if (!level.isClientSide && axle != null) {
            var old = axle;
            axle = null;
            recheckWheels(old, 0, wheels);
        }
        super.destroy();
    }

    @Override
    public float getRotationSpeedModifier(Direction face) {
        if (!hasSource() || face == getSourceFacing()) return 1;
        // Create stores the RPM of the face it reached first. When two outputs join,
        // one drive is traversed from the fast side back towards its own wheels.
        return ratio != 0 && isAssembledToward(face) ? 1 / ratio : ratio;
    }

    float getOutputSpeed() {
        if (axle == null || !hasSource() || ratio == 0) return 0;
        return getSpeed() * getRotationSpeedModifier(axle.side().getOpposite());
    }

    private float measureRatio() {
        if (axle == null || !hasSource() || getTheoreticalSpeed() == 0) return 0;
        Direction from = getSourceFacing();
        if (isAssembledToward(from.getOpposite())) {
            float generated = WheelTransmission.generatedSpeed(level, worldPosition, axle, wheels);
            return generated == 0 ? 0 : activeRatio(generated);
        }
        if (!isAssembledToward(from) || !WheelTransmission.hasWheelInput(level, source, axle, wheels)) return 0;
        return activeRatio(getTheoreticalSpeed());
    }

    protected float activeRatio(float inputRpm) {
        return 1;
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        if (level != null && !level.isClientSide) ratio = measureRatio();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide) return;
        validateAssembly();
        if (updateRatio()) notifyUpdate();
    }

    private boolean updateRatio() {
        float next = measureRatio();
        if (next == ratio) return false;
        detachKinetics();
        ratio = next;
        attachKinetics();
        return true;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        CreateLang.builder().add(message("title")).style(ChatFormatting.WHITE).forGoggles(tooltip);
        if (axle != null) {
            int sections = Math.ceilDiv(wheels, WheelAssembly.WHEELS_PER_SECTION);
            addCount(tooltip, "wheels", wheels, sections * WheelAssembly.WHEELS_PER_SECTION);
            addCount(tooltip, "sections", sections, WheelAssembly.MAX_SECTIONS);
            if (axle.shafts() > 0)
                addCount(tooltip, "shafts", axle.shafts(), WheelAssembly.MAX_SHAFTS);
        }

        if (axle == null || ratio == 0) {
            CreateLang.builder().add(message(axle == null ? "assembly" : "status"))
                    .style(ChatFormatting.GRAY).forGoggles(tooltip);
            CreateLang.builder().add(message(axle == null ? "assemble" : "no_flow"))
                    .style(ChatFormatting.YELLOW).forGoggles(tooltip, 1);
            if (axle == null) {
                String key = WheelAssemblyRenderer.isPinned(this) ? "hide_preview" : "show_preview";
                CreateLang.builder().add(message(key)).style(ChatFormatting.AQUA).forGoggles(tooltip, 1);
            }
        } else {
            CreateLang.translate("gui.speedometer.title").style(ChatFormatting.GRAY).forGoggles(tooltip);
            float input = getSpeed() * getRotationSpeedModifier(axle.side());
            CreateLang.number(Math.abs(input)).style(ChatFormatting.AQUA)
                    .text(ChatFormatting.GRAY, " → ").add(CreateLang.number(Math.abs(getOutputSpeed())))
                    .space().translate("generic.unit.rpm")
                    .add(CreateLang.text(" (×").add(CreateLang.number(ratio)).text(")").style(ChatFormatting.GRAY))
                    .forGoggles(tooltip, 1);
        }
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }

    private static void addCount(List<Component> tooltip, String key, int count, int limit) {
        CreateLang.builder().add(message(key)).style(ChatFormatting.GRAY).forGoggles(tooltip);
        CreateLang.number(count).style(ChatFormatting.AQUA)
                .add(CreateLang.text(" / ").add(CreateLang.number(limit)).style(ChatFormatting.GRAY))
                .forGoggles(tooltip, 1);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("WheelRatio", ratio);
        if (axle != null) {
            tag.putString("WheelSide", axle.side().getName());
            tag.putInt("WheelShafts", axle.shafts());
        }
        tag.putInt("WheelCount", wheels);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        Direction side = Direction.byName(tag.getString("WheelSide"));
        int shafts = tag.getInt("WheelShafts");
        axle = side != null && side.getAxis().isHorizontal() && shafts >= 0 && shafts <= WheelAssembly.MAX_SHAFTS
                ? new WheelAssembly.Axle(side, shafts) : null;
        wheels = axle == null ? 0 : Math.clamp(tag.getInt("WheelCount"), 1, WheelAssembly.MAX_WHEELS);
        ratio = axle != null && hasSource() ? tag.getFloat("WheelRatio") : 0;
    }
}
