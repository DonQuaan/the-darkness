package dq2vukhi;

import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Gặt Trồng: chuột phải hay đào vào một cây chín thì gặt luôn các cây chín quanh đó, mỗi gốc được trồng lại bằng hạt vừa rơi hoặc hạt trong túi. */
public final class DongGatTrong implements Dong {
	private static final int XA_NHAT = 4;

	/** Chuột phải vào cây chín: gặt chính cây ấy rồi lan ra. */
	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		if (!(p.pick(p.blockInteractionRange(), 1.0F, false) instanceof BlockHitResult nham)) return false;
		BlockPos o = nham.getBlockPos();
		BlockState cay = w.getBlockState(o);
		ItemStack cuoc = p.getMainHandItem();
		if (!chin(cay) || hatGiong(w, o, cay) == null || !w.mayInteract(p, o) || !conBen(cuoc.isDamageableItem(), cuoc.getMaxDamage(), cuoc.getDamageValue())) return false;
		double[] n = d.nho();
		n[0] = 1;
		try {
			if (!p.gameMode.destroyBlock(o)) return false;
			trong(p, w, o, cay);
			lan(d, p, w, o, Math.min(d.p().nguyen("ban_kinh"), XA_NHAT));
			return true;
		} finally {
			n[0] = 0;
		}
	}

	/** nho: [0] là 1 trong lúc đang tự gặt, để những cây ấy không gặt lan tiếp. */
	@Override
	public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
		double[] n = d.nho();
		if (n[0] != 0 || !chin(cu)) return;
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		BlockPos goc = o.immutable();
		int r = Math.min(d.p().nguyen("ban_kinh"), XA_NHAT);
		// đồ rơi của gốc đầu chỉ có sau khi game phá xong khối, nên đợi một tick mới trồng
		Nhip2.sau(1, () -> {
			if (!DongLaoChem.conDuoc(p, w) || p.getMainHandItem() != d.mon()) return;
			n[0] = 1;
			try {
				trong(p, w, goc, cu);
				lan(d, p, w, goc, r);
			} finally {
				n[0] = 0;
			}
		});
	}

	/** Gặt các cây chín trong vuông bán kính r, lệch cao thấp tối đa 1 khối, bằng đúng quyền phá khối của người chơi. */
	private static void lan(Dung d, ServerPlayer p, ServerLevel w, BlockPos goc, int r) {
		int gat = 0;
		for (BlockPos quet : BlockPos.betweenClosed(goc.getX() - r, goc.getY() - 1, goc.getZ() - r, goc.getX() + r, goc.getY() + 1, goc.getZ() + r)) {
			ItemStack cuoc = p.getMainHandItem();
			if (cuoc != d.mon() || !conBen(cuoc.isDamageableItem(), cuoc.getMaxDamage(), cuoc.getDamageValue())) break;
			BlockPos o = quet.immutable();
			if (!w.isLoaded(o) || !w.mayInteract(p, o)) continue;
			BlockState cay = w.getBlockState(o);
			if (!chin(cay) || hatGiong(w, o, cay) == null || !p.gameMode.destroyBlock(o)) continue;
			trong(p, w, o, cay);
			gat++;
		}
		if (gat > 0) {
			DongLaoChem.hat(w, d.he().hat(), Vec3.atCenterOf(goc), 12, r * 0.5);
			DongLaoChem.tieng(w, Vec3.atCenterOf(goc), d, 1.3F);
		}
	}

	/** Trồng lại cây cu tại o như người chơi tự đặt: lấy hạt vừa rơi trước, không có thì lấy trong túi. */
	private static void trong(ServerPlayer p, ServerLevel w, BlockPos o, BlockState cu) {
		if (!w.getBlockState(o).isAir() || !w.mayInteract(p, o)) return;
		BlockItem khoi = hatGiong(w, o, cu);
		if (khoi == null) return;
		Item hat = khoi;
		List<ItemEntity> roi = w.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(0.5), e -> DongHutDo.moiRoi(e) && e.getItem().is(hat));
		if (!roi.isEmpty()) {
			ItemEntity vat = roi.get(0);
			ItemStack chong = vat.getItem().copy();
			if (dat(p, o, cu, khoi, chong)) {
				if (chong.isEmpty()) vat.discard();
				else vat.setItem(chong);
			}
			return;
		}
		Inventory tui = p.getInventory();
		for (int i = 0; i < tui.getContainerSize(); i++) {
			ItemStack chong = tui.getItem(i);
			if (chong.is(hat)) {
				dat(p, o, cu, khoi, chong);
				return;
			}
		}
	}

	/** Món trồng ra đúng cây này; null khi cây không trồng lại được bằng một món, lúc ấy không tự gặt để khỏi mất gốc. */
	static @Nullable BlockItem hatGiong(ServerLevel w, BlockPos o, BlockState cay) {
		return cay.getCloneItemStack(w, o, false).getItem() instanceof BlockItem khoi && khoi.getBlock() == cay.getBlock() ? khoi : null;
	}

	private static boolean dat(ServerPlayer p, BlockPos o, BlockState cu, BlockItem khoi, ItemStack chong) {
		// cây thường đặt lên mặt đất bên dưới; ca cao bám vào thân gỗ theo hướng cũ
		Direction bam = cu.getBlock() instanceof CocoaBlock ? cu.getValue(CocoaBlock.FACING) : Direction.DOWN;
		BlockPos nen = o.relative(bam);
		Direction mat = bam.getOpposite();
		if (!p.mayUseItemAt(o, mat, chong)) return false;
		Vec3 cham = Vec3.atCenterOf(nen).add(mat.getStepX() * 0.5, mat.getStepY() * 0.5, mat.getStepZ() * 0.5);
		return khoi.place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, chong, new BlockHitResult(cham, mat, nen, false))).consumesAction();
	}

	/** Cây đã tới tuổi gặt: ruộng, nấm Địa Ngục, ca cao. */
	static boolean chin(BlockState s) {
		if (s.getBlock() instanceof CropBlock cay) return cay.isMaxAge(s);
		if (s.getBlock() instanceof NetherWartBlock) return s.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
		return s.getBlock() instanceof CocoaBlock && s.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE;
	}

	// ---- tính toán, thử được ngoài game

	/** Công cụ còn gặt tiếp được: dừng khi chỉ còn 1 độ bền. Món không mòn thì luôn được. */
	static boolean conBen(boolean coMon, int toiDa, int daMon) {
		return !coMon || toiDa - daMon > 1;
	}
}
