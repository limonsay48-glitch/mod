package dev.superiorsuit;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.util.Identifier;

public class SuitMod implements ModInitializer {
    public static Config CONFIG;
    public static Item CORE, EXTREMIS, HELMET, CHEST, LEGS, BOOTS;
    public static final Identifier ACTION = id("action");
    public static final Identifier SHOT = id("shot");

    public static Identifier id(String path) { return new Identifier("superiorsuit", path); }

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, id(name), item);
    }

    @Override
    public void onInitialize() {
        CONFIG = Config.load();
        var material = new SuitMaterial();
        CORE = register("nano_core", new Item(new Item.Settings().maxCount(1)));
        EXTREMIS = register("extremis", new ExtremisItem(new Item.Settings().maxCount(1)));
        HELMET = register("helmet", new ArmorItem(material, ArmorItem.Type.HELMET, new Item.Settings()));
        CHEST = register("chestplate", new ArmorItem(material, ArmorItem.Type.CHESTPLATE, new Item.Settings()));
        LEGS = register("leggings", new ArmorItem(material, ArmorItem.Type.LEGGINGS, new Item.Settings()));
        BOOTS = register("boots", new ArmorItem(material, ArmorItem.Type.BOOTS, new Item.Settings()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(e -> { e.add(CORE); e.add(EXTREMIS); });

        ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buf, sender) -> {
            int action = buf.readVarInt();
            server.execute(() -> SuitLogic.action(player, action));
        });
        ServerTickEvents.END_SERVER_TICK.register(server ->
            server.getPlayerManager().getPlayerList().forEach(SuitLogic::tick));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof PlayerEntity p && SuitLogic.wearing(p)) {
                return !(source.isIn(DamageTypeTags.IS_FIRE) || source.isOf(DamageTypes.SONIC_BOOM)
                        || source.isIn(DamageTypeTags.IS_FALL));
            }
            return true;
        });
    }
}
