package com.mcatogether.client;

import com.mcatogether.McaTogether;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The babies of MCA are flat pictures; here they are small people in a blanket. */
@Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BabyModels {
    private static final String[] BABIES = {"baby_boy", "baby_girl"};

    private BabyModels() {
    }

    @SubscribeEvent
    public static void onRegister(ModelEvent.RegisterAdditional event) {
        for (String baby : BABIES) {
            event.register(McaTogether.id("item/" + baby));
        }
    }

    @SubscribeEvent
    public static void onBake(ModelEvent.ModifyBakingResult event) {
        for (String baby : BABIES) {
            BakedModel model = event.getModels().get(McaTogether.id("item/" + baby));
            if (model != null) {
                // Babies of the joke villagers are wrapped in the same blanket.
                for (String item : new String[] {baby, "sirben_" + baby}) {
                    event.getModels().put(new ModelResourceLocation(new ResourceLocation("mca", item), "inventory"), model);
                }
            }
        }
    }

    /** The screen gets dark for a moment after the hug. */
    @Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT)
    public static final class Dark {
        private Dark() {
        }

        @SubscribeEvent
        public static void onGui(RenderGuiEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            Stage.Role role = minecraft.player == null ? null : Stage.of(minecraft.player);
            if (role == null || role.act() != com.mcatogether.Act.FAMILY) {
                return;
            }
            float age = role.age(event.getPartialTick());
            float dark = Math.min(1, Math.min((age - 70) / 40, (200 - age) / 30));
            if (dark > 0.02F) {
                event.getGuiGraphics().fill(0, 0, event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight(), (int) (dark * 255) << 24);
            }
        }
    }
}
