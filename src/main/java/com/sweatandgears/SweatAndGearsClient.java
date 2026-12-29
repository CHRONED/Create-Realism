package com.sweatandgears;

import com.sweatandgears.content.kinetics.CogwheelSpeedLimit;
import com.sweatandgears.content.kinetics.CrankStaminaHud;
import com.sweatandgears.content.kinetics.PunchyCrankCompat;
import com.sweatandgears.content.ponder.SweatAndGearsPonderPlugin;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = SweatAndGears.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = SweatAndGears.ID, value = Dist.CLIENT)
public class SweatAndGearsClient {
    // Flywheel collects partial models before Minecraft bakes the first resource pack.
    public static final PartialModel BRASS_COGWHEEL = PartialModel.of(SweatAndGears.asResource("block/brass_cogwheel"));
    public static final PartialModel MULTIPLIER_COG = PartialModel.of(
            SweatAndGears.asResource("block/wheel_speed_multiplier/cog"));
    public static final PartialModel MULTIPLIER_SHAFT_HALF = PartialModel.of(
            SweatAndGears.asResource("block/wheel_speed_multiplier/shaft_half"));

    public SweatAndGearsClient(IEventBus modBus) {
        modBus.addListener(this::onClientSetup);
        modBus.addListener(CrankStaminaHud::register);
    }

    @SubscribeEvent
    public static void addCogwheelLimit(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof BlockItem item)) return;
        int limit = CogwheelSpeedLimit.forBlock(item.getBlock());
        if (limit > 0)
            event.getToolTip().add(Component.translatable("gui.sweatandgears.cogwheel.limit", limit)
                    .withStyle(ChatFormatting.GOLD));
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PonderIndex.addPlugin(new SweatAndGearsPonderPlugin());
            if (ModList.get().isLoaded("punchy")) PunchyCrankCompat.register();
        });
    }
}
