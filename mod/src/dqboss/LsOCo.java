package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bàn cờ: nền chia ô vuông. Tới nhịp, ba ô báo vàng rồi sáng xanh một lúc; đứng trong ô sáng thì đỡ đòn hơn. Muốn an toàn phải
 * bỏ chỗ đang đánh mà chạy tới ô, rồi chịu đứng trong khung ô.
 */
final class LsOCo implements LuatSan {
	static final int SO_O = 3, DAU = 60, BAO = 40, SANG = 160, LAU = 20, NHIP = 5;
	/** Ô chỉ chọn trong tầm này quanh tâm sân, để còn kịp chạy tới. */
	static final double TAM = 14;
	private static final int VANG = 0xFFE873, XANH = 0x7CFF9B;

	enum Pha { NGHI, BAO, SANG }

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("o"), p.nguyen("nhip"));
	}

	/** dem: tick từ lúc luật chạy. Đợt đầu ở tick 60 rồi cứ nhip tick một đợt: báo 40 tick, sáng 160 tick. */
	static Pha pha(int dem, int nhip) {
		if (dem < DAU) return Pha.NGHI;
		int k = Math.floorMod(dem - DAU, nhip);
		return k < BAO ? Pha.BAO : k < BAO + SANG ? Pha.SANG : Pha.NGHI;
	}

	/** Ô cạnh o chứa điểm lệch (dx, dz) so với tâm sân. Ô (0, 0) nằm gọn giữa tâm. */
	static int[] oCua(double dx, double dz, int o) {
		return new int[] {(int) Math.floor(dx / o + 0.5), (int) Math.floor(dz / o + 0.5)};
	}

	static boolean trongO(double dx, double dz, int[] o, int canh) {
		int[] k = oCua(dx, dz, canh);
		return k[0] == o[0] && k[1] == o[1];
	}

	/** Mọi ô cạnh canh nằm trọn trong vòng bán kính r. */
	static List<int[]> cacO(int canh, double r) {
		List<int[]> ra = new ArrayList<>();
		int n = (int) (r / canh) + 1;
		for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) {
			if (Math.hypot(Math.abs(i) * canh + canh / 2.0, Math.abs(j) * canh + canh / 2.0) <= r) ra.add(new int[] {i, j});
		}
		return ra;
	}

	/** Chọn tối đa so ô; ưu tiên không chạm nhau (kể cả góc), hết ô rời thì lấy ô nào còn. rnd nhận số lựa chọn, trả chỉ số. */
	static List<int[]> chon(List<int[]> ds, int so, IntUnaryOperator rnd) {
		List<int[]> con = new ArrayList<>(ds), ra = new ArrayList<>();
		while (ra.size() < so && !con.isEmpty()) {
			List<int[]> roi = con.stream().filter(a -> ra.stream().noneMatch(b -> Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1])) < 2)).toList();
			List<int[]> tu = roi.isEmpty() ? con : roi;
			int[] x = tu.get(rnd.applyAsInt(tu.size()));
			con.remove(x);
			ra.add(x);
		}
		return ra;
	}

	private record O(int[] chiSo, Vec3 tam) {}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int canh, nhip;
		private final List<O> ds = new ArrayList<>();
		private final List<Entity> tam = new ArrayList<>();
		private final Set<UUID> daNhac = new HashSet<>();
		private Pha truoc = Pha.NGHI;
		private int dem;

		Cua(Tran t, int canh, int nhip) {
			this.t = t;
			this.canh = canh;
			this.nhip = nhip;
		}

		@Override
		public void nhip(int tuoi) {
			Pha nay = pha(++dem, nhip);
			boolean moi = nay != truoc;
			truoc = nay;
			if (moi) {
				xoaTam();
				if (nay == Pha.BAO) chonO();
				if (nay == Pha.NGHI) ds.clear();
				else if (!ds.isEmpty()) veTam(nay);
			}
			if (nay == Pha.NGHI || ds.isEmpty()) return; // không ô nào đứng được: đừng gọi người ta chạy tới ô không có
			if (nay == Pha.BAO && dem % 8 == 0) for (O o : ds) vien(o.tam, VANG);
			if (nay == Pha.SANG && dem % 20 == 0) for (O o : ds) vien(o.tam, XANH);
			if (dem % NHIP != 0) return;
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p)) continue;
				if (daNhac.add(p.getUUID())) Chu.nhanh(p, "Chạy vào ô sáng và đứng trong khung thì đỡ đòn hơn", ChatFormatting.YELLOW);
				if (nay == Pha.SANG && trongSang(p)) p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, LAU, 0, true, false, true));
			}
		}

		private boolean trongSang(ServerPlayer p) {
			return ds.stream().anyMatch(o -> Math.abs(p.getY() - o.tam.y) < 3 && trongO(p.getX() - t.nha.x, p.getZ() - t.nha.z, o.chiSo, canh));
		}

		/** Chỉ lấy ô có chỗ đứng được ở giữa. */
		private void chonO() {
			ds.clear();
			List<int[]> duoc = cacO(canh, Math.min(TAM, t.banKinh() - 2)).stream().filter(k -> cho(k) != null).toList();
			for (int[] k : chon(duoc, SO_O, t.rnd::nextInt)) ds.add(new O(k, cho(k)));
		}

		/** Tâm mặt sàn của ô; null: không đứng được. */
		private @Nullable Vec3 cho(int[] k) {
			Vec3 tho = t.nha.add(k[0] * canh, 0, k[1] * canh);
			if (!Ve.nap(t.w, tho.x, tho.z)) return null;
			Vec3 c = Ve.tren(t.w, tho);
			if (t.loai.kieu == LoaiBoss.Kieu.BOI) return c;
			return Ve.dungDuoc(t.w, c) && Math.abs(c.y - t.nha.y) <= 5 ? c : null;
		}

		private void veTam(Pha nay) {
			boolean bao = nay == Pha.BAO;
			for (O o : ds) tam.add(t.vatBao(Ve.dai(t.w, o.tam.add(0, 0, -canh / 2.0), 0, canh, canh, bao ? VANG : XANH), bao ? BAO : SANG));
			if (bao) Ve.am(t.w, t.nha, SoundEvents.NOTE_BLOCK_CHIME.value(), 3, 0.9);
			else Ve.am(t.w, t.nha, SoundEvents.BEACON_ACTIVATE, 2.5, 1.3);
		}

		private void vien(Vec3 c, int mau) {
			double h = canh / 2.0;
			Vec3[] goc = {c.add(-h, 0.2, -h), c.add(h, 0.2, -h), c.add(h, 0.2, h), c.add(-h, 0.2, h)};
			for (int i = 0; i < 4; i++) Ve.duong(t.w, Ve.bui(mau, 1.2), goc[i], goc[(i + 1) % 4], 1);
		}

		private void xoaTam() {
			tam.forEach(t::boVat);
			tam.clear();
		}

		@Override
		public void don() {
			xoaTam();
			ds.clear();
		}
	}
}
