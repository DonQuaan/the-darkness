package dqboss;

import dq2nen.Chu;
import dqchung.VienSang;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Phân thân: boss và mấy bóng giống hệt chạy một vòng quanh sân rồi đứng im. Chỉ con thật có khối quay quanh mình và rắc hạt của hệ. Đánh nhầm bóng
 * thì bóng vỡ, người đánh ăn đòn; tìm đúng con thật trong nửa đầu thì nó khựng. Né bằng cách nhìn cho kỹ rồi mới ra tay.
 */
final class MdPhanThan implements MoDun {
	/** Bán kính vòng đứng. */
	static final double VONG = 6;
	/** Một vòng dài gần 38 khối: chạy nhanh hơn chừng này tick thì mắt không theo kịp. */
	static final int QUAY_IT_NHAT = 40;
	/** Số khối quay quanh con thật khi boss không đeo sẵn khối nào. */
	static final int SO_KHOI = 3;
	/** Mỗi người ăn tối đa một đòn trong chừng này tick, dù một nhát quét vỡ nhiều bóng. */
	static final int CACH_PHAT = 20;
	private static final int KHUNG = 40;
	/** Mỗi tâm thử bấy nhiêu góc xoay để tìm vòng đủ chỗ đứng. */
	private static final int THU_GOC = 6;
	private static final int TRANG = 0xFFFFFF;

	/** Bóng đang sống của mọi trận. Lượt chiêu tự gỡ khi xong hoặc bị cắt; tắt server thì dọn sạch. */
	private static final Map<UUID, Bong> DANG = new HashMap<>();
	/** Lượt chiêu đang chờ người tìm ra con thật, theo mã thân boss. */
	private static final Map<UUID, Dien> TIM = new HashMap<>();
	private static boolean daNghe;

	enum Ket { TIEP, KHUNG, TAN }

	private record Cho(double goc, Vec3 o) {}

	private static final class Bong {
		final Mob m;
		final Cho cho;
		/** Đã dừng quay: từ đây đòn đánh vào mới tính. */
		boolean nhan;
		/** Người vừa đánh trúng, xử lý ở nhịp trận kế tiếp. */
		@Nullable ServerPlayer danh;

		Bong(Mob m, Cho cho) {
			this.m = m;
			this.cho = cho;
		}
	}

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Dien(t, l, Mau.bao(t, Math.max(l.bao, QUAY_IT_NHAT)));
	}

	// ---------- Phép tính ----------
	/** Đánh một mình thì chỉ hai bóng. */
	static int soBong(int so, int nguoi) {
		return nguoi <= 1 ? Math.min(so, 2) : so;
	}

	/** Chỗ thứ k trong tong chỗ chia đều vòng, tính bằng độ. */
	static double goc(int k, int tong, double dau) {
		return dau + 360.0 * k / tong;
	}

	static double[] diem(double goc) {
		double g = Math.toRadians(goc);
		return new double[] {Math.cos(g) * VONG, Math.sin(g) * VONG};
	}

	/** Phần vòng đã chạy ở tick i của lúc báo: vào chậm, ra chậm, tick cuối đúng 1. */
	static double quay(int i, int bao) {
		double x = Math.clamp((i + 1.0) / bao, 0, 1);
		return x * x * (3 - 2 * x);
	}

	/** Vòng quanh c có nằm trọn trong sân không, kể cả đoạn chỉ chạy ngang qua: ra quá mép 8 khối thì trận kéo boss về nhà và bỏ chiêu. */
	static boolean lotSan(double xaNha, int banKinh) {
		return xaNha + VONG <= banKinh + 7;
	}

	/** Đòn do chính người chơi ra tay. Thú nuôi cắn, gai trên giáp cào thì không phải ai tìm ra hay đánh nhầm. */
	static boolean tuTay(DamageSource s) {
		return s.getEntity() instanceof ServerPlayer && !s.is(DamageTypes.THORNS);
	}

	/** Có người vừa làm con thật mất máu: công của ai đó nhiều hơn lúc chốt sổ. */
	static boolean tang(Map<UUID, Float> cu, Map<UUID, Float> moi) {
		for (var x : moi.entrySet()) if (x.getValue() > cu.getOrDefault(x.getKey(), 0f)) return true;
		return false;
	}

	/** Có ăn đòn vì đánh nhầm không. Một nhát trúng cả con thật thì thôi; vừa ăn đòn xong thì thôi. truoc: tick ăn đòn lần trước, null là chưa. */
	static boolean trung(boolean trungBong, boolean trungThat, int nay, @Nullable Integer truoc) {
		return trungBong && !trungThat && (truoc == null || nay - truoc >= CACH_PHAT);
	}

	/** k: số tick từ lúc dừng quay. Vỡ hết bóng thì không còn gì để tìm. */
	static Ket xet(boolean trungThat, int conBong, int k, int lau) {
		if (trungThat) return k * 2 < lau ? Ket.KHUNG : Ket.TAN;
		return conBong == 0 || k >= lau ? Ket.TAN : Ket.TIEP;
	}

	// ---------- Đòn đánh vào bóng ----------
	private static void nghe() {
		if (daNghe) return;
		daNghe = true;
		// bóng không mất máu thật: nắng, mưa, nước hay thú nuôi không làm vỡ được, chỉ cú đánh của chính người chơi mới tính
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, st) -> {
			if (DANG.isEmpty()) return true;
			Dien d = TIM.get(e.getUUID());
			if (d != null && tuTay(s)) d.tay = true; // đòn có làm mất máu hay không thì nhịp trận sau đối chiếu với sổ công
			Bong b = DANG.get(e.getUUID());
			if (b == null || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
			if (b.nhan && tuTay(s)) b.danh = (ServerPlayer) s.getEntity();
			return false;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			DANG.clear();
			TIM.clear();
		});
	}

	private static final class Dien implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, lau;
		private final List<Bong> bong = new ArrayList<>();
		private final List<Entity> khoi = new ArrayList<>();
		private final Map<UUID, Integer> phat = new HashMap<>();
		private Map<UUID, Float> congCu = Map.of();
		private Vec3 tam = Vec3.ZERO;
		private @Nullable Cho that;
		private int chieu = 1;
		/** Từ nhịp trước tới giờ có người tự tay đánh vào con thật. */
		private boolean tay;
		private boolean het;

		Dien(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			lau = l.p.nguyen("lau");
		}

		@Override
		public boolean tick(int i) {
			if (het || t.boss == null) return false;
			if (i == 0 && !bay()) { // sân chật tới mức không xếp nổi vòng: bỏ chiêu, không phạt ai
				dut();
				return false;
			}
			dung(i < bao ? 360 * quay(i, bao) * chieu : 0);
			dau(i);
			if (i < bao) {
				if (i == 12) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Để mắt tới con có khối quay quanh mình!", ChatFormatting.GOLD); // chừa nửa giây cho tên chiêu
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.6), tam, VONG);
				if (i % 5 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BIT, 1.2, 0.6 + 1.1 * i / bao);
				return true;
			}
			int k = i - bao;
			if (k == 0) dungQuay();
			else if (k == lau / 2) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASS, 2, 0.6);
			// vòng trắng: tìm ra bây giờ thì boss còn khựng; hết nửa đầu thì về màu của chiêu
			if (k % 10 == 0) Ve.vong(t.w, Ve.bui(k * 2 < lau ? TRANG : l.rgb, 1.4), tam, VONG);
			boolean trungThat = tay && tang(congCu, t.gop);
			tay = false;
			congCu = Map.copyOf(t.gop);
			if (!trungThat) {
				xuBong(i);
				if (het || t.xong || t.boss == null) return false; // giáp gai của người ăn đòn có thể làm boss đổi giai đoạn ngay tại đây
			}
			Ket ket = xet(trungThat, bong.size(), k, lau);
			if (ket == Ket.TIEP) return true;
			if (trungThat) {
				Ve.vo(t.w, t.boss.position(), Blocks.GLASS, 2.5, 0.7);
				if (ket == Ket.TAN) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Đúng con thật rồi, nhưng nó đã kịp lấy lại sức.", ChatFormatting.GRAY);
			} else if (!bong.isEmpty()) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Hết giờ, mấy cái bóng tự tan. Lần sau tìm nhanh hơn nhé!", ChatFormatting.GRAY);
			dut();
			if (ket == Ket.KHUNG) t.choang(KHUNG, "Đúng con thật! " + t.loai.ten + " khựng lại, đánh đi!");
			return false;
		}

		@Override
		public void dut() {
			het = true;
			TIM.values().removeIf(d -> d == this);
			for (Bong b : List.copyOf(bong)) go(b);
			khoi.forEach(t::boVat);
			khoi.clear();
			if (t.boss != null && !t.dangAn()) t.boss.setCustomNameVisible(true);
		}

		// ---------- Xếp vòng ----------
		private boolean bay() {
			int so = soBong(l.p.nguyen("so"), t.gan.size());
			List<Cho> cho = xep(so + 1);
			if (cho.size() < 2) return false;
			nghe();
			chieu = t.rnd.nextBoolean() ? 1 : -1;
			that = cho.remove(t.rnd.nextInt(cho.size()));
			Ve.am(t.w, t.boss.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, 0.6);
			for (Cho c : cho) {
				Mob m = t.goi(t.loai.than, t.loai.ten, c.o, 1, 0, bao + lau + 20, false, this::giong, null);
				if (m == null) continue; // trận đã đủ quái phụ: ít bóng hơn
				Bong b = new Bong(m, c);
				bong.add(b);
				DANG.put(m.getUUID(), b);
				if (t.boss.hasGlowingTag()) VienSang.bat(m, t.loai.rgb); // boss raid có viền sáng thì bóng cũng phải có
			}
			if (bong.isEmpty()) return false;
			t.dich(that.o);
			t.boss.setCustomNameVisible(false);
			Ve.tranPhap(t, tam, VONG, l.rgb, bao + 2);
			if (t.loai.trangSuc.isEmpty()) for (int k = 0; k < SO_KHOI; k++) khoi.add(t.vatBao(Ve.khoi(t.w, l.he.khoi(), that.o, 0.45), bao + lau + 5));
			return true;
		}

		/** Mặc y hệt thân boss, đứng im chịu trận. */
		private void giong(Mob m) {
			t.loai.mac.accept(m, t.w.registryAccess());
			for (EquipmentSlot o : EquipmentSlot.values()) {
				m.setItemSlot(o, t.boss.getItemBySlot(o).copy());
				m.setDropChance(o, 0);
			}
			Tran.dat(m, Attributes.SCALE, t.loai.co);
			m.setCustomName(t.boss.getCustomName());
			m.setCustomNameVisible(false);
			m.setNoAi(true);
			m.setNoGravity(true);
		}

		/** Vòng có nhiều chỗ đứng được nhất quanh boss, quanh mục tiêu, hoặc giữa sân. Trả danh sách sửa được. */
		private List<Cho> xep(int tong) {
			List<Vec3> thu = new ArrayList<>(List.of(t.boss.position()));
			if (t.muc != null) thu.add(t.muc.position());
			thu.add(t.nha);
			double dau = t.rnd.nextDouble() * 360;
			List<Cho> tot = new ArrayList<>();
			for (Vec3 x : thu) {
				Vec3 c = Mau.nen(t, x);
				if (!lotSan(c.distanceTo(t.nha), t.banKinh())) continue;
				for (int g = 0; g < THU_GOC; g++) {
					List<Cho> ra = new ArrayList<>();
					for (int k = 0; k < tong; k++) {
						double goc = goc(k, tong, dau + 360.0 * g / tong / THU_GOC);
						Vec3 o = nen(c, goc);
						if (dungDuoc(c, o)) ra.add(new Cho(goc, o));
					}
					if (ra.size() <= tot.size()) continue;
					tot = ra;
					tam = c;
					if (ra.size() == tong) return ra;
				}
			}
			return tot;
		}

		private static Vec3 lech(Vec3 c, double goc) {
			double[] d = diem(goc);
			return c.add(d[0], 0, d[1]);
		}

		private Vec3 nen(Vec3 c, double goc) {
			return Mau.nen(t, lech(c, goc));
		}

		/** Có sàn, đủ chỗ cho cả thân boss, còn trong sân, và nhìn thẳng được từ tâm: không ai phải tìm con thật ở phòng bên. */
		private boolean dungDuoc(Vec3 c, Vec3 o) {
			if (Math.abs(o.y - c.y) >= 3 || o.distanceTo(t.nha) > t.banKinh() || !Ve.dungDuoc(t.w, o) || !t.trong(o)) return false;
			return t.w.clip(new ClipContext(c.add(0, 1.4, 0), o.add(0, 1.4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t.boss)).getType() == HitResult.Type.MISS;
		}

		// ---------- Mỗi nhịp ----------
		/** Đặt mọi con vào chỗ, lệch thêm goc độ khi còn đang quay; tất cả cùng nhìn một hướng để dáng đứng không tố cáo ai. */
		private void dung(double lech) {
			Vec3 nhin = t.muc == null ? tam : t.muc.position();
			dat(t.boss, that, lech, nhin);
			float mau = Math.clamp(t.tyLeMau(), 0.05f, 1f); // máu tối đa là 1: cùng tỷ lệ với boss thì vết nứt trên thân (golem sắt) cũng giống
			for (Bong b : bong) if (Tran.conSong(b.m)) {
				dat(b.m, b.cho, lech, nhin);
				b.m.setHealth(mau);
			}
		}

		private void dat(Mob m, Cho c, double lech, Vec3 nhin) {
			Vec3 o = c.o;
			if (lech != 0) {
				o = nen(tam, c.goc + lech);
				if (Math.abs(o.y - tam.y) >= 3) o = new Vec3(o.x, tam.y, o.z); // chạy ngang qua hố hay bậc cao thì lướt qua, đừng rơi theo
			}
			m.setPos(o.x, o.y, o.z);
			m.setDeltaMovement(Vec3.ZERO);
			m.fallDistance = 0;
			m.clearFire();
			float y = Ve.yaw(nhin.subtract(o));
			m.setYRot(y);
			m.setYBodyRot(y);
			m.setYHeadRot(y);
			m.setXRot(0);
		}

		/** Dấu của con thật, có từ lúc quay tới hết chiêu. */
		private void dau(int i) {
			double cao = t.boss.getBbHeight(), rong = t.boss.getBbWidth();
			if (i % 3 == 0) Ve.hat(t.w, l.he.hat(), t.bung(), 6, rong * 0.4 + 0.15, cao * 0.25, rong * 0.4 + 0.15, 0.02);
			for (int k = 0; k < khoi.size(); k++) {
				double g = Math.toRadians(i * 9 + 360.0 * k / khoi.size()), r = rong / 2 + 0.7;
				Vec3 o = t.boss.position().add(Math.cos(g) * r, cao * 0.55, Math.sin(g) * r);
				khoi.get(k).setPos(o.x, o.y, o.z);
			}
		}

		private void dungQuay() {
			for (Bong b : bong) b.nhan = true;
			congCu = Map.copyOf(t.gop);
			TIM.put(t.boss.getUUID(), this);
			t.vungTay();
			Ve.am(t.w, tam, SoundEvents.BELL_BLOCK, 2, 0.8);
			for (ServerPlayer p : t.gan) Chu.nhanh(p, "Chỉ con có khối quay quanh mình là thật. " + (l.st > 0 ? "Đánh nhầm bóng thì dính đòn!" : "Đừng phí đòn vào bóng!"), ChatFormatting.GOLD);
		}

		private void xuBong(int nay) {
			for (Bong b : List.copyOf(bong)) {
				ServerPlayer p = b.danh;
				b.danh = null;
				if (!Tran.conSong(b.m)) { // bị lệnh hay mod khác xoá: không phải lỗi của ai
					go(b);
					continue;
				}
				if (p == null || !t.trongTran(p)) continue;
				Vec3 o = b.m.position().add(0, b.m.getBbHeight() * 0.6, 0);
				go(b);
				Ve.vo(t.w, o, Blocks.GLASS, 2, 1.1);
				Ve.hat(t.w, Ve.bui(l.rgb, 1.8), o, 24, 0.5, 0.05);
				if (!trung(true, false, nay, phat.get(p.getUUID()))) continue;
				phat.put(p.getUUID(), nay);
				Ve.duong(t.w, Ve.bui(l.rgb, 1.4), o, p.position().add(0, 1, 0), 0.4);
				Chu.nhanh(p, "Nhầm bóng rồi! Con thật có khối quay quanh mình.", ChatFormatting.RED);
				l.trung(t, p);
				if (het || t.xong || t.boss == null) return;
			}
		}

		private void go(Bong b) {
			bong.remove(b);
			DANG.remove(b.m.getUUID());
			VienSang.tat(b.m);
			t.linhChet(b.m);
			if (Tran.conSong(b.m)) DqBoss.bien(b.m);
		}
	}
}
