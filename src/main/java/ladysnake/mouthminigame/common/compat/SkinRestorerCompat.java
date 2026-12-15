package ladysnake.mouthminigame.common.compat;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.authlib.properties.Property;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import it.unimi.dsi.fastutil.Pair;
import net.lionarius.skinrestorer.SkinRestorer;
import net.lionarius.skinrestorer.skin.SkinVariant;
import net.lionarius.skinrestorer.skin.provider.SkinProvider;
import net.lionarius.skinrestorer.util.SkinExecutor;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

public final class SkinRestorerCompat {
    private SkinRestorerCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded("skinrestorer");
    }

    public static List<String> providers() {
        return SkinRestorer.getProvidersRegistry().getPublicProviders().stream().map(Pair::left).sorted().toList();
    }

    public static CompletableFuture<Property> fetch(String name, String argument, String model)
            throws CommandSyntaxException {
        SkinProvider provider = SkinRestorer.getProvidersRegistry().getPublicProviders().stream()
            .filter(entry -> entry.left().equals(name))
            .map(Pair::right)
            .findFirst()
            .orElseThrow(() -> error("Skin Restorer provider is unavailable: " + name));
        boolean supportsModel = provider.hasVariantSupport();
        if (model != null && !supportsModel) {
            throw error("This Skin Restorer provider chooses the model automatically.");
        }
        SkinVariant variant = supportsModel ? ("slim".equals(model) ? SkinVariant.SLIM : SkinVariant.CLASSIC) : null;
        return CompletableFuture.supplyAsync(() -> {
            var result = provider.fetchSkin(argument, variant);
            if (result.isError()) throw new IllegalStateException(result.getErrorValue());
            return result.getSuccessValue().orElse(null);
        }, SkinExecutor.FETCH_EXECUTOR);
    }

    private static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message)).create();
    }
}
