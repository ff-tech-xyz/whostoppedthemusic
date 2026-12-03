package xyz.pyrehaven.whostoppedthemusic.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;

/** NeoForge start-up: hand over the config folder and register the M key. */
@Mod(value = WhoStoppedTheMusic.MOD_ID, dist = Dist.CLIENT)
public final class WhoStoppedTheMusicNeoForge {
    public WhoStoppedTheMusicNeoForge(IEventBus modBus) {
        WhoStoppedTheMusic.init(FMLPaths.CONFIGDIR.get());
        modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
            event.registerCategory(WhoStoppedTheMusic.KEY_CATEGORY);
            event.register(WhoStoppedTheMusic.OPEN_KEY);
        });
    }
}
