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

    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> UTILITY_BELT = ITEMS.register("utility_belt",
            () -> new NeoForgeUtilityBeltItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM,
                            Identifier.fromNamespaceAndPath(UniversalUtilityBeltNeoForge.MOD_ID, "utility_belt")))
                    .stacksTo(1)));

    private NeoForgeContent() {}

    public static void addCreativeTab(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(UTILITY_BELT.get());
        }
    }

    public static final class NeoForgeUtilityBeltItem extends Item implements TrinketCallback {
        public static final int SLOT_COUNT = 9;

        public NeoForgeUtilityBeltItem(Properties properties) {
            super(properties);
        }

        public static ItemContainerContents contents(ItemStack belt) {
            return belt.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER,
                    ItemContainerContents.EMPTY);
        }

        public static void setContents(ItemStack belt, ItemContainerContents contents) {
            belt.set(net.minecraft.core.component.DataComponents.CONTAINER, contents);
        }

        /** Right-click equips one belt into the same Trinkets Updated slot as Fabric. */
        @Override
        public InteractionResult use(Level level, net.minecraft.world.entity.player.Player player,
                                     InteractionHand hand) {
            if (!(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.SUCCESS;
            }

            var attachment = TrinketsApi.getAttachment(serverPlayer);
            if (attachment == null) return InteractionResult.PASS;
            TrinketInventory slot = attachment.getInventory("legs/belt");
            if (slot == null || slot.getContainerSize() == 0 || !slot.getItem(0).isEmpty()) {
                return InteractionResult.PASS;
            }

            ItemStack held = serverPlayer.getItemInHand(hand);
            if (held.isEmpty() || !(held.getItem() instanceof NeoForgeUtilityBeltItem)
                    || !slot.canPlaceItem(0, held)) {
                return InteractionResult.PASS;
            }

            ItemStack equipped = held.copyWithCount(1);
            slot.setItem(0, equipped);
            held.shrink(1);
            serverPlayer.setItemInHand(hand, held.isEmpty() ? ItemStack.EMPTY : held);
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

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                    Consumer<Component> tooltip, TooltipFlag flag) {
            int count = 0;
            net.minecraft.world.SimpleContainer view = new net.minecraft.world.SimpleContainer(SLOT_COUNT);
            contents(stack).copyInto(view.getItems());
            for (int i = 0; i < SLOT_COUNT; i++) if (!view.getItem(i).isEmpty()) count++;
            tooltip.accept(count == 0
                    ? Component.translatable("tooltip.universalutilitybelt.empty")
                    : Component.translatable("tooltip.universalutilitybelt.contents", count));
        }
    }
}
