package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import com.modpackoptimizer.Settings;
import net.minecraft.client.Minecraft;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/**
 * The graphics driver was restarted under the running game. Only a new start of the game brings a picture again, and the
 * game itself cannot show anything any more, so the system has to ask. The world is paused and saved first.
 */
final class DriverGone {
    private DriverGone() {}

    static void tell(String state) {
        ModpackOptimizer.LOG.error("The graphics driver no longer draws anything for the game: Windows most likely restarted it "
                + "after it had not answered. The game has to be started again; a newer graphics driver helps. {}", state);
        boolean lighter = Settings.driverStopped();
        Minecraft game = Minecraft.getInstance();
        game.pauseGame(false);
        boolean russian = game.getLanguageManager().getSelected().startsWith("ru");
        // Without quotes and apostrophes: the library does not pass them on.
        String text = russian
                ? "Драйвер видеокарты перестал рисовать игру. Картинку может вернуть только перезапуск игры. Помогает новый драйвер видеокарты."
                        + (lighter ? " При следующем запуске графика будет легче." : "") + "\n\nСохранить мир и закрыть игру?"
                : "The graphics driver stopped drawing the game. Only a restart of the game brings the picture back. A newer graphics driver helps."
                        + (lighter ? " The next start uses lighter graphics." : "") + "\n\nSave the world and close the game?";
        // Blocks this thread; the pause reaches the server with the next frame, hence a thread of its own.
        Thread asking = new Thread(() -> {
            if (TinyFileDialogs.tinyfd_messageBox("Minecraft", text, "yesno", "error", true)) {
                game.execute(game::stop);
            }
        }, "Modpack Optimizer question");
        asking.setDaemon(true);
        asking.start();
    }
}
