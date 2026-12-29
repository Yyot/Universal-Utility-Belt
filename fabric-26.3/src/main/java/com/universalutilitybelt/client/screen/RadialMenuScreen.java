package com.universalutilitybelt.client.screen;

import com.universalutilitybelt.client.CombatProtectionHandler;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.client.UniversalUtilityBeltClient;
import com.universalutilitybelt.client.BeltDebugLog;
import com.universalutilitybelt.network.ToggleActiveBeltSlotPayload;
import com.universalutilitybelt.network.SwapBeltSlotPayload;
import com.universalutilitybelt.network.DepositToBeltSlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import com.universalutilitybelt.UniversalUtilityBelt;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;

/** Nine-position radial utility selector. Clicking a segment swaps it into the main hand server-side. */
public class RadialMenuScreen extends Screen {
    private final BeltInventory inventory;
    private boolean pendingDeposit;
    private int lastHoveredSlot = -2;
    private String lastLayoutSignature = "";
    private boolean closeLogged;
    private boolean closing;
    private String closeReason = "action";
    private int pendingDepositSlot = -1;
    private int pendingDepositContainerId = -1;
    private static final int RADIUS = 82;
    private static final int BOX = 38;
    private static int activeSlot = -1;
    private static int activeHotbarSlot = -1;
    private static ItemStack activeStack = ItemStack.EMPTY;
    private static final String BORROWED_TRACKING_KEY = "universalutilitybelt_borrowed_id";

    private static boolean isTrackedBorrowed(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && !data.copyTag().getString(BORROWED_TRACKING_KEY).orElse("").isEmpty();
    }
    public RadialMenuScreen(BeltInventory inventory) {
        super(Component.translatable("screen.universalutilitybelt.radial"));
        this.inventory = inventory;
        Minecraft client = Minecraft.getInstance();
        BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                "OPEN selectedHotbar=" + (client.player == null ? -1 : client.player.getInventory().getSelectedSlot())
                        + " selectedItem=" + describeStack(client.player == null ? ItemStack.EMPTY
                        : client.player.getInventory().getSelectedItem())
                        + " cursor=" + describeStack(client.player == null ? ItemStack.EMPTY
                        : client.player.containerMenu.getCarried())
                        + " belt=" + describePouches(inventory));
        if (activeSlot >= 0 && client.player != null && client.player.getInventory().getSelectedSlot() != activeHotbarSlot) {
            activeSlot = -1;
            activeHotbarSlot = -1;
            activeStack = ItemStack.EMPTY;
        }
    }
    @Override public boolean isPauseScreen() { return false; }

    private static String describeStack(ItemStack stack) {
        return stack.isEmpty() ? "empty" : stack.getHoverName().getString() + " x" + stack.getCount();
    }

    private static String describePouches(BeltInventory belt) {
        StringBuilder result = new StringBuilder("[");
        for (int slot = 0; slot < belt.getContainerSize(); slot++) {
            if (slot > 0) result.append(", ");
            result.append(slot + 1).append('=').append(describeStack(belt.getItem(slot)));
        }
        return result.append(']').toString();
    }

    private void logClose(String reason) {
        if (closeLogged) return;
        closeLogged = true;
        Minecraft client = Minecraft.getInstance();
        BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                "CLOSE reason=" + reason + " selectedHotbar="
                        + (client.player == null ? -1 : client.player.getInventory().getSelectedSlot())
                        + " selectedItem=" + describeStack(client.player == null ? ItemStack.EMPTY
                        : client.player.getInventory().getSelectedItem())
                        + " cursor=" + describeStack(client.player == null ? ItemStack.EMPTY
                        : client.player.containerMenu.getCarried())
                        + " belt=" + describePouches(inventory));
    }

    @Override public void onClose() {
        logClose(closing ? closeReason : "screen_closed");
        super.onClose();
    }

    /** Begin the coordinated collapse animation; the screen closes after all outer pouches reach the buckle. */
    private void beginClosing(String reason) {
        if (closing) return;
        closing = true;
        closeReason = reason;
        lastHoveredSlot = -2;
        BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial", "CLOSE_ANIMATION start reason=" + reason);
    }

    /** Called only after the server has accepted or rejected a radial deposit. */
    public void onDepositResult(int containerId, int slot, int moved) {
        if (!pendingDeposit || slot != pendingDepositSlot || containerId != pendingDepositContainerId) return;
        pendingDeposit = false;
        pendingDepositSlot = -1;
        pendingDepositContainerId = -1;
        inventory.refreshFromOwner();
        Minecraft client = Minecraft.getInstance();
        BeltDebugLog.add(moved > 0 ? BeltDebugLog.Level.SUCCESS : BeltDebugLog.Level.WARNING,
                "Radial", "DEPOSIT_RESULT pouch=" + (slot + 1) + " moved=" + moved
                        + " container=" + containerId + " selectedItem="
                        + describeStack(client.player == null ? ItemStack.EMPTY
                        : client.player.getInventory().getSelectedItem())
                        + " belt=" + describePouches(inventory));
        if (moved > 0) {
            beginClosing("deposit_success");
        } else {
            BeltDebugLog.add(BeltDebugLog.Level.WARNING, "Belt",
                    "Radial deposit was rejected by the server; check pouch capacity and item restrictions.");
        }
    }

    @Override public boolean keyReleased(KeyEvent event) {
        // Match the actual configured binding rather than comparing a raw SDL
        // event code to the legacy key constant. This also respects user rebinding.
        if (UniversalUtilityBeltClient.RADIAL_MENU != null
                && UniversalUtilityBeltClient.RADIAL_MENU.matches(event)) {
            BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial", "KEY_RELEASE matched radial binding; closing wheel");
            beginClosing("radial_key_released");
            return true;
        }
        return super.keyReleased(event);
    }

    private int centerX() { return this.width / 2; }
    private int centerY() { return this.height / 2; }

    // ---- Animated, symmetric layout -------------------------------------------------
    // Slots 0-7 are pouches on the ring; slot 8 is the buckle hub and is always shown.
    // Empty pouches stay hidden. Occupied pouches pop out of the hub, and the visible
    // ones are always spaced evenly around the ring (1 = top, 2 = top/bottom, 3 = triangle,
    // 4 = diamond, ...). When the count changes, pouches glide to their new angles.
    private static final float POP_SPEED = 4.5f;      // progress per second (~0.22s pop)
    private static final float POP_STAGGER = 0.05f;   // seconds between pouches on open
    private static final float GLIDE_SPEED = 10f;     // angle easing, higher = snappier
    private static final float CLICKABLE_AT = 0.6f;   // progress needed before a pouch can be clicked
    private final float[] angle = new float[8];
    private final float[] prog = new float[8];
    private final boolean[] angleInit = new boolean[8];
    private final int[] drawX = new int[9];
    private final int[] drawY = new int[9];
    private final boolean[] clickable = new boolean[9];
    private long lastNanos = -1;
    private final long openNanos = System.nanoTime();

    private static float easeOutBack(float t) {
        float c1 = 1.70158f, c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    private static float wrapToPi(float a) {
        while (a > Math.PI) a -= (float) (2 * Math.PI);
        while (a < -Math.PI) a += (float) (2 * Math.PI);
        return a;
    }

    private ItemStack depositCandidate(Minecraft client) {
        // The radial wheel uses the selected hotbar stack, never the inventory
        // mouse cursor. Cursor-based transfers belong to the inventory UI.
        if (client.player == null) return ItemStack.EMPTY;
        return client.player.getInventory().getItem(client.player.getInventory().getSelectedSlot());
    }

    private boolean canDepositIntoSlot(int slot, ItemStack carried) {
        if (carried.isEmpty() || carried.getItem() instanceof com.universalutilitybelt.item.UtilityBeltItem
                || slot < 0 || slot >= inventory.getContainerSize()
                || !inventory.canPlaceItem(slot, carried)) return false;
        ItemStack existing = inventory.getItem(slot);
        if (existing.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(existing, carried)
                && existing.getCount() < Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize());
    }

    private boolean canDeposit(ItemStack carried) {
        if (carried.isEmpty() || carried.getItem() instanceof com.universalutilitybelt.item.UtilityBeltItem) return false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (canDepositIntoSlot(i, carried)) return true;
        }
        return false;
    }

    /** Radial deposits are sourced exclusively from the selected hotbar slot. */
    private ItemStack depositCandidateForSlot(Minecraft client, int slot) {
        if (client.player == null) return ItemStack.EMPTY;
        ItemStack hotbar = client.player.getInventory().getItem(
                client.player.getInventory().getSelectedSlot());
        return canDepositIntoSlot(slot, hotbar) ? hotbar : ItemStack.EMPTY;
    }

    /** Advances pop/glide animation and recomputes every slot's on-screen position. */
    private void updateLayout(Minecraft client, ItemStack carried) {
        // Keep the client snapshot current while the radial remains open.
        inventory.refreshFromOwner();
        long now = System.nanoTime();
        float dt = lastNanos < 0 ? 0f : Math.min(0.1f, (now - lastNanos) / 1_000_000_000f);
        lastNanos = now;
        float elapsed = (now - openNanos) / 1_000_000_000f;

        // A pouch is shown if it holds something. While carrying a depositable item, exactly one
        // extra pouch (the first empty slot) is also shown as the drop target, so the wheel grows
        // by one pouch instead of revealing every empty slot.
        int dropSlot = -1;
        if (!closing && canDeposit(carried)) {
            // Fill the eight outer pouches first. The ninth pouch is the buckle
            // hub and becomes the deposit target only after every outer pouch
            // is occupied (or otherwise unavailable for this stack).
            for (int i = 0; i < Math.min(8, inventory.getContainerSize()); i++) {
                ItemStack pouchCandidate = depositCandidateForSlot(client, i);
                if (inventory.getItem(i).isEmpty() && !pouchCandidate.isEmpty()) {
                    dropSlot = i;
                    break;
                }
            }
            boolean outerPouchesFull = inventory.getContainerSize() >= 8;
            for (int i = 0; i < 8 && outerPouchesFull; i++) {
                outerPouchesFull = !inventory.getItem(i).isEmpty();
            }
            if (dropSlot < 0 && outerPouchesFull && inventory.getContainerSize() > 8
                    && inventory.getItem(8).isEmpty()
                    && !depositCandidateForSlot(client, 8).isEmpty()) {
                dropSlot = 8;
            }
        }
        boolean[] want = new boolean[8];
        int[] rank = new int[8];
        int count = 0;
        for (int i = 0; i < 8; i++) {
            want[i] = !closing && i < inventory.getContainerSize() && (!inventory.getItem(i).isEmpty() || i == dropSlot);
            rank[i] = want[i] ? count++ : -1;
        }

        for (int i = 0; i < 8; i++) {
            if (want[i]) {
                float target = (float) (-Math.PI / 2 + 2 * Math.PI * rank[i] / count);
                if (!angleInit[i]) {
                    angle[i] = target;
                    angleInit[i] = true;
                } else {
                    angle[i] += wrapToPi(target - angle[i]) * Math.min(1f, dt * GLIDE_SPEED);
                }
            }
            float goal = want[i] && elapsed >= rank[i] * POP_STAGGER ? 1f : 0f;
            float step = dt * POP_SPEED;
            prog[i] += Math.max(-step, Math.min(step, goal - prog[i]));
            if (!want[i] && prog[i] <= 0f) angleInit[i] = false;

            float radius = prog[i] <= 0f ? 0f : RADIUS * easeOutBack(Math.min(1f, prog[i]));
            drawX[i] = centerX() + (int) (Math.cos(angle[i]) * radius) - BOX / 2;
            drawY[i] = centerY() + (int) (Math.sin(angle[i]) * radius) - BOX / 2;
            clickable[i] = want[i] && prog[i] >= CLICKABLE_AT;
        }
        drawX[8] = centerX() - BOX / 2;
        drawY[8] = centerY() - BOX / 2;
        clickable[8] = inventory.getContainerSize() > 8;
    }

    private static final Identifier WHEEL = texture("radial_wheel");
    private static final Identifier POUCH = texture("radial_pouch");
    private static final Identifier POUCH_HOVER = texture("radial_pouch_hover");
    private static final Identifier BUCKLE = texture("radial_buckle");
    private static final Identifier BUCKLE_HOVER = texture("radial_buckle_hover");
    private static final int WHEEL_SIZE = 220;
    private double pointerX = -1;
    private double pointerY = -1;

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "textures/gui/" + name + ".png");
    }

    private static void draw(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int size) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, size, size, size, size);
    }

    /** Dark leather tag behind text so it stays readable over any world. */
    private static void tag(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, 0xB0301810);
        graphics.fill(left, top, right, top + 1, 0xFFB87232);
        graphics.fill(left, bottom - 1, right, bottom, 0xFFB87232);
    }

    @Override public void mouseMoved(double mouseX, double mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
    }

    /** Logs only state transitions, not every render frame. */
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
            BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                    "HOVER slot=" + (hovered < 0 ? "none" : hovered + 1)
                            + " mouse=" + (int) pointerX + "," + (int) pointerY
                            + (hovered < 0 ? "" : " item=" + describeStack(inventory.getItem(hovered))
                            + " bounds=" + drawX[hovered] + "," + drawY[hovered] + ".."
                            + (drawX[hovered] + BOX) + "," + (drawY[hovered] + BOX)
                            + " clickable=true"));
        }

        StringBuilder signature = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            if (i < 8 && prog[i] <= 0f) continue;
            signature.append(i + 1).append(':').append(clickable[i] ? 'C' : 'N')
                    .append(':').append(describeStack(i < inventory.getContainerSize()
                            ? inventory.getItem(i) : ItemStack.EMPTY)).append(';');
        }
        String current = signature.toString();
        if (!current.equals(lastLayoutSignature)) {
            lastLayoutSignature = current;
            BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                    "LAYOUT center=" + centerX() + "," + centerY()
                            + " selectedHotbar=" + (client.player == null ? -1
                            : client.player.getInventory().getSelectedSlot())
                            + " visibleSlots={" + current + "}");
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Minecraft client = Minecraft.getInstance();
        // Refresh first so cursor-source eligibility uses the latest server snapshot.
        inventory.refreshFromOwner();
        ItemStack carried = depositCandidate(client);
        updateLayout(client, carried);
        if (closing) {
            boolean collapsed = true;
            for (int i = 0; i < 8; i++) {
                if (prog[i] > 0.001f) { collapsed = false; break; }
            }
            if (collapsed) {
                client.gui.setScreen(null);
                return;
            }
        }
        logHoverAndLayout(client);

        draw(graphics, WHEEL, centerX() - WHEEL_SIZE / 2, centerY() - WHEEL_SIZE / 2, WHEEL_SIZE);
        // Pouches first, buckle hub last so the pouches appear to emerge from underneath it.
        for (int n = 0; n < 9; n++) {
            int i = n == 8 ? 8 : n;
            if (i < 8 && prog[i] <= 0f) continue;
            int x = drawX[i], y = drawY[i];
            boolean hovered = clickable[i] && pointerX >= x && pointerX < x + BOX && pointerY >= y && pointerY < y + BOX;
            Identifier frame = i == 8 ? (hovered ? BUCKLE_HOVER : BUCKLE) : (hovered ? POUCH_HOVER : POUCH);
            draw(graphics, frame, x, y, BOX);
            // Only show contents/number once the pouch has mostly popped out.
            if (i < 8 && prog[i] < CLICKABLE_AT) continue;
            // Always render the belt snapshot: remaining items must stay visible after a one-item withdrawal.
            ItemStack stack = i < inventory.getContainerSize() ? inventory.getItem(i) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 11, y + 13);
                graphics.itemDecorations(this.font, stack, x + 11, y + 13);
            }
        }

        // Keep the screen's translatable title for accessibility; render the branded radial header separately.
        Component header = Component.literal("✦  UTILITY BELT  ✦").withStyle(ChatFormatting.GOLD);
        int titleWidth = this.font.width(header);
        int titleY = centerY() - RADIUS - 42;
        tag(graphics, centerX() - titleWidth / 2 - 8, titleY - 4, centerX() + titleWidth / 2 + 8, titleY + 12);
        graphics.text(this.font, header, centerX() - titleWidth / 2, titleY, 0xFFFFFFFF, true);

        Component hint = carried.isEmpty()
                ? Component.literal("Left-click: take tool · Right-click: borrow tool")
                : Component.literal("Left-click: store held item · Right-click: borrow tool");
        // The held item sits beside the hint, where the center pouch cannot cover it.
        int iconSpace = carried.isEmpty() ? 0 : 20;
        int width = this.font.width(hint) + iconSpace;
        int left = centerX() - width / 2;
        int hintY = centerY() + RADIUS + 30;
        tag(graphics, left - 6, hintY - 6, left + width + 6, hintY + 14);
        if (!carried.isEmpty()) {
            graphics.item(carried, left, hintY - 4);
            graphics.itemDecorations(this.font, carried, left, hintY - 4);
        }
        graphics.text(this.font, hint, left + iconSpace, hintY, 0xFFFFFFFF, true);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (closing) return true;
        int mx = (int) event.x(), my = (int) event.y();
        int hitSlot = -1;
        for (int i = 0; i < 9; i++) {
            if (clickable[i] && mx >= drawX[i] && mx < drawX[i] + BOX
                    && my >= drawY[i] && my < drawY[i] + BOX) {
                hitSlot = i;
                break;
            }
        }
        Minecraft clickClient = Minecraft.getInstance();
        BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                "CLICK button=" + event.button() + " mouse=" + mx + "," + my
                        + " hitSlot=" + (hitSlot < 0 ? "none" : hitSlot + 1)
                        + " selectedHotbar=" + (clickClient.player == null ? -1
                        : clickClient.player.getInventory().getSelectedSlot())
                        + " selectedItem=" + describeStack(clickClient.player == null ? ItemStack.EMPTY
                        : clickClient.player.getInventory().getSelectedItem())
                        + " cursor=" + describeStack(clickClient.player == null ? ItemStack.EMPTY
                        : clickClient.player.containerMenu.getCarried())
                        + " belt=" + describePouches(inventory));
        for (int i = 0; i < 9; i++) {
            int x = drawX[i], y = drawY[i];
            if (clickable[i] && mx >= x && mx < x + BOX && my >= y && my < y + BOX) {
                Minecraft client = Minecraft.getInstance();
                CombatProtectionHandler.manualOverride();
                ItemStack carried = depositCandidateForSlot(client, i);
                if (event.button() == 1 && !carried.isEmpty()
                        && inventory.getItem(i).isEmpty() && canDepositIntoSlot(i, carried)) {
                    if (!pendingDeposit) {
                        pendingDeposit = true;
                        pendingDepositSlot = i;
                        pendingDepositContainerId = client.player == null ? -1 : client.player.containerMenu.containerId;
                        BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                                "ACTION=deposit request source=selected_hotbar item="
                                        + describeStack(carried) + " pouch=" + (i + 1)
                                        + " selectedHotbar=" + client.player.getInventory().getSelectedSlot()
                                        + " cursor=" + describeStack(client.player.containerMenu.getCarried())
                                        + " menu=" + pendingDepositContainerId);
                        ClientPlayNetworking.send(new DepositToBeltSlotPayload(i));
                    }
                    return true;
                }
                // Left-click permanently takes the tool out by swapping it with
                // the selected hotbar stack. It is not a borrowed selection.
                if (event.button() == 1 && !inventory.getItem(i).isEmpty()) {
                    BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                            "ACTION=permanent_swap pouch=" + (i + 1)
                                    + " beltItem=" + describeStack(inventory.getItem(i))
                                    + " selectedHotbar=" + client.player.getInventory().getSelectedSlot()
                                    + " displaced=" + describeStack(client.player.getInventory().getSelectedItem()));
                    ClientPlayNetworking.send(new SwapBeltSlotPayload(i));
                    beginClosing("permanent_swap");
                    return true;
                }
                // Right-click is the only manual radial action that creates a
                // borrowed selection. Existing Auto Return behavior applies.
                if (event.button() == 3 && !inventory.getItem(i).isEmpty()) {
                    BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                            "ACTION=borrow pouch=" + (i + 1)
                                    + " beltItem=" + describeStack(inventory.getItem(i))
                                    + " selectedHotbar=" + (client.player == null ? -1
                                    : client.player.getInventory().getSelectedSlot())
                                    + " shift=" + event.hasShiftDown()
                                    + " autoReturn=" + com.universalutilitybelt.client.BeltClientConfig.autoReturn(i));
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i, event.hasShiftDown()));
                    activeSlot = i;
                    activeStack = ItemStack.EMPTY;
                    Minecraft gameClient = Minecraft.getInstance();
                    activeHotbarSlot = gameClient.player == null ? -1 : gameClient.player.getInventory().getSelectedSlot();
                    beginClosing("borrow");
                    return true;
                }
                if (i == activeSlot) {
                    BeltDebugLog.add(BeltDebugLog.Level.INFO, "Radial",
                            "ACTION=toggle_active_off pouch=" + (i + 1)
                                    + " shift=" + event.hasShiftDown());
                    ClientPlayNetworking.send(new ToggleActiveBeltSlotPayload(i, event.hasShiftDown()));
                    activeSlot = -1;
                    activeHotbarSlot = -1;
                    activeStack = ItemStack.EMPTY;
                }
                beginClosing("pouch_click");
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
