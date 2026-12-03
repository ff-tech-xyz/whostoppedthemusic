package xyz.pyrehaven.whostoppedthemusic.mixin;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;

/**
 * Adds the cassette player to the title and pause menus and opens the music screen with M
 * on the title screen, on both loaders (replaces Fabric API's screen events).
 */
@Mixin(Screen.class)
public abstract class ScreenHooksMixin {
    @Shadow
    protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

    // Right after the screen's own init(): on first open and on every resize.
    @Inject(method = {"init(II)V", "rebuildWidgets()V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;init()V", shift = At.Shift.AFTER))
    private void whostoppedthemusic$addWidgets(CallbackInfo ci) {
        WhoStoppedTheMusic.screenReady((Screen) (Object) this, this::addRenderableWidget);
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"), cancellable = true)
    private void whostoppedthemusic$openKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (WhoStoppedTheMusic.screenKey((Screen) (Object) this, event)) cir.setReturnValue(true);
    }
}
