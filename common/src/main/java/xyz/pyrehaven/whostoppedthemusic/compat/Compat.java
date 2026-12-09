package xyz.pyrehaven.whostoppedthemusic.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

/**
 * The few game methods that were renamed or moved between Minecraft 26.1 and 26.4.
 * (26.4's new GUI drawing methods are in Gui264.)
 *
 * The mod is compiled once against the newest version. Anything listed here is looked up by
 * name when the game starts, trying the newest name first, so the same jar runs on every
 * supported version. Everything else in the mod calls the game directly; tools/LinkCheck.java
 * proves those direct calls exist in every supported version.
 */
public final class Compat {
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.publicLookup();

    // (Minecraft) -> Screen         26.2+: minecraft.gui.screen()    26.1: minecraft.screen
    private static final MethodHandle SCREEN = first("screen", MethodType.methodType(Screen.class, Minecraft.class),
            () -> MethodHandles.filterArguments(
                    LOOKUP.findVirtual(Gui.class, "screen", MethodType.methodType(Screen.class)), 0, gui()),
            () -> LOOKUP.findGetter(Minecraft.class, "screen", Screen.class));

    // (Minecraft, Screen) -> void   26.2+: minecraft.gui.setScreen(s)   26.1: minecraft.setScreen(s)
    private static final MethodHandle SET_SCREEN = first("set_screen", MethodType.methodType(void.class, Minecraft.class, Screen.class),
            () -> MethodHandles.filterArguments(
                    LOOKUP.findVirtual(Gui.class, "setScreen", MethodType.methodType(void.class, Screen.class)), 0, gui()),
            () -> LOOKUP.findVirtual(Minecraft.class, "setScreen", MethodType.methodType(void.class, Screen.class)));

    // (GameRenderer) -> Camera      26.2+: mainCamera()   26.1: getMainCamera()
    private static final MethodHandle CAMERA = first("camera", MethodType.methodType(Camera.class, GameRenderer.class),
            () -> LOOKUP.findVirtual(GameRenderer.class, "mainCamera", MethodType.methodType(Camera.class)),
            () -> LOOKUP.findVirtual(GameRenderer.class, "getMainCamera", MethodType.methodType(Camera.class)));

    // (Gui) -> BossHealthOverlay    26.2+: gui.hud.getBossOverlay()   26.1: gui.getBossOverlay()
    private static final MethodHandle BOSS_OVERLAY = first("boss_overlay", MethodType.methodType(BossHealthOverlay.class, Gui.class),
            () -> {
                Class<?> hud = Class.forName("net.minecraft.client.gui.Hud");
                return MethodHandles.filterArguments(
                        LOOKUP.findVirtual(hud, "getBossOverlay", MethodType.methodType(BossHealthOverlay.class)), 0,
                        LOOKUP.findGetter(Gui.class, "hud", hud));
            },
            () -> LOOKUP.findVirtual(Gui.class, "getBossOverlay", MethodType.methodType(BossHealthOverlay.class)));

    // (Path) -> void                26.3: Blaze3D.openPath(p)   26.1–26.2: Util.getPlatform().openPath(p)
    private static final MethodHandle OPEN_PATH = first("open_path", MethodType.methodType(void.class, Path.class),
            () -> LOOKUP.findStatic(Class.forName("com.mojang.blaze3d.Blaze3D"), "openPath",
                    MethodType.methodType(void.class, Path.class)),
            () -> {
                Class<?> util = Class.forName("net.minecraft.util.Util");
                Class<?> os = Class.forName("net.minecraft.util.Util$OS");
                // Util.getPlatform() supplies the receiver: (OS, Path) -> void becomes (Path) -> void.
                return MethodHandles.collectArguments(
                        LOOKUP.findVirtual(os, "openPath", MethodType.methodType(void.class, Path.class)), 0,
                        LOOKUP.findStatic(util, "getPlatform", MethodType.methodType(os)));
            });

    // () -> HolderLookup.Provider   26.3: createWorldLookup()   26.1–26.2: createLookup()
    private static final MethodHandle WORLD_LOOKUP = first("world_lookup", MethodType.methodType(HolderLookup.Provider.class),
            () -> LOOKUP.findStatic(Class.forName("net.minecraft.data.registries.VanillaRegistries"), "createWorldLookup",
                    MethodType.methodType(HolderLookup.Provider.class)),
            () -> LOOKUP.findStatic(Class.forName("net.minecraft.data.registries.VanillaRegistries"), "createLookup",
                    MethodType.methodType(HolderLookup.Provider.class)));

    // (FormattedText, consumer, Style) -> Optional   26.4: visitUnbounded(c, s)   26.1–26.3: visit(c, s)
    // (26.4's visit(c, T, s) stops after 65536 characters; visitUnbounded is the old visit.)
    private static final MethodHandle VISIT = first("visit", MethodType.methodType(Optional.class, FormattedText.class,
                    FormattedText.StyledContentConsumer.class, Style.class),
            () -> LOOKUP.findVirtual(FormattedText.class, "visitUnbounded",
                    MethodType.methodType(Optional.class, FormattedText.StyledContentConsumer.class, Style.class)),
            () -> LOOKUP.findVirtual(FormattedText.class, "visit",
                    MethodType.methodType(Optional.class, FormattedText.StyledContentConsumer.class, Style.class)));

    // (Identifier) -> WeighedSoundEvents (no subtitle)   26.4: new W(Component)   26.1–26.3: new W(Identifier, String)
    private static final MethodHandle WEIGHED_SOUND_EVENTS = first("weighed_sound_events",
            MethodType.methodType(WeighedSoundEvents.class, Identifier.class),
            () -> MethodHandles.dropArguments(MethodHandles.insertArguments(
                    LOOKUP.findConstructor(WeighedSoundEvents.class, MethodType.methodType(void.class, Component.class)),
                    0, (Object) null), 0, Identifier.class),
            () -> MethodHandles.insertArguments(
                    LOOKUP.findConstructor(WeighedSoundEvents.class, MethodType.methodType(void.class, Identifier.class, String.class)),
                    1, (Object) null));

    // (key, scancode, modifiers) -> KeyEvent   26.4: new KeyEvent(k, s, m, repeat)   26.1–26.3: new KeyEvent(k, s, m)
    private static final MethodHandle KEY_EVENT = first("key_event",
            MethodType.methodType(KeyEvent.class, int.class, int.class, int.class),
            () -> MethodHandles.insertArguments(LOOKUP.findConstructor(KeyEvent.class,
                    MethodType.methodType(void.class, int.class, int.class, int.class, boolean.class)), 3, false),
            () -> LOOKUP.findConstructor(KeyEvent.class, MethodType.methodType(void.class, int.class, int.class, int.class)));

    // (AbstractWidget) -> boolean   26.4: widget.isVisible()   26.1–26.3: the public field widget.visible
    // (26.4 made the field protected, so reading it from another class fails there.)
    private static final MethodHandle VISIBLE = first("visible", MethodType.methodType(boolean.class, AbstractWidget.class),
            () -> LOOKUP.findVirtual(AbstractWidget.class, "isVisible", MethodType.methodType(boolean.class)),
            () -> LOOKUP.findGetter(AbstractWidget.class, "visible", boolean.class));

    // (AbstractWidget, boolean) -> void   26.4: widget.setVisible(v)   26.1–26.3: widget.visible = v
    private static final MethodHandle SET_VISIBLE = first("set_visible", MethodType.methodType(void.class, AbstractWidget.class, boolean.class),
            () -> LOOKUP.findVirtual(AbstractWidget.class, "setVisible", MethodType.methodType(void.class, boolean.class)),
            () -> LOOKUP.findSetter(AbstractWidget.class, "visible", boolean.class));

    private Compat() {}

    public static boolean visible(AbstractWidget widget) {
        try {
            return (boolean) VISIBLE.invokeExact(widget);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    public static void setVisible(AbstractWidget widget, boolean visible) {
        try {
            SET_VISIBLE.invokeExact(widget, visible);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** Walks the text piece by piece with each piece's style (no length limit). */
    @SuppressWarnings("unchecked")
    public static <T> Optional<T> visit(FormattedText text, FormattedText.StyledContentConsumer<T> consumer, Style style) {
        try {
            return (Optional<T>) VISIT.invokeExact(text, consumer, style);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** An empty sound event set without a subtitle. */
    public static WeighedSoundEvents weighedSoundEvents(Identifier id) {
        try {
            return (WeighedSoundEvents) WEIGHED_SOUND_EVENTS.invokeExact(id);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** A key press (not a repeat). */
    public static KeyEvent keyEvent(int key, int scancode, int modifiers) {
        try {
            return (KeyEvent) KEY_EVENT.invokeExact(key, scancode, modifiers);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** The open screen, or null. */
    public static Screen screen(Minecraft client) {
        try {
            return (Screen) SCREEN.invokeExact(client);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** Opens a screen (null closes it). */
    public static void setScreen(Minecraft client, Screen screen) {
        try {
            SET_SCREEN.invokeExact(client, screen);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    public static Camera camera(Minecraft client) {
        try {
            return (Camera) CAMERA.invokeExact(client.gameRenderer);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    public static BossHealthOverlay bossOverlay(Minecraft client) {
        try {
            return (BossHealthOverlay) BOSS_OVERLAY.invokeExact(client.gui);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** Opens a folder in the system file browser. */
    public static void openPath(Path path) {
        try {
            OPEN_PATH.invokeExact(path);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** Vanilla's built-in registries (biomes etc.), for use before a world is joined. */
    public static HolderLookup.Provider worldLookup() {
        try {
            return (HolderLookup.Provider) WORLD_LOOKUP.invokeExact();
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    private static MethodHandle gui() throws ReflectiveOperationException {
        return LOOKUP.findGetter(Minecraft.class, "gui", Gui.class);
    }

    private interface Finder {
        MethodHandle find() throws ReflectiveOperationException;
    }

    /**
     * The first lookup that works, adapted to {@code type}. If none works (a Minecraft version
     * this mod doesn't know yet), log it and return a handle that throws only when that one
     * feature is used, so the rest of the mod keeps working.
     */
    private static MethodHandle first(String name, MethodType type, Finder... finders) {
        Exception last = null;
        for (Finder finder : finders) {
            try {
                return finder.find().asType(type);
            } catch (ReflectiveOperationException | RuntimeException error) {
                last = error;
            }
        }
        var unsupported = new UnsupportedOperationException(
                "Who Stopped The Music can't find '" + name + "' in this Minecraft version", last);
        LoggerFactory.getLogger("whostoppedthemusic").error("Compat: {} is unavailable", name, unsupported);
        return MethodHandles.dropArguments(
                MethodHandles.throwException(type.returnType(), UnsupportedOperationException.class).bindTo(unsupported),
                0, type.parameterList());
    }

    private static RuntimeException rethrow(Throwable error) {
        if (error instanceof RuntimeException runtime) return runtime;
        if (error instanceof Error fatal) throw fatal;
        return new IllegalStateException(error);
    }
}
