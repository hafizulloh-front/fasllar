package uz.fasllar;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * O'yinchi atrofidagi 80 blokni ketma-ket aylanib chiqadi, hech bir joy tushib qolmaydi.
 * Bir tikda cheklangan miqdorda blok o'zgaradi, shunda o'yin qotmaydi.
 */
public class Sweep {
    private static final int CHUNKS = 5; // 5 chunk = 80 blok
    private static final int FLAGS = 2 | 16; // qo'shni bloklarni qayta hisoblamaydi
    private static final List<int[]> ORDER = new ArrayList<>();
    private static final Map<UUID, Integer> CURSOR = new HashMap<>();

    static {
        for (int x = -CHUNKS; x <= CHUNKS; x++) {
            for (int z = -CHUNKS; z <= CHUNKS; z++) ORDER.add(new int[] {x, z});
        }
        ORDER.sort(Comparator.comparingInt((int[] o) -> o[0] * o[0] + o[1] * o[1]));
    }

    static void run(ServerLevel level, ServerPlayer player) {
        int cursor = CURSOR.getOrDefault(player.getUUID(), 0);
        int budget = Fasllar.CHANGES.get();
        int total = ORDER.size() * 256;
        for (int i = 0; i < 384 && budget > 0; i++) {
            int[] o = ORDER.get(cursor / 256);
            int cx = (player.getBlockX() >> 4) + o[0];
            int cz = (player.getBlockZ() >> 4) + o[1];
            if (level.hasChunk(cx, cz)) {
                budget -= column(level, cx * 16 + cursor % 16, cz * 16 + (cursor % 256) / 16);
            }
            cursor = (cursor + 1) % total;
        }
        CURSOR.put(player.getUUID(), cursor);
    }

    /** Bitta ustunni faslga moslaydi va o'zgargan bloklar sonini qaytaradi. */
    private static int column(ServerLevel level, int x, int z) {
        boolean winter = Season.current == Season.QISH;
        int changed = trees(level, x, z, winter);
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
        return changed + (winter ? freeze(level, top) : thaw(level, top));
    }

    private static int trees(ServerLevel level, int x, int z, boolean winter) {
        BareLeavesBlock bare = (BareLeavesBlock) Fasllar.BARE_LEAVES.get();
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, surface, z);
        int changed = 0;
        for (int y = surface - 1; y > surface - 40 && y > level.getMinBuildHeight(); y--) {
            BlockState state = level.getBlockState(pos.setY(y));
            if (winter && state.getBlock() instanceof LeavesBlock) {
                BlockState next = bare.shed(state);
                if (next != null) {
                    level.setBlock(pos, next, FLAGS);
                    changed++;
                }
            } else if (!winter && state.is(bare)) {
                level.setBlock(pos, BareLeavesBlock.regrow(state), FLAGS);
                changed++;
            } else if (state.isSolidRender(level, pos) && !state.is(BlockTags.LOGS)
                    && !state.is(Blocks.SNOW_BLOCK)) {
                break; // yerga yetdik
            }
        }
        return changed;
    }

    private static boolean isVanilla(Block block) {
        return "minecraft".equals(ForgeRegistries.BLOCKS.getKey(block).getNamespace());
    }

    private static int freeze(ServerLevel level, BlockPos top) {
        BlockPos below = top.below();
        BlockState ground = level.getBlockState(below);
        BlockState here = level.getBlockState(top);

        if (ground.is(Blocks.WATER) && level.getFluidState(below).getType() == Fluids.WATER) {
            level.setBlock(below, Blocks.ICE.defaultBlockState(), 2);
            return 1;
        }

        // Ochiq havodagi ekinlar quriydi; yorug' va tomli issiqxonada yashaydi
        if (here.getBlock() instanceof CropBlock || here.getBlock() instanceof StemBlock) {
            if (!isVanilla(here.getBlock()) || level.getBrightness(LightLayer.BLOCK, top) >= 10) return 0;
            level.setBlock(top, Blocks.AIR.defaultBlockState(), 2);
            return 1;
        }

        boolean plant = here.is(Blocks.GRASS) || here.is(Blocks.FERN) || here.is(Blocks.TALL_GRASS)
                || here.is(Blocks.LARGE_FERN) || here.is(BlockTags.FLOWERS) && here.getFluidState().isEmpty();
        Block bare = Fasllar.BARE_LEAVES.get();

        if (here.is(Blocks.SNOW)) {
            if (!level.isRaining()) return 0;
            Direction downwind = Direction.getNearest(Season.windX, 0, Season.windZ);
            BlockPos wall = top.relative(downwind);
            boolean drift = level.hasChunkAt(wall) && level.getBlockState(wall).isSolidRender(level, wall);
            int max = drift ? 2 + Math.round(Season.windPower * 4) : 2;
            int layers = here.getValue(SnowLayerBlock.LAYERS);
            if (layers < max && level.random.nextFloat() < (drift ? 0.2f : 0.03f)) {
                level.setBlock(top, here.setValue(SnowLayerBlock.LAYERS, layers + 1), 2);
                return 1;
            }
            return 0;
        }

        if (!here.isAir() && !plant && !here.is(bare)) return 0;
        if (Blocks.SNOW.defaultBlockState().canSurvive(level, top)) {
            level.setBlock(top, Blocks.SNOW.defaultBlockState(), 2);
            return 1;
        }
        SnowCapBlock.Kind kind = SnowCapBlock.kindFor(ground);
        if (kind != null) {
            level.setBlock(top, Fasllar.SNOW_CAP.get().defaultBlockState().setValue(SnowCapBlock.KIND, kind), 2);
            return 1;
        }
        return 0;
    }

    private static int thaw(ServerLevel level, BlockPos top) {
        BlockState here = level.getBlockState(top);
        if (here.is(Fasllar.SNOW_CAP.get())) {
            level.removeBlock(top, false);
            return 1;
        }
        if (Season.current == Season.BAHOR && here.getBlock() instanceof CropBlock
                && isVanilla(here.getBlock()) && level.random.nextFloat() < 0.2f) {
            here.randomTick(level, top, level.random);
        }
        if (level.getBiome(top).value().getBaseTemperature() < 0.15f) return 0; // doimiy qorli joylar
        for (BlockPos pos : new BlockPos[] {top, top.below()}) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.SNOW)) {
                level.removeBlock(pos, false);
                return 1;
            }
            if (state.is(Blocks.ICE)) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
                return 1;
            }
        }
        return 0;
    }
}
