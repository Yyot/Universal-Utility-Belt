package com.universalutilitybelt.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.universalutilitybelt.compat.AccessoryCompat;
import com.universalutilitybelt.NeoForgeContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Lets damaged Mending tools stored in the equipped belt take part in vanilla XP repair. */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbBeltMendingMixin {
    @Unique private ItemStack uub$tool;
    @Unique private ItemStack uub$belt;
    @Unique private NonNullList<ItemStack> uub$contents;
    @Unique private ServerPlayer uub$player;

    @WrapOperation(method = "repairPlayerItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getRandomItemWith(Lnet/minecraft/core/component/DataComponentType;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ljava/util/Optional;"))
    private Optional<EnchantedItemInUse> uub$includeBeltTools(DataComponentType<?> type, LivingEntity entity,
            Predicate<ItemStack> filter, Operation<Optional<EnchantedItemInUse>> original) {
        uub$tool = null;
        if (type != EnchantmentEffectComponents.REPAIR_WITH_XP || !(entity instanceof ServerPlayer player)) {
            return original.call(type, entity, filter);
        }
        ItemStack belt = AccessoryCompat.getEquippedBelt(player);
        if (belt.isEmpty() || !(belt.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem)) return original.call(type, entity, filter);

        NonNullList<ItemStack> contents = NonNullList.withSize(54, ItemStack.EMPTY);
        belt.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(contents);
        List<ItemStack> tools = new ArrayList<>();
        for (ItemStack stack : contents) {
            if (!stack.isEmpty() && filter.test(stack) && EnchantmentHelper.has(stack, type)) tools.add(stack);
        }
        if (tools.isEmpty()) return original.call(type, entity, filter);

        // One equal chance for every damaged Mending item, worn or on the belt.
        int worn = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || !filter.test(stack)) continue;
            // Count as vanilla does: once per enchantment with this effect that works in this slot.
            for (var entry : stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()) {
                var enchantment = entry.getKey().value();
                if (enchantment.effects().has(type) && enchantment.matchingSlot(slot)) worn++;
            }
        }
        int pick = player.getRandom().nextInt(worn + tools.size());
        if (pick < worn) return original.call(type, entity, filter);

        uub$tool = tools.get(pick - worn);
        uub$belt = belt;
        uub$contents = contents;
        uub$player = player;
        return Optional.of(new EnchantedItemInUse(uub$tool, null, player));
    }

    @WrapOperation(method = "repairPlayerItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;setDamageValue(I)V"))
    private void uub$saveBeltTool(ItemStack stack, int damage, Operation<Void> original) {
        original.call(stack, damage);
        if (stack != uub$tool) return;
        // Write back before vanilla spends any remaining XP on another item.
        uub$belt.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(uub$contents));
        AccessoryCompat.syncEquippedBelt(uub$player, uub$belt,
                item -> item.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem);
        uub$tool = null;
        uub$belt = null;
        uub$contents = null;
        uub$player = null;
    }
}
