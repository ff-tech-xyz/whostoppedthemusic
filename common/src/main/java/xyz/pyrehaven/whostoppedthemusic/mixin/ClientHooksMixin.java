package xyz.pyrehaven.whostoppedthemusic.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;

/** Game start-up and the end of each client tick, on both loaders (replaces Fabric API's lifecycle events). */
@Mixin(Minecraft.class)
public abstract class ClientHooksMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void whostoppedthemusic$started(CallbackInfo ci) {
        WhoStoppedTheMusic.started((Minecraft) (Object) this);
    }

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void whostoppedthemusic$tick(CallbackInfo ci) {
        WhoStoppedTheMusic.tick((Minecraft) (Object) this);
    }
}
