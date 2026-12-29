package com.sweatandgears.content.ponder.util;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.instruction.RotateSceneInstruction;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

public final class PonderScene {
    private static final Map<SoundEvent, Long> LAST_PLAYED = new HashMap<>();

    private PonderScene() {}

    public static void tiltCamera(SceneBuilder scene, float degrees) {
        scene.addInstruction(new RotateSceneInstruction(degrees, 0f, true));
    }

    // Ponder's virtual level has no audio. Suppress bursts when scrubbing through a scene.
    public static void playSound(SceneBuilder scene, SoundEvent sound, float volume, float pitch) {
        scene.addInstruction(s -> {
            long now = Util.getMillis();
            Long last = LAST_PLAYED.put(sound, now);
            if (last == null || now - last >= 50)
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
        });
    }

    public static InputElementBuilder showClickWithItemAt(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos,
                                                         ItemStack item, Pointing pointing, int duration) {
        return scene.overlay().showControls(util.vector().topOf(pos), pointing, duration).rightClick().withItem(item);
    }
}
