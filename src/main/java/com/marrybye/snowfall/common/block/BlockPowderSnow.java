package com.marrybye.snowfall.common.block;

import java.util.List;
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
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.enchantment.EnchantmentTrailblazer;
import com.marrybye.snowfall.common.item.ModItems;
import com.marrybye.snowfall.mixins.AccessorEntityLivingBase;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Powder snow from the modern game. Entities sink into it, leather boots protect from the freezing damage and
 * carry their wearer on top, and an empty bucket can pick it up.
 */
public class BlockPowderSnow extends Block {

    private static final String FREEZE_TAG = "snowfallFreezeTicks";
    private static final String LAST_FREEZE_TICK_TAG = "snowfallLastFreezeWorldTick";
    private static final float MAX_CARRIED_FALL = 2.5F;
    private static final double EPSILON = 1.0E-5D;
    private static final double CLIMB_SPEED = 0.2D;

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

    /** The snow material is replaceable, but like in the modern game a placed block must not delete powder snow. */
    @Override
    public boolean isReplaceable(IBlockAccess world, int x, int y, int z) {
        return false;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    /**
     * Leather boots carry their wearer by the modern rules: the block is solid only from above, and sneaking or a long
     * fall goes through it.
     */
    @Override
    public void addCollisionBoxesToList(World world, int x, int y, int z, AxisAlignedBB mask, List<AxisAlignedBB> list,
        Entity entity) {
        if (entity == null || entity.boundingBox.minY < y + 1.0D - EPSILON
            || entity.fallDistance > MAX_CARRIED_FALL
            || entity.isSneaking()
            || !canWalkOnPowderSnow(entity)) {
            return;
        }
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1);
        if (mask.intersectsWith(box)) {
            list.add(box);
        }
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
        boolean resistsCold = resistsCold(living);
        if (!movesFreely(living)) {
            double horizontal = EnchantmentTrailblazer.easeSlowdown(living, resistsCold ? 0.9D : 0.75D);
            living.motionX *= horizontal;
            living.motionZ *= horizontal;
            living.motionY *= resistsCold ? 0.9D : 0.6D;
            if (living.motionY < CLIMB_SPEED && canWalkOnPowderSnow(living)
                && ((AccessorEntityLivingBase) living).snowfall$isJumping()) {
                living.motionY = CLIMB_SPEED;
            }
        }
        if (resistsCold) {
            return;
        }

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

    /** @return true if the entity is inside powder snow and nothing protects it from the cold. */
    public static boolean isFreezing(EntityLivingBase living) {
        if (living.noClip || resistsCold(living)) {
            return false;
        }
        AxisAlignedBB box = living.boundingBox.contract(0.001D, 0.001D, 0.001D);
        for (int x = MathHelper.floor_double(box.minX); x <= MathHelper.floor_double(box.maxX); x++) {
            for (int y = MathHelper.floor_double(box.minY); y <= MathHelper.floor_double(box.maxY); y++) {
                for (int z = MathHelper.floor_double(box.minZ); z <= MathHelper.floor_double(box.maxZ); z++) {
                    if (living.worldObj.getBlock(x, y, z) instanceof BlockPowderSnow) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean resistsCold(EntityLivingBase living) {
        return living instanceof EntitySnowman || Config.powderSnowLeatherBoots && hasLeatherBoots(living);
    }

    private static boolean canWalkOnPowderSnow(Entity entity) {
        return Config.powderSnowBootsWalk && entity instanceof EntityLivingBase
            && hasLeatherBoots((EntityLivingBase) entity);
    }

    /** Flying players pass at full speed, and so do spectators, whom Et Futurum Requiem gives no clipping. */
    private static boolean movesFreely(EntityLivingBase living) {
        return living.noClip || living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.isFlying;
    }

    private static boolean hasLeatherBoots(EntityLivingBase living) {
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
