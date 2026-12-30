package toughasnails.temperature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public class AreaFill {
    public record FillPos(BlockPos pos, int depth, Direction source) {}

    public interface PositionChecker {
        void onSolid(Level level, FillPos pos);

        void onPassable(Level level, FillPos pos);

        boolean isPassable(Level level, FillPos pos);
    }
}
