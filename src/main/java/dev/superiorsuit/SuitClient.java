package dev.superiorsuit;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class SuitClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBinding[] keys = {
            key("toggle", GLFW.GLFW_KEY_G), key("repulsor", GLFW.GLFW_KEY_R),
            key("unibeam", GLFW.GLFW_KEY_V), key("faceplate", GLFW.GLFW_KEY_H)
        };
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < keys.length; i++)
                while (keys[i].wasPressed()) {
                    if (client.player == null) continue;
                    var buf = PacketByteBufs.create();
                    buf.writeVarInt(i);
                    ClientPlayNetworking.send(SuitMod.ACTION, buf);
                }
        });
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.superiorsuit." + name, InputUtil.Type.KEYSYM, code, "category.superiorsuit"));
    }
}
