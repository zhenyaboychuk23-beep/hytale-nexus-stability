package fr.arnaud.nexus.item.weapon.system;

import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.io.adapter.PacketFilter;
import com.hypixel.hytale.server.core.io.handlers.game.GamePacketHandler;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

public final class WeaponAbilityGuard {

    private PacketFilter registeredFilter;

    public void register() {
        if (registeredFilter != null) return;
        registeredFilter = (packetHandler, packet) -> {
            if (!(packetHandler instanceof GamePacketHandler gameHandler)) return false;
            PlayerRef playerRef = gameHandler.getPlayerRef();
            return playerRef != null && interceptAbilityUse(playerRef, packet);
        };
        PacketAdapters.registerInbound(registeredFilter);
    }

    public void unregister() {
        if (registeredFilter == null) return;
        PacketAdapters.deregisterInbound(registeredFilter);
        registeredFilter = null;
    }

    private boolean interceptAbilityUse(
        @NonNullDecl PlayerRef playerRef,
        @NonNullDecl Packet packet
    ) {
        if (!(packet instanceof SyncInteractionChains syncPacket)) return false;

        for (SyncInteractionChain chain : syncPacket.updates) {
            if (chain.data == null || !chain.initial) continue;
            if (chain.interactionType != InteractionType.Primary
                && chain.interactionType != InteractionType.Secondary) continue;

            //TODO: Prevent player from using non-equipped weapons
            //if (chain.activeHotbarSlot != 0) return true;
        }

        return false;
    }
}
