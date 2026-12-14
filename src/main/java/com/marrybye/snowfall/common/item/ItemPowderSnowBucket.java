package com.marrybye.snowfall.common.item;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.block.ModBlocks;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A bucket that picks up and places powder snow. */
public class ItemPowderSnowBucket extends Item {

    @SideOnly(Side.CLIENT)
    private IIcon icon;

    public ItemPowderSnowBucket() {
        setUnlocalizedName("snowfall.powder_snow_bucket");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.tabTools);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        icon = register.registerIcon(Snowfall.MODID + ":powder_snow_bucket");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int meta) {
        return icon;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        MovingObjectPosition hit = getMovingObjectPositionFromPlayer(world, player, false);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return stack;
        }

        int x = hit.blockX;
        int y = hit.blockY;
        int z = hit.blockZ;
        Block block = world.getBlock(x, y, z);

        if (block == ModBlocks.powderSnow) {
            if (!world.isRemote) {
                world.setBlockToAir(x, y, z);
                world
                    .playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "snowfall:item.bucket.fill_powder_snow", 1.0F, 1.0F);
            }
            return replaceWithBucket(stack, player);
        }

        int side = hit.sideHit;
        if (side == 0) {
            y--;
        } else if (side == 1) {
            y++;
        } else if (side == 2) {
            z--;
        } else if (side == 3) {
            z++;
        } else if (side == 4) {
            x--;
        } else if (side == 5) {
            x++;
        }

        if (!player.canPlayerEdit(x, y, z, side, stack)) {
            return stack;
        }
        Block target = world.getBlock(x, y, z);
        if (!world.isAirBlock(x, y, z) && !target.getMaterial()
            .isReplaceable()) {
            return stack;
        }

        if (!world.isRemote) {
            world.setBlock(x, y, z, ModBlocks.powderSnow, 0, 3);
            world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "snowfall:item.bucket.empty_powder_snow", 1.0F, 1.0F);
        }
        return replaceWithBucket(stack, player);
    }

    private ItemStack replaceWithBucket(ItemStack stack, EntityPlayer player) {
        if (player.capabilities.isCreativeMode) {
            return stack;
        }
        if (--stack.stackSize <= 0) {
            return new ItemStack(Items.bucket);
        }
        ItemStack bucket = new ItemStack(Items.bucket);
        if (!player.inventory.addItemStackToInventory(bucket)) {
            player.dropPlayerItemWithRandomChoice(bucket, false);
        }
        return stack;
    }
}
