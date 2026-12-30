package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mất đèn: vài ngọn đèn thắp thành một vòng, sau báo cả sân tối, ai ở ngoài vùng sáng thì mất máu theo nhịp. Đèn tắt dần từng ngọn theo
 * chiều vòng nên chỗ trốn kế tiếp luôn ở ngay bên cạnh; ngọn cuối sáng tới hết chiêu. Né bằng cách giữ mình trong vùng còn sáng.
 */
final class MdMatDen implements MoDun {
	/** Hai ngọn kề nhau cách nhau chừng này khối: dưới 8, một người vẫn kịp chạy sang trong lúc ngọn cũ còn nhấp nháy. */
	static final double CACH_DEN = 7.5;
	/** Đèn nhấp nháy bấy nhiêu tick trước khi tắt. */
	static final int NHAY = 30;
	/** Một chu kỳ nhấp nháy dài bấy nhiêu tick (hai lần mỗi giây). */
	static final int CHU_KY = 10;
	static final int NHIP = 20;
	/** Phải có mặt trong sân ít nhất chừng này tick thì bóng tối mới cắn. */
	private static final int KIP_THAY = 30;
	private static final int TOI = 40;
	private static final int VANG = 0xFFE08A;
	/** Chỗ đặt đèn không đứng được thì kéo dần về giữa vòng. */
	private static final double[] KEO = {1, 0.75, 0.5, 0.25, 0};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Dot(t, l, Mau.bao(t, l.bao), l.p.nguyen("so"), l.p.so("ban_kinh"), l.p.nguyen("lau"));
	}

	// ---------- Phần tính thuần ----------
	/** Độ dời (x, z) của từng ngọn so với giữa vòng, xếp theo thứ tự tắt. chieu: 1 hoặc -1, chiều bóng tối đi quanh vòng. */
	static double[][] choDen(int so, double gocDau, int chieu) {
		double banKinhVong = CACH_DEN / (2 * Math.sin(Math.PI / so));
		double[][] ra = new double[so][];
		for (int i = 0; i < so; i++) {
			double g = Math.toRadians(gocDau + chieu * i * 360.0 / so);
			ra[i] = new double[] {Math.cos(g) * banKinhVong, Math.sin(g) * banKinhVong};
		}
		return ra;
	}

	/** Số tick sau báo mà ngọn thứ i tắt: chia đều trong lau, ngọn cuối trụ tới hết. */
	static int tatLuc(int i, int so, int lau) {
		return lau * (i + 1) / so;
	}

	/** k: số tick tính từ lúc hết báo, âm là đang báo. */
	static boolean conSang(int i, int so, int lau, int k) {
		return k < tatLuc(i, so, lau);
	}

	/** Ngọn sắp tắt đang ở nửa tối của nhịp nhấp nháy. Ngọn cuối không nháy vì nó tắt cùng lúc hết chiêu. */
	static boolean chop(int i, int so, int lau, int k) {
		int con = tatLuc(i, so, lau) - k;
		// nhịp đếm lùi từ lúc tắt của chính ngọn đó, nên nhấp đầu tiên luôn trọn nửa chu kỳ
		return i < so - 1 && con > 0 && con <= NHAY && (con - 1) % CHU_KY >= CHU_KY / 2;
	}

	/** Người ở (x, z) có nằm ngoài mọi vùng còn sáng lúc k không. den xếp theo thứ tự tắt. */
	static boolean trung(double x, double z, double[][] den, double r, int lau, int k) {
		for (int i = 0; i < den.length; i++) {
			if (conSang(i, den.length, lau, k) && Math.hypot(x - den[i][0], z - den[i][1]) < r + 0.25) return false;
		}
		return true;
	}

	// ---------- Phần đụng game ----------
	private static final class Ngon {
		final Vec3 cho;
		final List<Entity> vong = new ArrayList<>();
		@Nullable Entity cot;
		@Nullable Entity choa;
		boolean choaSang;
		boolean tat;

		Ngon(Vec3 cho) {
			this.cho = cho;
		}
	}

	private static final class Dot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao;
		private final int so;
		private final double r;
		private final int lau;
		private final List<Ngon> den = new ArrayList<>();
		private double[][] toaDo = new double[0][];
		private final Map<UUID, Integer> thay = new HashMap<>();
		private final Set<UUID> daToi = new HashSet<>();

		Dot(Tran t, LuotChieu l, int bao, int so, double r, int lau) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			this.so = so;
			this.r = r;
			this.lau = lau;
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) {
				if (t.gan.isEmpty()) return false;
				thap();
			}
			int k = i - bao;
			if (den.isEmpty()) return false;
			if (k >= lau) {
				goDen();
				return false;
			}
			for (ServerPlayer p : t.gan) thay.putIfAbsent(p.getUUID(), i);
			for (int n = 0; n < den.size(); n++) capNhat(n, k, i);
			if (k < 0) {
				if (i % 10 == 0) for (ServerPlayer p : t.gan) Ve.am(t.w, p.position(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.5 + 1.0 * i / bao);
				return true;
			}
			if (k == 0) {
				t.vungTay();
				Ve.am(t.w, t.boss.position(), SoundEvents.BEACON_DEACTIVATE, 2.5, 0.6);
			}
			if (k % NHIP == 0) toi(i, k);
			return true;
		}

		/** Đặt đèn quanh giữa đám người trong sân. */
		private void thap() {
			Vec3 giua = Vec3.ZERO;
			for (ServerPlayer p : t.gan) giua = giua.add(p.position().scale(1.0 / t.gan.size()));
			giua = Mau.nen(t, giua);
			if (!Ve.dungDuoc(t.w, giua)) giua = Mau.nen(t, (t.muc != null ? t.muc : t.gan.getFirst()).position());
			double[][] lech = choDen(so, t.rnd.nextDouble() * 360, t.rnd.nextBoolean() ? 1 : -1);
			toaDo = new double[so][];
			for (int n = 0; n < so; n++) {
				Vec3 cho = datDuoc(giua, lech[n][0], lech[n][1]);
				toaDo[n] = new double[] {cho.x, cho.z};
				Ngon d = new Ngon(cho);
				veVong(d, tatLuc(n, so, lau) + bao + 1);
				d.cot = t.vatBao(Ve.khoi(t.w, "dark_oak_fence", cho, 2), bao + lau + 1);
				dauDen(d, true, bao + lau + 1);
				den.add(d);
			}
			// dòng này đè lên tên chiêu vừa hiện trên thanh đồ nên phải nhắc lại tên
			for (ServerPlayer p : t.gan) Chu.nhanh(p, l.ten + ": đèn sắp tắt, đứng trong vùng sáng!", ChatFormatting.YELLOW);
			Ve.am(t.w, t.boss.position(), SoundEvents.BELL_RESONATE, 3, 0.6);
		}

		private Vec3 datDuoc(Vec3 giua, double dx, double dz) {
			for (double s : KEO) {
				Vec3 c = Mau.nen(t, giua.add(dx * s, 0, dz * s));
				if (Math.abs(c.y - giua.y) < 3 && Math.hypot(c.x - t.nha.x, c.z - t.nha.z) < t.banKinh() && Ve.dungDuoc(t.w, c)) return c;
			}
			return giua;
		}

		/** Hai ô vuông lệch 45 độ đánh dấu vùng sáng; giữ lại thực thể để gỡ được khi chiêu bị cắt. */
		private void veVong(Ngon d, int song) {
			double canh = r * 1.55;
			for (int n = 0; n < 2; n++) {
				float yaw = 45 * n;
				Vec3 goc = d.cho.subtract(Vec3.directionFromRotation(0, yaw).scale(canh / 2)).add(0, 0.015 * n, 0);
				d.vong.add(t.vatBao(Ve.dai(t.w, goc, yaw, canh, canh, VANG), song));
			}
		}

		private void dauDen(Ngon d, boolean sang, int song) {
			if (d.choa != null) t.boVat(d.choa);
			d.choa = t.vatBao(Ve.khoi(t.w, sang ? "glowstone" : "blackstone", d.cho.add(0, 2, 0), 0.7), song);
			d.choaSang = sang;
		}

		private void capNhat(int n, int k, int i) {
			Ngon d = den.get(n);
			boolean con = conSang(n, so, lau, k);
			boolean sang = con && !chop(n, so, lau, k);
			if (d.choaSang != sang) dauDen(d, sang, bao + lau + 1 - i);
			if (!con) {
				if (d.tat) return;
				d.tat = true;
				d.vong.forEach(t::boVat);
				Ve.am(t.w, d.cho, SoundEvents.LEVER_CLICK, 2, 0.7);
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, d.cho.add(0, 2.3, 0), 10, 0.2, 0.01);
				return;
			}
			if (tatLuc(n, so, lau) - k == NHAY && n < so - 1) Ve.am(t.w, d.cho, SoundEvents.NOTE_BLOCK_BIT, 2, 0.5);
			if (i % 5 != 0 || !sang) return;
			Ve.vong(t.w, Ve.bui(VANG, 1.6), d.cho, r);
			Ve.hat(t.w, ParticleTypes.END_ROD, d.cho.add(0, 3.4, 0), 3, 0.1, 0.7, 0.1, 0.01);
		}

		/** Một nhịp của bóng tối: ai ở ngoài mọi vùng sáng thì tối mắt và ăn một phần ba đòn. */
		private void toi(int i, int k) {
			t.tqVung();
			for (ServerPlayer p : List.copyOf(t.gan)) {
				// đòn lên người trước có thể làm chiêu bị cắt ngay giữa vòng lặp (boss đổi giai đoạn, trận kết thúc)
				if (den.isEmpty()) return;
				if (!t.trongTran(p) || i - thay.getOrDefault(p.getUUID(), i) < KIP_THAY) continue;
				if (!trung(p.getX(), p.getZ(), toaDo, r, lau, k)) continue;
				p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, TOI, 0));
				daToi.add(p.getUUID());
				l.trung(t, p, 1.0 / 3);
				Ve.hat(t.w, l.he.hat(), p.position().add(0, 1, 0), 10, 0.3, 0.05);
				Ve.am(t.w, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5, 1);
			}
		}

		private void goDen() {
			for (Ngon d : den) {
				d.vong.forEach(t::boVat);
				if (d.cot != null) t.boVat(d.cot);
				if (d.choa != null) t.boVat(d.choa);
			}
			den.clear();
		}

		@Override
		public void dut() {
			goDen();
			// chỉ gỡ lớp tối ngắn do chiêu này đặt, không đụng hiệu ứng dài hơn của nguồn khác
			for (ServerPlayer p : t.w.players()) {
				if (!daToi.contains(p.getUUID())) continue;
				MobEffectInstance e = p.getEffect(MobEffects.DARKNESS);
				if (e != null && e.getDuration() <= TOI) p.removeEffect(MobEffects.DARKNESS);
			}
			daToi.clear();
		}
	}
}
