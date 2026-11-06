package net.bichal.mods.stasis;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Stasis.MOD_ID)
public final class Stasis {

    public static final String MOD_ID = "stasis";
    public static final Logger LOGGER = LoggerFactory.getLogger("Stasis");

    public Stasis(IEventBus modBus, ModContainer container) {
        LOGGER.info("Stasis loaded");
    }
}
