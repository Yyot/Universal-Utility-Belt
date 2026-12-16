package dev.utilitybelt.storage;

import dev.utilitybelt.UniversalUtilityBelt;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponentType;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent inventory stored directly on each belt ItemStack.
 * Uses item-stack codecs so durability, enchantments and data components survive storage.
 */
public record BeltContents(List<ItemStack> items) {
    public static final int SIZE = 9;

    public static final Codec<BeltContents> CODEC =
            ItemStack.CODEC.listOf().xmap(BeltContents::normalized, BeltContents::items);

    public static final StreamCodec<RegistryFriendlyByteBuf, BeltContents> STREAM_CODEC =
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list())
                    .map(BeltContents::normalized, BeltContents::items);

    public static final DataComponentType<BeltContents> COMPONENT = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            UniversalUtilityBelt.id("belt_contents"),
            DataComponentType.<BeltContents>builder()
                    .persistent(CODEC)
                    .networkSynchronized(STREAM_CODEC)
                    .build()
    );

    public BeltContents {
        items = normalized(items);
    }

    public static BeltContents empty() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) list.add(ItemStack.EMPTY);
        return new BeltContents(list);
    }

    private static BeltContents normalized(List<ItemStack> source) {
        List<ItemStack> result = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = i < source.size() ? source.get(i) : ItemStack.EMPTY;
            result.add(stack == null ? ItemStack.EMPTY : stack.copy());
        }
        return new BeltContentsRaw(result).contents();
    }

    private record BeltContentsRaw(List<ItemStack> value) {
        BeltContents contents() {
            // Avoid invoking the public canonical constructor recursively.
            return new BeltContents(value, true);
        }
    }

    private BeltContents(List<ItemStack> items, boolean ignored) {
        this.items = List.copyOf(items);
    }

    public static void register() {
        // Class initialization performs the registry registration.
    }

    public ItemStack get(int slot) {
        return slot < 0 || slot >= SIZE ? ItemStack.EMPTY : items.get(slot).copy();
    }

    public BeltContents with(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SIZE) return this;
        List<ItemStack> next = new ArrayList<>(items);
        next.set(slot, stack == null ? ItemStack.EMPTY : stack.copy());
        return new BeltContents(next, true);
    }
}
