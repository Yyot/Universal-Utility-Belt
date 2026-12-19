package com.universalutilitybelt.item;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.inventory.BeltWithdraw;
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

    /**
     * Right-clicking a cursor-held belt on an empty slot extracts the newest pouch
     * stack into that slot. The menu invokes this on both logical sides, just like
     * vanilla bundle click behavior; the belt remains on the cursor.
     */
    @Override
    public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction clickAction, Player player) {
        if (clickAction != ClickAction.SECONDARY || !slot.getItem().isEmpty()) return false;

        BeltInventory inventory = getInventory(self);
        int pouch = BeltWithdraw.nextSlot(inventory);
        if (pouch >= 0) {
            BeltWithdraw.withdraw(self, () -> {}, slot);
        }

        // Vanilla BundleItem notifies the active menu after changing its contents.
        // Do the same even when empty so right-click never falls through to place
        // the belt in the target slot.
        if (player.containerMenu != null) {
            player.containerMenu.slotsChanged(player.getInventory());
        }
        return true;
    }

    /** Right-click only equips or swaps the belt; it never opens the contents screen. */
    @Override
    public InteractionResult use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            AccessoryCompat.tryEquipBelt(serverPlayer, hand,
                    stack -> stack.getItem() instanceof UtilityBeltItem);
        }
        // A missing/blocked accessory slot is a safe no-op. Opening the contents
        // screen here used to target a different belt stack and could duplicate
        // the visible inventory when equip validation failed.
        return InteractionResult.SUCCESS;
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
