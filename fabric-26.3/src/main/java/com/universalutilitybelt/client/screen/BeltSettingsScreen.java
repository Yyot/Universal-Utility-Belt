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

    private static final int ON_TEXT = 0x55FF55;
    private static final int OFF_TEXT = 0xFF5555;
    private static final int VALUE_TEXT = 0xFFFF55;
    private static final int STANDARD_TEXT = 0xFFFFFF;
    private static final int MUTED_TEXT = 0xAAAAAA;
    private static final int HEADER_TEXT = 0xFFAA00;

    private Component stateLabel(String name, boolean enabled) {
        return Component.literal(name + ": ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal(enabled ? "ON" : "OFF")
                        .withStyle(style -> style.withColor(enabled ? ON_TEXT : OFF_TEXT)));
    }
    private Component powerLabel() {
        return Component.literal("⏻").withStyle(style ->
                style.withColor(BeltClientConfig.beltEnabled() ? ON_TEXT : OFF_TEXT));
    }
    private Component toolUseLabel() { return stateLabel("Right-Click Tools", BeltClientConfig.beltToolUse()); }
    private Component spyglassLabel() { return stateLabel("Spyglass", BeltClientConfig.spyglass()); }
    private Component cropProtectionLabel() { return stateLabel("Protect Growing Crops", BeltClientConfig.protectGrowingCrops()); }
    private Component permanentToolLabel() { return stateLabel("Permanent Tool", BeltClientConfig.permanentToolSlotEnabled()); }
    private Component dirtToolLabel() {
        boolean shovel = BeltClientConfig.dirtRightClickShovel();
        return Component.literal("Dirt Tool: ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal("Shovel").withStyle(style ->
                        style.withColor(shovel ? VALUE_TEXT : STANDARD_TEXT)))
                .append(Component.literal(" / ").withStyle(style -> style.withColor(STANDARD_TEXT)))
                .append(Component.literal("Hoe").withStyle(style ->
                        style.withColor(shovel ? STANDARD_TEXT : VALUE_TEXT)));
    }
    private Component permanentSlotLabel() {
        return Component.literal("Hotbar Slot: ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal(String.valueOf(BeltClientConfig.permanentToolSlot() + 1))
                        .withStyle(style -> style.withColor(VALUE_TEXT)));
    }
    private static Component spyglassDelayLabel() {
        return Component.literal("Spyglass Hold Delay: ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal(String.format(java.util.Locale.ROOT, "%.1fs",
                        BeltClientConfig.spyglassDelayTicks() / 20.0))
                        .withStyle(style -> style.withColor(VALUE_TEXT)));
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
        return Component.literal(prefix + item + "  ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal(status).withStyle(style ->
                        style.withColor(BeltClientConfig.autoReturn(slot) ? ON_TEXT : OFF_TEXT)));
    }

    @Override
    protected void init() {
        int center = width / 2;
        int settingGap = 3;
        int powerWidth = 22;
        int settingWidth = Math.min(90, Math.max(64, (width - 24 - powerWidth - settingGap * 3) / 3));
        int groupWidth = powerWidth + settingGap + settingWidth * 3 + settingGap * 2;
        int settingStart = center - groupWidth / 2;

        addRenderableWidget(Button.builder(powerLabel(), b -> {
            UniversalUtilityBeltClient.setBeltEnabled(!BeltClientConfig.beltEnabled());
            b.setMessage(powerLabel());
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.literal("Power: " + (BeltClientConfig.beltEnabled() ? "ON" : "OFF"))));
        }).bounds(settingStart, 55, powerWidth, 20).tooltip(
                net.minecraft.client.gui.components.Tooltip.create(
                        Component.literal("Power: " + (BeltClientConfig.beltEnabled() ? "ON" : "OFF"))))
                .build());

        int togglesStart = settingStart + powerWidth + settingGap;
        addRenderableWidget(Button.builder(toolUseLabel(), b -> {
            BeltClientConfig.setBeltToolUse(!BeltClientConfig.beltToolUse());
            sendUseOptions();
            b.setMessage(toolUseLabel());
        }).bounds(togglesStart, 55, settingWidth, 20).build());

        addRenderableWidget(Button.builder(spyglassLabel(), b -> {
            BeltClientConfig.setSpyglass(!BeltClientConfig.spyglass());
            sendUseOptions();
            b.setMessage(spyglassLabel());
        }).bounds(togglesStart + settingWidth + settingGap, 55, settingWidth, 20).build());

        addRenderableWidget(Button.builder(dirtToolLabel(), b -> {
            BeltClientConfig.setDirtRightClickShovel(!BeltClientConfig.dirtRightClickShovel());
            sendUseOptions();
            b.setMessage(dirtToolLabel());
        }).bounds(togglesStart + (settingWidth + settingGap) * 2, 55, settingWidth, 20).build());

        addRenderableWidget(new AbstractSliderButton(center - 100, 76, 200, 18,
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
        }).bounds(center - 145, 98, 170, 20).tooltip(
                net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "Permanent Tool affects automatic mining-tool selection only. Manual borrowing uses your selected hotbar slot. Per-pouch Auto Return returns it when you switch away only while master Power is ON; with Auto Return OFF or master Power OFF, it stays until you return it."))).build());

        addRenderableWidget(Button.builder(permanentSlotLabel(), b -> {
            int nextSlot = (BeltClientConfig.permanentToolSlot() + 1) % 9;
            if (BeltClientConfig.permanentToolSlotEnabled() && !canClearHotbarSlot(nextSlot)) {
                showNoInventoryRoom();
                return;
            }
            BeltClientConfig.setPermanentToolSlot(nextSlot);
            sendPermanentToolSettings();
            b.setMessage(permanentSlotLabel());
        }).bounds(center + 28, 98, 117, 20).build());

        addRenderableWidget(Button.builder(cropProtectionLabel(), b -> {
            BeltClientConfig.setProtectGrowingCrops(!BeltClientConfig.protectGrowingCrops());
            b.setMessage(cropProtectionLabel());
        }).bounds(center - 145, 122, 170, 18).build());

        addRenderableWidget(Button.builder(Component.literal("\u2620 Combat Settings"),
                b -> Minecraft.getInstance().gui.setScreen(
                        new com.universalutilitybelt.client.CombatSettingsScreen(this)))
                .bounds(center + 28, 122, 117, 18).build());

        int gridWidth = Math.min(450, width - 32);
        int gridGap = 4;
        int gridButtonWidth = (gridWidth - gridGap * 2) / 3;
        int gridStartX = center - gridWidth / 2;
        int gridStartY = 148;
        int gridRowStep = 24;

        for (int i = 0; i < 9; i++) {
            final int slot = i;
            int column = i % 3;
            int row = i / 3;
            ItemStack stack = beltInventory == null ? ItemStack.EMPTY : beltInventory.getItem(i).copy();
            Button button = addRenderableWidget(Button.builder(slotLabel(slot, stack, gridButtonWidth - 12), b -> {
                boolean enabled = !BeltClientConfig.autoReturn(slot);
                BeltClientConfig.setAutoReturn(slot, enabled);
                if (Minecraft.getInstance().player != null)
                    ClientPlayNetworking.send(new SetAutoReturnPayload(slot, enabled));
                b.setMessage(slotLabel(slot, stack, gridButtonWidth - 12));
            }).bounds(gridStartX + column * (gridButtonWidth + gridGap),
                    gridStartY + row * gridRowStep, gridButtonWidth, 20).build());
            // From Mod Menu there is no live belt inventory to inspect; keep all
            // per-slot options configurable even when the player is not wearing the belt.
            button.active = beltInventory == null || !stack.isEmpty();
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.done"),
                b -> Minecraft.getInstance().gui.setScreen(parent))
                .bounds(center - 100, gridStartY + 3 * gridRowStep + 4, 200, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        Component title = Component.translatable("screen.universalutilitybelt.settings")
                .withStyle(style -> style.withColor(HEADER_TEXT));
        g.text(font, title, width / 2 - font.width(title) / 2, 12, 0xFFFFFFFF, true);
        Component hint = Component.literal(
                "Power, tool settings, and Auto Return controls. Enabled options are yellow.")
                .withStyle(style -> style.withColor(MUTED_TEXT));
        g.text(font, hint, width / 2 - font.width(hint) / 2, 30, 0xFFCCCCCC, false);
        Component credit = Component.literal("Made by Yyot ©");
        g.text(font, credit, width - font.width(credit) - 6, height - 12, 0xFF505050, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
