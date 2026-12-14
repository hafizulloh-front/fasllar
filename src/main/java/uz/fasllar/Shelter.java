package uz.fasllar;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

public class Shelter {
    private static final int LIMIT = 700;

    public static boolean hasRoof(Level level, BlockPos pos) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1;
    }

    /** Yopiq xona: tomi va devorlari butun bo'lsa, havo tashqariga chiqolmaydi. */
    public static boolean isWarmRoom(Level level, BlockPos start) {
        if (!hasRoof(level, start)) return false;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n) || !level.hasChunkAt(n)) continue;
                if (!level.getBlockState(n).getCollisionShape(level, n).isEmpty()) continue;
                seen.add(n);
                if (seen.size() > LIMIT) return false;
                queue.add(n);
            }
        }
        return true;
    }
}
