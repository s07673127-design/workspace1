package com.civilizations.client;

import com.civilizations.api.Civilization;
import com.civilizations.network.CivNetwork;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Base of the windows in which a citizen waits for an answer. */
abstract class TalkScreen extends Screen {
    protected final int entityId;
    protected final Civilization civilization;
    protected final ResourceLocation texture;

    protected TalkScreen(Component title, int entityId, ResourceLocation civilization) {
        super(title);
        this.entityId = entityId;
        this.civilization = CivGui.civilization(civilization);
        this.texture = CivGui.texture(this.civilization);
    }

    @Nullable
    protected Entity citizen() {
        return minecraft == null || minecraft.level == null ? null : minecraft.level.getEntity(entityId);
    }

    @Override
    public void tick() {
        Entity entity = citizen();
        if (entity == null || !entity.isAlive() || minecraft.player == null || minecraft.player.distanceTo(entity) > 10.0F) {
            onClose();
        }
    }

    @Override
    public void onClose() {
        CivNetwork.choose(entityId, "close");
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
