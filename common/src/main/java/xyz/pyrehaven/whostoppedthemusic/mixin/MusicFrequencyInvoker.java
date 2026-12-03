package xyz.pyrehaven.whostoppedthemusic.mixin;

import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.Music;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets MusicManagerMixin pick the gap before the next song the way the game does. */
@Mixin(MusicManager.MusicFrequency.class)
public interface MusicFrequencyInvoker {
    @Invoker("getNextSongDelay")
    int whostoppedthemusic$nextSongDelay(Music music, RandomSource random);
}
