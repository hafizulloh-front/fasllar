package uz.fasllar;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Qishloq aholisi uyini faslga moslaydi. Uylar buzilmaydi: faqat bo'sh joyga
 * bezak qo'yiladi va fasl almashganda o'sha bezaklar olib tashlanadi.
 */
public class Villages extends SavedData {
    private record Deco(long pos, String block, int season) {}

    private final List<Deco> decos = new ArrayList<>();

    private static Villages load(CompoundTag tag) {
        Villages v = new Villages();
        ListTag list = tag.getList("decos", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            v.decos.add(new Deco(t.getLong("pos"), t.getString("block"), t.getInt("season")));
        }
        return v;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Deco d : decos) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", d.pos());
            t.putString("block", d.block());
            t.putInt("season", d.season());
            list.add(t);
        }
        tag.put("decos", list);
        return tag;
    }

    static void update(ServerLevel level) {
        Villages data = level.getDataStorage().computeIfAbsent(Villages::load, Villages::new, "fasllar_villages");
        data.removeOld(level);
        for (ServerPlayer player : level.players()) {
            for (Villager v : level.getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(64))) {
                v.getBrain().getMemory(MemoryModuleType.HOME).ifPresent(home -> data.decorate(level, home));
            }
        }
    }

    private void removeOld(ServerLevel level) {
        boolean changed = decos.removeIf(d -> {
            BlockPos pos = BlockPos.of(d.pos());
            if (d.season() == Season.current.ordinal() || !level.hasChunkAt(pos)) return false;
            Block block = BuiltInRegistries.BLOCK.get(new ResourceLocation(d.block()));
            if (level.getBlockState(pos).is(block)) level.removeBlock(pos, false);
            return true;
        });
        if (changed) setDirty();
    }

    private void decorate(ServerLevel level, GlobalPos home) {
        if (home.dimension() != level.dimension()) return;
        BlockPos bed = home.pos();
        long near = decos.stream().filter(d -> BlockPos.of(d.pos()).closerThan(bed, 8)).count();
        if (near >= 3) return;
        for (int i = 0; i < 12; i++) {
            BlockPos pos = bed.offset(level.random.nextInt(9) - 4, level.random.nextInt(3) - 1,
                    level.random.nextInt(9) - 4);
            if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) continue;
            if (!level.getBlockState(pos.below()).isSolidRender(level, pos.below())) continue;
            BlockState state = switch (Season.current) {
                case QISH -> Blocks.LANTERN.defaultBlockState();
                case BAHOR -> Blocks.POTTED_DANDELION.defaultBlockState();
                case YOZ -> Blocks.POTTED_POPPY.defaultBlockState();
                case KUZ -> Blocks.PUMPKIN.defaultBlockState();
            };
            level.setBlockAndUpdate(pos, state);
            decos.add(new Deco(pos.asLong(), BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
                    Season.current.ordinal()));
            setDirty();
            return;
        }
    }
}
