package dqruong;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Vật phẩm rương: ngồi rồi bấm vào rương bậc thấp hơn thì thay khối tại chỗ, còn lại đặt khối như thường. */
final class RuongItem extends BlockItem {
	// hai chỗ tiêm lỗi cho tự kiểm; chạy thật không ai đổi
	static BiPredicate<Level, BlockPos> oMay = RuongItem::trongMay;
	static boolean gaHongThay;
	/** Dữ liệu của rương mà nâng cấp chép sang được; có khoá lạ nghĩa là mod khác đang gửi gì ở đó (bộ lọc Tom's Storage giữ vật phẩm thật). */
	private static final Set<String> CHEP_DUOC = Set.of("id", "x", "y", "z", "Items", "CustomName", "components");
	final Bac bac;

	RuongItem(Bac bac, Properties p) {
		super(bac.khoi, p);
		this.bac = bac;
	}

	@Override
	public InteractionResult useOn(UseOnContext c) {
		Player ai = c.getPlayer();
		if (ai == null || !ai.isSecondaryUseActive() || ai.isSpectator() || !nhanNangCap(c.getLevel().getBlockState(c.getClickedPos()))) return super.useOn(c);
		// phía người chơi chỉ vung tay, không đoán trước khối nào
		if (!(c.getLevel() instanceof ServerLevel w)) return InteractionResult.SUCCESS;
		BlockPos p = c.getClickedPos();
		if (!(w.getBlockEntity(p) instanceof BaseContainerBlockEntity kho)) return InteractionResult.FAIL;
		String loi = tuChoi(w, ai, kho, c.getClickedFace(), c.getItemInHand());
		if (loi != null) {
			ai.sendOverlayMessage(Component.translatable("dqruong.tu_choi." + loi));
			return InteractionResult.FAIL;
		}
		return nang(w, (ServerPlayer) ai, kho, c.getItemInHand()) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
	}

	private boolean nhanNangCap(BlockState s) {
		return s.is(Blocks.CHEST) || s.is(Blocks.BARREL) || s.getBlock() instanceof RuongBlock r && r.bac.ordinal() < bac.ordinal();
	}

	/** Lý do không cho nâng cấp (đuôi khoá dịch), null là được. */
	static String tuChoi(ServerLevel w, Player ai, BaseContainerBlockEntity kho, Direction mat, ItemStack tay) {
		BlockPos p = kho.getBlockPos();
		if (!ai.mayUseItemAt(p.relative(mat), mat, tay) || !w.mayInteract(ai, p)) return "khong_duoc";
		if (oMay.test(w, p)) return "may";
		if (kho instanceof RandomizableContainer r && r.getLootTable() != null) return "chua_mo";
		if (kho.isLocked()) return "khoa";
		if (!CHEP_DUOC.containsAll(kho.saveWithFullMetadata(w.registryAccess()).keySet())) return "gan_them";
		return dangMo(w, kho) ? "dang_mo" : null;
	}

	/** Có ai đang mở màn hình có ô thuộc kho này, kể cả màn hình rương đôi. */
	private static boolean dangMo(ServerLevel w, Container kho) {
		for (ServerPlayer q : w.players())
			for (Slot o : q.containerMenu.slots)
				if (o.container == kho || o.container instanceof CompoundContainer doi && doi.contains(kho)) return true;
		return false;
	}

	private boolean nang(ServerLevel w, ServerPlayer ai, BaseContainerBlockEntity kho, ItemStack tay) {
		BlockPos p = kho.getBlockPos();
		BlockState cu = w.getBlockState(p);
		Direction huong = cu.getValue(cu.is(Blocks.BARREL) ? BarrelBlock.FACING : RuongBlock.FACING);
		if (huong.getAxis().isVertical()) huong = ai.getDirection().getOpposite();
		ItemStack[] mon = new ItemStack[kho.getContainerSize()];
		for (int i = 0; i < mon.length; i++) mon[i] = kho.getItem(i);
		Component ten = tay.getOrDefault(DataComponents.CUSTOM_NAME, kho.getCustomName()); // rương đã đặt tên ở đe thì lấy tên đó
		DataComponentMap phu = kho.components();
		// phải dọn kho cũ trước khi thay khối, không thì game đổ đồ ra đất và đồ bị nhân đôi
		kho.clearContent();
		BlockState thay = bac.khoi.defaultBlockState().setValue(RuongBlock.FACING, huong)
			.setValue(RuongBlock.WATERLOGGED, cu.getValueOrElse(BlockStateProperties.WATERLOGGED, false));
		if (gaHongThay || !w.setBlock(p, thay, Block.UPDATE_ALL)) {
			for (int i = 0; i < mon.length; i++) kho.setItem(i, mon[i]); // không thay được khối thì trả đồ về kho cũ
			return false;
		}
		RuongBlockEntity moi = (RuongBlockEntity) w.getBlockEntity(p);
		if (ten != null) moi.applyComponents(DataComponentMap.builder().set(DataComponents.CUSTOM_NAME, ten).build(), DataComponentPatch.EMPTY);
		moi.setComponents(phu);
		for (int i = 0; i < mon.length; i++) moi.setItem(i, mon[i]);
		moi.setChanged();
		w.playSound(null, p, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1);
		// trừ rương trên tay trước để ô trống đó nhận được rương cũ
		if (!ai.hasInfiniteMaterials()) tay.shrink(1);
		ai.getInventory().placeItemBackInInventory(new ItemStack(cu.getBlock().asItem()), Prediction.SERVER_ONLY);
		return true;
	}

	/** Hỏi mod máy farm qua phản chiếu vì máy người chơi không có mod đó; chỉ tìm khi cần tới lần đầu. */
	static final class May {
		static final MethodHandle HAM = tim();

		private static MethodHandle tim() {
			try {
				return MethodHandles.publicLookup().findStatic(Class.forName("dqmay.BaoVe"), "trongMay", MethodType.methodType(boolean.class, Level.class, BlockPos.class));
			} catch (ReflectiveOperationException | LinkageError e) {
				return null;
			}
		}
	}

	private static boolean trongMay(Level w, BlockPos p) {
		try {
			return May.HAM != null && (boolean) May.HAM.invokeExact(w, p);
		} catch (Throwable e) {
			return false; // mod máy đổi hàm thì coi như không phải máy
		}
	}
}
