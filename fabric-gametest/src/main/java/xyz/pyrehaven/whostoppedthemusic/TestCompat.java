package xyz.pyrehaven.whostoppedthemusic;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.toasts.ToastManager;

/** Game names the tests use that differ between Minecraft 26.1 and 26.4 (the mod itself uses compat.Compat). */
final class TestCompat {
    private TestCompat() {}

    /** True when the running game is exactly this Minecraft version. */
    static boolean isMinecraft(String version) {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals(version)).orElse(false);
    }

    /** A keyboard key. 26.3: InputConstants.Type.KEYBOARD; older: KEYSYM. */
    static InputConstants.Key key(int keyCode) {
        var type = Arrays.stream(InputConstants.Type.values())
                .filter(t -> t.name().equals("KEYBOARD")).findFirst()
                .orElseGet(() -> InputConstants.Type.valueOf("KEYSYM"));
        return type.getOrCreate(keyCode);
    }

    /** 26.4: widget.isVisible() (the field became protected); older: the public field widget.visible. */
    static boolean visible(AbstractWidget widget) {
        try {
            return (boolean) AbstractWidget.class.getMethod("isVisible").invoke(widget);
        } catch (NoSuchMethodException older) {
            try {
                return AbstractWidget.class.getField("visible").getBoolean(widget);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException(error);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    /** 26.2+: TestCompat.toasts(client); 26.1: client.getToastManager(). */
    static ToastManager toasts(Minecraft client) {
        try {
            return (ToastManager) client.gui.getClass().getMethod("toastManager").invoke(client.gui);
        } catch (NoSuchMethodException newer) {
            try {
                return (ToastManager) Minecraft.class.getMethod("getToastManager").invoke(client);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException(error);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }
}
