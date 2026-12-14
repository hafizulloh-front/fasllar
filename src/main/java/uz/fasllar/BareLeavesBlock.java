package uz.fasllar;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** To'kilgan barg o'rni: ko'rinmaydi, bahorda aynan o'sha barg qaytadi. */
public class BareLeavesBlock extends Block {
    public enum Kind implements StringRepresentable {
        OAK(Blocks.OAK_LEAVES), BIRCH(Blocks.BIRCH_LEAVES), JUNGLE(Blocks.JUNGLE_LEAVES),
        ACACIA(Blocks.ACACIA_LEAVES), DARK_OAK(Blocks.DARK_OAK_LEAVES), MANGROVE(Blocks.MANGROVE_LEAVES),
        CHERRY(Blocks.CHERRY_LEAVES), AZALEA(Blocks.AZALEA_LEAVES),
        FLOWERING_AZALEA(Blocks.FLOWERING_AZALEA_LEAVES);

        public final Block leaves;

        Kind(Block leaves) { this.leaves = leaves; }

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);

    public BareLeavesBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KIND, Kind.OAK).setValue(LeavesBlock.DISTANCE, 1));
    }

    /** Archa bargi hayotdagidek to'kilmaydi, o'yinchi qo'ygan barglarga ham tegilmaydi. */
    public BlockState shed(BlockState leaf) {
        for (Kind kind : Kind.values()) {
            if (leaf.is(kind.leaves) && !leaf.getValue(LeavesBlock.PERSISTENT)
                    && !leaf.getValue(LeavesBlock.WATERLOGGED)) {
                return defaultBlockState().setValue(KIND, kind)
                        .setValue(LeavesBlock.DISTANCE, leaf.getValue(LeavesBlock.DISTANCE));
            }
        }
        return null;
    }

    public static BlockState regrow(BlockState bare) {
        return bare.getValue(KIND).leaves.defaultBlockState()
                .setValue(LeavesBlock.DISTANCE, bare.getValue(LeavesBlock.DISTANCE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND, LeavesBlock.DISTANCE);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
