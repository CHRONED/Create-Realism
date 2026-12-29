package com.sweatandgears.content.ponder;

import com.sweatandgears.AllBlocks;
import com.sweatandgears.SweatAndGears;

import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;

public class SweatAndGearsPonderPlugin implements PonderPlugin {

    @Override
    public String getModId() {
        return SweatAndGears.ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        var brass = AllBlocks.BRASS_COGWHEEL.getId();
        helper.forComponents(brass)
                .addStoryBoard("cogwheel_workshop", CogwheelScenes::brass, AllCreatePonderTags.KINETIC_RELAYS);
        helper.forComponents(brass, com.simibubi.create.AllBlocks.COGWHEEL.getId(),
                        com.simibubi.create.AllBlocks.LARGE_COGWHEEL.getId())
                .addStoryBoard("cogwheel_limits", CogwheelScenes::limits);

        var small = com.simibubi.create.AllBlocks.WATER_WHEEL.getId();
        var large = com.simibubi.create.AllBlocks.LARGE_WATER_WHEEL.getId();
        var bearing = AllBlocks.PILLOW_BLOCK_BEARING.getId();
        var drive = AllBlocks.WATER_DRIVE.getId();
        var multiplier = AllBlocks.WHEEL_SPEED_MULTIPLIER.getId();

        // Create registers first. Its two standalone wheel lessons no longer work with
        // assembly required. Leave other add-ons' lessons on these same items intact.
        PonderIndex.getSceneAccess().getRegisteredEntries().removeIf(entry ->
                (entry.getKey().equals(small) || entry.getKey().equals(large))
                        && entry.getValue().getNamespace().equals("create")
                        && entry.getValue().getSchematicLocation().equals(entry.getKey()));

        var source = AllCreatePonderTags.KINETIC_SOURCES;
        var windmill = new ArrayList<ResourceLocation>();
        windmill.add(com.simibubi.create.AllBlocks.WINDMILL_BEARING.getId());
        windmill.add(com.simibubi.create.AllBlocks.SAIL_FRAME.getId());
        for (var sail : com.simibubi.create.AllBlocks.DYED_SAILS)
            windmill.add(sail.getId());
        helper.forComponents(windmill)
                .addStoryBoard("windmill_tower", WindmillScenes::site, source)
                .addStoryBoard("windmill_tower", WindmillScenes::clearance);

        helper.forComponents(small, drive, bearing)
                .addStoryBoard("water_assembly", WaterWheelScenes::smallAssembly, source)
                .addStoryBoard("water_assembly", WaterWheelScenes::smallSections);
        helper.forComponents(large, multiplier)
                .addStoryBoard("water_assembly", WaterWheelScenes::largeAssembly, source)
                .addStoryBoard("water_assembly", WaterWheelScenes::largeSections);
        helper.forComponents(small, large, drive, multiplier)
                .addStoryBoard("water_assembly", WaterWheelScenes::shore);
        helper.forComponents(bearing)
                .addStoryBoard("water_assembly", WaterWheelScenes::bearing, AllCreatePonderTags.KINETIC_RELAYS);
        helper.forComponents(small, large)
                .addStoryBoard("water_assembly", WaterWheelScenes::flow);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.addTagToComponent(AllBlocks.BRASS_COGWHEEL.getId(), AllCreatePonderTags.KINETIC_RELAYS);
        helper.addToTag(AllCreatePonderTags.KINETIC_SOURCES)
                .add(AllBlocks.WATER_DRIVE.getId())
                .add(AllBlocks.WHEEL_SPEED_MULTIPLIER.getId());
        helper.addTagToComponent(AllBlocks.PILLOW_BLOCK_BEARING.getId(), AllCreatePonderTags.KINETIC_RELAYS);
    }
}
