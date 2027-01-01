package dev.superiorsuit;

import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.recipe.Ingredient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

public class SuitMaterial implements ArmorMaterial {
    public int getDurability(ArmorItem.Type type) { return 5000; }
    public int getProtection(ArmorItem.Type type) {
        return switch (type) { case HELMET -> 4; case CHESTPLATE -> 9; case LEGGINGS -> 7; case BOOTS -> 4; };
    }
    public int getEnchantability() { return 0; }
    public SoundEvent getEquipSound() { return SoundEvents.BLOCK_SLIME_BLOCK_PLACE; }
    public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    // "iron" = временная ванильная текстура; замените на свою
    public String getName() { return "superiorsuit"; }
    public float getToughness() { return 4; }
    public float getKnockbackResistance() { return 0.2f; }
}
