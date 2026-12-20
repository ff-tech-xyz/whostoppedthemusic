package xyz.pyrehaven.whostoppedthemusic.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MusicManager.class)
public interface MusicManagerAccessor {
    @Accessor("gameMusicFrequency")
    MusicManager.MusicFrequency whostoppedthemusic$frequency();

    @Accessor("nextSongDelay")
    int whostoppedthemusic$nextSongDelay();

    @Accessor("currentMusic")
    SoundInstance whostoppedthemusic$currentMusic();

    /** Lets go of a song that keeps playing on its own (a crossfade's fading tail). */
    @Accessor("currentMusic")
    void whostoppedthemusic$currentMusic(SoundInstance sound);

    @Accessor("nextSongDelay")
    void whostoppedthemusic$nextSongDelay(int delay);

    @Invoker("fadePlaying")
    boolean whostoppedthemusic$fadePlaying(float gain);
}
