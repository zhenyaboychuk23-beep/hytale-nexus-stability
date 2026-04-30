package fr.arnaud.nexus.item.weapon.system;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.io.adapter.PacketFilter;
import com.hypixel.hytale.server.core.io.handlers.game.GamePacketHandler;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.arnaud.nexus.item.weapon.component.PlayerWeaponStateComponent;
import fr.arnaud.nexus.item.weapon.data.WeaponTag;
import org.bson.BsonDocument;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

public final class WeaponSwapSystem {

    private final WeaponEquipSystem equipSystem;
    private PacketFilter registeredFilter;

    public WeaponSwapSystem(WeaponEquipSystem equipSystem) {
        this.equipSystem = equipSystem;
    }

    public void register() {
        if (registeredFilter != null) return;
        registeredFilter = (packetHandler, packet) -> {
            if (!(packetHandler instanceof GamePacketHandler gameHandler)) return false;
            PlayerRef playerRef = gameHandler.getPlayerRef();
            return playerRef != null && interceptAbility2(playerRef, packet);
        };
        PacketAdapters.registerInbound(registeredFilter);
    }

    public void unregister() {
        if (registeredFilter == null) return;
        PacketAdapters.deregisterInbound(registeredFilter);
        registeredFilter = null;
    }

    private boolean interceptAbility2(
        @NonNullDecl PlayerRef playerRef,
        @NonNullDecl Packet packet
    ) {
        if (!(packet instanceof SyncInteractionChains syncPacket)) return false;

        for (SyncInteractionChain chain : syncPacket.updates) {
            if (chain.data == null || !chain.initial) continue;
            if (chain.interactionType != InteractionType.Ability2) continue;

            Ref<EntityStore> ref = playerRef.getReference();
            if (ref == null || !ref.isValid()) return false;

            Store<EntityStore> store = ref.getStore();
            World world = store.getExternalData().getWorld();
            if (world == null) return false;

            world.execute(() -> performSwap(ref, store));

            return false;
        }

        return false;
    }

    private void performSwap(Ref<EntityStore> ref, Store<EntityStore> store) {
        PlayerWeaponStateComponent state = store.getComponent(
            ref, PlayerWeaponStateComponent.getComponentType()
        );
        if (state == null) return;

        BsonDocument incomingDoc = state.getInactiveDocument();
        if (incomingDoc == null) return;

        state.activeTag = state.getInactiveTag();

        InventoryComponent.Hotbar hotbar = store.getComponent(
            ref, InventoryComponent.Hotbar.getComponentType()
        );
        if (hotbar == null) return;

        ItemStack activeStack = buildStack(state.activeTag, incomingDoc);
        hotbar.getInventory().setItemStackForSlot((short) 0, activeStack);
        hotbar.markDirty();

        store.putComponent(ref, PlayerWeaponStateComponent.getComponentType(), state);
        equipSystem.onWeaponEquipped(ref, activeStack, store);
    }

    private ItemStack buildStack(WeaponTag tag, BsonDocument doc) {
        String archetypeId = doc.containsKey("archetype_id")
            ? doc.getString("archetype_id").getValue()
            : (tag == WeaponTag.MELEE
               ? "Nexus_Melee_Sword_Default"
               : "Nexus_Ranged_Staff_Default");
        return new ItemStack(archetypeId, 1, doc);
    }
}
