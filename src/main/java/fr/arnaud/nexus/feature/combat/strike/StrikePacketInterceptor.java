package fr.arnaud.nexus.feature.combat.strike;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.io.adapter.PacketFilter;
import com.hypixel.hytale.server.core.io.handlers.game.GamePacketHandler;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.arnaud.nexus.feature.ressource.PlayerStatsManager;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

/**
 * Intercepts Ability1 packets on the Netty thread.
 * Validates stamina and opens the hit-collection window on the world thread.
 * Never blocks the packet — always returns false.
 */
public final class StrikePacketInterceptor {

    private final PlayerStatsManager statsManager;
    private PacketFilter registeredFilter;

    public StrikePacketInterceptor(@NonNullDecl PlayerStatsManager statsManager) {
        this.statsManager = statsManager;
    }

    public void register() {
        if (registeredFilter != null) return;
        registeredFilter = (packetHandler, packet) -> {
            if (!(packetHandler instanceof GamePacketHandler gameHandler)) return false;
            PlayerRef playerRef = gameHandler.getPlayerRef();
            return playerRef != null && onPacket(playerRef, packet);
        };
        PacketAdapters.registerInbound(registeredFilter);
    }

    public void unregister() {
        if (registeredFilter == null) return;
        PacketAdapters.deregisterInbound(registeredFilter);
        registeredFilter = null;
    }

    private boolean onPacket(@NonNullDecl PlayerRef playerRef, @NonNullDecl Packet packet) {
        if (!(packet instanceof SyncInteractionChains syncPacket)) return false;

        for (SyncInteractionChain chain : syncPacket.updates) {
            if (chain.interactionType != InteractionType.Ability1) continue;
            if (chain.data == null || !chain.initial) continue;
            scheduleWindowOpen(playerRef);
            return false;
        }

        return false;
    }

    private void scheduleWindowOpen(@NonNullDecl PlayerRef playerRef) {
        Ref<EntityStore> ref = playerRef.getReference();
        if (ref == null || !ref.isValid()) {
            return;
        }

        Store<EntityStore> store = ref.getStore();
        World world = store.getExternalData().getWorld();
        if (world == null) return;

        world.execute(() -> {
            if (!ref.isValid()) return;

            StrikeComponent strike = store.getComponent(ref, StrikeComponent.getComponentType());
            if (strike == null) {
                return;
            }

            if (strike.getState() != StrikeComponent.State.IDLE) {
                return;
            }

            if (!hasEnoughStamina(ref, store)) {
                return;
            }

            drainStamina(ref, store);
            store.putComponent(ref, StrikePendingComponent.getComponentType(), new StrikePendingComponent());
        });
    }

    private boolean hasEnoughStamina(@NonNullDecl Ref<EntityStore> ref,
                                     @NonNullDecl Store<EntityStore> store) {
        float max = statsManager.getMaxStamina(ref, store);
        float current = statsManager.getStamina(ref, store);
        return max > 0f && current >= max * StrikeComponent.STAMINA_COST_RATIO;
    }

    private void drainStamina(@NonNullDecl Ref<EntityStore> ref,
                              @NonNullDecl Store<EntityStore> store) {
        float amount = statsManager.getMaxStamina(ref, store) * StrikeComponent.STAMINA_COST_RATIO;
        statsManager.removeStamina(ref, store, amount);
    }
}
