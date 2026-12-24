package dqruong;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Khối 14x14x14 đứng độc lập; không có nắp bật nên mở được cả khi bị khối khác đè lên. */
final class RuongBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
	static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	private static final VoxelShape HINH = Block.column(14, 0, 14);
	final Bac bac;

	RuongBlock(Bac bac, Properties p) {
		super(p);
		this.bac = bac;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, WATERLOGGED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext c) {
		return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite())
			.setValue(WATERLOGGED, c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER);
	}

	@Override
	protected FluidState getFluidState(BlockState s) {
		return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(s);
	}

	@Override
	protected BlockState updateShape(BlockState s, LevelReader w, ScheduledTickAccess lich, BlockPos p, Direction huong, BlockPos ben, BlockState sBen, RandomSource r) {
		if (s.getValue(WATERLOGGED)) lich.scheduleTick(p, Fluids.WATER, Fluids.WATER.getTickDelay(w));
		return super.updateShape(s, w, lich, p, huong, ben, sBen, r);
	}

	@Override
	protected BlockState rotate(BlockState s, Rotation r) {
		return s.setValue(FACING, r.rotate(s.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState s, Mirror m) {
		return s.rotate(m.getRotation(s.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) {
		return HINH;
	}

	@Override
	protected boolean isPathfindable(BlockState s, PathComputationType kieu) {
		return false;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
		return new RuongBlockEntity(p, s);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level w, BlockPos p, Player ai, BlockHitResult trung) {
		if (w instanceof ServerLevel sv && w.getBlockEntity(p) instanceof RuongBlockEntity ruong) {
			ai.openMenu(ruong);
			PiglinAi.angerNearbyPiglins(sv, ai, true); // như rương thường
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void tick(BlockState s, ServerLevel w, BlockPos p, RandomSource r) {
		if (w.getBlockEntity(p) instanceof RuongBlockEntity ruong) ruong.kiemNguoiMo();
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel w, BlockPos p, boolean piston) {
		Containers.updateNeighboursAfterDestroy(s, w, p);
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState s) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState s, Level w, BlockPos p, Direction huong) {
		return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(w.getBlockEntity(p));
	}
}
