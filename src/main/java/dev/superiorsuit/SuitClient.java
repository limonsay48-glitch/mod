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
    // id игрока -> до какого возраста держать позу стрельбы
    public static final java.util.Map<Integer, Integer> SHOTS = new java.util.HashMap<>();

    @Override
    public void onInitializeClient() {
        KeyBinding[] keys = {
            key("toggle", GLFW.GLFW_KEY_G), key("repulsor", GLFW.GLFW_KEY_R),
            key("unibeam", GLFW.GLFW_KEY_V), key("faceplate", GLFW.GLFW_KEY_H)
        };
        ClientPlayNetworking.registerGlobalReceiver(SuitMod.SHOT, (client, handler, buf, sender) -> {
            int id = buf.readVarInt();
            client.execute(() -> {
                if (client.world == null) return;
                var entity = client.world.getEntityById(id);
                if (entity != null) SHOTS.put(id, entity.age + 10);
            });
        });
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
