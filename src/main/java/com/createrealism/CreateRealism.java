package com.createrealism;

import com.createrealism.content.ponder.RealismPonderPlugin;
import com.createrealism.datagen.DeployingRecipes;
import com.google.gson.JsonParser;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import com.tterrag.registrate.providers.ProviderType;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

@Mod(CreateRealism.ID)
public final class CreateRealism {
    public static final String ID = "createrealism";
    public static final Logger LOGGER = LogManager.getLogger(ID);
    public static final CreateRegistrate REGISTRATE = CreateRegistrate.create(ID)
            .setTooltipModifierFactory(item -> new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
                    .andThen(TooltipModifier.mapNull(KineticStats.create(item))));

    public CreateRealism(IEventBus modBus) {
        REGISTRATE.registerEventListeners(modBus);
        REGISTRATE.setCreativeTab(REGISTRATE.defaultCreativeTab("create_realism", builder -> builder
                .icon(() -> AllBlocks.BRASS_COGWHEEL.asStack())
                .build()).register());
        AllBlocks.register();
        AllBlockEntityTypes.register();
        registerTranslations();
        modBus.addListener(this::gatherData);
    }

    public static ResourceLocation asResource(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    // Only the data run loads the English source strings and client-side storyboards here.
    private static void registerTranslations() {
        REGISTRATE.addDataGenerator(ProviderType.LANG, provider -> {
            String path = "/assets/" + ID + "/lang/default/interface.json";
            try (var reader = new InputStreamReader(Objects.requireNonNull(
                    CreateRealism.class.getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
                JsonParser.parseReader(reader).getAsJsonObject().entrySet()
                        .forEach(entry -> provider.add(entry.getKey(), entry.getValue().getAsString()));
            } catch (IOException e) {
                throw new IllegalStateException("Cannot load " + path, e);
            }
            PonderIndex.addPlugin(new RealismPonderPlugin());
            PonderIndex.getLangAccess().provideLang(ID, provider::add);
        });
    }

    private void gatherData(GatherDataEvent event) {
        var generator = event.getGenerator();
        generator.addProvider(event.includeServer(),
                new DeployingRecipes(generator.getPackOutput(), event.getLookupProvider()));
    }
}
