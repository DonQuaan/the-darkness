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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Ngụm Nước Sau Cùng, chiêu ký tên của Chủ Suối Cuối. Người ai cũng nóng dần, chỉ mạch suối mát mới hạ được; uống bao nhiêu thì suối cạn bấy nhiêu,
 * vòng mát hẹp lại và boss (cũng sống nhờ suối ấy) nhỏ theo. Cuối mỗi đợt suối phun hơi, phải bước ra. Hết bốn đợt boss nuốt phần nước còn lại
 * rồi trào ra: còn nhiều thì trào rộng và đau. Uống lúc người đã đỏ rực thì một ngụm rút gấp đôi, nhưng lỡ bốc cháy thì hơi nước chảy ngược về suối.
 * Uống cạn suối trước đó thì boss khô quắt và gục.
 */
final class MdKySaMacChuSuoi implements MoDun {
	static final int DOT = 4, KHOA = 30, KET = 44;
	/** Boss khô quắt lớn lại cỡ cũ trong chừng này tick, không dài hơn lần gục ngắn nhất. */
	static final int HOI_CO = 50;
	/** Thang nóng 0 tới 100. Từ DO_RUC mới vào suối thì cả lần uống ấy là ngụm lớn; chạm 100 thì bốc cháy, còn lại SAU_CHAY. */
	static final double DAY = 100, DO_RUC = 60, SAU_CHAY = 40, HA_MOI_TICK = 5;
	/** Phần nước chảy ngược về suối mỗi lần có người bốc cháy. */
	static final double TRA_LAI = 0.12;
	/** Lúc boss nuốt ngụm cuối mà nước chỉ còn tới chừng này thì nó hụt hơi sau cú trào. */
	static final double HUT_HOI = 0.2;
	/** Suối gần cạn vẫn rộng chừng này; trào nhỏ nhất; cỡ boss lúc suối cạn. */
	static final double SUOI_NHO = 1.8, TRAO_NHO = 4, CO_CAN = 0.55, CO_DAY = 1.15;
	private static final double XA_SUOI = 7, CAO = 10;
	private static final int CAM = 0xFF7043, TRANG = 0xFFFFFF, SO_VACH = 5;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	// ---------- Phần tính ----------
	/** Độ nóng của một người. */
	static final class Nong {
		double nhiet;
		boolean uong, lon;
		/** Số tick còn giữ câu báo bốc cháy trên thanh đồ. */
		int giuLoi;

		/** Một tick: ngoài suối thì nóng thêm toc, trong suối thì nguội. Trả lượng nước vừa uống. */
		double buoc(boolean trongSuoi, double toc) {
			if (!trongSuoi) {
				uong = lon = false;
				nhiet = Math.min(DAY, nhiet + toc);
				return 0;
			}
			if (!uong) lon = nhiet >= DO_RUC;
			uong = true;
			double ha = Math.min(nhiet, HA_MOI_TICK);
			nhiet -= ha;
			return lon ? ha * 2 : ha;
		}

		boolean bocChay() {
			if (nhiet < DAY) return false;
			nhiet = SAU_CHAY;
			return true;
		}
	}

	/** Lượng nước của suối: đông người thì nhiều hơn, nhưng mỗi người thêm chỉ thêm 0,7 phần nên đi đông vẫn nhẹ hơn. */
	static double sucNuoc(double motNguoi, int nguoi) {
		return motNguoi * (1 + 0.7 * (Math.clamp(nguoi, 1, 8) - 1));
	}

	static double rongSuoi(double phan, double day) {
		return SUOI_NHO + (day - SUOI_NHO) * phan;
	}

	static double rongTrao(double phan, double day) {
		return TRAO_NHO + (day - TRAO_NHO) * phan;
	}

	static double coBoss(double phan, double day) {
		return CO_CAN + (day - CO_CAN) * phan;
	}

	/** Cỡ boss k tick sau khi gục, từ cỡ cu lớn dần về cỡ thường. */
	static double coHoi(double cu, int k) {
		return cu + (1 - cu) * Math.clamp((double) k / HOI_CO, 0, 1);
	}

	/** Chỗ lệch tâm (dx, dz) có nằm trong vòng r đã vẽ không. Uống nước, hơi phun và nước trào đều xét đúng vòng này: chỗ nào uống được thì hơi cũng tới. */
	static boolean trung(double dx, double dz, double r) {
		return Math.hypot(dx, dz) < r;
	}

	/** Cạn càng sớm thì boss nằm càng lâu. conLai: số đợt chưa phải dùng tới. */
	static int tickGuc(int conLai) {
		return Math.min(120, 80 + 15 * Math.max(0, conLai));
	}

	static int vach(double phan) {
		return (int) Math.ceil(phan * SO_VACH - 1e-9);
	}

	// ---------- Một lượt chiêu ----------
	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip;
		private final double toc, rong, trao;
		private final Map<UUID, Nong> nguoi = new HashMap<>();
		private final Set<UUID> thay = new HashSet<>();
		private final List<Entity> dia = new ArrayList<>(), cot = new ArrayList<>(), da = new ArrayList<>();
		private Vec3 c = Vec3.ZERO, tamTrao = Vec3.ZERO;
		private double suc = 1, nuoc = 1, coDay = 1, co = 1, rVe = -1;
		private boolean cam, het;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			nhip = l.p.nguyen("nhip");
			toc = l.p.so("nong");
			rong = l.p.so("rong");
			trao = l.p.so("trao");
		}

		private double phan() {
			return Math.clamp(nuoc / suc, 0, 1);
		}

		private double r() {
			return rongSuoi(phan(), rong);
		}

		private boolean conTran() {
			return !het && !t.xong && t.boss != null; // het: đòn vừa rồi làm boss đổi giai đoạn và cắt chính chiêu này
		}

		private boolean trongTam(ServerPlayer p) {
			return t.trongTran(p) && Math.abs(p.getY() - c.y) < CAO;
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) moSuoi();
			doiCo();
			if (i < bao) {
				veSuoi(i, false);
				if (i % 8 == 0) Ve.am(t.w, c, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 2, 0.6 + 0.8 * i / bao);
				if (i % 10 == 2) noi("Hơi nóng sắp dâng! Chỉ mạch suối giữa vòng đá là mát, lại gần đi", ChatFormatting.AQUA);
				return true;
			}
			int k = i - bao, thu = k / nhip, m = k % nhip;
			if (thu >= DOT) return ngumCuoi(k - DOT * nhip);
			boolean sapPhun = m >= nhip - KHOA;
			if (m == nhip - KHOA) {
				nhoMat();
				Ve.am(t.w, c, SoundEvents.LAVA_EXTINGUISH, 1.6, 0.6);
			}
			for (ServerPlayer p : List.copyOf(t.gan)) {
				nongLen(p, i);
				if (!conTran()) return false;
				if (nuoc <= 0) { // xét ngay sau từng người, kẻo người kế bốc cháy cùng tick lại làm suối đầy lên
					canSuoi(DOT - 1 - thu);
					return false;
				}
			}
			veSuoi(i, sapPhun);
			if (sapPhun) {
				double con = (double) (nhip - 1 - m) / KHOA;
				if (m % 4 == 0) Ve.vong(t.w, Ve.bui(CAM, 1.8), c.add(0, 0.2, 0), r() + 4 * con);
				if (m % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + 1.1 * (1 - con));
			}
			if (i % 5 == 0) for (ServerPlayer p : t.gan) nhac(p, sapPhun);
			if (m == nhip - 1) phun();
			return conTran();
		}

		// ---------- Suối ----------
		private void moSuoi() {
			Vec3 b = t.boss.position();
			boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
			Vec3 goc = boi && t.muc != null ? new Vec3(b.x, Ve.san(t.w, b.x, t.muc.getY(), b.z), b.z) : Mau.nen(t, b); // dưới nước thì vẽ ngang tầm người chơi
			Vec3 h = t.muc == null ? new Vec3(1, 0, 0) : Mau.huong(b, t.muc.position());
			c = goc;
			for (int j = 0; j < 12; j++) { // suối mọc về phía người chơi, vướng tường thì dò sang hai bên
				Vec3 o = goc.add(Mau.xoayNgang(h, (j % 2 == 0 ? 1 : -1) * (j + 1) / 2 * 30).scale(XA_SUOI));
				if (!boi) o = Ve.tren(t.w, o);
				boolean trong = !Ve.ran(t.w, o.x, o.y + 0.5, o.z) && !Ve.ran(t.w, o.x, o.y + 1.5, o.z);
				if (!trong || Math.abs(o.y - goc.y) > 3 || !boi && !Ve.dungDuoc(t.w, o)) continue;
				c = o;
				break;
			}
			suc = nuoc = sucNuoc(l.p.so("nuoc"), t.gan.size());
			coDay = vuaCho(CO_DAY) ? CO_DAY : 1;
			int song = bao + DOT * nhip + KET + 5;
			for (int j = 0; j < 6; j++) da.add(t.vatBao(Ve.khoi(t.w, "prismarine_bricks", c.add(Mau.xoayNgang(new Vec3(rong + 0.5, 0, 0), 60 * j)), 0.6), song));
			Ve.am(t.w, c, SoundEvents.ELDER_GUARDIAN_CURSE, 1.2, 0.8);
		}

		private boolean vuaCho(double nhan) {
			var o = t.loai.than.getDimensions().scale((float) (t.loai.co * nhan)).makeBoundingBox(t.boss.position()).deflate(0.05).move(0, 0.06, 0);
			return t.w.noBlockCollision(t.boss, o);
		}

		/** Boss phình hay tóp dần theo lượng nước còn, mỗi tick một chút. */
		private void doiCo() {
			double dich = coBoss(phan(), coDay);
			if (Math.abs(dich - co) < 0.01) return;
			co += Math.clamp(dich - co, -0.02, 0.02);
			Tran.dat(t.boss, Attributes.SCALE, t.loai.co * co);
		}

		private void veSuoi(int i, boolean sapPhun) {
			double r = r();
			if (Math.abs(r - rVe) > 0.25 || cam != sapPhun) {
				rVe = r;
				cam = sapPhun;
				veDia(c, r, sapPhun ? CAM : l.rgb, bao + DOT * nhip + KET - Math.min(i, bao));
			}
			while (cot.size() > vach(phan())) {
				t.boVat(cot.removeLast());
				Ve.am(t.w, c, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 2, 0.6);
			}
			while (cot.size() < vach(phan())) cot.add(t.vatBao(Ve.khoi(t.w, "light_blue_stained_glass", c.add(0, 3 + 0.6 * cot.size(), 0), 0.55), bao + DOT * nhip + KET + 5 - i)); // có người bốc cháy thì vạch mọc lại
			if (i % 4 == 0) {
				Ve.vong(t.w, Ve.bui(sapPhun ? CAM : TRANG, 1.5), c, r);
				Ve.duong(t.w, Ve.bui(sapPhun ? CAM : l.rgb, 1.6), c, c.add(0, 1 + 5 * phan(), 0), 0.6);
			}
			if (i % 6 == 0) Ve.duong(t.w, l.he.hat(), c.add(0, 0.6, 0), t.bung(), 0.9); // boss cũng đang hút suối này
		}

		private void veDia(Vec3 o, double r, int rgb, int song) {
			boDia();
			double canh = r * 1.55;
			for (int n = 0; n < 2; n++) dia.add(t.vatBao(Ve.dai(t.w, o.add(Vec3.directionFromRotation(0, 45 * n).scale(-canh / 2)).add(0, 0.015 * n, 0), 45 * n, canh, canh, rgb), song));
		}

		private void boDia() {
			dia.forEach(t::boVat);
			dia.clear();
		}

		// ---------- Người ----------
		private void nongLen(ServerPlayer p, int i) {
			if (!t.trongTran(p)) return;
			Nong n = nguoi.computeIfAbsent(p.getUUID(), u -> new Nong());
			boolean cu = n.uong;
			nuoc -= n.buoc(trongTam(p) && trung(p.getX() - c.x, p.getZ() - c.z, r()), toc);
			if (n.uong && !cu && n.nhiet > 0) Ve.am(t.w, p.position(), SoundEvents.GENERIC_SPLASH, n.lon ? 1.6 : 0.8, n.lon ? 0.6 : 1.3);
			if (i % 5 == 0 && n.nhiet >= DO_RUC) Ve.hat(t.w, ParticleTypes.FLAME, p.position().add(0, 1, 0), 3, 0.3, 0.01);
			if (n.uong && n.nhiet > 0 && i % 3 == 0) Ve.hat(t.w, ParticleTypes.CLOUD, p.position().add(0, 1.6, 0), n.lon ? 4 : 1, 0.25, 0.02);
			if (n.giuLoi > 0) n.giuLoi--;
			if (!n.bocChay()) return;
			n.giuLoi = 25;
			nuoc = Math.min(suc, nuoc + suc * TRA_LAI);
			Ve.am(t.w, p.position(), SoundEvents.FIRECHARGE_USE, 1.4, 0.7);
			Ve.hat(t.w, ParticleTypes.FLAME, p.position().add(0, 1, 0), 20, 0.4, 0.05);
			Ve.duong(t.w, ParticleTypes.CLOUD, p.position().add(0, 1, 0), c.add(0, 1, 0), 0.7);
			Chu.nhanh(p, "Bốc cháy rồi! Hơi nước trên người bạn chảy ngược về suối", ChatFormatting.RED);
			t.tqVung();
			l.trung(t, p, 0.6);
		}

		private void nhoMat() {
			thay.clear();
			for (ServerPlayer p : t.gan) thay.add(p.getUUID()); // ai vào sân sau lúc này thì chưa kịp nhìn báo, bỏ qua họ
		}

		private void nhac(ServerPlayer p, boolean sapPhun) {
			Nong n = nguoi.get(p.getUUID());
			if (n == null || n.giuLoi > 0) return;
			String dau = "Nóng " + (int) n.nhiet + "%, suối còn " + (int) Math.ceil(phan() * 100) + "%. ";
			if (sapPhun && trung(p.getX() - c.x, p.getZ() - c.z, r())) Chu.nhanh(p, dau + "Suối sắp phun hơi, bước ra ngay!", ChatFormatting.RED);
			else if (n.uong && n.nhiet > 0) Chu.nhanh(p, dau + (n.lon ? "Ngụm lớn, nước rút gấp đôi!" : "Đang uống"), ChatFormatting.AQUA);
			else if (n.nhiet >= 85) Chu.nhanh(p, dau + "Sắp bốc cháy, xuống suối mau!", ChatFormatting.RED);
			else if (n.nhiet >= DO_RUC) Chu.nhanh(p, dau + "Người đỏ rực: uống lúc này rút nước gấp đôi", ChatFormatting.GOLD);
			else Chu.nhanh(p, dau + "Uống cạn suối thì hắn gục", ChatFormatting.YELLOW);
		}

		private void noi(String s, ChatFormatting mau) {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, s, mau);
		}

		// ---------- Đòn ----------
		private void phun() {
			double r = r();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, SoundEvents.LAVA_EXTINGUISH, 2, 0.5);
			Ve.am(t.w, c, l.he.tieng(), 1.6, 0.7);
			for (double x = 0.6; x <= r; x += 1.1) Ve.vong(t.w, ParticleTypes.CLOUD, c.add(0, 0.6, 0), x);
			Ve.duong(t.w, ParticleTypes.CLOUD, c, c.add(0, 6, 0), 0.4);
			danh(c, r, 1);
		}

		private void danh(Vec3 o, double r, double nhan) {
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran()) return; // boss chết vì gai giáp ngay giữa đợt
				if (thay.contains(p.getUUID()) && trongTam(p) && trung(p.getX() - o.x, p.getZ() - o.z, r)) l.trung(t, p, nhan);
			}
		}

		private boolean ngumCuoi(int k) {
			double r = rongTrao(phan(), trao);
			if (k == 0) {
				nhoMat();
				boCot();
				Vec3 b = t.boss.position();
				tamTrao = new Vec3(b.x, c.y, b.z);
				veDia(tamTrao, r, CAM, KET + 2);
				Ve.am(t.w, tamTrao, SoundEvents.BEACON_DEACTIVATE, 3, 0.5);
			}
			if (k < KET) {
				if (k % 4 == 0) {
					Ve.vong(t.w, Ve.bui(CAM, 2), tamTrao.add(0, 0.2, 0), r);
					Ve.vong(t.w, Ve.bui(l.rgb, 1.5), tamTrao.add(0, 0.2, 0), r * k / KET);
					Ve.duong(t.w, l.he.hat(), c.add(0, 0.5, 0), t.bung(), 0.5);
				}
				if (k % 5 == 0) Ve.am(t.w, tamTrao, SoundEvents.NOTE_BLOCK_BIT, 1.6, 0.5 + 1.2 * k / KET);
				if (k % 10 == 1) noi("Hắn nuốt " + (int) Math.ceil(phan() * 100) + "% nước còn lại rồi sẽ trào ra. Lùi khỏi vòng quanh hắn!", ChatFormatting.RED);
				return true;
			}
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tamTrao, l.he.tieng(), 2.4, 0.5);
			Ve.am(t.w, tamTrao, SoundEvents.GENERIC_EXPLODE, 2, 0.6);
			for (double x = 1.5; x <= r; x += 1.6) Ve.vong(t.w, l.he.hat(), tamTrao.add(0, 0.5, 0), x);
			danh(tamTrao, r, 0.6 + 0.6 * phan());
			if (conTran() && phan() <= HUT_HOI) gucKho(50, "Ngụm cuối chẳng còn mấy, " + t.loai.ten + " hụt hơi!");
			else dut();
			return false;
		}

		private void canSuoi(int conLai) {
			nuoc = 0;
			Ve.am(t.w, c, SoundEvents.BEACON_DEACTIVATE, 3, 0.5);
			Ve.hat(t.w, ParticleTypes.POOF, t.bung(), 30, 1, 0.05);
			gucKho(tickGuc(conLai), "Suối cạn khô! " + t.loai.ten + " quắt lại vì khát, xông vào!");
		}

		/** Dọn chiêu rồi cho boss gục, vẫn khô quắt và lớn lại dần trong lúc nằm. */
		private void gucKho(int tick, String loi) {
			double cu = co;
			dut();
			Tran.dat(t.boss, Attributes.SCALE, t.loai.co * cu);
			t.nenRieng(k -> {
				if (!t.dangAn()) Tran.dat(t.boss, Attributes.SCALE, t.loai.co * coHoi(cu, k));
				return k < HOI_CO;
			});
			if (!t.pha(tick, loi, null)) t.choang(tick, loi); // công tắc cách phá chưa bật thì vẫn choáng
		}

		private void boCot() {
			for (List<Entity> ds : List.of(cot, da)) {
				ds.forEach(t::boVat);
				ds.clear();
			}
		}

		@Override
		public void dut() {
			het = true;
			boDia();
			boCot();
			nguoi.clear();
			co = 1;
			if (t.boss != null && !t.dangAn()) Tran.dat(t.boss, Attributes.SCALE, t.loai.co);
		}
	}
}
