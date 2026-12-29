package com.sweatandgears.content.kinetics;

import com.sweatandgears.SweatAndGears;
import net.minecraft.client.Minecraft;
import punchy.api.PunchyApi;

public final class PunchyCrankCompat {
    private PunchyCrankCompat() {}

    public static void register() {
        try {
            if (PunchyApi.version() < 3) return;
            // Punchy draws its own hands. Apply the gesture after the pack's idle pose.
            PunchyApi.armPose(SweatAndGears.ID + "/crank", "final", pose -> {
                if (!pose.mainHand() || pose.player() != Minecraft.getInstance().player) return;
                float tick = pose.partialTick();
                float x = CrankControl.offsetX(tick);
                float y = CrankControl.offsetY(tick);
                if (x != 0 || y != 0) pose.moveView(x, y, 0);
            });
        } catch (NoClassDefFoundError | NoSuchMethodError missingApi) {
            SweatAndGears.LOGGER.debug("Punchy lacks the arm pose API", missingApi);
        }
    }
}
