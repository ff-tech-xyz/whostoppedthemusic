package xyz.pyrehaven.whostoppedthemusic.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.pyrehaven.whostoppedthemusic.music.DirectorAccess;
import xyz.pyrehaven.whostoppedthemusic.music.Fade;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;

@Mixin(MusicManager.class)
public abstract class MusicManagerMixin implements DirectorAccess {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private RandomSource random;
    @Unique private MusicDirector whostoppedthemusic$director;
    @Unique private boolean whostoppedthemusic$stopPickedDelay;

    @Override
    public MusicDirector whostoppedthemusic$director() {
        if (whostoppedthemusic$director == null) {
            whostoppedthemusic$director = new MusicDirector(minecraft, (MusicManager) (Object) this);
        }
        return whostoppedthemusic$director;
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void whostoppedthemusic$holdPause(CallbackInfo ci) {
        if (whostoppedthemusic$director().holdTick()) {
            ci.cancel();
        }
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getSituationalMusic()Lnet/minecraft/sounds/Music;"))
    private Music whostoppedthemusic$pool(Minecraft client) {
        return whostoppedthemusic$director().music(client.getSituationalMusic());
    }

    // 26.2+ picks the next song delay when music stops; 26.1 leaves that to tick (handled above).
    @Redirect(method = "stopPlaying()V", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getSituationalMusic()Lnet/minecraft/sounds/Music;"))
    private Music whostoppedthemusic$stopPool(Minecraft client) {
        return whostoppedthemusic$director().music(client.getSituationalMusic());
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getMusicVolume()F"))
    private float whostoppedthemusic$gain(Minecraft client) {
        return whostoppedthemusic$director().volume(client.getMusicVolume());
    }

    // 26.x caches this option in gameMusicFrequency; tick never reads OptionInstance.get().
    @Redirect(method = "tick", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/sounds/MusicManager;gameMusicFrequency:Lnet/minecraft/client/sounds/MusicManager$MusicFrequency;"))
    private MusicManager.MusicFrequency whostoppedthemusic$frequency(MusicManager manager) {
        return whostoppedthemusic$director().frequency(((MusicManagerAccessor) manager).whostoppedthemusic$frequency());
    }

    // See whostoppedthemusic$stopPool: only 26.2+ reads the frequency here.
    @Redirect(method = "stopPlaying()V", require = 0, at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/sounds/MusicManager;gameMusicFrequency:Lnet/minecraft/client/sounds/MusicManager$MusicFrequency;"))
    private MusicManager.MusicFrequency whostoppedthemusic$stopFrequency(MusicManager manager) {
        whostoppedthemusic$stopPickedDelay = true;
        return whostoppedthemusic$director().frequency(((MusicManagerAccessor) manager).whostoppedthemusic$frequency());
    }

    // Smooth fades: the manager replaces the song because the scenario changed (biome, weather...).
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/sounds/SoundManager;stop(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"))
    private void whostoppedthemusic$replace(SoundManager sounds, SoundInstance sound) {
        whostoppedthemusic$director().release(sounds, sound, Fade.SCENARIO_TICKS);
    }

    // Smooth fades: Next, Previous, a picked song (Stop and mode switches cut instead, see MusicDirector).
    @Redirect(method = "stopPlaying()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/sounds/SoundManager;stop(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"))
    private void whostoppedthemusic$release(SoundManager sounds, SoundInstance sound) {
        whostoppedthemusic$director().release(sounds, sound, Fade.SKIP_TICKS);
    }

    @Inject(method = "startPlaying", at = @At("HEAD"), cancellable = true)
    private void whostoppedthemusic$empty(Music music, CallbackInfo ci) {
        if (!whostoppedthemusic$director().mayStart()) ci.cancel();
    }

    @Redirect(method = "startPlaying", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;forMusic(Lnet/minecraft/sounds/SoundEvent;)Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;"))
    private SimpleSoundInstance whostoppedthemusic$track(SoundEvent event) {
        return whostoppedthemusic$director().choose(event);
    }

    @Inject(method = "startPlaying", at = @At("RETURN"))
    private void whostoppedthemusic$observe(Music music, CallbackInfo ci) {
        whostoppedthemusic$director().started();
    }

    @Inject(method = "stopPlaying()V", at = @At("HEAD"))
    private void whostoppedthemusic$stop(CallbackInfo ci) {
        whostoppedthemusic$stopPickedDelay = false;
        whostoppedthemusic$director().stopped();
    }

    // 26.2+ picks a fresh gap before the next song when music stops (see whostoppedthemusic$stopFrequency).
    // 26.1 keeps the old, possibly almost finished gap, so music could start again right away
    // after a pause or mode switch. Do what 26.2+ does when the game didn't.
    @Inject(method = "stopPlaying()V", at = @At("TAIL"))
    private void whostoppedthemusic$stopGap(CallbackInfo ci) {
        if (whostoppedthemusic$stopPickedDelay) return;
        var accessor = (MusicManagerAccessor) (Object) this;
        var director = whostoppedthemusic$director();
        var frequency = director.frequency(accessor.whostoppedthemusic$frequency());
        accessor.whostoppedthemusic$nextSongDelay(
                ((MusicFrequencyInvoker) (Object) frequency).whostoppedthemusic$nextSongDelay(
                        director.music(minecraft.getSituationalMusic()), random) + 100);
    }
}
