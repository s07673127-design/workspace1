package com.enderguardian.client;

import com.enderguardian.dialogue.DialogueView;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.network.Profile;
import net.minecraft.client.Minecraft;

/** Receives everything the server sends. */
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

    public static void voice(GuardianNetwork.VoicePacket packet) {
        VoicePlayer.play(packet);
    }

    public static void dialogue(DialogueView view) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof DialogueScreen open) {
            open.update(view);
        } else if (!view.options().isEmpty()) {
            minecraft.setScreen(new DialogueScreen(view));
        }
    }
}
