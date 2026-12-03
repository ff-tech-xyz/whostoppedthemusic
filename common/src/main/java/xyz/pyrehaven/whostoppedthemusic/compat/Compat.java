package xyz.pyrehaven.whostoppedthemusic.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Path;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.HolderLookup;
import org.slf4j.LoggerFactory;

/**
 * The few game methods that were renamed or moved between Minecraft 26.1 and 26.3.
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

    private Compat() {}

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
