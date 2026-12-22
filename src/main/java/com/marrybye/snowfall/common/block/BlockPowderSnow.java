package com.marrybye.snowfall.common.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.item.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Powder snow from the modern game. It has no collision, entities sink into it, leather boots protect from the
 * freezing damage and an empty bucket can pick it up.
 */
public class BlockPowderSnow extends Block {

    private static final String FREEZE_TAG = "snowfallFreezeTicks";
    private static final String LAST_FREEZE_TICK_TAG = "snowfallLastFreezeWorldTick";

    @SideOnly(Side.CLIENT)
    private IIcon icon;

    public BlockPowderSnow() {
        super(Material.snow);
        setBlockName("snowfall.powder_snow");
        setHardness(0.25F);
        setStepSound(soundTypeSnow);
        setLightOpacity(0);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        icon = register.registerIcon(Snowfall.MODID + ":powder_snow");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return icon;
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public int getRenderType() {
        return 0;
    }

    @Override
    public float getAmbientOcclusionLightValue() {
        return 1.0F;
    }

    @Override
    public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        return world.getBlock(x, y, z) != this && super.shouldSideBeRendered(world, x, y, z, side);
    }

    /** The snow material is replaceable, but like in the modern game a placed block must not delete powder snow. */
    @Override
    public boolean isReplaceable(IBlockAccess world, int x, int y, int z) {
        return false;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    @Override
    public Item getItemDropped(int meta, Random random, int fortune) {
        return null;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
        if (Config.powderSnowExtinguishFire && entity.isBurning()) {
            entity.extinguish();
            if (!world.isRemote) {
                world.playSoundAtEntity(
                    entity,
                    "random.fizz",
                    0.7F,
                    1.6F + (world.rand.nextFloat() - world.rand.nextFloat()) * 0.4F);
            }
        }
        entity.fallDistance = 0.0F;

        if (!(entity instanceof EntityLivingBase)) {
            return;
        }
        EntityLivingBase living = (EntityLivingBase) entity;
        boolean protectedFromCold = Config.powderSnowLeatherBoots && hasLeatherBoots(living);
        boolean immuneMob = living instanceof EntitySnowman;

        if (immuneMob || protectedFromCold) {
            living.motionX *= 0.9D;
            living.motionZ *= 0.9D;
            living.motionY *= 0.9D;
            return;
        }

        living.motionX *= 0.75D;
        living.motionZ *= 0.75D;
        living.motionY *= 0.6D;

        if (world.isRemote || !Config.powderSnowFreezing) {
            return;
        }
        if (living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.isCreativeMode) {
            return;
        }

        NBTTagCompound data = living.getEntityData();
        long now = world.getTotalWorldTime();
        boolean hasLast = data.hasKey(LAST_FREEZE_TICK_TAG);
        long last = hasLast ? data.getLong(LAST_FREEZE_TICK_TAG) : 0L;
        if (hasLast && last == now) {
            // An entity occupying two stacked powder snow blocks collides twice in one world tick.
            return;
        }
        int ticks = data.getInteger(FREEZE_TAG);
        if (!hasLast || now - last > 2L) {
            ticks = 0;
        }
        ticks++;
        int interval = Math.max(20, Config.powderSnowDamageInterval);
        if (ticks >= interval) {
            ticks = 0;
            living.attackEntityFrom(DamageSource.magic, 1.0F);
        }
        data.setInteger(FREEZE_TAG, ticks);
        data.setLong(LAST_FREEZE_TICK_TAG, now);
    }

    private boolean hasLeatherBoots(EntityLivingBase living) {
        ItemStack boots = living.getEquipmentInSlot(1);
        return boots != null && boots.getItem() == Items.leather_boots;
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        ItemStack held = player.getCurrentEquippedItem();
        if (held == null || held.getItem() != Items.bucket || !player.canPlayerEdit(x, y, z, side, held)) {
            return false;
        }
        if (!world.isRemote) {
            world.setBlockToAir(x, y, z);
            world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "snowfall:item.bucket.fill_powder_snow", 1.0F, 1.0F);
        }
        if (world.isRemote || player.capabilities.isCreativeMode) {
            return true;
        }

        ItemStack filled = new ItemStack(ModItems.powderSnowBucket);
        held.stackSize--;
        if (held.stackSize <= 0) {
            player.inventory.setInventorySlotContents(player.inventory.currentItem, filled);
        } else if (!player.inventory.addItemStackToInventory(filled)) {
            player.dropPlayerItemWithRandomChoice(filled, false);
        }
        return true;
    }
}
