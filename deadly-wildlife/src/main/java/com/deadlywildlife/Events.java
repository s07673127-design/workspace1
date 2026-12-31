package com.deadlywildlife;

import com.deadlywildlife.entity.DeadlyAnimal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

final class Events {
    private Events() {
    }

    /** Hemotoxin keeps wounds open: slow healing from food and regeneration does nothing, instant health still helps. */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (event.getAmount() <= 1 && event.getEntity().hasEffect(DeadlyWildlife.VENOMS.get("hemotoxin").get())) {
            event.setCanceled(true);
        }
    }

    /** Who eats a poison frog does not enjoy it. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof DeadlyAnimal animal && animal.species().has("toxic") && event.getSource().getDirectEntity() instanceof LivingEntity killer
                && !(killer instanceof Player)) {
            animal.poison(killer, 1);
        }
    }
}
