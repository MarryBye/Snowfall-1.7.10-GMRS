package com.marrybye.snowfall.common.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.EntityLivingBase;

import com.marrybye.snowfall.Snowfall;

/**
 * Chestplate enchantment that takes away a part of the slowdown in leaves and powder snow. Passable Leaves and Snowfall
 * share it: the mod that loads first registers it, the other one finds it by its name.
 */
public final class EnchantmentTrailblazer extends Enchantment {

    public static final int DEFAULT_ID = 120;

    private static final String NAME = "trailblazer";
    private static final int CHESTPLATE_SLOT = 3;
    /** Share of the slowdown every level removes. */
    private static final double REDUCTION_PER_LEVEL = 0.25D;

    private static Enchantment instance;

    private EnchantmentTrailblazer(int id) {
        super(id, 2, EnumEnchantmentType.armor_torso);
        setName(NAME);
    }

    /** Registers the enchantment unless Passable Leaves has done it. A negative id turns the registration off. */
    public static void register(int id) {
        if (id < 0 || find() != null) {
            return;
        }
        int freeId = id < enchantmentsList.length && enchantmentsList[id] == null ? id : findFreeId();
        if (freeId < 0) {
            Snowfall.LOG.error("No free enchantment id for Trailblazer, the enchantment is not available.");
            return;
        }
        if (freeId != id) {
            Snowfall.LOG.warn("Enchantment id {} is taken, Trailblazer uses {}.", id, freeId);
        }
        addToBookList(new EnchantmentTrailblazer(freeId));
    }

    /** Looks the enchantment up once every mod has registered its own. */
    public static void resolve() {
        instance = find();
    }

    /** Motion multiplier for an entity in leaves or powder snow; 1 means no slowdown. */
    public static double easeSlowdown(EntityLivingBase entity, double multiplier) {
        if (instance == null) {
            return multiplier;
        }
        int level = EnchantmentHelper
            .getEnchantmentLevel(instance.effectId, entity.getEquipmentInSlot(CHESTPLATE_SLOT));
        return 1.0D - (1.0D - multiplier) * Math.max(0.0D, 1.0D - REDUCTION_PER_LEVEL * level);
    }

    private static Enchantment find() {
        for (Enchantment enchantment : enchantmentsList) {
            if (enchantment != null && ("enchantment." + NAME).equals(enchantment.getName())) {
                return enchantment;
            }
        }
        return null;
    }

    private static int findFreeId() {
        for (int id = enchantmentsList.length - 1; id > 0; id--) {
            if (enchantmentsList[id] == null) {
                return id;
            }
        }
        return -1;
    }

    @Override
    public int getMaxLevel() {
        return 3;
    }

    @Override
    public int getMinEnchantability(int level) {
        return 10 * level;
    }

    @Override
    public int getMaxEnchantability(int level) {
        return getMinEnchantability(level) + 30;
    }
}
