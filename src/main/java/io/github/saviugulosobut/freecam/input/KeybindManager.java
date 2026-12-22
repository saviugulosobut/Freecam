package io.github.saviugulosobut.freecam.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class KeybindManager {
    public final KeyMapping toggle = register("toggle", GLFW.GLFW_KEY_F6);
    public final KeyMapping openConfig = register("config", GLFW.GLFW_KEY_RIGHT_SHIFT);
    public final KeyMapping esp = register("esp", GLFW.GLFW_KEY_J);
    public final KeyMapping radar = register("radar", GLFW.GLFW_KEY_N);
    public final KeyMapping controlPlayer = register("control_player", GLFW.GLFW_KEY_V);
    public final KeyMapping slow = register("slow", GLFW.GLFW_KEY_LEFT_ALT);

    private static KeyMapping register(String name, int key) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.freecampro." + name, InputConstants.Type.KEYSYM, key, "category.freecampro"));
    }
}
