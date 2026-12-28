package com.civilizations.client;

import com.civilizations.dialogue.DialogueView;
import com.civilizations.network.CivNetwork;
import com.civilizations.network.Profile;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** Receives the packets of the server on the client thread. */
public final class ClientPackets {
    private static Profile profile = Profile.EMPTY;

    private ClientPackets() {
    }

    public static Profile currentProfile() {
        return profile;
    }

    public static void profile(Profile received) {
        profile = received;
    }

    public static void citizen(CivNetwork.CitizenPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = minecraft.level == null ? null : minecraft.level.getEntity(packet.entity());
        if (entity != null) {
            packet.apply(entity);
        }
    }

    public static void dialogue(DialogueView view) {
        Minecraft.getInstance().setScreen(view.kind() == DialogueView.Kind.TALK ? new DialogueScreen(view) : new DuelScreen(view));
    }

    public static void questBoard(CivNetwork.QuestBoardPacket packet) {
        // Keeps the selected quest when the list is refreshed.
        ResourceLocation selected = Minecraft.getInstance().screen instanceof QuestScreen screen ? screen.selectedId() : null;
        Minecraft.getInstance().setScreen(new QuestScreen(packet, selected));
    }
}
