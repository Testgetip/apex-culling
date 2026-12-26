package dev.apexcull.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.apexcull.ApexCullMod;
import dev.apexcull.screen.ApexCullConfigScreen;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Optional ModMenu integration entrypoint.
 *
 * <p>Fabric only instantiates this class when ModMenu is present at runtime. If Cloth Config
 * is also installed, it delegates to {@link ClothConfigFactory}; otherwise it safely falls back
 * to the built-in vanilla {@link ApexCullConfigScreen} backed by {@code config/apexcull.json}.
 */
public final class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            if (FabricLoader.getInstance().isModLoaded("cloth-config")) {
                try {
                    return ClothConfigFactory.create(parent);
                } catch (Throwable ex) {
                    ApexCullMod.LOGGER.warn("[ApexCull] Cloth Config screen failed; using vanilla fallback: {}",
                            ex.getMessage());
                }
            }
            return new ApexCullConfigScreen(parent);
        };
    }
}
