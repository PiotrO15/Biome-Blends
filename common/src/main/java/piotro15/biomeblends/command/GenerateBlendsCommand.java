package piotro15.biomeblends.command;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.serialization.JsonOps;
import net.minecraft.IdentifierException;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FileUtil;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.storage.LevelResource;
import piotro15.biomeblends.blend.BlendType;
import piotro15.biomeblends.blend.blend_action.SetBiomeAction;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class GenerateBlendsCommand {
    private static final DynamicCommandExceptionType ERROR_INVALID_PATTERN = new DynamicCommandExceptionType(object -> Component.translatable("commands.exportblends.invalid_pattern", object));
    private static final SimpleCommandExceptionType ERROR_NO_BLENDS_FOUND = new SimpleCommandExceptionType(Component.translatable("commands.exportblends.no_blends_found"));
    private static Path generatedDir = null;

    public static void register(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        commandDispatcher.register(
                Commands.literal("generateblends")
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("pattern", StringArgument.string())
                        .then(Commands.argument("color_type", StringArgument.string())
                        .executes(context -> export(context.getSource(), StringArgumentType.getString(context, "pattern"), StringArgumentType.getString(context, "color_type"))))));
    }

    public static int export(CommandSourceStack commandSourceStack, String pattern, String colorType) throws CommandSyntaxException {
        if (!isValidRegex(pattern)) {
            throw ERROR_INVALID_PATTERN.create(pattern);
        }

        Registry<Biome> registry = commandSourceStack.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        generatedDir = commandSourceStack.getServer().getWorldPath(LevelResource.GENERATED_DIR).normalize();
        List<Identifier> blends = registry.keySet().stream().filter(resourceLocation -> resourceLocation.toString().matches(pattern)).toList();

        if (blends.isEmpty()) {
            throw ERROR_NO_BLENDS_FOUND.create();
        }

        try {
            Registry<Biome> biomeRegistry = commandSourceStack.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);

            blends.forEach(blend -> {
                Biome biome = biomeRegistry.getValue(blend);
                if (biome == null) {
                    return;
                }

                int blendColor = 0;
                if (colorType.equalsIgnoreCase("foliage_color")) {
                    blendColor = biome.getFoliageColor();
                } else if (colorType.equalsIgnoreCase("water_color")) {
                    blendColor = biome.getWaterColor();
                } else if (colorType.equalsIgnoreCase("grass_color")) {
                    blendColor = biome.getGrassColor(0, 0);
                }
                save(blend, blendColor);
            });
        } catch (IdentifierException e) {
            return 0;
        }

        commandSourceStack.sendSuccess(() -> Component.translatable("commands.exportblends.success", blends.size()), true);

        return blends.size();
    }

    public static void save(Identifier resourceLocation, int blendColor) {
        Path path = createAndValidatePath(resourceLocation);

        BlendType.BlendTypeBuilder builder = new BlendType.BlendTypeBuilder().action(new SetBiomeAction(resourceLocation));
        if (blendColor != 0) {
            builder.color(blendColor);
        }

        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            JsonElement e = BlendType.CODEC.encodeStart(JsonOps.INSTANCE, builder.build()).getOrThrow(error -> {
                throw new IdentifierException("Failed to encode blend data: " + error);
            });

            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            String jsonString = gson.toJson(e);

            Files.writeString(path, jsonString);
        } catch (Throwable exception) {
            throw new IdentifierException("Failed to save blend to " + path, exception);
        }
    }

    public static Path createAndValidatePath(Identifier resourceLocation) {
        if (resourceLocation.getPath().contains("//")) {
            throw new IdentifierException("Invalid resource path: " + resourceLocation);
        } else {
            try {
                Path path = generatedDir.resolve(resourceLocation.getNamespace());
                Path path2 = path.resolve("blend_type");
                Path path3 = FileUtil.resolvePath(path2, List.of(resourceLocation.getPath() + ".json"));
                if (path3.startsWith(generatedDir) && FileUtil.isPathPortable(path3)) { //  && FileUtil.isPathNormalized(path3)
                    return path3;
                } else {
                    throw new IdentifierException("Invalid resource path: " + path3);
                }
            } catch (InvalidPathException invalidPathException) {
                throw new IdentifierException("Invalid resource path: " + resourceLocation, invalidPathException);
            }
        }
    }

    private static boolean isValidRegex(String pattern) {
        try {
            Pattern.compile(pattern);
            return true;
        } catch (PatternSyntaxException e) {
            return false;
        }
    }
}
