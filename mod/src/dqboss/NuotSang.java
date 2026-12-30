package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Kẻ Nuốt Ánh Sáng bản 1.5: dạng chiêu, đòn giả, khoảng thở, Quay Lưng Về Phía Đèn, dùng thói quen. */
final class NuotSang {
	private static final int XANH = 0x00BFA5;
	private static final int MO = 0x00504A;
	private static final int NHAT = 0x9FE8DF;
	private static final int TUA = 0x00897B;
	private static final int TUA_MO = 0x00453F;
	private static final int VONG = 0x2FD6D6;
	private static final String DUNG_YEN = "ĐỨNG YÊN! Nó săn thứ gì cử động";
	/** Số nguồn sáng tối thiểu của một cụm và bán kính cụm. */
	private static final int DU_DEN = 3;
	private static final double RONG_CUM = 3;
	private static final int CHOANG = 80;

	private NuotSang() {}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		int lanPha;
		/** Người bị nhắm ở lần phá đầu. */
		String nguoiDau = "";
		/** Tâm hút của lượt Lệch Tâm gần nhất. */
		Vec3 tam = Vec3.ZERO;
	}

	static Rieng rieng(Tran t) {
		if (t.rieng instanceof Rieng r) return r;
		Rieng moi = new Rieng();
		t.rieng = moi;
		return moi;
	}

	static boolean ngauNhien() {
		return CongTac.bat("boss15.ngaunhien");
	}

	static boolean phaBat() {
		return CongTac.bat("boss15.pha");
	}

	private static long lan(ServerPlayer p, String khoa, String giaTri) {
		return Math.round(ThoiQuen.soMau(p.getUUID(), khoa, giaTri));
	}

	// ---------- Sóng Âm Huỷ Diệt ----------
	/** Ba hướng tia (hoặc một) từ chỗ boss, kèm tiếng tụ của bản gốc. */
	private static List<Vec3[]> huongTia(Tran t) {
		List<Vec3[]> v = new ArrayList<>();
		Vec3 a = t.boss.position();
		for (Vec3 h : Mau.quat(t, t.gd >= 2 ? 1 : 0, 28)) v.add(new Vec3[] {a, h.horizontal().normalize()});
		t.w.broadcastEntityEvent(t.boss, (byte) 62);
		Ve.am(t.w, a, SoundEvents.WARDEN_SONIC_CHARGE, 3, 1);
		return v;
	}

	/** Xoay Nửa Nhịp: dải mờ quay 20 độ trong 16 tick rồi khoá đúng hướng ngắm, còn 24 tick để né. */
	static Chieu.Dien songXoay(Tran t, Consumer<ServerPlayer> trung) {
		int bao = Mau.bao(t, 40);
		int quay = 16;
		double lech = t.rnd.nextBoolean() ? 20 : -20;
		List<Vec3[]> v = new ArrayList<>();
		List<Entity> dai = new ArrayList<>();
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) {
					v.addAll(huongTia(t));
					for (Vec3[] x : v) dai.add(t.vatBao(Ve.dai(t.w, x[0], Ve.yaw(Mau.xoayNgang(x[1], lech)), 22, 2.8, MO), quay + 1));
				}
				if (i < quay) {
					for (int k = 0; k < v.size(); k++) dai.get(k).setYRot((float) Mth.wrapDegrees(Ve.yaw(Mau.xoayNgang(v.get(k)[1], lech * (quay - i) / quay)) + 180));
					return true;
				}
				if (i == quay && !v.isEmpty()) {
					dai.forEach(t::boVat);
					dai.clear();
					for (Vec3[] x : v) dai.add(t.vatBao(Ve.dai(t.w, x[0], Ve.yaw(x[1]), 22, 2.8, XANH), bao - quay + 3));
					Ve.am(t.w, t.boss.position(), SoundEvents.LEVER_CLICK, 3, 1.4);
				}
				if (i < bao) {
					if (i % 5 == 0) for (Vec3[] x : v) Ve.duong(t.w, Ve.bui(XANH, 1.6), x[0].add(0, 0.5, 0), x[0].add(x[1].scale(22)).add(0, 0.5, 0), 1.2);
					return true;
				}
				Ve.am(t.w, t.bung(), SoundEvents.WARDEN_SONIC_BOOM, 3, 1);
				t.vungTay();
				t.tqVung();
				Set<UUID> da = new HashSet<>();
				for (Vec3[] x : v) {
					Ve.duong(t.w, ParticleTypes.SONIC_BOOM, x[0].add(0, 1.1, 0), x[0].add(x[1].scale(22)).add(0, 1.1, 0), 1);
					for (ServerPlayer p : t.gan) {
						Vec3 q = p.position().subtract(x[0]);
						double doc = q.x * x[1].x + q.z * x[1].z;
						double ngang = Math.abs(q.x * x[1].z - q.z * x[1].x);
						if (doc > -0.5 && doc < 22 && ngang < 1.7 && Math.abs(q.y) < 5 && da.add(p.getUUID())) trung.accept(p);
					}
				}
				return false;
			}

			@Override
			public void dut() {
				dai.forEach(t::boVat);
			}
		};
	}

	/** Kẹp: hai tia ngoài (đậm) bắn trước, tia giữa (nhạt) sau 14 tick; cả ba hiện từ đầu. */
	static Chieu.Dien songKep(Tran t, Consumer<ServerPlayer> trung) {
		List<Vec3[]> v = new ArrayList<>();
		Set<UUID> da = new HashSet<>();
		Runnable no = () -> Ve.am(t.w, t.bung(), SoundEvents.WARDEN_SONIC_BOOM, 3, 1);
		int bao = Math.max(t.baoItNhat(), 32);
		Chieu.Dien ngoai = Mau.tiaThang(t, () -> {
			v.addAll(huongTia(t));
			return v.size() < 3 ? v : List.of(v.get(0), v.get(2));
		}, 22, 1.4, bao, XANH, ParticleTypes.SONIC_BOOM, no, trung, da);
		Chieu.Dien giua = Mau.tiaThang(t, () -> v.size() < 3 ? List.of() : List.<Vec3[]>of(v.get(1)), 22, 1.4, bao + 14, NHAT, ParticleTypes.SONIC_BOOM, no, trung, da);
		return Mau.noi(List.of(ngoai, giua), 0);
	}

	// ---------- Tiếng Thét Câm ----------
	/** Dạng 0 một lượt nghe, 1 hai lượt, 2 vội. Mỗi người trúng tối đa một lần. */
	static Chieu.Dien thetCam(Tran t, Consumer<ServerPlayer> trung) {
		int dang = t.bienThe(3);
		if (t.epBienThe < 0) {
			if (t.tinhKhi() == TinhKhi.THU_THE && t.rnd.nextBoolean()) dang = 1; // Nín Thở hay ra Hai Lượt
			var q = t.doanMot("dung_yen", (p, v) -> v.equals("nhuc")).orElse(null);
			if (q != null) {
				dang = 1;
				t.noiDoan(q.getKey(), "dung_yen", "nhuc", lan(q.getKey(), "dung_yen", "nhuc"));
			}
		}
		int d = dang;
		int bao = Mau.bao(t, d == 2 ? 36 : 44);
		int[] dau = d == 1 ? new int[] {bao, bao + 40} : new int[] {bao};
		int nghe = d == 0 ? 34 : d == 1 ? 16 : 17;
		int het = dau[dau.length - 1] + nghe;
		List<java.util.Map<UUID, Vec3>> cho = new ArrayList<>();
		Set<UUID> da = new HashSet<>();
		return i -> {
			if (i == 0) for (ServerPlayer p : t.gan) p.sendOverlayMessage(Component.literal(DUNG_YEN).withStyle(ChatFormatting.BOLD, ChatFormatting.AQUA));
			// tim thật đập hai tiếng một, ngực sáng theo
			if (i < bao && (i % 10 == 0 || i % 10 == 3)) {
				Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_HEARTBEAT, 3, 0.7 + 0.8 * i / bao);
				Ve.hat(t.w, ParticleTypes.END_ROD, t.bung(), 6, 0.25, 0.01);
			}
			if (i % 5 == 0 && (i < bao || d == 1)) {
				double ti = Math.min(1, (double) i / bao);
				double r = 1.5 - 1.2 * (d == 2 ? Math.sqrt(ti) : ti);
				for (ServerPlayer p : t.gan) {
					Ve.vong(t.w, Ve.bui(VONG, 1.2), p.position(), r);
					if (d == 1 && i <= dau[0] + nghe) Ve.vong(t.w, Ve.bui(VONG, 1.2), p.position(), r + 0.7);
				}
			}
			for (int k = 0; k < dau.length; k++) {
				if (i == dau[k]) {
					java.util.Map<UUID, Vec3> m = new java.util.HashMap<>();
					for (ServerPlayer p : t.gan) m.put(p.getUUID(), p.position());
					cho.add(m);
					Ve.am(t.w, t.boss.position(), SoundEvents.SCULK_SHRIEKER_SHRIEK, 3, 0.8);
				}
				if (i > dau[k] + 4 && i <= dau[k] + nghe) for (ServerPlayer p : List.copyOf(t.gan)) {
					Vec3 a = cho.get(k).get(p.getUUID());
					if (a != null && p.position().distanceTo(a) > 0.7 && da.add(p.getUUID())) trung.accept(p);
				}
			}
			if (i < het) return true;
			for (ServerPlayer p : t.gan) ThoiQuen.ghi(p.getUUID(), "dung_yen", da.contains(p.getUUID()) ? "nhuc" : "yen");
			return false;
		};
	}

	/** Cả nhóm đứng yên giỏi thì hay nhử Tiếng Thét Câm hơn. */
	static double nhuThem(Tran t, Chieu c) {
		if (!c.ten().equals("Tiếng Thét Câm") || t.gan.isEmpty()) return 0;
		for (ServerPlayer p : t.gan) if (!ThoiQuen.thuoc(p.getUUID(), "dung_yen").orElse("").equals("yen")) return 0;
		return t.doanMot("dung_yen", (p, v) -> true).isPresent() ? 0.3 : 0;
	}

	/** Đòn giả: tim đập một tiếng một, ngực tối. Chỉ vẽ. */
	static void thetGia(Tran t, int i) {
		if (i == 0) for (ServerPlayer p : t.gan) p.sendOverlayMessage(Component.literal(DUNG_YEN).withStyle(ChatFormatting.AQUA));
		if (i % 10 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_HEARTBEAT, 3, 0.7 + 0.8 * i / 30.0);
		if (i % 5 == 0) for (ServerPlayer p : t.gan) Ve.vong(t.w, Ve.bui(VONG, 1.2), p.position(), 1.5 - 1.2 * i / 30.0);
	}

	/** Đòn giả: thân mờ đi như sắp lặn rồi hiện lại. Chỉ vẽ. */
	static void nuotGia(Tran t, int i) {
		if (i == 0) Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_DIG, 2, 1.2);
		if (i < 20 && i % 2 == 0) Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, t.bung(), 12, 0.6, 0.01);
		if (i == 20) Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_AMBIENT, 2, 0.6);
	}

	// ---------- Nuốt Sáng ----------
	/** Dạng 0 sau lưng, 1 Bước Hai, 2 Đổi Người. Chạy khi boss15.ngaunhien hoặc boss15.pha bật. */
	static Chieu.Dien nuotSang(Tran t) {
		boolean nn = ngauNhien();
		int dang = nn ? t.bienThe(3) : 0;
		if (nn && t.epBienThe < 0) {
			var q = t.gan.size() >= 2 ? t.doanMot("cuu_ngay", (p, v) -> v.equals("co")).orElse(null) : null;
			if (q != null) {
				t.bamMuc(q.getKey());
				t.noiDoan(q.getKey(), "cuu_ngay", "co", lan(q.getKey(), "cuu_ngay", "co"));
			}
			if (t.muc != null && t.doan(t.muc, "xoay_lan").orElse("").equals("co")) {
				dang = 1;
				t.noiDoan(t.muc, "xoay_lan", "co", lan(t.muc, "xoay_lan", "co"));
			}
		}
		int d = dang == 2 && t.gan.size() < 2 ? 0 : dang;
		int bao = Mau.bao(t, nn ? 26 : 20);
		int lanMat = d == 1 ? 46 : 34;
		return new Chieu.Dien() {
			private final List<Entity> vetBao = new ArrayList<>();
			private Vec3 h;
			private @Nullable ServerPlayer theo;
			private float gocCu;
			private double xoay;

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					t.an(true);
					Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_DIG, 2, 1.2);
					for (ServerPlayer p : t.gan) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0), t.boss);
				}
				if (d == 2 && i == 8) {
					List<ServerPlayer> khac = t.gan.stream().filter(p -> p != t.muc).toList();
					if (!khac.isEmpty()) t.bamMuc(khac.get(t.rnd.nextInt(khac.size())));
				}
				if (t.muc == null) {
					t.an(false);
					return false;
				}
				if (i < lanMat) {
					if (theo != t.muc) {
						theo = t.muc;
						xoay = 0;
					} else xoay += Math.abs(Mth.wrapDegrees(t.muc.getYRot() - gocCu));
					gocCu = t.muc.getYRot();
					boolean buoc = d != 2 || i < 8 ? i % 8 == 0 : i >= 10 && (i - 10) % 8 == 0;
					if (buoc) Ve.am(t.w, Mau.quanh(t, t.muc.position(), 3, 6), SoundEvents.WARDEN_STEP, 2, 0.7);
					if (d == 1 && i == 34) Ve.am(t.w, t.muc.position(), SoundEvents.PLAYER_BREATH, 3, 1.6);
					return true;
				}
				if (i == lanMat) {
					if (nn) ThoiQuen.ghi(t.muc.getUUID(), "xoay_lan", xoay >= 180 ? "co" : "khong");
					if (phaBat() && phaDen(t, t.muc)) return false;
					Vec3 c = null;
					for (int k = 0; k < 16 && c == null; k++) {
						Vec3 x = Ve.tren(t.w, t.muc.position().subtract(Vec3.directionFromRotation(0, t.muc.getYRot() + (k % 2 == 0 ? k : -k) * 12).scale(3.2)));
						if (Math.abs(x.y - t.muc.getY()) < 2.5 && t.trong(x)) c = x;
					}
					if (c != null) t.boss.teleportTo(c.x, c.y, c.z);
					t.an(false);
					h = Mau.huong(t.boss.position(), t.muc.position());
					Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_EMERGE, 2, 1.8);
					vetBao.add(t.vatBao(Ve.dai(t.w, t.boss.position(), Ve.yaw(h), 6, 5, 0x1DE9B6), bao));
				}
				Vec3 a = t.boss.position();
				t.nhinVe(a.add(h));
				if (i < lanMat + bao) {
					if (i % 4 == 0) Ve.hat(t.w, ParticleTypes.SCULK_SOUL, a.add(h.scale(3)).add(0, 1, 0), 12, 1.6, 0.02);
					return true;
				}
				t.vungTay();
				Ve.am(t.w, a, SoundEvents.WARDEN_ATTACK_IMPACT, 3, 0.7);
				for (int k = 1; k < 5; k++) Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, a.add(h.scale(k * 1.3)).add(0, 1.2, 0), 4, 0.8 * k * 0.5, 0);
				boolean trung = false;
				for (ServerPlayer p : t.trong(a, 6)) {
					Vec3 v = p.position().subtract(a).horizontal();
					if (v.length() < 1 || v.normalize().dot(h) > 0.45) {
						trung = true;
						t.danh(p, 16, false);
					}
				}
				if (!trung && t.tho(60 + t.thoThem(), LoiMoi.NUOT_THO_HUT)) dauHut(t, h);
				return false;
			}

			@Override
			public void dut() {
				t.an(false);
				vetBao.forEach(t::boVat);
			}
		};
	}

	// ---------- Quay Lưng Về Phía Đèn ----------
	private static boolean laDen(BlockState s) {
		// kể tên từng khối: lớp cha của đuốc gồm cả đuốc đá đỏ
		return s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.SOUL_TORCH) || s.is(Blocks.SOUL_WALL_TORCH) || s.is(Blocks.LANTERN) || s.is(Blocks.SOUL_LANTERN);
	}

	/** Nguồn sáng trong vòng r khối quanh c, từ thap tới cao khối so với c. */
	static List<BlockPos> den(Tran t, Vec3 c, double r, int thap, int cao) {
		List<BlockPos> ra = new ArrayList<>();
		BlockPos g = BlockPos.containing(c.x, c.y + 0.1, c.z);
		int n = Mth.ceil(r);
		for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
			double bx = g.getX() + x + 0.5;
			double bz = g.getZ() + z + 0.5;
			if (Math.hypot(bx - c.x, bz - c.z) > r || Math.hypot(bx - t.nha.x, bz - t.nha.z) > t.banKinh() || !Ve.nap(t.w, bx, bz)) continue; // không đụng đèn ngoài sân
			for (int y = thap; y <= cao; y++) {
				BlockPos p = g.offset(x, y, z);
				if (laDen(t.w.getBlockState(p))) ra.add(p);
			}
		}
		return ra;
	}

	/** Số cụm đủ điều kiện đang có trong sân. */
	private static int soCum(Tran t) {
		List<BlockPos> con = den(t, t.nha, t.banKinh(), -3, 5);
		int n = 0;
		while (!con.isEmpty()) {
			BlockPos goc = con.getFirst();
			List<BlockPos> cum = con.stream().filter(p -> p.distSqr(goc) <= RONG_CUM * RONG_CUM).toList();
			if (cum.size() >= DU_DEN) {
				n++;
				con.removeAll(cum);
			} else con.removeFirst();
		}
		return n;
	}

	/** Thân boss đứng được ở c, không tính nguồn sáng là vướng. */
	private static boolean quang(Tran t, Vec3 c) {
		if (!Ve.nap(t.w, c.x, c.z) || !Ve.ran(t.w, c.x, c.y - 0.1, c.z)) return false;
		AABB b = t.loai.than.getDimensions().scale((float) t.loai.co).makeBoundingBox(c).deflate(0.05).move(0, 0.06, 0);
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(b.minX, b.minY, b.minZ), BlockPos.containing(b.maxX, b.maxY, b.maxZ))) {
			BlockState s = t.w.getBlockState(p);
			if (!laDen(s) && !s.getCollisionShape(t.w, p).isEmpty()) return false;
		}
		return true;
	}

	/** Chỗ trồi (sau lưng 3,2 khối) nằm giữa cụm đèn thì boss loá và choáng, đèn bung ra. */
	private static boolean phaDen(Tran t, ServerPlayer muc) {
		Vec3 c = muc.position().subtract(Vec3.directionFromRotation(0, muc.getYRot()).scale(3.2));
		List<BlockPos> cum = den(t, c, RONG_CUM, -1, 2);
		if (cum.size() < DU_DEN || !quang(t, c)) return false;
		Rieng r = rieng(t);
		String ten = muc.getGameProfile().name();
		String loi = r.lanPha == 1 && t.gan.size() >= 2 ? LoiMoi.NUOT_PHA_2.replace("{ten}", r.nguoiDau)
				: soCum(t) >= 2 ? LoiMoi.NUOT_PHA_3 : LoiMoi.NUOT_PHA_1;
		t.boss.teleportTo(c.x, c.y, c.z);
		t.an(false);
		if (!t.pha(CHOANG, "Ánh đèn loá mắt, " + t.loai.ten + " choáng!", loi)) return false;
		if (r.lanPha++ == 0) r.nguoiDau = ten;
		for (BlockPos p : cum) t.w.destroyBlock(p, true);
		for (ServerPlayer p : t.gan) p.removeEffect(MobEffects.DARKNESS);
		Ve.am(t.w, c, SoundEvents.BEACON_POWER_SELECT, 2, 1.6);
		Ve.hat(t.w, ParticleTypes.END_ROD, t.bung(), 40, 0.6, 0.15);
		return true;
	}

	/** Dấu miễn choáng: khói đen quấn quanh hai tay. */
	static void khoiTay(Tran t) {
		Vec3 ngang = Mau.xoayNgang(new Vec3(0.8, 0, 0), -t.boss.getYRot());
		for (int k = -1; k <= 1; k += 2) Ve.hat(t.w, ParticleTypes.SQUID_INK, t.boss.position().add(ngang.scale(k)).add(0, t.boss.getBbHeight() * 0.5, 0), 6, 0.2, 0.01);
	}

	// ---------- Xúc Tu Sculk ----------
	private static Chieu.Dien hangTua(Tran t, Vec3 goc, Vec3 h, boolean khep, int rgb, Set<UUID> da) {
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int k = 1; k <= 6; k++) {
			int i = khep ? 7 - k : k;
			ds.add(Mau.vongNo(t, List.of(Mau.nen(t, goc.add(h.scale(2.2 * i)))), 1.5, 20, rgb, c -> {
				t.vat(Ve.khoi(t.w, "sculk_catalyst", c.add(0, -0.2, 0), 0.9), 14);
				Ve.hat(t.w, ParticleTypes.SCULK_SOUL, c.add(0, 0.6, 0), 8, 0.4, 0.05);
				Ve.vo(t.w, c, Blocks.SCULK, 1, 0.6);
			}, p -> {
				t.danh(p, 12, true);
				Tran.day(p, new Vec3(0, 0.6, 0));
			}, da));
		}
		return Mau.noi(ds, 6);
	}

	/** Dạng 1 Khép (ngoài vào trong), 2 So Le (ba hàng sau trễ 16 tick). Cả lượt chung một sổ đã trúng. */
	static Chieu.Dien xucTu(Tran t, int dang) {
		Vec3 goc = t.boss.position();
		double g = t.muc == null ? 0 : Ve.yaw(Mau.huong(goc, t.muc.position()));
		Set<UUID> da = new HashSet<>();
		List<Vec3> huong = new ArrayList<>();
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int k = 0; k < 6; k++) {
			Vec3 h = Vec3.directionFromRotation(0, (float) (g + k * 60));
			huong.add(h);
			boolean sau = dang == 2 && k % 2 == 1;
			Chieu.Dien hang = hangTua(t, goc, h, dang == 1, sau ? TUA_MO : TUA, da);
			ds.add(sau ? Mau.coDut(i -> i < 16 || hang.tick(i - 16), hang::dut) : hang);
		}
		Chieu.Dien tat = Mau.noi(ds, 0);
		return Mau.coDut(i -> {
			if (dang == 2 && i < 24 && i % 5 == 0) for (int k = 0; k < 6; k++)
				Ve.duong(t.w, Ve.bui(k % 2 == 0 ? TUA : TUA_MO, k % 2 == 0 ? 1.6 : 0.7), goc.add(huong.get(k).scale(2)).add(0, 0.2, 0), goc.add(huong.get(k).scale(13)).add(0, 0.2, 0), 1);
			return tat.tick(i);
		}, tat::dut);
	}

	// ---------- Vực Thẳm ----------
	private static Chieu.Dien hut(Tran t, java.util.function.Supplier<Vec3> tam, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		return Mau.hut(t, tam, 14, 26, 55, 0.2, 4.6, 0x004D40, ParticleTypes.SCULK_SOUL, no, trung);
	}

	/** Ba Hơi: cùng 55 tick hút, chia ba nhịp, giữa hai nhịp nghỉ 10 tick. */
	static Chieu.Dien baHoi(Tran t, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		int bao = Math.max(t.baoItNhat(), 26);
		Chieu.Dien d = hut(t, () -> t.boss.position(), no, trung);
		List<Entity> cuoi = new ArrayList<>(); // vòng của hơi cuối, vẽ lại vì vòng đầu đã hết giờ
		return Mau.coDut(i -> {
			if (i == bao - 8 || i == bao + 20 || i == bao + 48) Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_SNIFF, 3, 0.6);
			if (i >= bao + 18 && i < bao + 28 || i >= bao + 46 && i < bao + 56) return true;
			if (i == bao + 56) cuoi.addAll(Ve.phapGiu(t, t.boss.position(), 4.6, 0x004D40, 20));
			return d.tick(i < bao + 28 ? i : i < bao + 56 ? i - 10 : i - 20);
		}, () -> {
			d.dut();
			cuoi.forEach(t::boVat);
		});
	}

	/** Lệch Tâm: tâm hút cách thân 5 khối. */
	static Chieu.Dien lechTam(Tran t, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		return hut(t, () -> rieng(t).tam = Mau.nen(t, t.boss.position().add(Mau.xoayNgang(new Vec3(5, 0, 0), t.rnd.nextDouble() * 360))), no, trung);
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, Consumer<Integer> ve) {
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			ve.accept(i);
			return true;
		});
	}

	/** Quỳ, ngực hé: đốm hồn bay ra chậm, hơi thở dài. */
	static void dauVuc(Tran t) {
		trongLucTho(t, i -> {
			if (i % 25 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.PLAYER_BREATH, 3, 0.4);
			if (i % 4 == 0) Ve.hat(t.w, ParticleTypes.SCULK_SOUL, t.bung(), 2, 0.3, 0.02);
		});
	}

	/** Tua rụt về, tiếng sột soạt nhỏ dần. */
	static void dauTua(Tran t) {
		trongLucTho(t, i -> {
			if (i % 8 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.SCULK_BLOCK_SPREAD, Math.max(0.3, 2 - i / 30.0), 0.7);
			if (i % 5 == 0) Ve.vong(t.w, Ve.bui(TUA, 1.4), t.boss.position(), Math.max(0.6, 3 - i / 15.0));
		});
	}

	/** Tay cắm vào đất, đầu quay tìm sai hướng, tiếng gõ đất. */
	private static void dauHut(Tran t, Vec3 h) {
		trongLucTho(t, i -> {
			if (i % 10 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BASEDRUM, 2, 0.5);
			if (i % 5 == 0) Ve.vo(t.w, t.boss.position(), Blocks.ROOTED_DIRT, 1, 0.5);
			if (i % 20 == 0) t.nhinVe(t.boss.position().add(Mau.xoayNgang(h, i % 40 == 0 ? 130 : -130)));
		});
	}
}
