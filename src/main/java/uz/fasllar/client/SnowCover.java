package uz.fasllar.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.player.Player;

/** Har bir o'yinchi ustida qancha qor turgani (0..1). */
public class SnowCover {
    public float top, front, back, left, right;

    private static final Map<Player, SnowCover> ALL = new WeakHashMap<>();

    public static SnowCover of(Player p) {
        return ALL.computeIfAbsent(p, k -> new SnowCover());
    }

    static float step(float v, float change) {
        return Math.max(0, Math.min(1, v + change));
    }
}
