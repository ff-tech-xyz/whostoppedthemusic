package xyz.pyrehaven.whostoppedthemusic.compat;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Key and mouse button numbers, looked up by name when the game starts.
 *
 * Minecraft 26.3 switched its input library (GLFW to SDL3) and the numbers changed: M is 77
 * before 26.3 and 16 from 26.3. Java copies constants like InputConstants.KEY_M into the
 * compiled jar as plain numbers, so a jar built for 26.3 would press the wrong keys on older
 * versions. Never use InputConstants.KEY_* or MOUSE_BUTTON_* in the mod; use these instead.
 * (tools/LinkCheck.java reports any game constant the source uses that differs between versions.)
 */
public final class Keys {
    public static final int M = code("key.keyboard.m");
    public static final int LEFT = code("key.keyboard.left");
    public static final int RIGHT = code("key.keyboard.right");
    public static final int UP = code("key.keyboard.up");
    public static final int DOWN = code("key.keyboard.down");
    public static final int HOME = code("key.keyboard.home");
    public static final int END = code("key.keyboard.end");
    public static final int MOUSE_LEFT = code("key.mouse.left");
    public static final int MOUSE_RIGHT = code("key.mouse.right");

    private Keys() {}

    private static int code(String name) {
        return InputConstants.getKey(name).getValue();
    }
}
