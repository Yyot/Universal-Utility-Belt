package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.client.UniversalUtilityBeltClient;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.network.SetAutoReturnPayload;
import com.universalutilitybelt.network.SetUseOptionsPayload;
import com.universalutilitybelt.network.SetPermanentToolSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;

public class BeltSettingsScreen extends Screen {
    private final Screen parent;
    private final BeltInventory beltInventory;

    public BeltSettingsScreen(Screen parent, BeltInventory beltInventory) {
        super(Component.translatable("screen.universalutilitybelt.settings"));
        this.parent = parent;
        this.beltInventory = beltInventory;
    }

    private Component powerLabel() { return Component.literal("⏻").withStyle(style -> style.withColor(BeltClientConfig.beltEnabled() ? 0xFFFFFF : 0xFF5555)); }
    private Component toolUseLabel() { return Component.literal("Tool Use: " + (BeltClientConfig.beltToolUse() ? "ON" : "OFF")); }
    private Component spyglassLabel() { return Component.literal("Spyglass: " + (BeltClientConfig.spyglass() ? "ON" : "OFF")); }
    private Component dirtToolLabel() { return Component.literal(BeltClientConfig.dirtRightClickShovel() ? "Dirt: Shovel" : "Dirt: Hoe"); }
    private Component cropProtectionLabel() { return Component.literal("Protect Growing Crops: " + (BeltClientConfig.protectGrowingCrops() ? "ON" : "OFF")); }
    private Component permanentToolLabel() { return Component.literal("Permanent Tool: " + (BeltClientConfig.permanentToolSlotEnabled() ? "ON" : "OFF")); }
    private Component permanentSlotLabel() { return Component.literal("Hotbar Slot: " + (BeltClientConfig.permanentToolSlot() + 1)); }
    private static Component spyglassDelayLabel() {
        return Component.literal(String.format(java.util.Locale.ROOT, "Spyglass Delay: %.1fs", BeltClientConfig.spyglassDelayTicks() / 20.0));
    }
    private void sendUseOptions() {
        if (Minecraft.getInstance().player != null)
            ClientPlayNetworking.send(new SetUseOptionsPayload(BeltClientConfig.beltEnabled(), BeltClientConfig.beltToolUse(), BeltClientConfig.spyglass(), BeltClientConfig.dirtRightClickShovel()));
    }

    private void sendPermanentToolSettings() {
        if (Minecraft.getInstance().player != null)
            ClientPlayNetworking.send(new SetPermanentToolSlotPayload(BeltClientConfig.permanentToolSlotEnabled(), BeltClientConfig.permanentToolSlot()));
    }

    private boolean canClearHotbarSlot(int slot) {
        var player = Minecraft.getInstance().player;
        if (player == null) return true;
        var inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty()) return true;
        if (stack.getItem() instanceof UtilityBeltItem) return false;
        if (stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES) || stack.is(Items.SHEARS) || stack.is(Items.BRUSH)) return true;

        // Keep this preflight in sync with the server's whole-stack relocation:
        // main-inventory empty/merge slots first, then an empty unreserved hotbar
        // slot. Never count a borrowed slot or the slot being protected.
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
        String item = stack.isEmpty() ? "Empty" : stack.getHoverName().getString();
        if (item.length() > 13) item = item.substring(0, 12) + "…";
        String status = BeltClientConfig.autoReturn(slot) ? "ON" : "OFF";
        return Component.literal((slot + 1) + "  " + item + "  ·  " + status);
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(440, width - 20);
        int left = (width - panelWidth) / 2;
        int innerLeft = left + 12;
        int innerWidth = panelWidth - 24;
        int gap = 6;
        int thirdWidth = (innerWidth - gap * 2) / 3;
        int halfWidth = (innerWidth - gap) / 2;
        int row1 = 54;
        int row2 = 79;
        int sliderY = 104;
        int permanentY = 130;
        int autoStartY = 177;
        int autoStep = 23;

        addRenderableWidget(Button.builder(powerLabel().copy().append(Component.literal(
                "  " + (BeltClientConfig.beltEnabled() ? "ON" : "OFF"))), b -> {
            UniversalUtilityBeltClient.setBeltEnabled(!BeltClientConfig.beltEnabled());
            b.setMessage(Component.literal("Belt Power  " + (BeltClientConfig.beltEnabled() ? "ON" : "OFF")));
        }).bounds(innerLeft, row1, thirdWidth, 20).build());
        addRenderableWidget(Button.builder(toolUseLabel(), b -> {
            BeltClientConfig.setBeltToolUse(!BeltClientConfig.beltToolUse());
            sendUseOptions();
            b.setMessage(toolUseLabel());
        }).bounds(innerLeft + thirdWidth + gap, row1, thirdWidth, 20).build());
        addRenderableWidget(Button.builder(spyglassLabel(), b -> {
            BeltClientConfig.setSpyglass(!BeltClientConfig.spyglass());
            sendUseOptions();
            b.setMessage(spyglassLabel());
        }).bounds(innerLeft + (thirdWidth + gap) * 2, row1, thirdWidth, 20).build());

        addRenderableWidget(Button.builder(dirtToolLabel(), b -> {
            BeltClientConfig.setDirtRightClickShovel(!BeltClientConfig.dirtRightClickShovel());
            sendUseOptions();
            b.setMessage(dirtToolLabel());
        }).bounds(innerLeft, row2, halfWidth, 20).build());
        addRenderableWidget(Button.builder(cropProtectionLabel(), b -> {
            BeltClientConfig.setProtectGrowingCrops(!BeltClientConfig.protectGrowingCrops());
            b.setMessage(cropProtectionLabel());
        }).bounds(innerLeft + halfWidth + gap, row2, halfWidth, 20).build());

        addRenderableWidget(new AbstractSliderButton(innerLeft + (innerWidth - 230) / 2, sliderY, 230, 18,
                spyglassDelayLabel(), BeltClientConfig.spyglassDelayTicks() / 40.0) {
            @Override protected void updateMessage() {
                setMessage(spyglassDelayLabel());
            }
            @Override protected void applyValue() {
                BeltClientConfig.setSpyglassDelayTicks((int) Math.round(value * 40.0));
                updateMessage();
            }
        });

        addRenderableWidget(Button.builder(permanentToolLabel(), b -> {
            boolean enabling = !BeltClientConfig.permanentToolSlotEnabled();
            if (enabling && !canClearHotbarSlot(BeltClientConfig.permanentToolSlot())) {
                showNoInventoryRoom();
                return;
            }
            BeltClientConfig.setPermanentToolSlotEnabled(enabling);
            sendPermanentToolSettings();
            b.setMessage(permanentToolLabel());
        }).bounds(innerLeft, permanentY, innerWidth - 112 - gap, 20).build());
        addRenderableWidget(Button.builder(permanentSlotLabel(), b -> {
            int nextSlot = (BeltClientConfig.permanentToolSlot() + 1) % 9;
            if (BeltClientConfig.permanentToolSlotEnabled() && !canClearHotbarSlot(nextSlot)) {
                showNoInventoryRoom();
                return;
            }
            BeltClientConfig.setPermanentToolSlot(nextSlot);
            sendPermanentToolSettings();
            b.setMessage(permanentSlotLabel());
        }).bounds(innerLeft + innerWidth - 112, permanentY, 112, 20).build());

        for (int i = 0; i < 9; i++) {
            final int slot = i;
            ItemStack stack = beltInventory == null ? ItemStack.EMPTY : beltInventory.getItem(i).copy();
            Button button = addRenderableWidget(Button.builder(slotLabel(slot, stack), b -> {
                boolean enabled = !BeltClientConfig.autoReturn(slot);
                BeltClientConfig.setAutoReturn(slot, enabled);
                if (Minecraft.getInstance().player != null)
                    ClientPlayNetworking.send(new SetAutoReturnPayload(slot, enabled));
                b.setMessage(slotLabel(slot, stack));
            }).bounds(innerLeft + (i % 3) * (thirdWidth + gap),
                    autoStartY + (i / 3) * autoStep, thirdWidth, 20).build());
            button.active = !stack.isEmpty();
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.done"),
                b -> Minecraft.getInstance().gui.setScreen(parent))
                .bounds(width / 2 - 90, height - 29, 180, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);

        int panelWidth = Math.min(440, width - 20);
        int left = (width - panelWidth) / 2;
        int right = left + panelWidth;
        // Fine leather-toned rules frame the settings without obscuring controls.
        g.fill(left, 38, right, 39, 0xFFC18A52);
        g.fill(left, 38, left + 1, height - 18, 0xFF70472D);
        g.fill(right - 1, 38, right, height - 18, 0xFF70472D);
        g.fill(left, height - 18, right, height - 17, 0xFFC18A52);

        Component powerTitle = Component.literal("UTILITY BELT SETTINGS");
        g.text(font, powerTitle, width / 2 - font.width(powerTitle) / 2, 13, 0xFFFFD79A, true);
        Component general = Component.literal("AUTOMATION & TOOL BEHAVIOR");
        g.text(font, general, left + 12, 42, 0xFFE5C49A, false);
        Component delay = Component.literal("Spyglass hold delay");
        g.text(font, delay, width / 2 - font.width(delay) / 2, 96, 0xFFBFA98E, false);
        Component permanent = Component.literal("PERMANENT TOOL SLOT");
        g.text(font, permanent, left + 12, 124, 0xFFE5C49A, false);
        Component autoReturn = Component.literal("AUTO RETURN  ·  Toggle each occupied belt slot");
        g.text(font, autoReturn, left + 12, 158, 0xFFE5C49A, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}