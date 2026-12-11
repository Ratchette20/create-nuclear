package io.github.ratchette20.createnuclear.world;

import io.github.ratchette20.createnuclear.core.network.StructureManager;
import net.minecraftforge.event.server.ServerStoppedEvent;

/**
 * Registre des structures assemblées de la partie en cours. Il est vidé à l'arrêt du serveur pour ne rien
 * mélanger d'un monde à l'autre.
 *
 * <p>Limite actuelle : il n'est pas sauvegardé. Après un redémarrage, il faut réassembler (le relais, lui, est
 * conservé et retrouve le signal). La persistance passera par les contrôleurs.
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
