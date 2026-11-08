package piotro15.biomeblends.datagen;

import biomesoplenty.core.BiomesOPlenty;
import net.minecraft.DetectedVersion;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.metadata.PackMetadataGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.ColorMapColorUtil;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
//import net.potionstudios.biomeswevegone.BiomesWeveGone;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;
import org.jetbrains.annotations.NotNull;
import piotro15.biomeblends.BiomeBlends;
import piotro15.biomeblends.registry.BiomeBlendsRegistries;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = BiomeBlends.MOD_ID)
public class DataGenerators {
    private static LanguageDatagen languageProvider;

    @SubscribeEvent
    public static void onGatherData(GatherDataEvent.Client event) {
        PackOutput packOutput = event.getGenerator().getPackOutput();

        languageProvider = new LanguageDatagen(packOutput, BiomeBlends.MOD_ID, "en_us");

        event.addProvider(DatapackBuiltinEntriesProvider.forReloadableLayer(packOutput, "BiomeBlends Recipes", event.getWorldLookupProvider(), event.getReloadableLookupProvider(), new RegistrySetBuilder().add(RecipeDatagen.create()), Set.of(BiomeBlends.MOD_ID, "minecraft")));
//        event.addProvider(namedProvider("Recipes " + BiomeBlends.MOD_ID, new RecipeDatagen.BlendRecipeProvider.Runner(packOutput, event.getLookupProvider())));


        addExtraDataPackProvider(BiomesOPlenty.MOD_ID, event, BlendData.biomesOPlentyBlends);
//        addExtraDataPackProvider(BiomesWeveGone.MOD_ID, event, BlendData.biomesWeveGoneBlends);

        event.addProvider(languageProvider);
        event.addProvider(new ItemModelDatagen(packOutput));
    }

    @SubscribeEvent
    public static void onGatherDataRegistryEntries(GatherDataRegistryEntriesEvent event) {
        event.gatherFor("minecraft").add(BiomeBlendsRegistries.BLEND_TYPE, context -> BlendTypeProvider.registerBlendTypes(context, BlendData.blends));
    }

    private static void addExtraDataPackProvider(String modId, GatherDataEvent event, List<BlendData> blends) {
        DataGenerator generator = event.getGenerator();
        PackOutput dataOutput = generator.getPackOutput("datapacks/" + modId);

        event.addProvider(namedProvider("Pack Metadata " + modId, new PackMetadataGenerator(dataOutput)
                .add(PackMetadataSection.SERVER_TYPE, new PackMetadataSection(Component.translatable("biomeblends.datapacks." + modId), new InclusiveRange<>(DetectedVersion.BUILT_IN.packVersion(PackType.SERVER_DATA))))));

        event.addProvider(DatapackBuiltinEntriesProvider.forWorldLayer(dataOutput, "Registries " + modId, event.getWorldLookupProvider(), new RegistrySetBuilder().add(BiomeBlendsRegistries.BLEND_TYPE, (context) -> BlendTypeProvider.registerBlendTypes(context, blends)), Set.of(modId)));

        event.addProvider(DatapackBuiltinEntriesProvider.forReloadableLayer(dataOutput, "Recipes " + modId, event.getWorldLookupProvider(), event.getReloadableLookupProvider(), new RegistrySetBuilder().add(RecipeDatagen.BlendRecipeProvider.create(blends)), Set.of(modId)));
        languageProvider.addBlendTranslations(blends);
    }

    private static int[] colorMap;

    private static int[] colorMap() {
        if (colorMap == null) {
            String path = "assets/minecraft/textures/colormap/foliage.png";
            try (InputStream is = DataGenerators.class.getClassLoader().getResourceAsStream(path)) {
                if (is == null) throw new IllegalStateException("Missing " + path);
                BufferedImage img = ImageIO.read(is);
                colorMap = img.getRGB(0, 0, 256, 256, null, 0, 256);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to load foliage colormap", e);
            }
        }
        return colorMap;
    }

    public static int getColor(double temperature, double downfall) {
        return ColorMapColorUtil.get(temperature, downfall, colorMap(), -12012264);
    }

    public static DataProvider namedProvider(String name, DataProvider provider) {
        return new DataProvider() {
            @Override
            public @NotNull CompletableFuture<?> run(@NotNull CachedOutput output) {
                return provider.run(output);
            }

            @Override
            public @NotNull String getName() {
                return name;
            }
        };
    }
}
