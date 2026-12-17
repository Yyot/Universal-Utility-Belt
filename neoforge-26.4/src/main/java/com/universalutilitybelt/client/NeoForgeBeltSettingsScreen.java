package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.Locale;

/**
 * NeoForge implementation of the finalized Fabric settings screen.
 * Layout, labels, control order, sizing, and interaction rules intentionally
 * mirror Fabric; only loader-specific config/network calls differ.
 */
public final class NeoForgeBeltSettingsScreen extends Screen {
    private final Screen parent;

    public NeoForgeBeltSettingsScreen() {
        this(Minecraft.getInstance().screen);
    }

    public NeoForgeBeltSettingsScreen(Screen parent) {
        super(Component.translatable("screen.universalutilitybelt.settings"));
        this.parent = parent;
    }

    private Component powerLabel() {
        return Component.literal("⏻").withStyle(style ->
                style.withColor(NeoForgeClientConfig.beltEnabled() ? 0xFFFFFF : 0xFF5555));
    }
    private Component toolUseLabel() { return Component.literal("Tool Use: " + (NeoForgeClientConfig.beltToolUse() ? "ON" : "OFF")); }
    private Component spyglassLabel() { return Component.literal("Spyglass: " + (NeoForgeClientConfig.spyglass() ? "ON" : "OFF")); }
    private Component dirtToolLabel() { return Component.literal(NeoForgeClientConfig.dirtRightClickShovel() ? "Dirt: Shovel" : "Dirt: Hoe"); }
    private Component permanentToolLabel() { return Component.literal("Permanent Tool: " + (NeoForgeClientConfig.permanentToolSlotEnabled() ? "ON" : "OFF")); }
    private Component permanentSlotLabel() { return Component.literal("Hotbar Slot: " + (NeoForgeClientConfig.permanentToolSlot() + 1)); }
    private Component spyglassDelayLabel() {
        return Component.literal(String.format(Locale.ROOT, "Spyglass Delay: %.1fs", NeoForgeClientConfig.spyglassDelayTicks() / 20.0));
    }

    private void sendUseOptions() {
        if (Minecraft.getInstance().player != null) {
            NeoForgeClientNetwork.setUseOptions(NeoForgeClientConfig.beltToolUse(),
                    NeoForgeClientConfig.spyglass(), NeoForgeClientConfig.dirtRightClickShovel());
        }
    }

    private void sendPermanentToolSettings() {
        if (Minecraft.getInstance().player != null) {
            NeoForgeClientNetwork.setPermanentToolSlot(
                    NeoForgeClientConfig.permanentToolSlotEnabled(), NeoForgeClientConfig.permanentToolSlot());
        }
    }

    private boolean canClearHotbarSlot(int slot) {
        var player = Minecraft.getInstance().player;
        if (player == null) return true;
        var inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty()) return true;
        if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return false;
        if (stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES) || stack.is(Items.SHEARS) || stack.is(Items.BRUSH)) return true;

        // Match the server's whole-stack relocation rules before protecting a slot.
        for (int i = 9; i < 36; i++) {
            ItemStack target = inventory.getItem(i);
            if (target.isEmpty() || (ItemStack.isSameItemSameComponents(target, stack)
                    && target.getMaxStackSize() - target.getCount() >= stack.getCount())) return true;
        }
        for (int i = 0; i < 9; i++) {
            if (i == slot) continue;
            ItemStack target = inventory.getItem(i);
            if (!target.isEmpty()) continue;
            CustomData data = target.get(DataComponents.CUSTOM_DATA);
            if (data != null && !data.copyTag()
                    .getString("universalutilitybelt_borrowed_id").orElse("").isEmpty()) continue;
            return true;
        }
        return false;
    }

    private void showNoInventoryRoom() {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendOverlayMessage(Component.literal(
                "Can't enable Permanent Tool Slot: make room in your inventory first."));
    }

    private Component slotLabel(int slot, ItemStack stack) {
        if (stack.isEmpty()) return Component.literal((slot + 1) + ". Empty");
        String status = NeoForgeClientConfig.autoReturn(slot) ? "ON" : "OFF";
        return Component.literal((slot + 1) + ". " + stack.getHoverName().getString() + " — Auto Return: " + status);
    }

    @Override
    protected void init() {
        int center = width / 2;
        int startY = Math.max(122, height / 2 - 82);
        int rowStep = Math.min(18, (height - startY - 24) / 9);
        int settingGap = 3;
        int powerWidth = 22;
        int settingWidth = Math.min(90, Math.max(64, (width - 24 - powerWidth - settingGap * 3) / 3));
        int groupWidth = powerWidth + settingGap + settingWidth * 3 + settingGap * 2;
        int settingStart = center - groupWidth / 2;

        addRenderableWidget(Button.builder(powerLabel(), b -> {
            NeoForgeClientEvents.setPowerEnabled(!NeoForgeClientConfig.beltEnabled());
            b.setMessage(powerLabel());
        }).bounds(settingStart, 55, powerWidth, 20).build());

        int togglesStart = settingStart + powerWidth + settingGap;
        addRenderableWidget(Button.builder(toolUseLabel(), b -> {
            NeoForgeClientConfig.setBeltToolUse(!NeoForgeClientConfig.beltToolUse());
            sendUseOptions();
            b.setMessage(toolUseLabel());
        }).bounds(togglesStart, 55, settingWidth, 20).build());

        addRenderableWidget(Button.builder(spyglassLabel(), b -> {
            NeoForgeClientConfig.setSpyglass(!NeoForgeClientConfig.spyglass());
            sendUseOptions();
            b.setMessage(spyglassLabel());
        }).bounds(togglesStart + settingWidth + settingGap, 55, settingWidth, 20).build());

        addRenderableWidget(Button.builder(dirtToolLabel(), b -> {
            NeoForgeClientConfig.setDirtRightClickShovel(!NeoForgeClientConfig.dirtRightClickShovel());
            sendUseOptions();
            b.setMessage(dirtToolLabel());
        }).bounds(togglesStart + (settingWidth + settingGap) * 2, 55, settingWidth, 20).build());

        addRenderableWidget(new AbstractSliderButton(center - 100, 76, 200, 18,
                spyglassDelayLabel(), NeoForgeClientConfig.spyglassDelayTicks() / 40.0) {
            @Override protected void updateMessage() { setMessage(spyglassDelayLabel()); }
            @Override protected void applyValue() {
                NeoForgeClientConfig.setSpyglassDelayTicks((int) Math.round(value * 40.0));
                updateMessage();
            }
        });

        addRenderableWidget(Button.builder(permanentToolLabel(), b -> {
            boolean enabling = !NeoForgeClientConfig.permanentToolSlotEnabled();
            if (enabling && !canClearHotbarSlot(NeoForgeClientConfig.permanentToolSlot())) {
                showNoInventoryRoom();
                return;
            }
            NeoForgeClientConfig.setPermanentToolSlotEnabled(enabling);
            sendPermanentToolSettings();
            b.setMessage(permanentToolLabel());
        }).bounds(center - 145, 98, 170, 20).build());

        addRenderableWidget(Button.builder(permanentSlotLabel(), b -> {
            int nextSlot = (NeoForgeClientConfig.permanentToolSlot() + 1) % 9;
            if (NeoForgeClientConfig.permanentToolSlotEnabled() && !canClearHotbarSlot(nextSlot)) {
                showNoInventoryRoom();
                return;
            }
            NeoForgeClientConfig.setPermanentToolSlot(nextSlot);
            sendPermanentToolSettings();
            b.setMessage(permanentSlotLabel());
        }).bounds(center + 28, 98, 117, 20).build());

        ItemStack beltStack = Minecraft.getInstance().player == null ? ItemStack.EMPTY
                : NeoForgeBeltMenu.findBeltStack(Minecraft.getInstance().player);
        NeoForgeBeltInventory beltInventory = new NeoForgeBeltInventory(beltStack);
        for (int i = 0; i < 9; i++) {
            final int slot = i;
            ItemStack stack = beltInventory.getItem(i).copy();
            Button button = addRenderableWidget(Button.builder(slotLabel(slot, stack), b -> {
                boolean enabled = !NeoForgeClientConfig.autoReturn(slot);
                NeoForgeClientConfig.setAutoReturn(slot, enabled);
                if (Minecraft.getInstance().player != null)
                    NeoForgeClientNetwork.setAutoReturn(slot, enabled);
                b.setMessage(slotLabel(slot, stack));
            }).bounds(center - 145, startY + i * rowStep, 290, rowStep - 1).build());
            button.active = !stack.isEmpty();
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.done"),
                b -> Minecraft.getInstance().gui.setScreen(parent))
                .bounds(center - 100, startY + 9 * rowStep + 2, 200, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.text(font, title, width / 2 - font.width(title) / 2, 12, 0xFFFFFFFF, true);
        Component hint = Component.literal("Power off to pause belt automation while building. Configure automatic tools, right-click tools, spyglass, and Auto Return below.");
        graphics.text(font, hint, width / 2 - font.width(hint) / 2, 30, 0xFFCCCCCC, false);
    }

    @Override public boolean isPauseScreen() { return false; }
}
