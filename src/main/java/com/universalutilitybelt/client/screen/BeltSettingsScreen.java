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
        if (stack.isEmpty()) return Component.literal((slot + 1) + ". Empty");
        String status = BeltClientConfig.autoReturn(slot) ? "ON" : "OFF";
        return Component.literal((slot + 1) + ". " + stack.getHoverName().getString() + " — Auto Return: " + status);
    }

    @Override
    protected void init() {
        int center = width / 2;
        int startY = Math.max(143, height / 2 - 82);
        // Tighten the rows on short screens so the Done button stays visible.
        int rowStep = Math.min(18, (height - startY - 24) / 9);
        int settingGap = 3;
        int powerWidth = 22;
        int settingWidth = Math.min(90, Math.max(64, (width - 24 - powerWidth - settingGap * 3) / 3));
        int groupWidth = powerWidth + settingGap + settingWidth * 3 + settingGap * 2;
        int settingStart = center - groupWidth / 2;
        addRenderableWidget(Button.builder(powerLabel(), b -> {
            boolean enabled = !BeltClientConfig.beltEnabled();
            UniversalUtilityBeltClient.setBeltEnabled(enabled);
            b.setMessage(powerLabel());
        }).bounds(settingStart, 55, powerWidth, 20).build());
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
        addRenderableWidget(Button.builder(cropProtectionLabel(), b -> {
            BeltClientConfig.setProtectGrowingCrops(!BeltClientConfig.protectGrowingCrops());
            b.setMessage(cropProtectionLabel());
        }).bounds(center - 100, 120, 200, 20).build());
        addRenderableWidget(Button.builder(permanentToolLabel(), b -> {
            boolean enabling = !BeltClientConfig.permanentToolSlotEnabled();
            if (enabling && !canClearHotbarSlot(BeltClientConfig.permanentToolSlot())) {
                showNoInventoryRoom();
                return;
            }
            BeltClientConfig.setPermanentToolSlotEnabled(enabling);
            sendPermanentToolSettings();
            b.setMessage(permanentToolLabel());
        }).bounds(center - 145, 98, 170, 20).build());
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
        for (int i = 0; i < 9; i++) {
            final int slot = i;
            ItemStack stack = beltInventory == null ? ItemStack.EMPTY : beltInventory.getItem(i).copy();
            Button button = addRenderableWidget(Button.builder(slotLabel(slot, stack), b -> {
                boolean enabled = !BeltClientConfig.autoReturn(slot);
                BeltClientConfig.setAutoReturn(slot, enabled);
                if (Minecraft.getInstance().player != null)
                    ClientPlayNetworking.send(new SetAutoReturnPayload(slot, enabled));
                b.setMessage(slotLabel(slot, stack));
            }).bounds(center - 145, startY + i * rowStep, 290, rowStep - 1).build());
            button.active = !stack.isEmpty();
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),
                b -> Minecraft.getInstance().gui.setScreen(parent))
                .bounds(center - 100, startY + 9 * rowStep + 2, 200, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        g.text(font, title, width / 2 - font.width(title) / 2, 12, 0xFFFFFFFF, true);
        Component hint = Component.literal("Power off to pause belt automation while building. Configure automatic tools, right-click tools, spyglass, and Auto Return below.");
        g.text(font, hint, width / 2 - font.width(hint) / 2, 30, 0xFFCCCCCC, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}