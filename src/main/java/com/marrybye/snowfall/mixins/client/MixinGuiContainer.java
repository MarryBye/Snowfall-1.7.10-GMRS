package com.marrybye.snowfall.mixins.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.client.IGuiContainerBounds;
import com.marrybye.snowfall.client.IGuiContainerSlots;
import com.marrybye.snowfall.client.SnowGuiElements;

/** Exposes the panel bounds and slots of every container screen, and draws the snow caps above slots before items. */
@Mixin(GuiContainer.class)
public class MixinGuiContainer implements IGuiContainerBounds, IGuiContainerSlots {

    @Shadow
    protected int guiLeft;
    @Shadow
    protected int guiTop;
    @Shadow
    protected int xSize;
    @Shadow
    protected int ySize;
    @Shadow
    public Container inventorySlots;

    @Unique
    private boolean snowfall$inForegroundLayer;

    @Override
    public int snowfall$guiLeft() {
        return guiLeft;
    }

    @Override
    public int snowfall$guiTop() {
        return guiTop;
    }

    @Override
    public int snowfall$guiWidth() {
        return xSize;
    }

    @Override
    public int snowfall$guiHeight() {
        return ySize;
    }

    @Override
    public boolean snowfall$inForegroundLayer() {
        return snowfall$inForegroundLayer;
    }

    @Override
    public List<Slot> snowfall$slots() {
        return inventorySlots == null ? null : inventorySlots.inventorySlots;
    }

    @Inject(
        method = "drawScreen",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerBackgroundLayer(FII)V",
            shift = At.Shift.AFTER))
    private void snowfall$drawSlotCaps(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        SnowGuiElements.renderSlotCaps((GuiScreen) (Object) this, guiLeft, guiTop);
    }

    @Inject(
        method = "drawScreen",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerForegroundLayer(II)V",
            shift = At.Shift.BEFORE))
    private void snowfall$enterForegroundLayer(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        snowfall$inForegroundLayer = true;
    }

    @Inject(
        method = "drawScreen",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerForegroundLayer(II)V",
            shift = At.Shift.AFTER))
    private void snowfall$leaveForegroundLayer(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        snowfall$inForegroundLayer = false;
    }

    @Inject(method = "drawScreen", at = @At("RETURN"))
    private void snowfall$protectHeldStack(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        snowfall$inForegroundLayer = false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.thePlayer != null
            && mc.thePlayer.inventory != null
            && mc.thePlayer.inventory.getItemStack() != null) {
            SnowGuiElements.addOccludingRect(mouseX - 8, mouseY - 8, 16, 16);
        }
    }
}
