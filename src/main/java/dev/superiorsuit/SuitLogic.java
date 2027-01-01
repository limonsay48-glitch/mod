package dev.superiorsuit;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.*;
import net.minecraft.particle.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;
import java.util.*;

public class SuitLogic {
    public static final int TOGGLE = 0, REPULSOR = 1, UNIBEAM = 2, FACEPLATE = 3;
    private static final Map<UUID, Float> energy = new HashMap<>();
    private static final Map<String, Integer> readyAt = new HashMap<>();
    private static final String FLIGHT = "superiorsuit_flight";

    public static boolean wearing(PlayerEntity p) {
        return p.getEquippedStack(EquipmentSlot.CHEST).isOf(SuitMod.CHEST);
    }

    private static boolean isSuit(ItemStack s) {
        return s.isOf(SuitMod.HELMET) || s.isOf(SuitMod.CHEST) || s.isOf(SuitMod.LEGS) || s.isOf(SuitMod.BOOTS);
    }

    private static boolean ready(ServerPlayerEntity p, String key, int cooldown) {
        int now = p.server.getTicks();
        String k = p.getUuid() + key;
        if (now < readyAt.getOrDefault(k, 0)) return false;
        readyAt.put(k, now + cooldown);
        return true;
    }

    private static void equip(ServerPlayerEntity p, EquipmentSlot slot, Item item) {
        ItemStack s = new ItemStack(item);
        s.addEnchantment(Enchantments.BINDING_CURSE, 1);
        s.addEnchantment(Enchantments.VANISHING_CURSE, 1);
        p.equipStack(slot, s);
    }

    private static void dismiss(ServerPlayerEntity p) {
        for (EquipmentSlot slot : EquipmentSlot.values())
            if (isSuit(p.getEquippedStack(slot))) p.equipStack(slot, ItemStack.EMPTY);
    }

    public static void action(ServerPlayerEntity p, int action) {
        if (p.isSpectator() || !p.isAlive()) return;
        var cfg = SuitMod.CONFIG;
        if (action == TOGGLE) {
            if (wearing(p)) { dismiss(p); return; }
            if (!p.getInventory().contains(new ItemStack(SuitMod.CORE))) return;
            if (p.hasStatusEffect(StatusEffects.NAUSEA) || p.hasStatusEffect(StatusEffects.BLINDNESS)) return;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                if (!p.getEquippedStack(slot).isEmpty()) {
                    p.sendMessage(Text.translatable("message.superiorsuit.slots"), true);
                    return;
                }
            if (!ready(p, "suit", 20)) return;
            equip(p, EquipmentSlot.HEAD, SuitMod.HELMET);
            equip(p, EquipmentSlot.CHEST, SuitMod.CHEST);
            equip(p, EquipmentSlot.LEGS, SuitMod.LEGS);
            equip(p, EquipmentSlot.FEET, SuitMod.BOOTS);
            burst(p, ParticleTypes.END_ROD, 60);
            sound(p, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.8f);
            return;
        }
        if (!wearing(p)) return;
        if (action == FACEPLATE) {
            // Убираем только модель шлема; защита от огня и звука остаётся от нагрудника
            if (p.getEquippedStack(EquipmentSlot.HEAD).isOf(SuitMod.HELMET)) p.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
            else if (p.getEquippedStack(EquipmentSlot.HEAD).isEmpty()) equip(p, EquipmentSlot.HEAD, SuitMod.HELMET);
        } else if (action == REPULSOR) {
            fire(p, "rep", cfg.repulsorCooldown, cfg.repulsorCost, cfg.repulsorDamage, 32, false);
        } else if (action == UNIBEAM) {
            fire(p, "uni", cfg.unibeamCooldown, cfg.unibeamCost, cfg.unibeamDamage, 48, true);
        }
    }

    private static void fire(ServerPlayerEntity p, String key, int cooldown, float cost, float damage, double range, boolean pierce) {
        float e = energy.getOrDefault(p.getUuid(), SuitMod.CONFIG.maxEnergy);
        if (e < cost || !ready(p, key, cooldown)) return;
        energy.put(p.getUuid(), e - cost);
        var world = p.getServerWorld();
        Vec3d start = p.getEyePos(), dir = p.getRotationVec(1), end = start.add(dir.multiply(range));
        var wall = world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getPos();
        var box = p.getBoundingBox().stretch(dir.multiply(range)).expand(1);

        List<Entity> targets = new ArrayList<>();
        if (pierce) {
            Vec3d to = end;
            targets.addAll(world.getOtherEntities(p, box, t -> t.canHit() && t.getBoundingBox().expand(0.5).raycast(start, to).isPresent()));
        } else {
            var hit = ProjectileUtil.raycast(p, start, end, box, t -> !t.isSpectator() && t.canHit(), start.squaredDistanceTo(end));
            if (hit != null) { targets.add(hit.getEntity()); end = hit.getPos(); }
        }
        for (Entity t : targets) {
            if (t.damage(world.getDamageSources().playerAttack(p), damage) && t instanceof LivingEntity living)
                living.takeKnockback(pierce ? 2 : 1, -dir.x, -dir.z);
        }
        Vec3d origin = pierce ? p.getPos().add(0, 1.15, 0).add(dir.multiply(0.6))
                : p.getPos().add(0, 1.2, 0).add(Vec3d.fromPolar(0, p.getYaw() + 90).multiply(0.4)).add(dir.multiply(0.7));
        Vec3d line = end.subtract(origin);
        var color = new DustParticleEffect(pierce ? new Vector3f(0.7f, 0.2f, 1f) : new Vector3f(1f, 0.65f, 0.1f), pierce ? 2.5f : 1.2f);
        int steps = (int) (line.length() / 0.25);
        double spread = pierce ? 0.15 : 0.02;
        for (int i = 0; i <= steps; i++) {
            Vec3d at = origin.add(line.multiply(i / (double) Math.max(1, steps)));
            world.spawnParticles(color, at.x, at.y, at.z, pierce ? 6 : 2, spread, spread, spread, 0);
            if (pierce && i % 4 == 0) world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0);
        }
        world.spawnParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0, 0, 0, 0);

        Set<ServerPlayerEntity> viewers = new HashSet<>(PlayerLookup.tracking(p));
        viewers.add(p);
        for (ServerPlayerEntity viewer : viewers) {
            var buf = PacketByteBufs.create();
            buf.writeVarInt(p.getId());
            ServerPlayNetworking.send(viewer, SuitMod.SHOT, buf);
        }
        sound(p, pierce ? SoundEvents.ENTITY_WARDEN_SONIC_BOOM : SoundEvents.ENTITY_BLAZE_SHOOT, pierce ? 1.4f : 1.8f);
    }

    public static void tick(ServerPlayerEntity p) {
        var cfg = SuitMod.CONFIG;
        // Части костюма не должны оставаться в инвентаре
        var inv = p.getInventory();
        for (var list : List.of(inv.main, inv.offHand))
            for (int i = 0; i < list.size(); i++)
                if (isSuit(list.get(i))) list.set(i, ItemStack.EMPTY);

        if (p.getCommandTags().contains("extremis") && p.server.getTicks() % 100 == 0) {
            buff(p, StatusEffects.SPEED);
            buff(p, StatusEffects.STRENGTH);
            buff(p, StatusEffects.REGENERATION);
            p.addExhaustion(1);
        }

        // Сбой псионической связи: костюм растекается
        if (wearing(p) && (p.hasStatusEffect(StatusEffects.NAUSEA) || p.hasStatusEffect(StatusEffects.BLINDNESS))) {
            dismiss(p);
            burst(p, ParticleTypes.ITEM_SNOWBALL, 80);
            sound(p, SoundEvents.ENTITY_SLIME_SQUISH, 0.6f);
            ready(p, "suit", cfg.puddleCooldown);
        }

        boolean on = wearing(p);
        var abilities = p.getAbilities();
        boolean normal = !p.isCreative() && !p.isSpectator();
        if (on) {
            p.extinguish();
            p.removeStatusEffect(StatusEffects.DARKNESS);
            if (!p.getCommandTags().contains(FLIGHT)) {
                p.addCommandTag(FLIGHT);
                abilities.allowFlying = true;
                abilities.setFlySpeed(cfg.flySpeed);
                p.sendAbilitiesUpdate();
            } else if (!abilities.allowFlying) {
                abilities.allowFlying = true;
                p.sendAbilitiesUpdate();
            }
            energy.put(p.getUuid(), Math.min(cfg.maxEnergy, energy.getOrDefault(p.getUuid(), cfg.maxEnergy) + cfg.energyRegen));
            if (p.server.getTicks() % 5 == 0) {
                boolean rage = p.getHealth() <= cfg.rageHealth || p.hurtTime > 0;
                var color = rage ? new Vector3f(1f, 0.05f, 0.05f) : new Vector3f(0.1f, 0.5f, 1f);
                Vec3d chest = p.getPos().add(Vec3d.fromPolar(0, p.bodyYaw).multiply(0.3)).add(0, 1.15, 0);
                p.getServerWorld().spawnParticles(new DustParticleEffect(color, 0.6f), chest.x, chest.y, chest.z, 2, 0.02, 0.02, 0.02, 0);
            }
            if (p.server.getTicks() % 10 == 0)
                p.sendMessage(Text.translatable("message.superiorsuit.energy", (int) (float) energy.getOrDefault(p.getUuid(), cfg.maxEnergy)), true);
        } else if (p.getCommandTags().contains(FLIGHT)) {
            p.removeScoreboardTag(FLIGHT);
            abilities.setFlySpeed(0.05f);
            if (normal) { abilities.allowFlying = false; abilities.flying = false; }
            p.sendAbilitiesUpdate();
        }
    }

    private static void buff(PlayerEntity p, StatusEffect effect) {
        p.addStatusEffect(new StatusEffectInstance(effect, 220, 0, true, false));
    }

    private static void burst(ServerPlayerEntity p, ParticleEffect type, int count) {
        p.getServerWorld().spawnParticles(type, p.getX(), p.getY() + 1, p.getZ(), count, 0.4, 0.8, 0.4, 0.05);
    }

    private static void sound(ServerPlayerEntity p, SoundEvent s, float pitch) {
        p.getServerWorld().playSound(null, p.getBlockPos(), s, SoundCategory.PLAYERS, 1f, pitch);
    }
}
