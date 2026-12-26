package com.universalutilitybelt;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side state for borrowed belt tools and their recovery settings.
 * Lifecycle transitions remain in UniversalUtilityBelt so this extraction
 * does not change when or how borrowed items are returned.
 */
final class BorrowedToolState {
    private BorrowedToolState() {}

    record BeltLocation(ItemStack stack, Runnable update) {}
    record ActiveBeltSelection(ItemStack beltStack, int beltSlot, int hotbarSlot, Item borrowedItem, ItemStack previousStack, boolean automaticToolSelection, String trackingId) {}
    static final Map<UUID, Map<Integer, ActiveBeltSelection>> ACTIVE_BELT_SELECTIONS = new HashMap<>();
    /** Borrowed stacks that left accessible player storage remain recoverable by tracking ID. */
    static final Map<UUID, Map<String, ActiveBeltSelection>> PENDING_BORROWED_RETURNS = new HashMap<>();
    static final Map<UUID, Map<Integer, Boolean>> AUTO_RETURN_SETTINGS = new HashMap<>();
    static final Map<UUID, Boolean> BELT_POWER_SETTINGS = new HashMap<>();
    record PermanentToolSlotSettings(boolean enabled, int slot) {}
    static final Map<UUID, PermanentToolSlotSettings> PERMANENT_TOOL_SLOTS = new HashMap<>();
    /** Saved copy of one selection. The belt is found again when the player rejoins. */
    record SavedSelection(int beltSlot, int hotbarSlot, Item borrowedItem, ItemStack previousStack, boolean automaticToolSelection, String trackingId, String beltIdentity, boolean pending) {
        static final Codec<SavedSelection> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("belt_slot").forGetter(SavedSelection::beltSlot),
                Codec.INT.fieldOf("hotbar_slot").forGetter(SavedSelection::hotbarSlot),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("borrowed_item").forGetter(SavedSelection::borrowedItem),
                ItemStack.OPTIONAL_CODEC.fieldOf("previous_stack").forGetter(SavedSelection::previousStack),
                Codec.BOOL.fieldOf("automatic").forGetter(SavedSelection::automaticToolSelection),
                Codec.STRING.fieldOf("tracking_id").forGetter(SavedSelection::trackingId),
                Codec.STRING.optionalFieldOf("belt_identity", "").forGetter(SavedSelection::beltIdentity),
                Codec.BOOL.optionalFieldOf("pending", false).forGetter(SavedSelection::pending)
        ).apply(instance, SavedSelection::new));
    }

    /** Stored in the player's own data, so it is saved together with their inventory. */
    static final AttachmentType<List<SavedSelection>> SAVED_SELECTIONS = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "borrowed_items"), SavedSelection.CODEC.listOf());
}
