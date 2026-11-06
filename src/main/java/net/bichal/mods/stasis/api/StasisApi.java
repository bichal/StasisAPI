package net.bichal.mods.stasis.api;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Public, host-agnostic entry point for other mods. Stasis API itself never
 * decides *where* an extension's widget ends up (HUD vs. inventory vs. some
 * other mod's own screen) — that is a host decision (RetainUI, or any other
 * mod building its own Stasis tree). This class only keeps the registry so a
 * host can ask "what has been contributed under this slot id" at tree-build
 * time.
 */
public final class StasisApi {

    private static final Map<ResourceLocation, StasisExtensionPoint> EXTENSIONS = new LinkedHashMap<>();

    private StasisApi() {
    }

    /** Registers (or replaces) an extension point under a stable id, e.g. {@code "mymod:minimap"}. */
    public static void register(ResourceLocation id, StasisExtensionPoint point) {
        EXTENSIONS.put(id, point);
    }

    public static void unregister(ResourceLocation id) {
        EXTENSIONS.remove(id);
    }

    /** Iterates every registered extension in registration order; hosts call this once per tree build. */
    public static void forEach(BiConsumer<ResourceLocation, StasisExtensionPoint> consumer) {
        EXTENSIONS.forEach(consumer);
    }
}
