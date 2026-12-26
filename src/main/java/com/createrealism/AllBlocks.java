package com.createrealism;

import com.createrealism.content.kinetics.BrassCogwheelBlock;
import com.createrealism.content.kinetics.PillowBlockBearingBlock;
import com.createrealism.content.kinetics.PillowBlockBearingItem;
import com.createrealism.content.kinetics.WaterDriveBlock;
import com.createrealism.content.kinetics.WheelSpeedMultiplierBlock;
import com.simibubi.create.content.decoration.palettes.AllPaletteBlocks;
import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockModel;
import com.simibubi.create.content.kinetics.simpleRelays.CogwheelBlockItem;
import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.BlockStateGen;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.RegistrateBlockstateProvider;
import com.tterrag.registrate.providers.RegistrateRecipeProvider;
import com.tterrag.registrate.util.entry.BlockEntry;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;

public final class AllBlocks {
    private AllBlocks() {}

    public static final TagKey<Item> BRASS_INGOTS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/brass"));

    public static final BlockEntry<BrassCogwheelBlock> BRASS_COGWHEEL = CreateRealism.REGISTRATE
            .block("brass_cogwheel", BrassCogwheelBlock::new)
            .initialProperties(() -> Blocks.ANDESITE)
            .properties(p -> p.sound(SoundType.WOOD).mapColor(MapColor.GOLD))
            .tag(BlockTags.MINEABLE_WITH_AXE, BlockTags.MINEABLE_WITH_PICKAXE)
            .blockstate(BlockStateGen.axisBlockProvider(false))
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .recipe((ctx, prov) -> {
                var cog = com.simibubi.create.AllBlocks.COGWHEEL.get();
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ctx.get())
                        .requires(cog)
                        .requires(BRASS_INGOTS)
                        .unlockedBy("has_cogwheel", RegistrateRecipeProvider.has(cog))
                        .save(prov);
            })
            .item(CogwheelBlockItem::new)
            .build()
            .register();

    public static final BlockEntry<PillowBlockBearingBlock> PILLOW_BLOCK_BEARING = CreateRealism.REGISTRATE
            .block("pillow_block_bearing", PillowBlockBearingBlock::new)
            .initialProperties(() -> Blocks.ANDESITE)
            .properties(p -> p.noOcclusion().strength(3.0f).sound(SoundType.METAL))
            .tag(BlockTags.MINEABLE_WITH_PICKAXE)
            .blockstate((ctx, prov) -> {
                ModelFile housing = prov.models().getExistingFile(ctx.getId().withPrefix("block/"));
                prov.getVariantBuilder(ctx.get()).forAllStatesExcept(state -> ConfiguredModel.builder()
                        .modelFile(housing)
                        .rotationY(state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X ? 0 : 90)
                        .build(), BlockStateProperties.WATERLOGGED);
            })
            .loot((prov, block) -> {
                var shaft = com.simibubi.create.AllBlocks.SHAFT.get();
                prov.add(block, prov.createSingleItemTable(block)
                        .withPool(prov.applyExplosionCondition(shaft, LootPool.lootPool().add(LootItem.lootTableItem(shaft)))));
            })
            .recipe((ctx, prov) -> ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ctx.get())
                    .pattern(" Z ")
                    .pattern("ZIZ")
                    .pattern(" Z ")
                    .define('Z', com.simibubi.create.AllItems.ZINC_INGOT.get())
                    .define('I', com.simibubi.create.AllItems.IRON_SHEET.get())
                    .unlockedBy("has_zinc_ingot", RegistrateRecipeProvider.has(com.simibubi.create.AllItems.ZINC_INGOT.get()))
                    .save(prov))
            .item(PillowBlockBearingItem::new)
            .build()
            .register();

    public static final BlockEntry<WaterDriveBlock> WATER_DRIVE = CreateRealism.REGISTRATE
            .block("water_drive", WaterDriveBlock::new)
            .initialProperties(() -> Blocks.ANDESITE)
            .properties(p -> p.noOcclusion().strength(3.0f).sound(SoundType.WOOD))
            .tag(BlockTags.MINEABLE_WITH_AXE, BlockTags.MINEABLE_WITH_PICKAXE)
            .recipe((ctx, prov) -> {
                var small = com.simibubi.create.AllBlocks.WATER_WHEEL.get();
                var large = com.simibubi.create.AllBlocks.LARGE_WATER_WHEEL.get();
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ctx.get())
                        .pattern("IZI")
                        .pattern("ICI")
                        .pattern("IWI")
                        .define('I', com.simibubi.create.AllItems.IRON_SHEET.get())
                        .define('Z', com.simibubi.create.AllItems.ZINC_INGOT.get())
                        .define('C', com.simibubi.create.AllBlocks.ANDESITE_CASING.get())
                        .define('W', Ingredient.of(small, large))
                        .unlockedBy("has_water_wheel", RegistrateRecipeProvider.has(small))
                        .unlockedBy("has_large_water_wheel", RegistrateRecipeProvider.has(large))
                        .save(prov);
            })
            .blockstate(AllBlocks::wheelTransmissionState)
            .item()
            .model(AssetLookup.customBlockItemModel("_", "item"))
            .build()
            .register();

    public static final BlockEntry<WheelSpeedMultiplierBlock> WHEEL_SPEED_MULTIPLIER = CreateRealism.REGISTRATE
            .block("wheel_speed_multiplier", WheelSpeedMultiplierBlock::new)
            .lang("Brass Speed Multiplier")
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.noOcclusion().strength(3.0f))
            .tag(BlockTags.MINEABLE_WITH_PICKAXE)
            .recipe((ctx, prov) -> ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ctx.get())
                    .pattern("GTG")
                    .pattern("GCG")
                    .pattern("GWG")
                    .define('G', AllPaletteBlocks.FRAMED_GLASS.get())
                    .define('T', com.simibubi.create.AllItems.ELECTRON_TUBE.get())
                    .define('C', com.simibubi.create.AllBlocks.BRASS_CASING.get())
                    .define('W', BRASS_COGWHEEL.get())
                    .unlockedBy("has_brass_cogwheel", RegistrateRecipeProvider.has(BRASS_COGWHEEL.get()))
                    .save(prov))
            .blockstate(AllBlocks::wheelTransmissionState)
            .item()
            .model(AssetLookup.customBlockItemModel("_", "item"))
            .build()
            .register();

    // Both Blockbench housings have the shaft along Z.
    private static <T extends WaterDriveBlock> void wheelTransmissionState(DataGenContext<Block, T> ctx,
                                                                          RegistrateBlockstateProvider prov) {
        ModelFile housing = prov.models().getExistingFile(ctx.getId().withPrefix("block/"));
        prov.getVariantBuilder(ctx.get()).forAllStates(state -> {
            Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
            return ConfiguredModel.builder().modelFile(housing)
                    .rotationX(axis == Direction.Axis.Y ? 90 : 0)
                    .rotationY(axis == Direction.Axis.X ? 90 : 0)
                    .build();
        });
    }

    public static void register() {}
}
