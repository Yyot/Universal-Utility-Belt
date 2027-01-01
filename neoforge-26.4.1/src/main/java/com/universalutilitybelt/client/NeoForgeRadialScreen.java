package com.universalutilitybelt.client;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Animated NeoForge port of the nine-position utility belt radial selector. */
public final class NeoForgeRadialScreen extends Screen {
    private final NeoForgeBeltInventory inventory;
    private static final int RADIUS = 82, BOX = 38, WHEEL_SIZE = 220;
    private static final float POP_SPEED = 4.5f, POP_STAGGER = 0.05f;
    private static final float GLIDE_SPEED = 10f, CLICKABLE_AT = 0.6f;
    private static int activeSlot = -1, activeHotbarSlot = -1;
    private final float[] angle = new float[8], progress = new float[8];
    private final boolean[] angleInitialized = new boolean[8];
    private final int[] drawX = new int[9], drawY = new int[9];
    private final boolean[] clickable = new boolean[9];
    private long lastNanos = -1L;
    private final long openedNanos = System.nanoTime();
    private double pointerX = -1, pointerY = -1;
    private boolean closing;
    private String closeReason = "screen_closed";
    private boolean closeLogged;
    private int lastHoveredSlot = -2;
    private String lastLayoutSignature = "";
    private boolean pendingDeposit;
    private int pendingDepositSlot = -1;
    private int pendingDepositContainerId = -1;

    private static final Identifier WHEEL = texture("radial_wheel");
    private static final Identifier POUCH = texture("radial_pouch");
    private static final Identifier POUCH_HOVER = texture("radial_pouch_hover");
    private static final Identifier BUCKLE = texture("radial_buckle");
    private static final Identifier BUCKLE_HOVER = texture("radial_buckle_hover");

    public NeoForgeRadialScreen(NeoForgeBeltInventory inventory) {
        super(Component.translatable("screen.universalutilitybelt.radial"));
        this.inventory = inventory;
        Minecraft client = Minecraft.getInstance();
        if (activeSlot >= 0 && client.player != null
                && client.player.getInventory().getSelectedSlot() != activeHotbarSlot) {
            activeSlot = -1;
            activeHotbarSlot = -1;
        }
    }

    /** Clears hotbar-linked radial selection state when the client session ends. */
    public static void resetSessionState() {
        activeSlot = -1;
        activeHotbarSlot = -1;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean keyReleased(KeyEvent event) {
        if (NeoForgeClientEvents.radialMenuMatches(event)) {
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                    "KEY_RELEASE matched radial binding; closing wheel");
            beginClosing("radial_key_released");
            return true;
        }
        return super.keyReleased(event);
    }

    private int centerX() { return width / 2; }
    private int centerY() { return height / 2; }
    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("universalutilitybelt", "textures/gui/" + name + ".png");
    }
    private static void draw(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int size) {
        graphics.blit(GuiPipeline.TEXTURED, texture, x, y, 0, 0, size, size, size, size, size, size);
    }
    private static void tag(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, 0xB0301810);
        graphics.fill(left, top, right, top + 1, 0xFFB87232);
        graphics.fill(left, bottom - 1, right, bottom, 0xFFB87232);
    }
    private static float easeOutBack(float t) {
        float c1 = 1.70158f, c3 = c1 + 1f, u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }
    private static float wrapToPi(float value) {
        while (value > Math.PI) value -= (float)(2 * Math.PI);
        while (value < -Math.PI) value += (float)(2 * Math.PI);
        return value;
    }
    private boolean canDepositIntoSlot(int slot, ItemStack carried) {
        if (carried.isEmpty() || carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem
                || slot < 0 || slot >= inventory.getContainerSize()
                || !inventory.canPlaceItem(slot, carried)) return false;
        ItemStack existing = inventory.getItem(slot);
        if (existing.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(existing, carried)
                && existing.getCount() < Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize());
    }

    private static String describeStack(ItemStack stack) {
        return stack.isEmpty() ? "empty"
                : stack.getHoverName().getString() + "x" + stack.getCount();
    }

    private String describePouches(NeoForgeBeltInventory belt) {
        StringBuilder out = new StringBuilder("[");
        for (int slot = 0; slot < belt.getContainerSize(); slot++) {
            if (slot > 0) out.append(", ");
            out.append(slot + 1).append('=').append(describeStack(belt.getItem(slot)));
        }
        return out.append(']').toString();
    }

    private ItemStack depositCandidateForSlot(Minecraft client, int slot) {
        if (client.player == null) return ItemStack.EMPTY;
        ItemStack hotbar = client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());
        return canDepositIntoSlot(slot, hotbar) ? hotbar : ItemStack.EMPTY;
    }

    private void logHoverAndLayout(Minecraft client) {
        int hovered = -1;
        for (int i = 0; i < 9; i++) {
            int x = drawX[i], y = drawY[i];
            if (clickable[i] && pointerX >= x && pointerX < x + BOX
                    && pointerY >= y && pointerY < y + BOX) {
                hovered = i;
                break;
            }
        }
        if (hovered != lastHoveredSlot) {
            lastHoveredSlot = hovered;
            String detail = hovered < 0 ? ""
                    : " item=" + describeStack(inventory.getItem(hovered))
                    + " depositCandidate=" + describeStack(depositCandidateForSlot(client, hovered));
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                    "HOVER slot=" + (hovered < 0 ? "none" : hovered + 1)
                            + " mouse=" + pointerX + "," + pointerY + detail);
        }

        StringBuilder visible = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            if (i < 8 && progress[i] <= 0f) continue;
            if (visible.length() > 0) visible.append(';');
            visible.append(i + 1).append(':').append(clickable[i] ? "clickable" : "disabled")
                    .append(':').append(describeStack(
                            i < inventory.getContainerSize() ? inventory.getItem(i) : ItemStack.EMPTY));
        }
        String signature = visible.toString();
        if (!signature.equals(lastLayoutSignature)) {
            lastLayoutSignature = signature;
            int selectedHotbar = client.player == null ? -1 : client.player.getInventory().getSelectedSlot();
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                    "LAYOUT center=" + centerX() + "," + centerY()
                            + " activeSlot=" + activeSlot
                            + " selectedHotbar=" + selectedHotbar
                            + " visibleSlots={" + signature + "}");
        }
    }

    private void logClose(String reason) {
        if (closeLogged) return;
        closeLogged = true;
        Minecraft client = Minecraft.getInstance();
        int selectedHotbar = client.player == null ? -1 : client.player.getInventory().getSelectedSlot();
        ItemStack selectedItem = client.player == null ? ItemStack.EMPTY
                : client.player.getInventory().getItem(selectedHotbar);
        ItemStack cursor = client.player == null ? ItemStack.EMPTY : client.player.containerMenu.getCarried();
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                "CLOSE reason=" + reason
                        + " activeSlot=" + activeSlot
                        + " activeHotbarSlot=" + activeHotbarSlot
                        + " selectedHotbar=" + selectedHotbar
                        + " selectedItem=" + describeStack(selectedItem)
                        + " cursor=" + describeStack(cursor)
                        + " belt=" + describePouches(inventory)
                        + " elapsedMs=" + ((System.nanoTime() - openedNanos) / 1_000_000L));
    }

    @Override
    public void onClose() {
        logClose(closing ? closeReason : "screen_closed");
        super.onClose();
    }

    private boolean canDeposit(ItemStack carried) {
        if (carried.isEmpty() || carried.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) return false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (canDepositIntoSlot(i, carried)) return true;
        }
        return false;
    }

    public static void onDepositResult(int containerId, int slot, boolean success) {
        Minecraft client = Minecraft.getInstance();
        if (client.gui.screen() instanceof NeoForgeRadialScreen screen)
            screen.handleDepositResult(containerId, slot, success);
    }

    private void handleDepositResult(int containerId, int slot, boolean success) {
        if (!pendingDeposit || pendingDepositSlot != slot
                || pendingDepositContainerId != containerId) return;
        pendingDeposit = false;
        pendingDepositSlot = -1;
        pendingDepositContainerId = -1;
        inventory.refreshFromOwner();
        Minecraft client = Minecraft.getInstance();
        ItemStack selectedItem = client.player == null ? ItemStack.EMPTY
                : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());
        ItemStack cursor = client.player == null ? ItemStack.EMPTY : client.player.containerMenu.getCarried();
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                success ? com.universalutilitybelt.NeoForgeBeltDebugLog.Level.SUCCESS
                        : com.universalutilitybelt.NeoForgeBeltDebugLog.Level.WARNING,
                "Radial", "SERVER_DEPOSIT_RESULT pouch=" + (slot + 1)
                        + " result=" + (success ? "accepted" : "rejected")
                        + " selectedItem=" + describeStack(selectedItem)
                        + " cursor=" + describeStack(cursor)
                        + " belt=" + describePouches(inventory));
        if (success) beginClosing("deposit_success");
    }

    private void beginClosing(String reason) {
        if (closing) return;
        closing = true;
        closeReason = reason;
        lastHoveredSlot = -2;
        com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                "CLOSE_ANIMATION start reason=" + reason);
    }

    private void updateLayout(ItemStack carried) {
        inventory.refreshFromOwner();
        long now = System.nanoTime();
        float dt = lastNanos < 0 ? 0f : Math.min(0.1f, (now - lastNanos) / 1_000_000_000f);
        lastNanos = now;
        float elapsed = (now - openedNanos) / 1_000_000_000f;

        int dropSlot = -1;
        if (!closing && canDeposit(carried)) {
            for (int i = 0; i < Math.min(8, inventory.getContainerSize()); i++) {
                if (inventory.getItem(i).isEmpty() && canDepositIntoSlot(i, carried)) {
                    dropSlot = i;
                    break;
                }
            }
            boolean outerPouchesFull = inventory.getContainerSize() >= 8;
            for (int i = 0; i < 8 && outerPouchesFull; i++)
                outerPouchesFull = !inventory.getItem(i).isEmpty();
            if (dropSlot < 0 && outerPouchesFull && inventory.getContainerSize() > 8
                    && inventory.getItem(8).isEmpty() && canDepositIntoSlot(8, carried)) {
                dropSlot = 8;
            }
        }

        boolean[] wanted = new boolean[8];
        int[] rank = new int[8];
        int count = 0;
        for (int i = 0; i < 8; i++) {
            wanted[i] = !closing && i < inventory.getContainerSize()
                    && (!inventory.getItem(i).isEmpty() || i == dropSlot);
            rank[i] = wanted[i] ? count++ : -1;
        }
        for (int i = 0; i < 8; i++) {
            if (wanted[i]) {
                float target = (float)(-Math.PI / 2 + 2 * Math.PI * rank[i] / count);
                if (!angleInitialized[i]) {
                    angle[i] = target;
                    angleInitialized[i] = true;
                } else {
                    angle[i] += wrapToPi(target - angle[i]) * Math.min(1f, dt * GLIDE_SPEED);
                }
            }
            float goal = wanted[i] && elapsed >= rank[i] * POP_STAGGER ? 1f : 0f;
            float step = dt * POP_SPEED;
            progress[i] += Math.max(-step, Math.min(step, goal - progress[i]));
            if (!wanted[i] && progress[i] <= 0f) angleInitialized[i] = false;
            float radius = progress[i] <= 0f ? 0f : RADIUS * easeOutBack(Math.min(1f, progress[i]));
            drawX[i] = centerX() + (int)(Math.cos(angle[i]) * radius) - BOX / 2;
            drawY[i] = centerY() + (int)(Math.sin(angle[i]) * radius) - BOX / 2;
            clickable[i] = wanted[i] && progress[i] >= CLICKABLE_AT;
        }
        drawX[8] = centerX() - BOX / 2;
        drawY[8] = centerY() - BOX / 2;
        clickable[8] = inventory.getContainerSize() > 8;
    }

    @Override public void mouseMoved(double mouseX, double mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
    }

        @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        Minecraft client = Minecraft.getInstance();
        ItemStack carried = client.player == null ? ItemStack.EMPTY
                : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());
        updateLayout(carried);
        if (!closing) logHoverAndLayout(client);
        if (closing) {
            boolean collapsed = true;
            for (int i = 0; i < 8; i++) if (progress[i] > 0.001f) { collapsed = false; break; }
            if (collapsed) {
                client.gui.setScreen(null);
                return;
            }
        }
        draw(graphics, WHEEL, centerX() - WHEEL_SIZE / 2, centerY() - WHEEL_SIZE / 2, WHEEL_SIZE);
        // Match Fabric ordering: outer pouches first, then the center buckle hub.
        for (int i = 0; i < 9; i++) {
            if (i < 8 && progress[i] <= 0f) continue;
            int x = drawX[i], y = drawY[i];
            boolean hovered = clickable[i] && pointerX >= x && pointerX < x + BOX
                    && pointerY >= y && pointerY < y + BOX;
            Identifier frame = i == 8
                    ? (hovered ? BUCKLE_HOVER : BUCKLE)
                    : (hovered ? POUCH_HOVER : POUCH);
            draw(graphics, frame, x, y, BOX);
            // Only show outer pouch contents once the pouch has mostly popped out.
            if (i < 8 && progress[i] < CLICKABLE_AT) continue;
            ItemStack stack = i < inventory.getContainerSize() ? inventory.getItem(i) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 11, y + 13);
                graphics.itemDecorations(this.font, stack, x + 11, y + 13);
            }
        }

        Component header = Component.literal("✦  UTILITY BELT  ✦").withStyle(ChatFormatting.GOLD);
        int titleWidth = font.width(header), titleY = centerY() - RADIUS - 42;
        tag(graphics, centerX() - titleWidth / 2 - 8, titleY - 4,
                centerX() + titleWidth / 2 + 8, titleY + 12);
        graphics.text(font, header, centerX() - titleWidth / 2, titleY, 0xFFFFFFFF, true);

        Component hint = carried.isEmpty()
                ? Component.literal("Left-click: take tool · Right-click: borrow tool")
                : Component.literal("Left-click: empty hand to take tool · Right-click: borrow tool");
        // Keep the held-item icon and hint positioned exactly like Fabric.
        int iconSpace = carried.isEmpty() ? 0 : 20;
        int textWidth = this.font.width(hint) + iconSpace, left = centerX() - textWidth / 2;
        int hintY = centerY() + RADIUS + 30;
        tag(graphics, left - 6, hintY - 6, left + textWidth + 6, hintY + 14);
        if (!carried.isEmpty()) {
            graphics.item(carried, left, hintY - 4);
            graphics.itemDecorations(this.font, carried, left, hintY - 4);
        }
        graphics.text(this.font, hint, left + iconSpace, hintY, 0xFFFFFFFF, true);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (closing) return true;
        inventory.refreshFromOwner();
        int mx = (int) event.x(), my = (int) event.y();
        for (int i = 0; i < 9; i++) {
            int x = drawX[i], y = drawY[i];
            if (!clickable[i] || mx < x || mx >= x + BOX || my < y || my >= y + BOX) continue;

            Minecraft client = Minecraft.getInstance();
            CombatProtectionHandler.manualOverride();
            ItemStack carried = client.player == null ? ItemStack.EMPTY
                    : client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());
            com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                    com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                    "CLICK button=" + event.button() + " mouse=" + mx + "," + my
                            + " pouch=" + (i + 1)
                            + " selectedHotbar=" + (client.player == null ? -1 : client.player.getInventory().getSelectedSlot())
                            + " selectedItem=" + describeStack(carried)
                            + " cursor=" + describeStack(client.player == null ? ItemStack.EMPTY : client.player.containerMenu.getCarried())
                            + " belt=" + describePouches(inventory));

            // Left-click an empty pouch to deposit an eligible selected-hotbar stack.
            if (event.button() == 1 && !carried.isEmpty()
                    && inventory.getItem(i).isEmpty() && canDepositIntoSlot(i, carried)) {
                if (!pendingDeposit) {
                    pendingDeposit = true;
                    pendingDepositSlot = i;
                    pendingDepositContainerId = client.player == null ? -1 : client.player.containerMenu.containerId;
                    com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                            com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                            "ACTION=deposit request source=selected_hotbar item=" + carried.getHoverName().getString()
                                    + " pouch=" + (i + 1)
                                    + " selectedHotbar=" + client.player.getInventory().getSelectedSlot()
                                    + " cursor=" + client.player.containerMenu.getCarried().getHoverName().getString()
                                    + " menu=" + pendingDepositContainerId);
                    NeoForgeClientNetwork.depositToBeltSlot(i);
                }
                return true;
            }

            // Left-click permanently swaps any occupied pouch, including the buckle.
            if (event.button() == 1 && !inventory.getItem(i).isEmpty()) {
                com.universalutilitybelt.NeoForgeBeltDebugLog.add(
                        com.universalutilitybelt.NeoForgeBeltDebugLog.Level.INFO, "Radial",
                        "ACTION=permanent_swap pouch=" + (i + 1)
                                + " beltItem=" + inventory.getItem(i).getHoverName().getString()
                                + " selectedHotbar=" + (client.player == null ? -1
                                : client.player.getInventory().getSelectedSlot())
                                + " displaced=" + (client.player == null ? "empty"
                                : client.player.getInventory().getSelectedItem().getHoverName().getString()));
                NeoForgeClientNetwork.swapBeltSlot(i);
                beginClosing("permanent_swap");
                return true;
            }

            // Right-click any occupied pouch, including the buckle, to borrow it.
            if (event.button() == 3 && !inventory.getItem(i).isEmpty()) {
                NeoForgeClientNetwork.toggleBeltSlot(i, event.hasShiftDown());
                activeSlot = i;
                activeHotbarSlot = client.player == null ? -1 : client.player.getInventory().getSelectedSlot();
                beginClosing("borrow");
                return true;
            }

            if (i == activeSlot) {
                NeoForgeClientNetwork.toggleBeltSlot(i, event.hasShiftDown());
                activeSlot = -1;
                activeHotbarSlot = -1;
            }
            beginClosing("pouch_click");
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
