package xyz.pyrehaven.whostoppedthemusic.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import org.slf4j.LoggerFactory;

/**
 * Minecraft 26.4's new GUI drawing methods, for a jar compiled against 26.3.
 *
 * Up to 26.3 every draw method gets the mouse position and partial tick as arguments:
 * {@code extractRenderState(graphics, mouseX, mouseY, partialTick)}. From 26.4 they take only the
 * graphics, which carries the rest: {@code graphics.mouseX()}, {@code mouseY()}, {@code partialTicks()}.
 *
 * So each of the mod's widgets and screens has its 26.3-style method (marked
 * {@code @VersionGated("26.1-26.3")}) with the real drawing code, plus a 26.4-style twin (marked
 * {@code @VersionGated("26.4+")}) that only calls the 26.3-style one with the values from here.
 * Calls into the game's own draw methods (another widget, or {@code super}) go through here
 * too, picking the method this Minecraft version has.
 */
public final class Gui264 {
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.publicLookup();
    private static final MethodType NEW = MethodType.methodType(void.class, GuiGraphicsExtractor.class);
    private static final MethodType OLD = MethodType.methodType(void.class, GuiGraphicsExtractor.class, int.class, int.class, float.class);

    // 26.4+ only (null before).
    private static final MethodHandle MOUSE_X = optional(() ->
            LOOKUP.findVirtual(GuiGraphicsExtractor.class, "mouseX", MethodType.methodType(int.class)));
    private static final MethodHandle MOUSE_Y = optional(() ->
            LOOKUP.findVirtual(GuiGraphicsExtractor.class, "mouseY", MethodType.methodType(int.class)));
    private static final MethodHandle PARTIAL_TICKS = optional(() ->
            LOOKUP.findVirtual(GuiGraphicsExtractor.class, "partialTicks", MethodType.methodType(float.class)));
    private static final MethodHandle WITHOUT_MOUSE = optional(() ->
            LOOKUP.findVirtual(GuiGraphicsExtractor.class, "extractWithoutMouse", MethodType.methodType(void.class, Runnable.class)));

    // Renderable.extractRenderState: (Renderable, graphics) on 26.4+, (Renderable, graphics, x, y, tick) before.
    private static final MethodHandle RENDER_NEW = optional(() ->
            LOOKUP.findVirtual(Renderable.class, "extractRenderState", NEW));
    private static final MethodHandle RENDER_OLD = RENDER_NEW != null ? null : required("extractRenderState", () ->
            LOOKUP.findVirtual(Renderable.class, "extractRenderState", OLD));

    private Gui264() {}

    /** The mouse position for this frame (-1 while drawing "without mouse"). */
    @VersionGated("26.4+")
    public static int mouseX(GuiGraphicsExtractor graphics) {
        try {
            return (int) MOUSE_X.invokeExact(graphics);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    @VersionGated("26.4+")
    public static int mouseY(GuiGraphicsExtractor graphics) {
        try {
            return (int) MOUSE_Y.invokeExact(graphics);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    @VersionGated("26.4+")
    public static float partialTicks(GuiGraphicsExtractor graphics) {
        try {
            return (float) PARTIAL_TICKS.invokeExact(graphics);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** Draws another widget or screen ({@code renderable.extractRenderState}). */
    public static void extract(Renderable renderable, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        try {
            if (RENDER_NEW != null) RENDER_NEW.invokeExact(renderable, graphics);
            else RENDER_OLD.invokeExact(renderable, graphics, mouseX, mouseY, partialTick);
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /** Draws another widget or screen as if the mouse were nowhere (so nothing shows as hovered). */
    public static void extractWithoutMouse(Renderable renderable, GuiGraphicsExtractor graphics, float partialTick) {
        if (RENDER_NEW == null) {
            extract(renderable, graphics, -1, -1, partialTick);
            return;
        }
        try {
            WITHOUT_MOUSE.invokeExact(graphics, (Runnable) () -> extract(renderable, graphics, -1, -1, partialTick));
        } catch (Throwable error) {
            throw rethrow(error);
        }
    }

    /**
     * A {@code super.name(graphics, ...)} call for a draw method whose arguments changed in 26.4.
     * Create it inside the calling class: {@code Gui264.superCall(MethodHandles.lookup(), Screen.class, "extractRenderState")}.
     * It always runs the game's method, never the calling class's own 26.4 twin.
     */
    public static SuperCall superCall(MethodHandles.Lookup caller, Class<?> superclass, String name) {
        Class<?> self = caller.lookupClass();
        MethodType generic = MethodType.methodType(void.class, Object.class, GuiGraphicsExtractor.class);
        MethodHandle modern = optional(() -> caller.findSpecial(superclass, name, NEW, self).asType(generic));
        MethodHandle legacy = modern != null ? null : required(self.getSimpleName() + " super." + name, () ->
                caller.findSpecial(superclass, name, OLD, self).asType(generic.appendParameterTypes(int.class, int.class, float.class)));
        return new SuperCall(modern, legacy);
    }

    public static final class SuperCall {
        private final MethodHandle modern;
        private final MethodHandle legacy;

        private SuperCall(MethodHandle modern, MethodHandle legacy) {
            this.modern = modern;
            this.legacy = legacy;
        }

        public void invoke(Object self, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            try {
                if (modern != null) modern.invokeExact(self, graphics);
                else legacy.invokeExact(self, graphics, mouseX, mouseY, partialTick);
            } catch (Throwable error) {
                throw rethrow(error);
            }
        }
    }

    private interface Finder {
        MethodHandle find() throws ReflectiveOperationException;
    }

    /** The handle, or null when this Minecraft version doesn't have it. */
    private static MethodHandle optional(Finder finder) {
        try {
            return finder.find();
        } catch (ReflectiveOperationException | RuntimeException error) {
            return null;
        }
    }

    /** The handle; if missing (a Minecraft version this mod doesn't know yet), log it and return null. */
    private static MethodHandle required(String name, Finder finder) {
        try {
            return finder.find();
        } catch (ReflectiveOperationException | RuntimeException error) {
            var unsupported = new UnsupportedOperationException(
                    "Who Stopped The Music can't find '" + name + "' in this Minecraft version", error);
            LoggerFactory.getLogger("whostoppedthemusic").error("Gui264: {} is unavailable", name, unsupported);
            return null;
        }
    }

    private static RuntimeException rethrow(Throwable error) {
        if (error instanceof RuntimeException runtime) return runtime;
        if (error instanceof Error fatal) throw fatal;
        return new IllegalStateException(error);
    }
}
