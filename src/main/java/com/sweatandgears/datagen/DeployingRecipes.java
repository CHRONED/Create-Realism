package com.sweatandgears.datagen;

import com.sweatandgears.AllBlocks;
import com.sweatandgears.SweatAndGears;
import com.simibubi.create.api.data.recipe.DeployingRecipeGen;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;

import java.util.concurrent.CompletableFuture;

public final class DeployingRecipes extends DeployingRecipeGen {
    public DeployingRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, SweatAndGears.ID);
        create("brass_cogwheel", recipe -> recipe
                .require(com.simibubi.create.AllBlocks.COGWHEEL.get())
                .require(AllBlocks.BRASS_INGOTS)
                .output(AllBlocks.BRASS_COGWHEEL.get()));
    }
}
