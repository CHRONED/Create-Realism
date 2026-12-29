package com.sweatandgears.content.kinetics;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import javax.annotation.Nullable;

public final class CrankDrive {
    // At 8 RPM the shaft travels 2.4 degrees per tick. Bound any buffered motion to 150 ms.
    private static final int STEP = HandCrankLimits.RPM * 3;
    private static final int MAX_ARC = 3 * STEP;
    private static final int TIMEOUT = 15;

    private final Player player;
    private final HandCrankBlockEntity crank;
    private long lastInput;
    private int arc;
    private int foodTicks;

    private CrankDrive(Player player, HandCrankBlockEntity crank) {
        this.player = player;
        this.crank = crank;
        lastInput = player.level().getGameTime();
    }

    public static boolean canWork(Player player) {
        if (!player.isAlive() || player.isSpectator() || player.isRemoved()) return false;
        if (player.isCreative()) return true;
        CrankStamina stamina = CrankStamina.get(player);
        return stamina == null || !stamina.exhausted();
    }

    public static void grab(Player player, HandCrankBlockEntity crank) {
        BlockPos pos = crank.getBlockPos();
        Handle handle = (Handle) crank;
        if (heldBy(player) != null || !inReach(player, pos)) return;
        if (handle.sweatandgears$drive() != null) {
            player.displayClientMessage(Component.translatable("gui.sweatandgears.crank.busy"), true);
            return;
        }
        handle.sweatandgears$setDrive(new CrankDrive(player, crank));
        player.setData(CrankStamina.GRIP, pos);
    }

    @Nullable
    public static BlockPos heldBy(Player player) {
        return player.getExistingDataOrNull(CrankStamina.GRIP);
    }

    private static boolean inReach(Player player, BlockPos pos) {
        if (!player.canInteractWithBlock(pos, 0) || !player.level().isLoaded(pos)) return false;
        var hit = player.level().clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(pos),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || pos.equals(hit.getBlockPos());
    }

    @Nullable
    private static CrankDrive driveAt(Player player, BlockPos pos) {
        if (player.level().isLoaded(pos) && player.level().getBlockEntity(pos) instanceof Handle handle)
            return handle.sweatandgears$drive();
        return null;
    }

    // A block broken or unloaded while held no longer gets a block entity tick.
    public static void checkGrip(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        BlockPos pos = heldBy(player);
        if (pos == null) return;
        CrankDrive drive = driveAt(player, pos);
        if (drive == null || drive.player != player) player.removeData(CrankStamina.GRIP);
    }

    public static void input(Player player, CrankInput input) {
        if (!input.pos().equals(heldBy(player))) return;
        CrankDrive drive = driveAt(player, input.pos());
        if (drive == null || drive.player != player) return;
        if (input.arc() == CrankInput.RELEASE) {
            drive.release();
            return;
        }
        drive.lastInput = player.level().getGameTime();
        if (input.arc() == 0) return;
        if (drive.arc * input.arc() < 0) drive.arc = 0;
        drive.arc = Math.clamp(drive.arc + input.arc(), -MAX_ARC, MAX_ARC);
    }

    public void tick(float stress, float capacity, boolean overloaded) {
        BlockPos pos = crank.getBlockPos();
        if (!canWork(player) || player.level() != crank.getLevel() || !pos.equals(heldBy(player))
                || player.level().getGameTime() - lastInput > TIMEOUT || player.isUsingItem()
                || player.containerMenu != player.inventoryMenu || !inReach(player, pos)) {
            release();
            return;
        }
        if (Math.abs(arc) < STEP) return;
        if (!player.isCreative() && !CrankStamina.work(player, stress, capacity, overloaded)) {
            release();
            return;
        }

        boolean clockwise = arc > 0;
        arc += clockwise ? -STEP : STEP;
        crank.turn(clockwise);
        // Create decrements this after our tick. Without more motion it detaches on the next tick.
        crank.inUse = 2;
        if (foodTicks++ % 4 == 0 && !player.isCreative()) {
            if (!player.getMainHandItem().is(AllItems.EXTENDO_GRIP.get())) {
                var block = (HandCrankBlock) crank.getBlockState().getBlock();
                player.causeFoodExhaustion(block.getRotationSpeed() * AllConfigs.server().kinetics.crankHungerMultiplier.getF());
            }
            if (player.getFoodData().getFoodLevel() == 0) AllAdvancements.HAND_CRANK.awardTo(player);
        }
    }

    private void release() {
        if (crank.inUse > 0) crank.inUse = 1;
        ((Handle) crank).sweatandgears$setDrive(null);
        if (crank.getBlockPos().equals(heldBy(player))) player.removeData(CrankStamina.GRIP);
    }

    public interface Handle {
        @Nullable CrankDrive sweatandgears$drive();
        void sweatandgears$setDrive(@Nullable CrankDrive drive);
    }
}
