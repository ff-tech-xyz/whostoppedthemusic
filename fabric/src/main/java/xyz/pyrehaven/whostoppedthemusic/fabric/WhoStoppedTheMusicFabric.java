package xyz.pyrehaven.whostoppedthemusic.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;

/** Fabric start-up: hand over the config folder and register the M key. */
public final class WhoStoppedTheMusicFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        WhoStoppedTheMusic.init(FabricLoader.getInstance().getConfigDir());
        KeyMappingHelper.registerKeyMapping(WhoStoppedTheMusic.OPEN_KEY);
    }
}
