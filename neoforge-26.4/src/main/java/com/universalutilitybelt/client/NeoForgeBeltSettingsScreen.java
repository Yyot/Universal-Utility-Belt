package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.Locale;

/** Full settings surface ported from Fabric. Does not alter belt or radial screens. */
public final class NeoForgeBeltSettingsScreen extends Screen {
    public NeoForgeBeltSettingsScreen() { super(Component.translatable("screen.universalutilitybelt.settings")); }

    private Component powerLabel() { return Component.literal("Power: " + (NeoForgeClientConfig.beltEnabled() ? "ON" : "OFF")); }
    private Component toolLabel() { return Component.literal("Tool Use: " + (NeoForgeClientConfig.beltToolUse() ? "ON" : "OFF")); }
    private Component spyglassLabel() { return Component.literal("Spyglass: " + (NeoForgeClientConfig.spyglass() ? "ON" : "OFF")); }
    private Component dirtLabel() { return Component.literal(NeoForgeClientConfig.dirtRightClickShovel() ? "Dirt: Shovel" : "Dirt: Hoe"); }
    private Component permanentLabel() { return Component.literal("Permanent Tool: " + (NeoForgeClientConfig.permanentToolSlotEnabled() ? "ON" : "OFF")); }
    private Component slotLabel() { return Component.literal("Hotbar Slot: " + (NeoForgeClientConfig.permanentToolSlot() + 1)); }
    private Component delayLabel() { return Component.literal(String.format(Locale.ROOT, "Spyglass Delay: %.1fs", NeoForgeClientConfig.spyglassDelayTicks()/20.0)); }

    private void syncPower() {
        NeoForgeClientEvents.setPowerEnabled(NeoForgeClientConfig.beltEnabled());
    }
    private void syncPermanentSlot() {
        NeoForgeClientNetwork.setPermanentToolSlot(NeoForgeClientConfig.permanentToolSlotEnabled(), NeoForgeClientConfig.permanentToolSlot());
    }
    private void syncOptions() {
        syncPower();
        NeoForgeClientNetwork.setUseOptions(NeoForgeClientConfig.beltToolUse(), NeoForgeClientConfig.spyglass(), NeoForgeClientConfig.dirtRightClickShovel());
    }

    @Override protected void init() {
        int center = width / 2;
        int y = 52;
        int gap = 4;
        int w = Math.min(100, Math.max(72, (width - 32) / 3));
        int total = w * 3 + gap * 2;
        int left = center - total / 2;
        addRenderableWidget(Button.builder(powerLabel(), b -> {
            NeoForgeClientConfig.setBeltEnabled(!NeoForgeClientConfig.beltEnabled()); syncPower(); b.setMessage(powerLabel());
        }).bounds(left, y, w, 20).build());
        addRenderableWidget(Button.builder(toolLabel(), b -> {
            NeoForgeClientConfig.setBeltToolUse(!NeoForgeClientConfig.beltToolUse()); syncOptions(); b.setMessage(toolLabel());
        }).bounds(left+w+gap, y, w, 20).build());
        addRenderableWidget(Button.builder(spyglassLabel(), b -> {
            NeoForgeClientConfig.setSpyglass(!NeoForgeClientConfig.spyglass()); syncOptions(); b.setMessage(spyglassLabel());
        }).bounds(left+(w+gap)*2, y, w, 20).build());
        addRenderableWidget(Button.builder(dirtLabel(), b -> {
            NeoForgeClientConfig.setDirtRightClickShovel(!NeoForgeClientConfig.dirtRightClickShovel()); syncOptions(); b.setMessage(dirtLabel());
        }).bounds(center-100, y+25, 200, 20).build());
        addRenderableWidget(new AbstractSliderButton(center-100, y+50, 200, 20, delayLabel(), NeoForgeClientConfig.spyglassDelayTicks()/40.0) {
            @Override protected void updateMessage() { setMessage(delayLabel()); }
            @Override protected void applyValue() { NeoForgeClientConfig.setSpyglassDelayTicks((int)Math.round(value*40.0)); updateMessage(); }
        });
        addRenderableWidget(Button.builder(permanentLabel(), b -> {
            NeoForgeClientConfig.setPermanentToolSlotEnabled(!NeoForgeClientConfig.permanentToolSlotEnabled());
            syncPermanentSlot(); b.setMessage(permanentLabel());
        }).bounds(center-145, y+75, 170, 20).build());
        addRenderableWidget(Button.builder(slotLabel(), b -> {
            NeoForgeClientConfig.setPermanentToolSlot((NeoForgeClientConfig.permanentToolSlot()+1)%9);
            syncPermanentSlot(); b.setMessage(slotLabel());
        }).bounds(center+28, y+75, 117, 20).build());

        int startY = y+103;
        int rowStep = Math.min(18, Math.max(13, (height-startY-28)/9));
        ItemStack beltStack = Minecraft.getInstance().player == null ? ItemStack.EMPTY
                : NeoForgeBeltMenu.findBeltStack(Minecraft.getInstance().player);
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
        for (int i=0;i<9;i++) {
            final int slot=i;
            ItemStack stack = belt.getItem(i).copy();
            String itemName = stack.isEmpty() ? "Empty" : stack.getHoverName().getString();
            Button button = addRenderableWidget(Button.builder(
                    Component.literal((i+1)+". "+itemName+" — Auto Return: "+(NeoForgeClientConfig.autoReturn(i)?"ON":"OFF")),
                    b -> {
                        NeoForgeClientConfig.setAutoReturn(slot, !NeoForgeClientConfig.autoReturn(slot));
                        NeoForgeClientNetwork.setAutoReturn(slot, NeoForgeClientConfig.autoReturn(slot));
                        b.setMessage(Component.literal((slot+1)+". "+itemName+" — Auto Return: "+(NeoForgeClientConfig.autoReturn(slot)?"ON":"OFF")));
                    }).bounds(center-145, startY+i*rowStep, 290, rowStep-1).build());
            button.active = !stack.isEmpty();
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(center-100, Math.min(height-24, startY+9*rowStep+2), 200, 20).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.text(font, title, width/2-font.width(title)/2, 12, 0xFFFFFFFF, true);
        Component hint = Component.literal("Configure automation, tool use, spyglass behavior, and per-slot Auto Return.");
        graphics.text(font, hint, width/2-font.width(hint)/2, 30, 0xFFCCCCCC, false);
    }
    @Override public boolean isPauseScreen() { return false; }
}