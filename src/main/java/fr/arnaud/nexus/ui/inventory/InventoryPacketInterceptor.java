package fr.arnaud.nexus.ui.inventory;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.window.ClientOpenWindow;
import com.hypixel.hytale.protocol.packets.window.CloseWindow;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.io.adapter.PacketFilter;
import com.hypixel.hytale.server.core.io.handlers.game.GamePacketHandler;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class InventoryPacketInterceptor {

    private static final long OPEN_DEBOUNCE_NANOS = 250_000_000L;

    private final Set<Ref<EntityStore>> openInventories = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<Ref<EntityStore>, Long> lastOpenAttemptNanos = new ConcurrentHashMap<>();
    private PacketFilter registeredFilter;

    public void register() {
        if (registeredFilter != null) return;

        registeredFilter = (packetHandler, packet) -> {
            if (!(packetHandler instanceof GamePacketHandler gameHandler)) return false;

            if (packet instanceof CloseWindow closeWindow && closeWindow.id == 0) {
                PlayerRef playerRef = gameHandler.getPlayerRef();
                Ref<EntityStore> ref = playerRef != null ? playerRef.getReference() : null;
                if (ref != null) openInventories.remove(ref);
                return true;
            }

            if (!(packet instanceof ClientOpenWindow)) return false;

            PlayerRef playerRef = gameHandler.getPlayerRef();
            if (playerRef == null) return true;

            Ref<EntityStore> ref = playerRef.getReference();
            if (ref == null || !ref.isValid()) return true;

            long now = System.nanoTime();
            Long lastOpen = lastOpenAttemptNanos.get(ref);
            if (lastOpen != null && now - lastOpen < OPEN_DEBOUNCE_NANOS) return true;
            lastOpenAttemptNanos.put(ref, now);

            if (openInventories.contains(ref)) return true;

            Store<EntityStore> store = ref.getStore();
            World world = store.getExternalData().getWorld();
            if (world == null) return true;

            world.execute(() -> {
                if (!ref.isValid()) {
                    openInventories.remove(ref);
                    return;
                }

                Store<EntityStore> s = ref.getStore();
                Player p = s.getComponent(ref, Player.getComponentType());
                if (p == null) {
                    openInventories.remove(ref);
                    return;
                }

                if (!openInventories.add(ref)) return;
                p.getPageManager().openCustomPage(ref, s, new NexusInventoryPage(playerRef));
            });

            return true;
        };
        PacketAdapters.registerInbound(registeredFilter);
    }

    public void cleanupPlayer(Ref<EntityStore> ref) {
        openInventories.remove(ref);
        lastOpenAttemptNanos.remove(ref);
    }

    public void unregister() {
        if (registeredFilter != null) {
            PacketAdapters.deregisterInbound(registeredFilter);
            registeredFilter = null;
            openInventories.clear();
            lastOpenAttemptNanos.clear();
        }
    }
}
