package com.universalutilitybelt;

import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;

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

    public static final class NeoForgeUtilityBeltItem extends Item {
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

        /** Accessory slots are optional; without one, right-click opens the inventory belt. */
        @Override
        public InteractionResult use(Level level, net.minecraft.world.entity.player.Player player,
                                     InteractionHand hand) {
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            if (AccessoryCompat.tryEquipBelt(serverPlayer, hand,
                    stack -> stack.getItem() instanceof NeoForgeUtilityBeltItem)) {
                return InteractionResult.SUCCESS;
            }
            NeoForgeBeltMenu.open(serverPlayer);
            return InteractionResult.SUCCESS;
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
