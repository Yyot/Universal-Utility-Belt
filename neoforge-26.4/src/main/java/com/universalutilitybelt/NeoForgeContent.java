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

    // Keep the historical ID available for existing worlds and add the full tier progression.
    public static final net.neoforged.neoforge.registries.DeferredItem<NeoForgeUtilityBeltItem> UTILITY_BELT =
            registerBelt("utility_belt", 9, false);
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
                .stacksTo(1);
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
            event.accept(UTILITY_BELT.get());
        }
    }

    public static final class NeoForgeUtilityBeltItem extends Item {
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
            for (int i = 0; i < getSlotCount(stack); i++) if (!view.getItem(i).isEmpty()) count++;
            tooltip.accept(count == 0
                    ? Component.translatable("tooltip.universalutilitybelt.empty")
                    : Component.translatable("tooltip.universalutilitybelt.contents", count));
        }
    }
}
