package dq2vukhi;

import dq2nen.Nhip2;
import dq2nen.mixin.ItemEntity2Accessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Hút Đồ: đồ rơi ra từ khối mình vừa phá bay thẳng về túi. Đồ người khác ném ra, đồ của người vừa chết hay đã nằm sẵn thì để nguyên. */
public final class DongHutDo implements Dong {
	private static final double XA_NHAT = 10;
	/** Đồ khối hay quái nhả ra chờ nhặt tối đa 10 tick; đồ từ túi người chơi, kể cả lúc chết (không ghi tên chủ), luôn chờ 40. */
	private static final int CHO_NHAT = 10;
	/** Lệch ngang và lệch cao so với xác: món rơi ra từ đúng chỗ người chết thì trong hai tick đầu chưa trôi quá chừng này. */
	private static final double XAC_NGANG = 0.6, XAC_CAO = 1.5;

	@Override
	public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		BlockPos cho = o.immutable();
		double r = Math.min(d.p().so("ban_kinh"), XA_NHAT);
		// đồ rơi chỉ xuất hiện sau khi game phá xong khối
		Nhip2.sau(1, () -> {
			if (!DongLaoChem.conDuoc(p, w)) return;
			for (ItemEntity vat : w.getEntitiesOfClass(ItemEntity.class, new AABB(cho).inflate(1), e -> moiRoi(e) && duocHut(e.distanceToSqr(p), r))) {
				DongLaoChem.hat(w, d.he().hat(), vat.position(), 2, 0.1);
				vat.setNoPickUpDelay();
				vat.playerTouch(p);
				// túi đầy thì phần còn lại nằm ngay chân người đào
				if (!vat.isRemoved()) vat.setPos(p.getX(), p.getY(), p.getZ());
			}
		});
	}

	/** Món vừa do thế giới nhả ra (khối vỡ, quái chết), không phải của một người chơi nào. */
	static boolean moiRoi(ItemEntity e) {
		return e.isAlive() && moiRoi(e.tickCount, e.getOwner() != null, ((ItemEntity2Accessor) e).dq2$choNhat()) && !cuaXac(e);
	}

	/** Mod ba lô thả cái ba lô đang đeo ngay chỗ người chết mà chỉ đặt chờ 10 tick, y như đồ của khối: số tick chờ không nhận ra được, phải xem có xác ở đó không. */
	private static boolean cuaXac(ItemEntity e) {
		return e.level() instanceof ServerLevel w && w.players().stream().anyMatch(p -> p.isDeadOrDying() && cuaXac(e.getX() - p.getX(), e.getY() - p.getY(), e.getZ() - p.getZ()));
	}

	// ---- tính toán, thử được ngoài game

	/** tuoi: tick từ lúc rơi; choNhat: số tick còn phải chờ mới nhặt được. */
	static boolean moiRoi(int tuoi, boolean coNguoiNem, int choNhat) {
		return tuoi <= 2 && !coNguoiNem && choNhat <= CHO_NHAT;
	}

	/** Lệch (dx, dy, dz) của món so với xác một người chơi: món này có rơi ra từ xác ấy không. */
	static boolean cuaXac(double dx, double dy, double dz) {
		return Math.abs(dx) <= XAC_NGANG && Math.abs(dz) <= XAC_NGANG && Math.abs(dy) <= XAC_CAO;
	}

	/** Còn trong bán kính r; xa2 là bình phương khoảng cách. */
	static boolean duocHut(double xa2, double r) {
		return xa2 <= r * r;
	}
}
