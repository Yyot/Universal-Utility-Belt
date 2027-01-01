package com.universalutilitybelt;

import eu.pb4.trinkets.api.TrinketInventory;
import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketSlotAccess;
import eu.pb4.trinkets.api.callback.TrinketCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Native NeoForge registrations and the first shared gameplay slice.
 *
 * Belt contents use the vanilla CONTAINER component, matching the Fabric
 * implementation's persistent data format. Trinkets Updated owns the
 * legs/belt equipment slot on both loaders.
 */
public final class NeoForgeContent {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(UniversalUtilityBeltNeoForge.MOD_ID);

    public static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.MENU, UniversalUtilityBeltNeoForge.MOD_ID);

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<NeoForgeBeltMenu>> BELT_MENU =
            MENUS.register("belt_menu", () -> new net.minecraft.world.inventory.MenuType<>(NeoForgeBeltMenu::new, net.minecraft.world.flag.FeatureFlags.VANILLA_SET));

    // Keep the historical ID available for existing worlds and add the full tier progression.
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> UTILITY_BELT =
            registerBelt("utility_belt", 2, false);
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> WORN_BELT =
            registerBelt("worn_utility_belt", 2, false);
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> REINFORCED_BELT =
            registerBelt("reinforced_utility_belt", 3, false);
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> ADVANCED_BELT =
            registerBelt("advanced_utility_belt", 4, false);
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> EXPERT_BELT =
            registerBelt("expert_utility_belt", 5, false);
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> MASTERWORK_BELT =
            registerBelt("masterwork_utility_belt", 7, false);
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> SPECIALIST_BELT =
            registerBelt("specialist_utility_belt", 9, true);

    private static net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> registerBelt(
            String id, int slots, boolean fireResistant) {
        Item.Properties properties = new Item.Properties()
                .setId(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(UniversalUtilityBeltNeoForge.MOD_ID, id)))
                .stacksTo(1)
                .rarity(net.minecraft.world.item.Rarity.EPIC);
        if (fireResistant) properties.fireResistant();
        final int capacity = slots;
        return ITEMS.register(id, () -> new NeoForgeUtilityBeltItem(properties, capacity));
    }

    private NeoForgeContent() {}

    public static void addCreativeTab(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(WORN_BELT.get());
            event.accept(REINFORCED_BELT.get());
            event.accept(ADVANCED_BELT.get());
            event.accept(EXPERT_BELT.get());
            event.accept(MASTERWORK_BELT.get());
            event.accept(SPECIALIST_BELT.get());
        }
    }

    public static final class NeoForgeUtilityBeltItem extends Item implements TrinketCallback {
        public static final int SLOT_COUNT = 9;
        private final int slotCount;

        public NeoForgeUtilityBeltItem(Properties properties) { this(properties, SLOT_COUNT); }
        public NeoForgeUtilityBeltItem(Properties properties, int slotCount) {
            super(properties);
            if (slotCount < 1 || slotCount > SLOT_COUNT) throw new IllegalArgumentException("Invalid belt capacity: " + slotCount);
            this.slotCount = slotCount;
        }
        public int getSlotCount() { return slotCount; }
        public static int getSlotCount(ItemStack stack) {
            return stack.getItem() instanceof NeoForgeUtilityBeltItem belt ? belt.getSlotCount() : SLOT_COUNT;
        }

        public static ItemContainerContents contents(ItemStack belt) {
            return belt.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER,
                    ItemContainerContents.EMPTY);
        }

        public static void setContents(ItemStack belt, ItemContainerContents contents) {
            belt.set(net.minecraft.core.component.DataComponents.CONTAINER, contents);
        }

        /** Right-click equips or swaps a belt, matching the Fabric reference. */
        @Override
        public InteractionResult use(Level level, net.minecraft.world.entity.player.Player player,
                                     InteractionHand hand) {
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            var attachment = TrinketsApi.getAttachment(serverPlayer);
            TrinketInventory slot = attachment == null ? null : attachment.getInventory("legs/belt");
            if (slot == null || slot.getContainerSize() <= 0) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "Equipping a belt requires the Trinkets accessory slot."), true);
                return InteractionResult.FAIL;
            }

            ItemStack held = serverPlayer.getItemInHand(hand);
            if (held.isEmpty() || !(held.getItem() instanceof NeoForgeUtilityBeltItem)) return InteractionResult.FAIL;
            ItemStack previous = slot.getItem(0);
            if (!previous.isEmpty() && !(previous.getItem() instanceof NeoForgeUtilityBeltItem)) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "The belt slot is unavailable. Check that another accessory isn't occupying it."), true);
                return InteractionResult.FAIL;
            }
            if (!previous.isEmpty() && held.getCount() != 1) return InteractionResult.FAIL;
            if (!slot.canPlaceItem(0, held)) return InteractionResult.FAIL;

            ItemStack replacement = held.copyWithCount(1);
            slot.setItem(0, replacement);
            ItemStack updated = slot.getItem(0);
            if (updated.isEmpty() || !ItemStack.isSameItemSameComponents(updated, replacement)) {
                slot.setItem(0, previous);
                return InteractionResult.FAIL;
            }

            if (previous.isEmpty()) {
                held.shrink(1);
                serverPlayer.setItemInHand(hand, held.isEmpty() ? ItemStack.EMPTY : held);
            } else {
                // Return the original equipped stack, not a copy, so active
                // borrowed-tool identity records remain attached to that belt.
                serverPlayer.setItemInHand(hand, previous);
            }
            serverPlayer.getInventory().setChanged();
            serverPlayer.containerMenu.broadcastChanges();
            return InteractionResult.SUCCESS;
        }

        @Override
        public void forEachTrinketModifier(ItemStack stack, TrinketSlotAccess slot, LivingEntity entity,
                                            Identifier id,
                                            BiConsumer<Holder<net.minecraft.world.entity.ai.attributes.Attribute>,
                                                    net.minecraft.world.entity.ai.attributes.AttributeModifier> consumer) {
            // Storage-only equipment: no attribute modifiers.
        }

        /** Native bundle-style belt deposit and one-item extraction. */
        @Override
        public boolean overrideStackedOnOther(ItemStack self, net.minecraft.world.inventory.Slot slot,
                net.minecraft.world.inventory.ClickAction action, net.minecraft.world.entity.player.Player player) {
            if (!slot.isActive()) return false;
            if (player.containerMenu instanceof NeoForgeBeltMenu menu
                    && self == menu.getBeltInventory().getOwnerStack()) {
                int menuSlot = player.containerMenu.slots.indexOf(slot);
                if (menuSlot >= 0 && menuSlot < menu.getBeltInventory().getContainerSize()) return true;
            }

            NeoForgeBeltInventory inventory = new NeoForgeBeltInventory(self);
            ItemStack source = slot.getItem();
            if (source.isEmpty()) {
                if (action != net.minecraft.world.inventory.ClickAction.SECONDARY) return false;
                int pouch = -1;
                var metadata = self.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                if (metadata != null) {
                    int remembered = metadata.copyTag().getInt(NeoForgeBeltInventory.LAST_INSERTED_SLOT_KEY).orElse(-1);
                    if (remembered >= 0 && remembered < inventory.getContainerSize()
                            && !inventory.getItem(remembered).isEmpty()) pouch = remembered;
                }
                if (pouch < 0) {
                    for (int i = inventory.getContainerSize() - 1; i >= 0; i--) {
                        if (!inventory.getItem(i).isEmpty()) { pouch = i; break; }
                    }
                }
                if (pouch < 0) return false;
                ItemStack extracted = inventory.getItem(pouch).copyWithCount(1);
                if (!slot.mayPlace(extracted) || !slot.safeInsert(extracted, 1).isEmpty()) return true;
                ItemStack remaining = inventory.getItem(pouch).copy();
                remaining.shrink(1);
                inventory.setItem(pouch, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
                return true;
            }

            if (action != net.minecraft.world.inventory.ClickAction.PRIMARY
                    && action != net.minecraft.world.inventory.ClickAction.SECONDARY) return false;
            if (source.getItem() instanceof NeoForgeUtilityBeltItem) return false;
            if (NeoForgeBorrowedToolManager.isBorrowedToolStack(source)) {
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    if (NeoForgeBorrowedToolManager.returnBorrowedToBelt(serverPlayer, self, source)) return true;
                    // A live loan cannot be deposited into a different belt. Only
                    // an orphaned marker may fall through to ordinary deposit.
                    if (!NeoForgeBorrowedToolManager.clearOrphanedBorrowedTracking(serverPlayer, source)) return true;
                } else {
                    return true;
                }
            }

            // Match Fabric's authoritative deposit checks before merging. Existing
            // stacks must not bypass the current DENIED/ALLOWED item rules.
            if (!inventory.canPlaceItem(0, source)) return false;
            if (!slot.mayPickup(player)) return true;

            int remaining = action == net.minecraft.world.inventory.ClickAction.PRIMARY ? source.getCount() : 1;
            int moved = 0;
            for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
                ItemStack existing = inventory.getItem(i);
                if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, source)) continue;
                int room = Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
                int transfer = Math.min(Math.max(0, room), remaining);
                if (transfer > 0) {
                    ItemStack updated = existing.copy();
                    updated.grow(transfer);
                    inventory.setItem(i, updated);
                    moved += transfer;
                    remaining -= transfer;
                }
            }
            for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
                if (!inventory.getItem(i).isEmpty() || !inventory.canPlaceItem(i, source)) continue;
                int transfer = Math.min(remaining, Math.min(inventory.getMaxStackSize(), source.getMaxStackSize()));
                inventory.setItem(i, source.copyWithCount(transfer));
                moved += transfer;
                remaining -= transfer;
            }
            if (moved > 0) {
                source.shrink(moved);
                if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
                else slot.setChanged();
            }
            return moved > 0;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                    Consumer<Component> tooltip, TooltipFlag flag) {
            int count = 0;
            net.minecraft.world.SimpleContainer view = new net.minecraft.world.SimpleContainer(SLOT_COUNT);
            contents(stack).copyInto(view.getItems());
            for (int i = 0; i < getSlotCount(stack); i++) if (!view.getItem(i).isEmpty()) count++;
            tooltip.accept(count == 0
                    ? Component.translatable("tooltip.universalutilitybelt.empty")
                    : Component.translatable("tooltip.universalutilitybelt.contents", count));
        }
    }
}
