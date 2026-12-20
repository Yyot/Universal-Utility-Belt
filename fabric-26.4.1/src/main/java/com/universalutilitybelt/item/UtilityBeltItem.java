package com.universalutilitybelt.item;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.inventory.BeltDeposit;
import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;


/** A utility belt whose core item behavior does not depend on an accessory API. */
public class UtilityBeltItem extends Item {
    public static final int SLOT_COUNT = 9;
    /** Persistent index of the pouch most recently changed by an insertion. */
    public static final String LAST_INSERTED_SLOT_KEY = "universalutilitybelt_last_inserted_slot";
    private final int slotCount;
    public UtilityBeltItem(Properties properties) { this(properties, SLOT_COUNT); }
    public UtilityBeltItem(Properties properties, int slotCount) {
        super(properties);
        if (slotCount < 1 || slotCount > SLOT_COUNT) throw new IllegalArgumentException("Invalid belt capacity: " + slotCount);
        this.slotCount = slotCount;
    }
    public int getSlotCount() { return slotCount; }
    public static int getSlotCount(ItemStack stack) { return stack.getItem() instanceof UtilityBeltItem belt ? belt.getSlotCount() : SLOT_COUNT; }

    public static BeltInventory getInventory(ItemStack stack) { return new BeltInventory(stack); }

    public static void setInventory(ItemStack stack, BeltInventory inventory) {
        stack.set(net.minecraft.core.component.DataComponents.CONTAINER, inventory.toComponentContents());
    }

    /** Right-click only equips or swaps the belt; it never opens the contents screen. */
    @Override
    public InteractionResult use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            boolean equipped = AccessoryCompat.tryEquipBelt(serverPlayer, hand,
                    stack -> stack.getItem() instanceof UtilityBeltItem);
            if (!equipped) {
                String reason = AccessoryCompat.hasBeltSlot(serverPlayer)
                        ? "The belt slot is unavailable. Check that another accessory isn't occupying it."
                        : "Equipping a belt requires the Trinkets accessory slot.";
                serverPlayer.sendSystemMessage(Component.literal(reason), true);
                return InteractionResult.FAIL;
            }
        }
        // A missing/blocked accessory slot is reported as a failed equip rather
        // than pretending the belt was equipped successfully.
        return InteractionResult.SUCCESS;
    }

    /**
     * Vanilla bundle-style extraction: secondary-clicking an empty menu slot
     * while this belt is carried moves one item from the newest occupied pouch
     * directly into that slot. The carried belt remains on the cursor.
     *
     * This hook is invoked by the normal container click transaction on both
     * logical sides, so the server validates and synchronizes the same operation
     * through vanilla menu state rather than a second, racing custom packet.
     */
    private static boolean isOwnBeltMenuSlot(ItemStack self, Slot slot, Player player) {
        if (!(player.containerMenu instanceof com.universalutilitybelt.inventory.BeltContainer beltMenu)
                || self != beltMenu.getBeltInventory().getOwnerStack()) return false;
        int menuSlot = player.containerMenu.slots.indexOf(slot);
        return menuSlot >= 0 && menuSlot < beltMenu.getBeltInventory().getContainerSize();
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction action, Player player) {
        if (!slot.isActive()) return false;

        // Prevent a second view from mutating the carried belt's own pouch component.
        if (isOwnBeltMenuSlot(self, slot, player)) return true;

        ItemStack source = slot.getItem();
        if (source.isEmpty()) {
            if (action != ClickAction.SECONDARY) return false;

            BeltInventory inventory = getInventory(self);
            // Prefer the explicit last-insertion marker. Older belts fall back
            // to the legacy highest-occupied-slot behavior.
            int pouchIndex = -1;
            net.minecraft.world.item.component.CustomData metadata =
                    self.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (metadata != null) {
                int remembered = metadata.copyTag().getInt(LAST_INSERTED_SLOT_KEY).orElse(-1);
                if (remembered >= 0 && remembered < inventory.getContainerSize()
                        && !inventory.getItem(remembered).isEmpty()) pouchIndex = remembered;
            }
            if (pouchIndex < 0) {
                for (int i = inventory.getContainerSize() - 1; i >= 0; i--) {
                    if (!inventory.getItem(i).isEmpty()) { pouchIndex = i; break; }
                }
            }
            if (pouchIndex < 0) return false;

            ItemStack stored = inventory.getItem(pouchIndex);
            ItemStack extracted = stored.copyWithCount(1);
            if (!slot.mayPlace(extracted)) return true;

            // Ask the target slot to accept exactly one item before changing the
            // belt component. A rejected slot consumes this right-click without
            // allowing vanilla to fall through and place/swap the belt itself.
            ItemStack remainder = slot.safeInsert(extracted, 1);
            if (!remainder.isEmpty()) return true;

            ItemStack remainingInPouch = stored.copy();
            remainingInPouch.shrink(1);
            inventory.setItem(pouchIndex, remainingInPouch.isEmpty() ? ItemStack.EMPTY : remainingInPouch);
            return true;
        }

        // The belt is the carried stack and the clicked slot is the source.
        // Handle this in the same native item-click transaction as bundle
        // extraction; a second custom packet races vanilla's slot processing.
        if (action != ClickAction.PRIMARY && action != ClickAction.SECONDARY) return false;

        // A borrowed tool must be returned through its loan path first; storing
        // it here would orphan the active tracking record.
        if (UniversalUtilityBelt.isBorrowedToolStack(source)) {
            // This native item-click hook runs on both logical sides. The client
            // consumes the click; the server validates the original belt and
            // completes the existing loan-return transaction.
            if (player instanceof ServerPlayer serverPlayer) {
                boolean returned = UniversalUtilityBelt.tryReturnBorrowedTool(serverPlayer, self, source, "native_item_handler");
                UniversalUtilityBelt.LOGGER.info("[Belt/ReturnDiag] native_handler result={} target={} targetUuid={} source={} trackingPresent={}",
                        returned ? "SUCCESS" : "REJECTED", self.getItem(),
                        UniversalUtilityBelt.describeBeltIdentityForDiagnostics(self), source.getItem(),
                        UniversalUtilityBelt.isBorrowedToolStack(source));
            }
            return true;
        }
        if (!BeltDeposit.canDeposit(self, source)) return false;

        // A belt's own pouch slots are views of the same component. Do not
        // deposit a pouch into its owning belt while that belt is carried.
        if (isOwnBeltMenuSlot(self, slot, player)) return true;
        if (!slot.mayPickup(player)) return true;

        int moved;
        if (action == ClickAction.PRIMARY) {
            moved = BeltDeposit.deposit(self, slot::setChanged, source);
        } else {
            ItemStack one = source.copyWithCount(1);
            moved = BeltDeposit.deposit(self, () -> {}, one);
            if (moved > 0) source.shrink(moved);
        }
        if (moved > 0) {
            if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        BeltInventory inventory = getInventory(stack);
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) if (!inventory.getItem(i).isEmpty()) count++;
        tooltip.accept(count == 0 ? Component.translatable("tooltip.universalutilitybelt.empty")
                : Component.translatable("tooltip.universalutilitybelt.contents", count));
    }
}
