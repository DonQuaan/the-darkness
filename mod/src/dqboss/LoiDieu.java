package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.phys.Vec3;

/** Lôi Vũ Thiên Điểu bản 1.5: dạng chiêu, đòn giả, khoảng thở, Trả Sét Về Trời, dùng thói quen. */
final class LoiDieu {
	private static final int VANG = 0xFFEE58;
	/** Cột giữ sét, cột nguội, boss lượn thấp sau khi choáng (tick). */
	static final int GIU_SET = 500;
	static final int NGUOI_COT = 800;
	private static final int LUON_THAP = 400;
	private static final int CHOANG = 120;

	private LoiDieu() {}

	/** Sét đang nằm trong một cột: hết lúc nào, ai là người đứng giữ. */
	record Sac(int den, UUID ai) {}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Cột của trận (chỉ là vật trưng bày); doi ghép hai cột của một cặp. */
		final Map<BlockPos, Entity> cot = new LinkedHashMap<>();
		final Map<BlockPos, BlockPos> doi = new HashMap<>();
		final Map<BlockPos, Sac> sac = new HashMap<>();
		final Map<BlockPos, Integer> nguoi = new HashMap<>();
		int lanPha;
		/** Bổ Nhào kế phải là Cắt Chéo (câu P3 đã báo). */
		boolean cheoKe;
		/** Lượn thấp tới lúc này (giờ server). */
		int thapDen;
		/** Hướng đường lao gần nhất, các vòng Thiên Lôi / Mắt Bão gần nhất: bộ tự kiểm đọc. */
		Vec3 lao = Vec3.ZERO;
		List<Vec3> vong = List.of();
		/** Các vệt Lưới Điện gần nhất: gốc và hướng. */
		List<Vec3[]> vet = List.of();
	}

	static Rieng rieng(Tran t) {
		if (t.rieng instanceof Rieng r) return r;
		Rieng moi = new Rieng();
		t.rieng = moi;
		return moi;
	}

	private static boolean ngauNhien() {
		return CongTac.bat("boss15.ngaunhien");
	}

	private static boolean phaBat() {
		return CongTac.bat("boss15.pha");
	}

	private static int gio(Tran t) {
		return t.w.getServer().getTickCount();
	}

	/** Dạng của chiêu; đúng tính khí ưa thì thêm một nửa cơ hội ra dạng uu. */
	private static int dang(Tran t, TinhKhi khi, int uu) {
		int d = t.bienThe(3);
		return t.tinhKhi() == khi && t.epBienThe < 0 && t.rnd.nextBoolean() ? uu : d;
	}

	/** Đòn thật mở bằng tiếng vỗ cánh nặng và tia điện đầu cánh; đòn giả không có. */
	private static void voCanh(Tran t) {
		Ve.am(t.w, t.boss.position(), SoundEvents.PHANTOM_FLAP, 3, 0.5);
		Vec3 ngang = Vec3.directionFromRotation(0, t.boss.getYRot() + 90).scale(t.boss.getBbWidth() * 0.5 + 0.3);
		for (Vec3 canh : List.of(ngang, ngang.scale(-1))) Ve.hat(t.w, ParticleTypes.ELECTRIC_SPARK, t.bung().add(canh), 14, 0.2, 0.05);
	}

	// ---------- Lời đoán ----------
	private static void noiNe(Tran t, ServerPlayer p, String ne) {
		UUID u = p.getUUID();
		double lan = ThoiQuen.soMau(u, "huong_ne", ne);
		long so = ne.equals("lui") ? Math.round(10 * lan / ThoiQuen.soMau(u, "huong_ne")) : Math.round(lan);
		t.noiDoan(p, "huong_ne", ne, so);
	}

	/** Một lời đoán đang chờ chấm: người, chỗ đứng lúc đoán, hướng về boss, hướng đã đoán. */
	private record Doan(ServerPlayer p, Vec3 cho, Vec3 truoc, String ne) {}

	private static Chieu.Dien chamDoan(Tran t, List<Doan> ds, Chieu.Dien d) {
		return Mau.coDut(i -> {
			if (d.tick(i)) return true;
			for (Doan x : ds) {
				Vec3 doi = x.p.position().subtract(x.cho).horizontal();
				if (doi.length() >= 1.5 && !Tran.huongDoi(doi, x.truoc).equals(x.ne)) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
			}
			return false;
		}, d::dut);
	}

	// ---------- Cột thu lôi ----------
	private static Vec3 giua(BlockPos p) {
		return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
	}

	private static double ngang(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	/** Cột của trận và cột người chơi cắm, cách c không quá r theo mặt đất. */
	static Set<BlockPos> cotQuanh(Tran t, Vec3 c, double r) {
		Set<BlockPos> ra = new LinkedHashSet<>();
		for (BlockPos p : rieng(t).cot.keySet()) if (ngang(giua(p), c) <= r && Math.abs(p.getY() - c.y) <= 2.5) ra.add(p);
		if (!Ve.nap(t.w, c.x - r, c.z - r) || !Ve.nap(t.w, c.x + r, c.z + r) || !Ve.nap(t.w, c.x - r, c.z + r) || !Ve.nap(t.w, c.x + r, c.z - r)) return ra;
		BlockPos goc = BlockPos.containing(c);
		int n = (int) Math.ceil(r);
		for (BlockPos p : BlockPos.betweenClosed(goc.offset(-n, -2, -n), goc.offset(n, 2, n)))
			if (ngang(giua(p), c) <= r && t.w.getBlockState(p).getBlock() instanceof LightningRodBlock) ra.add(p.immutable());
		return ra;
	}

	/** Tâm sân của boss bay nằm trên không, Ve.san chỉ dò xuống 7 khối: dò từng nấc cho tới mặt đứng được. */
	private static Vec3 matDat(Tran t, Vec3 c) {
		for (int ha = 0; ha <= 24; ha += 6) {
			Vec3 g = Mau.nen(t, c.add(0, -ha, 0));
			if (Ve.dungDuoc(t.w, g)) return g;
		}
		return c;
	}

	/** Mọc hai cặp cột ở chỗ ngẫu nhiên, hai cột một cặp cách nhau 4 khối. */
	private static void mocCot(Tran t, Rieng r) {
		for (int cap = 0; cap < 2; cap++) for (int lan = 0; lan < 30; lan++) {
			Vec3 a = matDat(t, Mau.quanh(t, t.nha, 5, 14));
			Vec3 b = Mau.nen(t, a.add(Mau.xoayNgang(new Vec3(4, 0, 0), 90 * t.rnd.nextInt(4))));
			BlockPos pa = BlockPos.containing(a.add(0, 0.01, 0));
			BlockPos pb = BlockPos.containing(b.add(0, 0.01, 0));
			if (!Ve.dungDuoc(t.w, a) || !Ve.dungDuoc(t.w, b) || Math.abs(a.y - b.y) >= 1.5 || r.cot.containsKey(pa) || r.cot.containsKey(pb)) continue;
			r.cot.put(pa, null);
			r.cot.put(pb, null);
			r.doi.put(pa, pb);
			r.doi.put(pb, pa);
			break;
		}
	}

	private static void boCot(Tran t, Rieng r) {
		for (Entity e : r.cot.values()) if (e != null) t.boVat(e);
		r.cot.clear();
		r.doi.clear();
		r.sac.clear();
		r.nguoi.clear();
	}

	/** Gọi mỗi tick boss hoạt động: giữ cột đứng đó, cột đang giữ sét thì sáng và kêu. */
	static void nhip(Tran t) {
		if (!phaBat()) {
			if (t.rieng instanceof Rieng r && !r.cot.isEmpty()) boCot(t, r);
			return;
		}
		Rieng r = rieng(t);
		if (r.cot.isEmpty()) mocCot(t, r);
		for (var e : r.cot.entrySet()) if (e.getValue() == null || e.getValue().isRemoved()) e.setValue(t.vat(Ve.khoi(t.w, "lightning_rod", giua(e.getKey()), 1), 72000));
		int gio = gio(t);
		r.sac.values().removeIf(s -> s.den <= gio); // hết sét, không phạt gì
		if (gio % 5 != 0) return;
		for (BlockPos p : r.sac.keySet()) {
			Ve.hat(t.w, ParticleTypes.END_ROD, giua(p).add(0, 0.7, 0), 6, 0.12, 0.4, 0.12, 0.01);
			if (gio % 20 == 0) Ve.am(t.w, giua(p), SoundEvents.BEE_LOOP, 0.8, 1.8);
		}
	}

	/** Boss đang lao mà sượt cột còn sét: sét phóng ngược lên. Trả true thì chiêu bị cắt. */
	private static boolean traSet(Tran t) {
		Rieng r = rieng(t);
		int gio = gio(t);
		Vec3 b = t.boss.position();
		BlockPos cot = null;
		for (var e : r.sac.entrySet()) if (e.getValue().den > gio && ngang(giua(e.getKey()), b) <= 2 && Math.abs(b.y - e.getKey().getY()) <= 4) cot = e.getKey();
		if (cot == null) return false;
		Sac s = r.sac.remove(cot);
		r.nguoi.put(cot, gio + NGUOI_COT);
		String loi = r.lanPha == 0 ? LoiMoi.DIEU_PHA_1 : r.lanPha == 1 ? LoiMoi.DIEU_PHA_2 : null;
		if (!t.pha(CHOANG, "Sét phóng ngược lên! " + t.loai.ten + " cháy cánh, xông vào!", loi)) return false;
		r.lanPha++;
		r.thapDen = gio + CHOANG + LUON_THAP;
		BoChieu.set(t, giua(cot));
		Ve.duong(t.w, ParticleTypes.ELECTRIC_SPARK, giua(cot).add(0, 1, 0), t.bung(), 0.4);
		if (r.lanPha >= 3 && ngauNhien() && t.w.getPlayerByUUID(s.ai) instanceof ServerPlayer p) {
			XepLoi.Ca ca = new XepLoi.Ca();
			ca.ai = s.ai;
			ca.ten = p.getGameProfile().name();
			t.muonNoi(XepLoi.Muc.PHA, List.of(LoiBoss.c(LoiMoi.DIEU_PHA_3)), t.gan.size(), ca, Set.of());
			r.cheoKe = true;
		}
		return true;
	}

	/** Lượn rộng hơn 3 khối khi Trời Xa; thấp hơn 2 khối trong 20 giây sau cú choáng do cột. */
	static Vec3 doiLuon(Tran t, Vec3 d) {
		if (t.tinhKhi() == TinhKhi.THU_THE) {
			Vec3 o = t.muc.position();
			d = new Vec3(o.x + (d.x - o.x) * 11 / 8, d.y, o.z + (d.z - o.z) * 11 / 8);
		}
		return t.rieng instanceof Rieng r && r.thapDen > gio(t) ? d.add(0, -2, 0) : d;
	}

	/** Dấu miễn choáng: vòng mây xám quấn quanh cổ. */
	static void mayCo(Tran t) {
		Ve.vong(t.w, Ve.bui(0x9E9E9E, 1.8), t.boss.position().add(0, t.boss.getBbHeight() * 0.6, 0), t.boss.getBbWidth() * 0.4 + 0.3);
	}

	// ---------- Thiên Lôi ----------
	private static final double R_SET = 2.2;

	static Chieu.Dien thienLoi(Tran t) {
		int dang = t.bienThe(3);
		Rieng r = rieng(t);
		// khoá vòng: ai đứng cạnh cột nào thì cột đó (và cột cùng cặp) sẵn sàng nhận sét
		Map<BlockPos, UUID> cho = new HashMap<>();
		if (phaBat()) for (ServerPlayer p : t.gan) for (BlockPos c : cotQuanh(t, p.position(), 1.5)) {
			cho.put(c, p.getUUID());
			BlockPos kia = r.doi.get(c);
			if (kia != null) cho.put(kia, p.getUUID());
		}
		Consumer<Vec3> no = c -> {
			BoChieu.set(t, c);
			Ve.hat(t.w, ParticleTypes.ELECTRIC_SPARK, c.add(0, 0.8, 0), 30, 1, 0.3);
			for (var e : cho.entrySet()) {
				if (ngang(giua(e.getKey()), c) > R_SET || r.nguoi.getOrDefault(e.getKey(), 0) > gio(t)) continue;
				r.sac.put(e.getKey(), new Sac(gio(t) + GIU_SET, e.getValue()));
				Ve.am(t.w, giua(e.getKey()), SoundEvents.BEE_LOOP, 1.5, 1.8);
			}
		};
		Consumer<ServerPlayer> trung = p -> t.danh(p, 11, true);
		if (dang == 1) return bacThang(t, no, trung);
		if (dang == 2) return vanhKhuyen(t, no, trung);
		List<Vec3> tam = Mau.chan(t, 2, 6);
		r.vong = tam;
		return Mau.vongNo(t, tam, R_SET, 24, 0xFFF176, no, trung);
	}

	/** Ba vòng thẳng hàng theo hướng đang chạy, nổ cách nhau 8 tick: vòng gần thu nhanh, vòng xa thu chậm. */
	private static Chieu.Dien bacThang(Tran t, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		List<List<Vec3>> dot = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		List<Doan> doan = new ArrayList<>();
		for (ServerPlayer p : t.gan) {
			Vec3 o = p.position();
			Vec3 di = p.getKnownMovement().horizontal();
			Vec3 h = di.lengthSqr() > 1e-3 ? di.normalize() : Mau.huong(t.boss.position(), o);
			String ne = t.doan(p, "huong_ne").orElse(null);
			if (ne != null && !ne.equals("ap_vao")) {
				Vec3 truoc = Mau.huong(o, t.boss.position());
				h = ne.equals("lui") ? truoc.scale(-1) : ne.equals("phai") ? new Vec3(-truoc.z, 0, truoc.x) : new Vec3(truoc.z, 0, -truoc.x);
				doan.add(new Doan(p, o, truoc, ne));
				noiNe(t, p, ne);
			}
			for (int j = 0; j < 3; j++) dot.get(j).add(Mau.nen(t, o.add(h.scale(3 * j))));
		}
		Set<UUID> da = new HashSet<>();
		List<Chieu.Dien> ds = new ArrayList<>();
		List<Vec3> tat = new ArrayList<>();
		for (int j = 0; j < 3; j++) {
			ds.add(Mau.vongNo(t, dot.get(j), R_SET, 24 + 8 * j, 0xFFF176, no, trung, da));
			tat.addAll(dot.get(j));
		}
		rieng(t).vong = tat;
		Chieu.Dien ghep = Mau.noi(ds, 0);
		return chamDoan(t, doan, Mau.coDut(i -> {
			if (i == 0 || i == 4 || i == 8) Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BELL, 2, 0.8 + 0.1 * i);
			return ghep.tick(i);
		}, ghep::dut));
	}

	/** Ba vòng ôm quanh, tâm cách chân 4 khối; có cột cách chân 3 tới 5 khối thì một vòng phủ lên nó. */
	private static Chieu.Dien vanhKhuyen(Tran t, Consumer<Vec3> no, Consumer<ServerPlayer> trung) {
		List<Vec3> tam = new ArrayList<>();
		List<Vec3> chan = new ArrayList<>();
		for (ServerPlayer p : t.gan) {
			Vec3 o = p.position();
			chan.add(o);
			Vec3 h = Mau.xoayNgang(new Vec3(4, 0, 0), t.rnd.nextDouble() * 360);
			Vec3 cot = null;
			for (BlockPos c : cotQuanh(t, o, 5.5)) if (ngang(giua(c), o) >= 2.7) cot = giua(c);
			if (cot != null) h = Mau.huong(o, cot).scale(4);
			for (int k = 0; k < 3; k++) tam.add(k == 0 && cot != null ? cot : Mau.nen(t, o.add(Mau.xoayNgang(h, 120 * k))));
		}
		rieng(t).vong = tam;
		Chieu.Dien d = Mau.vongNo(t, tam, R_SET, 24, 0xFFF176, no, trung);
		return Mau.coDut(i -> {
			if (i < 24 && i % 4 == 0) for (Vec3 c : chan) Ve.hat(t.w, Ve.bui(0x40C4FF, 2), c.add(0, 0.15, 0), 8, 0.15, 0.02, 0.15, 0);
			return d.tick(i);
		}, d::dut);
	}

	// ---------- Bổ Nhào ----------
	static Chieu.Dien boNhao(Tran t) {
		boolean nn = ngauNhien();
		int dang = dang(t, TinhKhi.HUNG_HANG, 0);
		if (t.tinhKhi() == TinhKhi.MUU_MO) dang = dang(t, TinhKhi.MUU_MO, 1);
		boolean phai = false;
		List<Doan> doan = new ArrayList<>();
		if (nn) {
			// người quen đứng xa bị chọn làm đích nhiều hơn
			var q = t.doanMot("khoang_cach", (p, v) -> v.equals("xa")).orElse(null);
			if (q != null) {
				t.muc = q.getKey();
				t.noiDoan(q.getKey(), "khoang_cach", "xa", Math.round(ThoiQuen.soMau(q.getKey().getUUID(), "khoang_cach", "xa")));
			}
			phai = t.rnd.nextBoolean();
			String ne = t.muc == null ? null : t.doan(t.muc, "huong_ne").orElse(null);
			if ("trai".equals(ne) || "phai".equals(ne)) {
				dang = 2;
				phai = ne.equals("phai");
				doan.add(new Doan(t.muc, t.muc.position(), Mau.huong(t.muc.position(), t.boss.position()), ne));
				noiNe(t, t.muc, ne);
			}
			if (rieng(t).cheoKe) {
				dang = 2;
				rieng(t).cheoKe = false;
			}
		}
		int d0 = dang;
		boolean benPhai = phai;
		int goc = nn && CongTac.bat("boss15.khung") ? 26 : 22;
		int bao = Mau.bao(t, d0 == 1 ? goc + 12 : goc);
		boolean[] co = new boolean[1];
		Chieu.Dien lao = Mau.lao(t, 1, 26, 2.2, bao, 1.25, VANG, ParticleTypes.ELECTRIC_SPARK, p -> {
			if (t.danh(p, 14, false)) co[0] = true;
		}, null, h -> {
			Vec3 ra = h;
			if (d0 == 2) {
				// lệch 25 độ về phía người đó (quay mặt vào boss) hay né
				Vec3 ben = new Vec3(h.z, 0, -h.x).scale(benPhai ? 1 : -1);
				Vec3 x = Mau.xoayNgang(h, 25);
				ra = x.dot(ben) > 0 ? x : Mau.xoayNgang(h, -25);
			}
			rieng(t).lao = ra;
			return ra;
		}, d0 == 1 ? 0xFFFFFF : VANG);
		return chamDoan(t, doan, i -> {
			if (nn && i == 0) voCanh(t);
			if (d0 == 1 && i < bao && i % 10 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.ELYTRA_FLYING, 0.6, 1.4);
			boolean con = lao.tick(i);
			if (phaBat() && i >= bao && traSet(t)) return false;
			if (con) return true;
			if (!phaBat()) t.choang(110, "Thiên Điểu cắm đầu xuống đất! Xông vào!");
			else if (co[0]) thoTrung(t);
			else thoHut(t);
			return false;
		});
	}

	// ---------- Cuồng Phong ----------
	static Chieu.Dien cuongPhong(Tran t) {
		boolean nn = ngauNhien();
		int dang = t.bienThe(3);
		boolean hut = dang == 1;
		boolean haiHoi = dang == 2;
		int bao = Mau.bao(t, 26);
		Set<UUID> da = new HashSet<>();
		return i -> {
			Vec3 c = t.boss.position();
			if (nn && i == 0) voCanh(t);
			if (i < bao) {
				if (i % 4 == 0) for (ServerPlayer p : t.gan) Ve.vong(t.w, ParticleTypes.CLOUD, p.position(), 2.6 - 0.08 * i);
				if (haiHoi ? i == 4 || i == 7 || i == 16 || i == 19 : i % 8 == 0) Ve.am(t.w, c, SoundEvents.ENDER_DRAGON_FLAP, 3, haiHoi ? 1 : 0.6 + i * 0.02);
				if (nn && i % 4 == 0) may(t, c, hut);
				return true;
			}
			if (i == bao || haiHoi && i == bao + 24) gio(t, c, hut, da);
			return haiHoi && i < bao + 24;
		};
	}

	/** Hạt mây chạy từ boss ra, hoặc từ ngoài vào khi sắp hút. */
	private static void may(Tran t, Vec3 c, boolean hut) {
		for (int k = 0; k < 12; k++) {
			Vec3 h = Mau.xoayNgang(new Vec3(1, 0, 0), 30 * k);
			Vec3 a = c.add(h.scale(hut ? 9 : 1.5)).add(0, 0.5, 0);
			Vec3 v = h.scale(hut ? -0.6 : 0.6);
			t.w.sendParticles(ParticleTypes.CLOUD, true, true, a.x, a.y, a.z, 0, v.x, 0, v.z, 1);
		}
	}

	/** Một hồi gió; da giữ người đã trúng để hai hồi chỉ trúng một lần. */
	private static void gio(Tran t, Vec3 c, boolean hut, Set<UUID> da) {
		Ve.am(t.w, c, SoundEvents.BREEZE_WIND_CHARGE_BURST, 3, 0.6);
		for (ServerPlayer p : t.gan) {
			Ve.hat(t.w, ParticleTypes.GUST, p.position().add(0, 0.5, 0), 3, 0.6, 0);
			if (p.isShiftKeyDown()) { // ngồi thụp xuống thì bám được đất
				p.sendOverlayMessage(Component.literal("Bạn bám chặt xuống đất!").withColor(0xA5D6A7));
				continue;
			}
			if (!da.add(p.getUUID())) continue;
			t.danh(p, 6, false);
			Tran.day(p, Mau.huong(c, p.position()).scale(hut ? -1.1 : 1.1).add(0, 0.95, 0));
		}
	}

	// ---------- Lưới Điện ----------
	static Chieu.Dien luoiDien(Tran t) {
		int dang = dang(t, TinhKhi.MUU_MO, 1);
		List<Vec3[]> dau = new ArrayList<>();
		List<Vec3[]> sau = new ArrayList<>();
		Runnable sinh = () -> {
			for (ServerPlayer p : t.gan) {
				if (dau.size() + sau.size() >= 8) break;
				Vec3 c = Mau.nen(t, p.position());
				double g = t.rnd.nextDouble() * 180;
				for (int k = 0; k < 2; k++) {
					Vec3 h = Vec3.directionFromRotation(0, (float) (dang == 1 ? g : g + 90 * k));
					Vec3 o = c.subtract(h.scale(9));
					// song song: hai vệt kẹp hai bên, giữa chừa khe 2 khối
					if (dang == 1) o = o.add(new Vec3(-h.z, 0, h.x).scale(k == 0 ? 1.8 : -1.8));
					(dang == 2 && k == 1 ? sau : dau).add(new Vec3[] {o, h});
				}
			}
			List<Vec3[]> tat = new ArrayList<>(dau);
			tat.addAll(sau);
			rieng(t).vet = tat;
		};
		Set<UUID> da = new HashSet<>();
		Runnable tieng = () -> Ve.am(t.w, t.boss.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 1.3);
		Consumer<ServerPlayer> trung = p -> t.danh(p, 12, true);
		Chieu.Dien d = Mau.tiaThang(t, () -> {
			sinh.run();
			return dau;
		}, 18, 0.8, 24, 0xFFFF8D, ParticleTypes.ELECTRIC_SPARK, tieng, trung, da);
		if (dang != 2) return d;
		return Mau.noi(List.of(d, Mau.tiaThang(t, () -> sau, 18, 0.8, 36, 0x6D6D45, ParticleTypes.ELECTRIC_SPARK, tieng, trung, da)), 0);
	}

	// ---------- Mắt Bão ----------
	static Chieu.Dien matBao(Tran t) {
		boolean nn = ngauNhien();
		int dang = t.bienThe(3);
		Vec3 troi = Vec3.directionFromRotation(0, t.rnd.nextFloat() * 360).scale(0.09);
		Mau.Troi kieu = !nn ? new Mau.Troi() {} : new Mau.Troi() {
			@Override
			public boolean di(int k) {
				return dang != 2 || k / 30 % 2 == 1;
			}

			@Override
			public Vec3 xoay(Vec3 h) {
				return dang == 1 ? Mau.xoayNgang(h, 1.2) : h;
			}

			@Override
			public void ve(int k, List<Vec3> vong, List<Vec3> huong) {
				rieng(t).vong = vong;
				if (k + 56 < 0 || k % 4 != 0) return;
				boolean sapDi = dang == 2 && k >= 0 && k % 60 >= 20;
				for (int i = 0; i < vong.size(); i++) {
					Vec3 c = vong.get(i).add(0, 0.4, 0);
					Vec3 h = huong.get(i).normalize();
					if (sapDi) Ve.vong(t.w, Ve.bui(0x0D47A1, 2.2), c, 3.6);
					if (dang == 0) Ve.duong(t.w, ParticleTypes.CLOUD, c.add(h.scale(3.6)), c.add(h.scale(5)), 0.35);
					if (dang == 1) for (int g = 0; g < 6; g++) {
						Vec3 q = Mau.xoayNgang(h, 60 * g + k * 6).scale(3.6);
						Vec3 v = Mau.xoayNgang(q, 90).scale(0.08);
						t.w.sendParticles(ParticleTypes.CLOUD, true, true, c.x + q.x, c.y, c.z + q.z, 0, v.x, 0, v.z, 1);
					}
				}
				if (dang == 2 && k >= 0 && k % 60 == 20) Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_CHIME, 3, 0.8);
			}
		};
		return Mau.anToan(t, 1, 3.6, 56, 100, 20, 0x81D4FA, "Trốn vào mắt bão và đi theo nó!", ParticleTypes.CLOUD, troi, p -> {
			BoChieu.set(t, p.position());
			t.danh(p, 8, true);
		}, p -> {}, kieu);
	}

	// ---------- Đòn giả: chỉ vẽ, im tiếng cánh, đầu cánh tối ----------
	static void nhaoGia(Tran t, int i) {
		if (i % 4 != 0 || t.muc == null) return;
		Vec3 a = t.boss.position();
		Vec3 h = t.muc.position().add(0, 0.2, 0).subtract(a).normalize();
		t.nhinVe(a.add(h));
		Ve.duong(t.w, Ve.bui(VANG, 1.5), a.add(0, 0.6, 0), a.add(h.scale(26)).add(0, 0.6, 0), 1);
	}

	static void phongGia(Tran t, int i) {
		if (i % 4 == 0) for (ServerPlayer p : t.gan) Ve.vong(t.w, ParticleTypes.CLOUD, p.position(), 2.6 - 0.08 * i);
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, int cach, Runnable ve) {
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			if (i % cach == 0) ve.run();
			return true;
		});
	}

	/** Bổ Nhào không trúng ai: mỏ cắm đất, cánh xoã. */
	private static void thoHut(Tran t) {
		if (!t.tho(110 + t.thoThem(), LoiMoi.DIEU_THO_HUT)) return;
		Ve.am(t.w, t.boss.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5);
		Ve.am(t.w, t.boss.position(), SoundEvents.FIRE_EXTINGUISH, 2, 0.6);
		trongLucTho(t, 5, () -> Ve.hat(t.w, ParticleTypes.SMOKE, t.boss.position().add(0, 0.2, 0), 14, 1.6, 0.05, 1.6, 0.01));
	}

	/** Bổ Nhào trúng người: đứng rũ cánh. */
	private static void thoTrung(Tran t) {
		if (!t.tho(60 + t.thoThem(), LoiMoi.DIEU_THO_TRUNG)) return;
		trongLucTho(t, 20, () -> Ve.am(t.w, t.boss.position(), SoundEvents.PHANTOM_FLAP, 2, 0.4));
	}

	/** Sau Mắt Bão: đáp xuống, gió tắt, một tiếng sấm xa. */
	static void dauMatBao(Tran t) {
		Ve.am(t.w, t.boss.position().add(30, 0, 30), SoundEvents.LIGHTNING_BOLT_THUNDER, 3, 0.6);
		trongLucTho(t, 5, () -> Ve.hat(t.w, ParticleTypes.CLOUD, t.boss.position(), 4, 1, 0.2, 1, 0.01));
	}
}
