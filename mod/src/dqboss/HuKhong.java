package dqboss;

import dqchung.CongTac;
import dqchung.ThoiQuen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Chúa Tể Hư Không bản 1.5: dạng chiêu, đòn giả, khoảng thở, dẫn vào vòng Đảo Trọng Lực, dùng thói quen. */
final class HuKhong {
	private static final int TIM = 0x7C4DFF;
	private static final int DAO = 0xD500F9;
	private static final int VET = 0xB388FF;
	/** Số tick boss bị nhấc (1,7 giây) và số tick choáng sau khi chạm đất. */
	static final int NHAC = 34;
	static final int CHOANG = 100;

	private HuKhong() {}

	/** Trạng thái riêng trong một trận. */
	static final class Rieng {
		/** Tâm Hố Đen của lượt gần nhất (dạng Lăn thì trôi). */
		@Nullable Vec3 den;
		/** Vòng dưới chân và vòng kèm của Đảo Trọng Lực lượt gần nhất. */
		List<Vec3> dao = List.of();
		List<Vec3> daoThem = List.of();
		/** Góc lưới của Xé Không Gian lượt gần nhất (độ). */
		double goc;
		/** Vòng sáng của Sụp Đổ lượt gần nhất. */
		List<Vec3> vong = List.of();
		int lanPha;
		/** Chỗ mỗi người đứng lúc bốn kẻ hiện ra, và ai đã chọn rồi. */
		final Map<UUID, Vec3> choNguoi = new HashMap<>();
		final List<Vec3> choKe = new ArrayList<>();
		final Set<UUID> daChon = new HashSet<>();
		@Nullable Mob doi;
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

	// ---------- Dấu thật giả ----------
	/** Đòn thật: hạt cổng bay vào thân. */
	private static void hatVao(Tran t, Vec3 c) {
		for (int k = 0; k < 10; k++) {
			Vec3 d = Mau.xoayNgang(new Vec3(1.8, 0, 0), t.rnd.nextDouble() * 360);
			t.w.sendParticles(ParticleTypes.PORTAL, true, true, c.x, c.y, c.z, 0, d.x, t.rnd.nextDouble() - 0.5, d.z, 1);
		}
	}

	/** Đòn giả: hạt bay ra. */
	private static void hatRa(Tran t, Vec3 c) {
		for (int k = 0; k < 10; k++) {
			Vec3 d = Mau.xoayNgang(new Vec3(0.25, 0, 0), t.rnd.nextDouble() * 360);
			t.w.sendParticles(ParticleTypes.REVERSE_PORTAL, true, true, c.x, c.y, c.z, 0, d.x, 0.02, d.z, 1);
		}
	}

	/** Phần báo của chiêu thật: hạt bay vào, tiếng rít cao dần. */
	static Chieu.Dien that(Tran t, int goc, Chieu.Dien d) {
		if (!ngauNhien()) return d;
		int bao = Math.max(t.baoItNhat(), goc);
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i < bao && i % 4 == 0) hatVao(t, t.bung());
				if (i < bao && i % 6 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.VEX_AMBIENT, 1.5, 0.5 + 1.4 * i / bao);
				return d.tick(i);
			}

			@Override
			public void dut() {
				d.dut();
			}
		};
	}

	private static void daiGia(Tran t, int i, int dai) {
		if (i % 4 == 0) hatRa(t, t.bung());
		if (i % 6 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.VEX_AMBIENT, 1.5, 1.9 - 1.4 * i / dai);
	}

	static void denGia(Tran t, int i) {
		daiGia(t, i, 24);
		if (i == 0) {
			rieng(t).den = null;
			tamDen(t);
			Ve.tranPhap(t, rieng(t).den, 4.4, TIM, 24);
		}
		Vec3 c = rieng(t).den;
		if (i % 4 == 0) Ve.vong(t.w, Ve.bui(TIM, 1.6), c, 13);
		if (i % 4 == 0) loiDen(t, c);
	}

	static void daoGia(Tran t, int i) {
		daiGia(t, i, 16);
		if (i == 0) for (Vec3 c : Mau.chan(t, 1, 5)) Ve.tranPhap(t, c, 2.8, DAO, 16);
	}

	// ---------- Thói quen ----------
	/** Lời đoán đang chờ chấm: người, chỗ đứng, hướng về boss, thói né đọc được, có đang đoán ngược không. */
	private record Doan(ServerPlayer p, Vec3 cho, Vec3 truoc, String ne, boolean nguoc) {}

	private static String doiHuong(String ne) {
		return switch (ne) {
			case "trai" -> "phai";
			case "phai" -> "trai";
			case "lui" -> "ap_vao";
			default -> "lui";
		};
	}

	private static Vec3 vector(String ne, Vec3 truoc) {
		return switch (ne) {
			case "trai" -> new Vec3(truoc.z, 0, -truoc.x);
			case "phai" -> new Vec3(-truoc.z, 0, truoc.x);
			case "lui" -> truoc.scale(-1);
			default -> truoc;
		};
	}

	/** Hướng boss đặt đòn theo thói quen né của p; null là không dùng thói quen. */
	private static @Nullable Vec3 huongDat(Tran t, ServerPlayer p, List<Doan> ds) {
		if (!ngauNhien()) return null;
		String ne = t.doan(p, "huong_ne").orElse(null);
		if (ne == null) return null;
		UUID u = p.getUUID();
		boolean nguoc = t.doan(p, "lam_trai").orElse("").equals("co");
		Vec3 truoc = Mau.huong(p.position(), t.boss.position());
		if (nguoc) t.noiDoan(p, "lam_trai", "co", Math.round(ThoiQuen.soMau(u, "lam_trai", "co")));
		else {
			double lan = ThoiQuen.soMau(u, "huong_ne", ne);
			t.noiDoan(p, "huong_ne", ne, ne.equals("lui") ? Math.round(10 * lan / ThoiQuen.soMau(u, "huong_ne")) : Math.round(lan));
		}
		ds.add(new Doan(p, p.position(), truoc, ne, nguoc));
		return vector(nguoc ? doiHuong(ne) : ne, truoc);
	}

	/** Chiêu xong thì ghi người bị đoán có làm trái không; đoán thường mà sai thì nói câu đoán sai. */
	private static void chamDoan(Tran t, List<Doan> ds) {
		for (Doan x : ds) {
			Vec3 doi = x.p.position().subtract(x.cho).horizontal();
			if (doi.length() < 1.5) continue;
			boolean trai = !Tran.huongDoi(doi, x.truoc).equals(x.ne);
			ThoiQuen.ghi(x.p.getUUID(), "lam_trai", trai ? "co" : "khong");
			if (trai && !x.nguoc) t.noiPhu(Tran.LoiPhu.DOAN_SAI);
		}
		ds.clear();
	}

	// ---------- Hố Đen ----------
	/** Tâm như bản gốc: quanh mục tiêu 2 tới 5 khối; giữ lại để dạng và bộ tự kiểm đọc. */
	static Vec3 tamDen(Tran t) {
		Vec3 c = Mau.nen(t, t.muc == null ? t.boss.position() : Mau.quanh(t, t.muc.position(), 2, 5));
		rieng(t).den = c;
		return c;
	}

	private static void loiDen(Tran t, Vec3 c) {
		Ve.hat(t.w, Ve.bui(0x101010, 2.2), c.add(0, 1, 0), 10, 0.3, 0.01);
	}

	static Chieu.Dien hoDen(Tran t) {
		int dang = t.bienThe(3);
		if (dang == 0) {
			Chieu.Dien d = BoChieu.hoDenGoc(t);
			return that(t, 26, Mau.coDut(i -> {
				if (i > 0 && i % 4 == 0 && rieng(t).den != null) loiDen(t, rieng(t).den);
				return d.tick(i);
			}, d::dut));
		}
		int bao = Mau.bao(t, 26);
		Consumer<Vec3> no = BoChieu.denNo(t);
		List<Doan> doan = new ArrayList<>();
		Vec3[] buoc = {Vec3.ZERO};
		int[] con = {0};
		List<Entity> vet = new ArrayList<>();
		return that(t, 26, Mau.coVet(t, vet, i -> {
			Rieng r = rieng(t);
			if (i == 0) {
				tamDen(t);
				if (dang == 2) vet.addAll(Ve.phapGiu(t, r.den, 4.4, TIM, bao + 60));
			}
			Vec3 c = r.den;
			boolean lan = dang == 1;
			if (lan && i == bao) {
				Vec3 h = t.muc == null ? null : huongDat(t, t.muc, doan);
				double xa = 4;
				if (h == null) {
					Vec3 toi = t.muc == null ? Vec3.ZERO : t.muc.position().subtract(c).horizontal();
					xa = Math.min(4, toi.length());
					h = toi.lengthSqr() < 1e-4 ? Vec3.ZERO : toi.normalize();
				}
				buoc[0] = h.scale(xa / 30);
				con[0] = 30;
			}
			if (lan && con[0] > 0) {
				con[0]--;
				c = Mau.nen(t, c.add(buoc[0]));
				r.den = c;
				// đuôi chỉ hướng trôi
				if (i % 3 == 0 && buoc[0].lengthSqr() > 1e-6) Ve.duong(t.w, Ve.bui(VET, 1.4), c.add(0, 0.6, 0), c.add(buoc[0].normalize().scale(-2.5)).add(0, 0.6, 0), 0.4);
			}
			if (lan && i % 10 == 0 && i < bao + 60) {
				vet.removeIf(Entity::isRemoved);
				vet.addAll(Ve.phapGiu(t, c, 4.4, TIM, 11));
			}
			if (i % 4 == 0) loiDen(t, c);
			if (i < bao) {
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(TIM, 1.6), c, 13);
				if (i % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
				return true;
			}
			int k = i - bao;
			if (k < 60) {
				boolean ngung = dang == 2 && k >= 22 && k < 38;
				if (ngung) {
					// hạt đứng yên giữa không trung, tiếng vù tắt
					if (k == 22) Ve.am(t.w, c, SoundEvents.BEACON_DEACTIVATE, 2, 1.2);
					if (k % 4 == 2) for (int g = 0; g < 12; g++) Ve.hat(t.w, Ve.bui(0xFFFFFF, 0.8), c.add(Mau.xoayNgang(new Vec3(7, 0, 0), g * 30)).add(0, 1.2, 0), 1, 0, 0);
					return true;
				}
				if (k % 3 == 0) {
					for (int g = 0; g < 10; g++) {
						Vec3 a = Mau.quanh(t, c, 6.5, 13).add(0, 0.3 + t.rnd.nextDouble() * 1.5, 0);
						Vec3 v = c.add(0, 1, 0).subtract(a).scale(0.12);
						t.w.sendParticles(ParticleTypes.REVERSE_PORTAL, true, true, a.x, a.y, a.z, 0, v.x, v.y, v.z, 1);
					}
					Ve.vong(t.w, Ve.bui(TIM, 1.5), c, 4.4);
				}
				if (k % 10 == 0 || dang == 2 && k == 38) Ve.am(t.w, c, SoundEvents.BEACON_AMBIENT, 2, 0.5 + 0.02 * k);
				if (k % 4 == 0) for (ServerPlayer p : t.trong(c, 13)) {
					Vec3 v = c.subtract(p.position());
					if (v.length() > 1) Tran.day(p, p.getKnownMovement().scale(0.5).add(v.normalize().multiply(0.21, 0.21 * 0.4, 0.21)).add(0, p.onGround() ? 0.06 : 0, 0));
				}
				return true;
			}
			no.accept(c);
			for (ServerPlayer p : t.trong(c, 4.4)) t.danh(p, 18, true);
			chamDoan(t, doan);
			return false;
		}));
	}

	// ---------- Xé Không Gian ----------
	/** Dạng 1 kẻ ô (mọi vệt thẳng hàng), 2 lật trang (đợt sau là đợt trước xoay 45 độ). */
	static Chieu.Dien xeKhong(Tran t, int dang) {
		int so = t.gd >= 2 ? 3 : 2;
		double goc = t.rnd.nextDouble() * 360;
		rieng(t).goc = goc;
		List<Vec3> tamGoc = new ArrayList<>();
		List<Vec3[]> truoc = new ArrayList<>();
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int dot = 0; dot < so; dot++) {
			int d0 = dot;
			Chieu.Dien tia = Mau.tiaThang(t, () -> {
				if (dang == 1 || tamGoc.isEmpty()) {
					tamGoc.clear();
					for (ServerPlayer p : t.gan) tamGoc.add(Mau.nen(t, p.position()));
				}
				double xoay = dang == 2 ? goc + 45 * d0 : goc;
				List<Vec3[]> v = new ArrayList<>();
				for (Vec3 c : tamGoc) for (int k = 0; k < 2 && v.size() < 10; k++) {
					Vec3 h = Vec3.directionFromRotation(0, (float) (xoay + 90 * k));
					v.add(new Vec3[] {c.subtract(h.scale(10)), h});
				}
				truoc.addAll(v);
				return v;
			}, 20, 0.8, 22, VET, ParticleTypes.REVERSE_PORTAL, () -> Ve.am(t.w, t.boss.position(), SoundEvents.ENDERMAN_SCREAM, 3, 0.7), p -> t.danh(p, 14, true));
			ds.add(tia);
		}
		Chieu.Dien noi = Mau.noi(ds, 24);
		return that(t, 22, Mau.coDut(i -> {
			// lật trang: các đợt đã qua để lại vệt mờ
			if (dang == 2 && i >= 24 && i % 6 == 0) for (int k = 0; k < truoc.size() - 2; k++) {
				Vec3[] x = truoc.get(k);
				Ve.duong(t.w, Ve.bui(0x555566, 0.7), x[0].add(0, 0.2, 0), x[0].add(x[1].scale(20)).add(0, 0.2, 0), 2);
			}
			return noi.tick(i);
		}, noi::dut));
	}

	// ---------- Đảo Trọng Lực ----------
	/** Dạng 0 dưới chân, 1 cặp đôi (số tám), 2 trễ (vòng kèm nổ sau 14 tick). */
	static Chieu.Dien daoTrongLuc(Tran t) {
		int dang = t.bienThe(3);
		List<Vec3> ca = Mau.chan(t, 1, 5);
		List<Vec3> chan = new ArrayList<>();
		List<Vec3> them = new ArrayList<>();
		List<Doan> doan = new ArrayList<>();
		for (int k = 0; k < t.gan.size(); k++) {
			ServerPlayer p = t.gan.get(k);
			Vec3 o = p.position();
			Vec3 h = huongDat(t, p, doan);
			Vec3 kem = ca.get(2 * k + 1);
			if (dang == 1) {
				Vec3 truc = h != null ? h : Mau.xoayNgang(new Vec3(0, 0, 1), t.rnd.nextDouble() * 360);
				kem = Mau.nen(t, o.add(truc.scale(5.6)));
			} else if (h != null) kem = Mau.nen(t, o.add(h.scale(4)));
			chan.add(ca.get(2 * k));
			them.add(kem);
		}
		Rieng r = rieng(t);
		r.dao = chan;
		r.daoThem = them;
		ServerPlayer muc = t.muc;
		Vec3 boss0 = t.boss.position();
		boolean sat = muc != null && chan.size() == t.gan.size() && muc.position().subtract(boss0).horizontalDistance() <= 3;
		Vec3 o = sat ? Mau.nen(t, muc.position()) : null;
		Consumer<Vec3> no = BoChieu.daoNo(t);
		Consumer<ServerPlayer> trung = BoChieu.daoTrung(t);
		List<Vec3> dot = new ArrayList<>(chan);
		if (dang != 2) for (int k = 0; k < them.size(); k++) dot.add(2 * k + 1, them.get(k));
		Set<UUID> da = new HashSet<>();
		Chieu.Dien no1 = Mau.vongNo(t, dot, 2.8, 26, DAO, no, trung, da);
		int bao = Math.max(t.baoItNhat(), 26);
		return that(t, 26, Mau.coDut(i -> {
			if (dang == 1 && i < bao && i % 4 == 0) for (int k = 0; k < chan.size(); k++)
				Ve.duong(t.w, Ve.bui(0xFFFFFF, 1.1), chan.get(k).add(0, 0.2, 0), them.get(k).add(0, 0.2, 0), 0.5);
			if (dang == 2 && i < bao + 14 && i % 4 == 0) for (Vec3 c : them) Ve.vong(t.w, Ve.bui(DAO, 1.3), c, 2.8);
			if (i <= bao) {
				boolean con = no1.tick(i);
				if (!con && o != null && phaBat() && thuPha(t, muc, o, boss0)) return false;
				if (con || dang == 2) return true;
			} else if (i < bao + 14) return true;
			else for (Vec3 c : them) {
				no.accept(c);
				for (ServerPlayer p : t.trong(c, 2.8)) if (da.add(p.getUUID())) trung.accept(p);
			}
			chamDoan(t, doan);
			return false;
		}, no1::dut));
	}

	/** Lúc vòng dưới chân mục tiêu nổ: mục tiêu đã ra mà thân boss còn ở trong thì boss bị nhấc. */
	private static boolean thuPha(Tran t, ServerPlayer muc, Vec3 o, Vec3 boss0) {
		if (!t.trongTran(muc) || Math.hypot(muc.getX() - o.x, muc.getZ() - o.z) < 3.05) return false;
		if (t.boss.position().subtract(o).horizontalDistance() < 2.8) return nhac(t, muc);
		// đã vòng ra sau mà vòng không trúng
		if (muc.position().subtract(boss0).horizontal().dot(o.subtract(boss0).horizontal()) < 0) {
			XepLoi.Ca ca = new XepLoi.Ca();
			ca.ai = muc.getUUID();
			ca.ten = muc.getGameProfile().name();
			t.muonNoi(XepLoi.Muc.PHA, List.of(LoiBoss.c(LoiMoi.HU_PHA_3)), 1, ca, Set.of());
		}
		return false;
	}

	/** Nhấc boss 1,7 giây bằng chuyển động của mod, dập xuống rồi mới tính choáng. */
	private static boolean nhac(Tran t, ServerPlayer muc) {
		if (!t.tho(60, null)) return false;
		Mob boss = t.boss;
		Vec3 g = boss.position();
		boss.setNoGravity(true);
		t.nen(k -> {
			if (k < NHAC) {
				boss.setPos(g.x, g.y + Math.min(k + 1, 8) * 0.35, g.z);
				boss.setDeltaMovement(Vec3.ZERO);
				boss.setYRot(boss.getYRot() + 24);
				boss.setYBodyRot(boss.getYRot());
				if (k % 4 == 0) Ve.hat(t.w, ParticleTypes.PORTAL, boss.position().add(0, 1, 0), 20, 0.6, 0.3);
				return true;
			}
			boss.setNoGravity(false);
			boss.setPos(g.x, g.y, g.z);
			Ve.am(t.w, g, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7);
			Ve.hat(t.w, ParticleTypes.END_ROD, t.bung(), 40, 0.3, 0.2);
			String loi = ++rieng(t).lanPha == 1 ? LoiMoi.HU_PHA_1 : LoiMoi.HU_PHA_2;
			t.pha(CHOANG, "Hư Không bị dập xuống, ngực vỡ toang!", loi);
			return false;
		});
		return true;
	}

	/** Dấu miễn choáng: vành trắng mảnh đứng yên trên đầu. */
	static void vanhTrang(Tran t) {
		Ve.vong(t.w, Ve.bui(0xFFFFFF, 0.6), t.dinh().add(0, 0.3, 0), 0.5);
	}

	// ---------- Phân Thân ----------
	/** cho: các chỗ đã bốc quanh giua. Trả chỗ của kẻ thật (đã lấy ra khỏi cho). */
	static Vec3 chonThat(Tran t, List<Vec3> cho, Vec3 giua) {
		Rieng r = rieng(t);
		r.choNguoi.clear();
		r.choKe.clear();
		r.daChon.clear();
		r.doi = null;
		if (!ngauNhien()) return cho.remove(t.rnd.nextInt(cho.size()));
		if (t.bienThe(3) == 1) hangNgang(t, cho, giua);
		for (ServerPlayer p : t.gan) r.choNguoi.put(p.getUUID(), p.position());
		r.choKe.addAll(cho);
		var q = t.doanMot("bong_than", (p, v) -> v.equals("co")).orElse(null);
		if (q != null) {
			ServerPlayer p = q.getKey();
			t.noiDoan(p, "bong_than", "co", Math.round(ThoiQuen.soMau(p.getUUID(), "bong_than", "co")));
			Vec3 xa = cho.stream().max(java.util.Comparator.comparingDouble(p.position()::distanceTo)).orElseThrow();
			cho.remove(xa);
			return xa;
		}
		return cho.remove(t.rnd.nextInt(cho.size()));
	}

	/** Bốn chỗ thẳng hàng; thiếu chỗ đứng thì giữ cách rải quanh. */
	private static void hangNgang(Tran t, List<Vec3> cho, Vec3 giua) {
		double dau = t.rnd.nextDouble() * 360;
		for (int thu = 0; thu < 8; thu++) {
			Vec3 h = Mau.xoayNgang(new Vec3(0, 0, 1), dau + 45 * thu);
			Vec3 ngang = new Vec3(-h.z, 0, h.x);
			List<Vec3> hang = new ArrayList<>();
			for (int k = 0; k < 4; k++) {
				Vec3 x = Mau.nen(t, giua.add(h.scale(6)).add(ngang.scale(3 * k - 4.5)));
				if (Math.abs(x.y - giua.y) < 3 && t.trong(x)) hang.add(x);
			}
			if (hang.size() == 4) {
				cho.clear();
				cho.addAll(hang);
				return;
			}
		}
	}

	/** Mỗi tick từ lúc bốn kẻ hiện ra (k = 0): hạt vào/ra, đổi chỗ một lần, ghi ai chọn kẻ gần nhất. */
	static void nhipPhanThan(Tran t, int k, List<Mob> bong) {
		if (!ngauNhien()) return;
		Rieng r = rieng(t);
		if (k % 4 == 0) {
			hatVao(t, t.bung());
			for (Mob m : bong) if (Tran.conSong(m)) hatRa(t, m.position().add(0, m.getBbHeight() * 0.6, 0));
		}
		if (t.bienThe(3) == 2) {
			if (k == 36) r.doi = bong.stream().filter(Tran::conSong).findAny().orElse(null);
			if (k >= 36 && k < 60 && r.doi != null && k % 4 == 0) for (Vec3 c : List.of(t.boss.position(), r.doi.position()))
				Ve.hat(t.w, Ve.bui(DAO, 2), c.add(0, 1.5, 0), 25, 0.4, 0.01);
			if (k == 60 && r.doi != null && Tran.conSong(r.doi)) {
				Vec3 a = t.boss.position();
				Vec3 b = r.doi.position();
				t.dich(b);
				r.doi.teleportTo(a.x, a.y, a.z);
			}
		}
		for (Mob m : bong) if (!Tran.conSong(m) && m.getLastHurtByMob() instanceof ServerPlayer p) ghiChon(r, p, m.position());
		if (t.boss.getLastHurtByMob() instanceof ServerPlayer p && t.boss.hurtTime > 0) ghiChon(r, p, t.boss.position());
	}

	private static void ghiChon(Rieng r, ServerPlayer p, Vec3 chon) {
		Vec3 o = r.choNguoi.get(p.getUUID());
		if (o == null || r.choKe.isEmpty() || !r.daChon.add(p.getUUID())) return;
		double gan = r.choKe.stream().mapToDouble(o::distanceTo).min().orElseThrow();
		ThoiQuen.ghi(p.getUUID(), "bong_than", o.distanceTo(chon) <= gan + 1 ? "co" : "khong");
	}

	/** Tìm ra kẻ thật khi boss15.pha bật: các bóng vỡ, chỉ là khoảng thở 4 giây. */
	static void timRa(Tran t, List<Mob> bong) {
		for (Mob m : bong) if (Tran.conSong(m)) Ve.hat(t.w, ParticleTypes.END_ROD, m.position().add(0, 1.5, 0), 20, 0.4, 0.15);
		if (t.tho(80, LoiMoi.HU_THO_GUONG)) Ve.vo(t.w, t.boss.position(), net.minecraft.world.level.block.Blocks.GLASS, 3, 0.6);
	}

	// ---------- Sụp Đổ ----------
	/** Dạng 0 trôi thẳng, 1 trôi giật, 2 đổi vòng. */
	static Chieu.Dien supDo(Tran t, Vec3 troi) {
		int dang = t.bienThe(3);
		Rieng r = rieng(t);
		r.vong = List.of();
		return BoChieu.supDoKieu(t, troi, new Mau.Troi() {
			private @Nullable Vec3 cu;

			@Override
			public boolean di(int k) {
				return dang != 1 || k % 40 >= 20;
			}

			@Override
			public void ve(int k, List<Vec3> vong, List<Vec3> huong) {
				r.vong = vong;
				if (dang == 0 && (k + 60) % 4 == 0) for (int i = 0; i < vong.size(); i++) {
					Vec3 h = huong.get(i).normalize();
					Ve.duong(t.w, ParticleTypes.END_ROD, vong.get(i).add(h.scale(3.4)).add(0, 0.3, 0), vong.get(i).add(h.scale(5)).add(0, 0.3, 0), 0.4);
				}
				if (dang == 1 && k >= 0 && k % 40 >= 14 && k % 40 < 20 && k % 2 == 0) for (Vec3 v : vong) Ve.vong(t.w, Ve.bui(0xFFFFFF, 3), v.add(0, 0.5, 0), 3.4);
				if (dang != 2) return;
				if (k == 30) {
					cu = vong.getFirst();
					int so = vong.size();
					for (int i = 0; i < so; i++) {
						Vec3 a = vong.get(i);
						Vec3 moi = a;
						for (int thu = 0; thu < 12; thu++) {
							Vec3 x = Mau.nen(t, Mau.quanh(t, a, 4, 6));
							if (Math.abs(x.y - a.y) < 3 && Ve.dungDuoc(t.w, x)) {
								moi = x;
								break;
							}
						}
						vong.add(moi);
						huong.add(huong.get(i));
						Ve.tranPhap(t, moi, 3.4, 0xFFFFFF, 11);
					}
				}
				if (cu == null) return;
				int nua = vong.size() / 2;
				if (k == 30 || k == 38 || k == 46) Ve.am(t.w, t.boss.position(), SoundEvents.BELL_BLOCK, 3, 1);
				if (k >= 30 && k < 90 && k % 4 == 0) for (int i = 0; i < nua; i++) {
					Ve.duong(t.w, ParticleTypes.END_ROD, vong.get(i).add(0, 0.5, 0), vong.get(i + nua).add(0, 0.5, 0), 0.5);
					// vòng cũ mờ dần: càng về sau càng nhiều tro xám phủ lên
					Ve.hat(t.w, Ve.bui(0x555555, 1.5), vong.get(i).add(0, 0.4, 0), (k - 30) / 3, 1.7, 0.2, 1.7, 0);
				}
				if (k == 90) {
					vong.subList(0, nua).clear();
					huong.subList(0, nua).clear();
					cu = null;
				}
			}
		});
	}

	// ---------- Khoảng thở ----------
	private static void trongLucTho(Tran t, java.util.function.IntConsumer ve) {
		t.nen(i -> {
			if (t.boss == null || t.choangTho <= 0) return false;
			ve.accept(i);
			return true;
		});
	}

	/** Hai tay buông, thân nhấp nháy như thiếu nét. */
	static void dauHoDen(Tran t) {
		trongLucTho(t, i -> {
			if (i % 10 >= 5 || i % 2 != 0) return;
			Ve.hat(t.w, Ve.bui(0x101010, 1.6), t.bung(), 8, 0.3, 0.9, 0.3, 0);
			for (int ben = -1; ben <= 1; ben += 2) Ve.hat(t.w, Ve.bui(TIM, 1), t.boss.position().add(Mau.xoayNgang(new Vec3(0.8 * ben, 0, 0), -t.boss.getYRot())).add(0, 1.2, 0), 2, 0.05, 0.3, 0.05, 0);
		});
	}

	/** Mảnh obsidian khóc rơi quanh chân; lặng 1 giây rồi gió. */
	static void dauSupDo(Tran t) {
		trongLucTho(t, i -> {
			if (i % 4 == 0) Ve.hat(t.w, ParticleTypes.FALLING_OBSIDIAN_TEAR, t.boss.position().add(0, 1.2, 0), 12, 1, 0.2, 1, 0);
			if (i == 20) Ve.am(t.w, t.boss.position(), SoundEvents.BREEZE_IDLE_AIR, 3, 0.5);
		});
	}
}
