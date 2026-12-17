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

    private static final int MINECRAFT_YELLOW = 0xFFFF55;
    private static final int STANDARD_TEXT = 0xFFFFFF;
    private static final int SECTION_TEXT = 0xAAAAAA;

    private Component stateLabel(String name, boolean enabled) {
        return Component.literal(name + ": " + (enabled ? "ON" : "OFF"))
                .withStyle(style -> style.withColor(enabled ? MINECRAFT_YELLOW : STANDARD_TEXT));
    }
    private Component powerLabel() {
        return Component.literal("⏻").withStyle(style ->
                style.withColor(BeltClientConfig.beltEnabled() ? MINECRAFT_YELLOW : STANDARD_TEXT));
    }
    private Component toolUseLabel() { return stateLabel("Manual Tool Use", BeltClientConfig.beltToolUse()); }
    private Component spyglassLabel() { return stateLabel("Spyglass", BeltClientConfig.spyglass()); }
    private Component cropProtectionLabel() { return stateLabel("Protect Growing Crops", BeltClientConfig.protectGrowingCrops()); }
    private Component permanentToolLabel() { return stateLabel("Permanent Tool", BeltClientConfig.permanentToolSlotEnabled()); }
    private Component dirtToolLabel() {
        boolean shovel = BeltClientConfig.dirtRightClickShovel();
        return Component.literal("Dirt Tool: ").append(
                Component.literal("Shovel").withStyle(style -> style.withColor(shovel ? MINECRAFT_YELLOW : STANDARD_TEXT)))
                .append(Component.literal(" / "))
                .append(Component.literal("Hoe").withStyle(style -> style.withColor(shovel ? STANDARD_TEXT : MINECRAFT_YELLOW)));
    }
    private Component permanentSlotLabel() { return Component.literal("Hotbar Slot: " + (BeltClientConfig.permanentToolSlot() + 1)); }
    private static Component spyglassDelayLabel() {
        return Component.literal(String.format(java.util.Locale.ROOT, "Spyglass Hold Delay: %.1fs",
                BeltClientConfig.spyglassDelayTicks() / 20.0));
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

    private Component slotLabel(int slot, ItemStack stack, int maxTextWidth) {
        String item = stack.isEmpty() ? "Empty" : stack.getHoverName().getString();
        String prefix = (slot + 1) + "  ";
        String status = BeltClientConfig.autoReturn(slot) ? "ON" : "OFF";
        while (!item.isEmpty() && font.width(prefix + item + "  " + status) > maxTextWidth) {
            item = item.substring(0, item.length() - 1);
        }
        if (item.length() < (stack.isEmpty() ? 5 : stack.getHoverName().getString().length())) {
            while (!item.isEmpty() && font.width(prefix + item + "…" + "  " + status) > maxTextWidth)
                item = item.substring(0, item.length() - 1);
            item += "…";
        }
        return Component.literal(prefix + item + "  ")
                .append(Component.literal(status).withStyle(style ->
                        style.withColor(BeltClientConfig.autoReturn(slot) ? MINECRAFT_YELLOW : STANDARD_TEXT)));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(480, width - 24);
        int left = (width - panelWidth) / 2;
        int innerLeft = left + 8;
        int innerWidth = panelWidth - 16;
        int gap = 6;
        int halfWidth = (innerWidth - gap) / 2;
        int thirdWidth = (innerWidth - gap * 2) / 3;
        int row1 = 58;
        int row2 = 84;
        int sliderY = 132;
        int permanentY = 178;
        int autoStartY = 222;
        int autoStep = 23;

        addRenderableWidget(Button.builder(powerLabel(), b -> {
            UniversalUtilityBeltClient.setBeltEnabled(!BeltClientConfig.beltEnabled());
            b.setMessage(powerLabel());
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.literal("Power: " + (BeltClientConfig.beltEnabled() ? "ON" : "OFF"))));
        }).bounds(innerLeft, row1, 28, 20).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.literal("Power: " + (BeltClientConfig.beltEnabled() ? "ON" : "OFF")))).build());

        addRenderableWidget(Button.builder(toolUseLabel(), b -> {
            BeltClientConfig.setBeltToolUse(!BeltClientConfig.beltToolUse());
            sendUseOptions();
            b.setMessage(toolUseLabel());
        }).bounds(innerLeft + 28 + gap, row1, (innerWidth - 28 - gap * 2) / 2, 20).build());

        addRenderableWidget(Button.builder(spyglassLabel(), b -> {
            BeltClientConfig.setSpyglass(!BeltClientConfig.spyglass());
            sendUseOptions();
            b.setMessage(spyglassLabel());
        }).bounds(innerLeft + 28 + gap + (innerWidth - 28 - gap * 2) / 2 + gap,
                row1, (innerWidth - 28 - gap * 2) / 2, 20).build());

        addRenderableWidget(Button.builder(dirtToolLabel(), b -> {
            BeltClientConfig.setDirtRightClickShovel(!BeltClientConfig.dirtRightClickShovel());
            sendUseOptions();
            b.setMessage(dirtToolLabel());
        }).bounds(innerLeft, row2, halfWidth, 20).build());

        addRenderableWidget(Button.builder(cropProtectionLabel(), b -> {
            BeltClientConfig.setProtectGrowingCrops(!BeltClientConfig.protectGrowingCrops());
            b.setMessage(cropProtectionLabel());
        }).bounds(innerLeft + halfWidth + gap, row2, halfWidth, 20).build());

        addRenderableWidget(new AbstractSliderButton(innerLeft + (innerWidth - 230) / 2,
                sliderY, 230, 20, spyglassDelayLabel(), BeltClientConfig.spyglassDelayTicks() / 40.0) {
            @Override protected void updateMessage() { setMessage(spyglassDelayLabel()); }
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
            Button button = addRenderableWidget(Button.builder(slotLabel(slot, stack, thirdWidth - 12), b -> {
                boolean enabled = !BeltClientConfig.autoReturn(slot);
                BeltClientConfig.setAutoReturn(slot, enabled);
                if (Minecraft.getInstance().player != null)
                    ClientPlayNetworking.send(new SetAutoReturnPayload(slot, enabled));
                b.setMessage(slotLabel(slot, stack, thirdWidth - 12));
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

        // Keep the screen close to vanilla settings: restrained white/gray labels,
        // clean section spacing, and no oversized decorative frame.
        Component title = Component.literal("UTILITY BELT SETTINGS");
        g.text(font, title, width / 2 - font.width(title) / 2, 14, STANDARD_TEXT, true);

        Component general = Component.literal("GENERAL");
        g.text(font, general, (width - Math.min(480, width - 24)) / 2 + 8, 42, SECTION_TEXT, false);

        Component delay = Component.literal("SPYGLASS");
        g.text(font, delay, width / 2 - font.width(delay) / 2, 115, SECTION_TEXT, false);

        Component permanent = Component.literal("PERMANENT TOOL SLOT");
        g.text(font, permanent, (width - Math.min(480, width - 24)) / 2 + 8, 161, SECTION_TEXT, false);

        Component autoReturn = Component.literal("AUTO RETURN");
        g.text(font, autoReturn, (width - Math.min(480, width - 24)) / 2 + 8, 205, SECTION_TEXT, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}