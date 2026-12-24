package net.bichal.mods.stasis;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps the two clocks everything retained is measured against, so that no host has to forward events. */
@Mod(value = Stasis.MOD_ID, dist = Dist.CLIENT)
public final class Stasis {

    public static final String MOD_ID = "stasis";
    public static final Logger LOGGER = LoggerFactory.getLogger("Stasis");

    /** What {@link net.bichal.mods.stasis.gpu.StasisShader} stands in for. */
    private static final String[] SHADERS = {"position_tex", "position_tex_color", "rendertype_gui", "rendertype_text", "rendertype_text_intensity",
            "rendertype_gui_overlay", "rendertype_entity_cutout", "rendertype_entity_translucent_cull"};

    private static int ticks;
    private static int reloads;
    private static int fontOptions;
    private static boolean shadersReplaced;

    public Stasis(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick());
        modBus.addListener(RegisterClientReloadListenersEvent.class,
                event -> event.registerReloadListener((ResourceManagerReloadListener) Stasis::reload));
    }

    private static void reload(ResourceManager resources) {
        reloads++;
        shadersReplaced = false;
        for (String shader : SHADERS) {
            for (String extension : new String[]{".vsh", ".fsh"}) {
                Resource resource = resources.getResource(ResourceLocation.withDefaultNamespace("shaders/core/" + shader + extension)).orElse(null);
                shadersReplaced |= resource != null && !resource.sourcePackId().equals("vanilla");
            }
        }
    }

    private static void tick() {
        ticks++;
        // These two make new font textures without a reload.
        Options options = Minecraft.getInstance().options;
        int now = (options.forceUnicodeFont().get() ? 1 : 0) | (options.japaneseGlyphVariants().get() ? 2 : 0);
        if (now != fontOptions) {
            fontOptions = now;
            reloads++;
        }
    }

    /** Client ticks so far. It also advances while the game is paused. */
    public static int ticks() {
        return ticks;
    }

    /** Resource and font reloads so far: textures and sprites baked under another number are gone. */
    public static int reloads() {
        return reloads;
    }

    /** Whether a resource pack has its own shaders for the GUI, as those of some servers do to move or hide text. */
    public static boolean shadersReplaced() {
        return shadersReplaced;
    }
}
