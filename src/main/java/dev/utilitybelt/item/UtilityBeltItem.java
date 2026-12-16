package dev.utilitybelt.item;

import dev.utilitybelt.storage.BeltContents;
import dev.utilitybelt.tools.UtilityItemRules;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Belt item. The actual equipped item lives in Trinkets Updated's legs/belt slot.
 * Right-clicking the item in-hand is a convenience fallback; the client keybind opens
 * the inventory while the belt is equipped.
 */
public final class UtilityBeltItem extends Item {
    public UtilityBeltItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            dev.utilitybelt.client.BeltClient.openBeltScreen();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }
}
