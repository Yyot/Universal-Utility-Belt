package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeBeltMenu;
import com.universalutilitybelt.NeoForgeContent;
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

public final class NeoForgeBeltSettingsScreen extends Screen {
    private final Screen parent;
    private NeoForgeBeltInventory beltInventory;

    public NeoForgeBeltSettingsScreen(Screen parent) {
        super(Component.translatable("screen.universalutilitybelt.settings"));
        this.parent = parent;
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
                style.withColor(NeoForgeClientConfig.beltEnabled() ? ON_TEXT : OFF_TEXT));
    }
    private Component toolUseLabel() { return stateLabel("Right-Click Tools", NeoForgeClientConfig.beltToolUse()); }
    private Component spyglassLabel() { return stateLabel("Spyglass", NeoForgeClientConfig.spyglass()); }
    private Component cropProtectionLabel() { return stateLabel("Protect Growing Crops", NeoForgeClientConfig.protectGrowingCrops()); }
    private Component permanentToolLabel() { return stateLabel("Permanent Tool", NeoForgeClientConfig.permanentToolSlotEnabled()); }
    private Component dirtToolLabel() {
        boolean shovel = NeoForgeClientConfig.dirtRightClickShovel();
        return Component.literal("Dirt Tool: ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal("Shovel").withStyle(style ->
                        style.withColor(shovel ? VALUE_TEXT : STANDARD_TEXT)))
                .append(Component.literal(" / ").withStyle(style -> style.withColor(STANDARD_TEXT)))
                .append(Component.literal("Hoe").withStyle(style ->
                        style.withColor(shovel ? STANDARD_TEXT : VALUE_TEXT)));
    }
    private Component permanentSlotLabel() {
        return Component.literal("Hotbar Slot: ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal(String.valueOf(NeoForgeClientConfig.permanentToolSlot() + 1))
                        .withStyle(style -> style.withColor(VALUE_TEXT)));
    }
    private static Component spyglassDelayLabel() {
        return Component.literal("Spyglass Hold Delay: ").withStyle(style -> style.withColor(STANDARD_TEXT))
                .append(Component.literal(String.format(java.util.Locale.ROOT, "%.1fs",
                        NeoForgeClientConfig.spyglassDelayTicks() / 20.0))
                        .withStyle(style -> style.withColor(VALUE_TEXT)));
    }
    private void sendUseOptions() {
        if (Minecraft.getInstance().player != null)
            NeoForgeClientNetwork.setUseOptions(NeoForgeClientConfig.beltToolUse(), NeoForgeClientConfig.spyglass(), NeoForgeClientConfig.dirtRightClickShovel());
    }

    private void sendPermanentToolSettings() {
        if (Minecraft.getInstance().player != null)
            NeoForgeClientNetwork.setPermanentToolSlot(NeoForgeClientConfig.permanentToolSlotEnabled(), NeoForgeClientConfig.permanentToolSlot());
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
        String status = NeoForgeClientConfig.autoReturn(slot) ? "ON" : "OFF";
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
                        style.withColor(NeoForgeClientConfig.autoReturn(slot) ? ON_TEXT : OFF_TEXT)));
    }

    @Override
    protected void init() {
        ItemStack beltStack = Minecraft.getInstance().player == null ? ItemStack.EMPTY
                : NeoForgeBeltMenu.findBeltStack(Minecraft.getInstance().player);
        beltInventory = beltStack.isEmpty() ? null : new NeoForgeBeltInventory(beltStack);

        int center = width / 2;
        int settingGap = 3;
        int powerWidth = 22;
        int settingWidth = Math.min(90, Math.max(64, (width - 24 - powerWidth - settingGap * 3) / 3));
        int groupWidth = powerWidth + settingGap + settingWidth * 3 + settingGap * 2;
        int settingStart = center - groupWidth / 2;

        addRenderableWidget(Button.builder(powerLabel(), b -> {
            NeoForgeClientEvents.setPowerEnabled(!NeoForgeClientConfig.beltEnabled());
            b.setMessage(powerLabel());
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.literal("Power: " + (NeoForgeClientConfig.beltEnabled() ? "ON" : "OFF"))));
        }).bounds(settingStart, 55, powerWidth, 20).tooltip(
                net.minecraft.client.gui.components.Tooltip.create(
                        Component.literal("Power: " + (NeoForgeClientConfig.beltEnabled() ? "ON" : "OFF"))))
                .build());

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
            @Override protected void updateMessage() {
                setMessage(spyglassDelayLabel());
            }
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
        }).bounds(center - 145, 98, 170, 20).tooltip(
                net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "Permanent Tool affects automatic mining-tool selection only. Manual borrowing uses your selected hotbar slot. Per-pouch Auto Return returns it when you switch away only while master Power is ON; with Auto Return OFF or master Power OFF, it stays until you return it."))).build());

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

        addRenderableWidget(Button.builder(cropProtectionLabel(), b -> {
            NeoForgeClientConfig.setProtectGrowingCrops(!NeoForgeClientConfig.protectGrowingCrops());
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
                boolean enabled = !NeoForgeClientConfig.autoReturn(slot);
                NeoForgeClientConfig.setAutoReturn(slot, enabled);
                if (Minecraft.getInstance().player != null)
                    NeoForgeClientNetwork.setAutoReturn(slot, enabled);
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
