package uz.fasllar.client;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import uz.fasllar.Fasllar;
import uz.fasllar.Season;

@Mod.EventBusSubscriber(modid = Fasllar.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientSetup {
    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            PlayerRenderer renderer = e.getSkin(skin);
            if (renderer != null) renderer.addLayer(new SnowOnPlayer(renderer));
        }
    }

    /** Faqat vanilla o'simliklar rangi o'zgaradi, boshqa modlarnikiga tegilmaydi. */
    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Block e) {
        e.register((state, view, pos, tint) -> season(view != null && pos != null
                        ? BiomeColors.getAverageFoliageColor(view, pos) : FoliageColor.getDefaultColor(), true),
                Blocks.OAK_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.JUNGLE_LEAVES,
                Blocks.ACACIA_LEAVES, Blocks.MANGROVE_LEAVES, Blocks.BIRCH_LEAVES);
        e.register((state, view, pos, tint) -> season(view != null && pos != null
                        ? BiomeColors.getAverageGrassColor(view, pos) : GrassColor.get(0.5, 1.0), false),
                Blocks.GRASS_BLOCK, Blocks.GRASS, Blocks.TALL_GRASS, Blocks.FERN);
    }

    private static int season(int base, boolean leaves) {
        return switch (Season.current) {
            case QISH -> mix(base, leaves ? 0x6E5F50 : 0xA8B0A0, 0.8f);
            case BAHOR -> mix(base, 0x6FD640, 0.45f);
            case YOZ -> base;
            case KUZ -> mix(base, leaves ? 0xD9791E : 0xB5A03A, 0.75f);
        };
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
