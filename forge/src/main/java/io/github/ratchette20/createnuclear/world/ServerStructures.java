package io.github.ratchette20.createnuclear.world;

import io.github.ratchette20.createnuclear.core.network.StructureManager;
import net.minecraftforge.event.server.ServerStoppedEvent;

/**
 * Registre des structures assemblées de la partie en cours. Il est vidé à l'arrêt du serveur pour ne rien
 * mélanger d'un monde à l'autre.
 *
 * <p>Il est sauvegardé et rechargé par {@link StructurePersistence} (réassemblage depuis le monde au démarrage).
 */
public final class ServerStructures {

    private static StructureManager manager = new StructureManager();

    private ServerStructures() {
    }

    public static StructureManager get() {
        return manager;
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        manager = new StructureManager();
    }
}
