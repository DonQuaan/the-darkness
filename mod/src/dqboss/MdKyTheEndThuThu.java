package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chữ ký của Thủ Thư Vô Âm. Báo: cuốn sách mở trên đầu nó, nó chép việc cả đội làm nhiều nhất. Căng: mỗi chương nó trả lại đúng thói quen của chương trước,
 * mỗi thói quen một hình và một cách né riêng, trong khi vẫn đang chép chương này. Lật kèo: lúc nó trả đòn mà đội đang làm việc khác thì trang không khớp:
 * đòn nhẹ đi một nửa và nó mất máu; mọi trang đều không khớp thì nó lật tìm trong hoang mang, đứng choáng.
 */
final class MdKyTheEndThuThu implements MoDun {
	static final int CHEM = 0, BAN = 1, DO = 2, CHAY = 3, AN = 4, SO = 5;
	private static final String[] TEN = {"CHÉM", "BẮN", "ĐỠ KHIÊN", "CHẠY", "ĂN UỐNG"};
	private static final String[] NE = {"lùi khỏi vòng đỏ", "bước ngang khỏi vệt mực", "vòng ra sau lưng nó", "đừng đứng lên dấu chân cũ", "áp sát chân nó"};
	private static final String[] MON = {"iron_sword", "bow", "shield", "leather_boots", "bread"};
	/** Vệt mực bám theo người rồi đứng yên khi còn bấy nhiêu tick. */
	static final int KHOA = 22;
	static final int KET = 20;
	/** Vệt mực dài bấy nhiêu; sách đập xa bấy nhiêu trước mặt; mực đổ xa bấy nhiêu quanh boss. */
	static final double DAI = 20, TAM_DO = 10, NGOAI = 18;
	/** Mỗi người để lại nhiều nhất bấy nhiêu dấu chân một chương, cả đội nhiều nhất BUOC_DOI. */
	private static final int BUOC_NGUOI = 5;
	static final int BUOC_DOI = 12;
	private static final double CACH_BUOC = 2.2;
	private static final int QUEN_SAN = 60, CHOANG = 40;
	private static final int DO_TUOI = 0xE53935, XANH = 0xB2FF9E, MUC = 0x1A237E;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Sach(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	static int tong(int bao, int chuong, int nhip) {
		return bao + chuong * nhip + KET;
	}

	/** Cộng thói quen cả đội: mỗi người một phiếu chia theo việc mình làm, nên một người bấm nhanh không quyết thay cả đội. */
	static double[] gop(Collection<double[]> nguoi) {
		double[] ra = new double[SO];
		for (double[] x : nguoi) {
			double tong = 0;
			for (double v : x) tong += v;
			if (tong < 0.5) continue;
			for (int k = 0; k < SO; k++) ra[k] += x[k] / tong;
		}
		return ra;
	}

	/** Thói quen nhiều nhất, -1 là trang trắng. Ngang nhau thì sách giữ lại thói quen cũ: muốn đổi phải đổi hẳn. */
	static int nhieuNhat(double[] diem, int cu) {
		int ra = -1;
		double max = 1e-6;
		for (int k = 0; k < SO; k++) if (diem[k] > max + 1e-9 || k == cu && diem[k] > 1e-6 && diem[k] >= max - 1e-9) {
			max = diem[k];
			ra = k;
		}
		return ra;
	}

	/** Trang sắp trả không khớp với việc đội đang làm. Trang trắng thì không tính là đổi. */
	static boolean khongKhop(int tra, int dangChep) {
		return dangChep >= 0 && dangChep != tra;
	}

	static boolean trungChem(double dx, double dz, double gan) {
		return Math.hypot(dx, dz) <= gan - 0.2;
	}

	/** (dx, dz) tính từ gốc vệt; (hx, hz) là hướng vệt, dài 1. */
	static boolean trungBan(double dx, double dz, double hx, double hz, double rong) {
		double doc = dx * hx + dz * hz;
		return doc > 0 && doc < DAI && Math.abs(dx * hz - dz * hx) < rong + 0.1;
	}

	/** goc: nửa góc của quạt trước mặt, tính bằng độ. */
	static boolean trungDo(double dx, double dz, double hx, double hz, double goc) {
		double xa = Math.hypot(dx, dz);
		return xa > 0.3 && xa <= TAM_DO && (dx * hx + dz * hz) / xa > Math.cos(Math.toRadians(goc - 4));
	}

	static boolean trungChay(double x, double z, List<double[]> buoc, double r) {
		for (double[] b : buoc) if (Math.hypot(x - b[0], z - b[1]) <= r - 0.1) return true;
		return false;
	}

	static boolean trungAn(double dx, double dz, double sat) {
		double xa = Math.hypot(dx, dz);
		return xa > sat + 0.4 && xa <= NGOAI;
	}

	/** Chọn dấu chân cho cả đội, lần lượt mỗi người một dấu để đội đông thì ai cũng có phần, nhiều nhất toiDa. */
	static List<double[]> chonBuoc(List<List<double[]>> doi, int toiDa) {
		List<double[]> ra = new ArrayList<>();
		for (int n = 0; n < BUOC_NGUOI; n++) for (List<double[]> x : doi) if (n < x.size() && ra.size() < toiDa) ra.add(x.get(n));
		return ra;
	}

	// ---------- Diễn ----------
	/** Điều sách ghi về một người. */
	private static final class So {
		final double[] diem = new double[SO];
		final List<double[]> buoc = new ArrayList<>();
		final int tu;
		boolean dangBan, dangVung;
		int vungTu;
		Vec3 cho;

		So(int tu, Vec3 cho) {
			this.tu = tu;
			this.cho = cho;
		}
	}

	private static final class Sach implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, chuong, nhip, song;
		private final double gan, rong, goc, dau, sat, mauBoss;
		private final Map<UUID, So> so = new HashMap<>();
		private final List<Entity> hinh = new ArrayList<>();
		private final List<Vec3> vet = new ArrayList<>();
		private final List<double[]> buoc = new ArrayList<>();
		private @Nullable Entity sach, iconTra, iconChep;
		private Vec3 c = Vec3.ZERO, huong = new Vec3(0, 0, 1);
		private int nay, nhuong, tra = -1, chep = -1, soDoi, choang = -1;
		private boolean don;

		Sach(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			chuong = l.p.nguyen("chuong");
			nhip = l.p.nguyen("nhip");
			gan = l.p.so("gan");
			rong = l.p.so("rong");
			goc = l.p.so("goc");
			dau = l.p.so("dau");
			sat = l.p.so("sat");
			mauBoss = l.p.so("mau_boss");
			song = tong(bao, chuong, nhip) + 40;
		}

		@Override
		public boolean tick(int i) {
			if (don && choang < 0 || t.xong || t.boss == null) return false;
			nay = i;
			if (choang >= 0) { // công tắc cách phá đang tắt: boss vẫn đứng ngẩn lật sách một lúc
				if (i % 8 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.BOOK_PAGE_TURN, 2, 0.6 + t.rnd.nextDouble() * 0.8);
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.ENCHANT, t.dinh(), 12, 0.6, 0.4);
				return i < choang + CHOANG;
			}
			if (i == 0) {
				if (t.muc != null) huong = Mau.huong(t.boss.position(), t.muc.position());
				sach = hinhMon("writable_book", cho(0), 2.2);
				MdKyTheEndLongMau.nhac(t, "Nó đang chép lại lối đánh của bạn. Đừng làm mãi một kiểu!", ChatFormatting.GOLD);
				Ve.am(t.w, t.boss.position(), SoundEvents.BOOK_PAGE_TURN, 3, 0.5);
			}
			for (ServerPlayer p : t.gan) ghi(so.computeIfAbsent(p.getUUID(), u -> new So(i, p.position())), p, i);
			if (i % 5 == 0) xemTrang();
			doiSach();
			if (i < bao) {
				if (i % 8 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.INK_SAC_USE, 1.6, 0.6 + 0.8 * i / bao);
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.4), t.boss.position(), 2 + 4.0 * i / bao);
				return true;
			}
			int k = i - bao;
			if (k >= chuong * nhip) return ket(i, k - chuong * nhip);
			int u = k % nhip, con = nhip - u;
			if (u == 0) moTrang();
			veTrang(u, con);
			if (con > 1 || dongTrang()) return true;
			xoaHet();
			return false;
		}

		// ---------- Chép ----------
		private void ghi(So s, ServerPlayer p, int i) {
			ItemStack tay = p.getUseItem();
			boolean dung = p.isUsingItem(), nem = tay.getItem() instanceof ProjectileWeaponItem || tay.getItem() instanceof TridentItem;
			if (s.dangBan && !dung) s.diem[BAN] += 2;
			s.dangBan = dung && nem && (s.dangBan || p.getTicksUsingItem() >= 5);
			boolean vung = p.isSwinging();
			if (vung && (!s.dangVung || i - s.vungTu >= 10)) { // bấm liên tục cũng chỉ tính một nhát mỗi nửa giây
				s.diem[CHEM]++;
				s.vungTu = i;
			}
			s.dangVung = vung;
			if (p.isBlocking()) s.diem[DO] += 0.1;
			else if (dung && tay.has(DataComponents.CONSUMABLE)) s.diem[AN] += 0.125;
			Vec3 a = p.position();
			double di = a.subtract(s.cho).horizontal().length();
			s.cho = a;
			if (p.isSprinting() && di < 1.5) s.diem[CHAY] += di / 5; // bước quá dài là vừa bị dịch chuyển
			if (i % 5 != 0 || s.buoc.size() >= BUOC_NGUOI) return;
			for (double[] b : s.buoc) if (Math.hypot(a.x - b[0], a.z - b[1]) < CACH_BUOC) return;
			s.buoc.add(new double[] {a.x, a.z, a.y});
		}

		private int dangChep() {
			List<double[]> ds = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (so.get(p.getUUID()) instanceof So s) ds.add(s.diem);
			return nhieuNhat(gop(ds), tra);
		}

		/** Hình nhỏ bên sách là việc nó đang chép, hình to là việc nó sắp trả: nhìn từ xa cũng biết phải đổi hay chưa. */
		private void xemTrang() {
			int moi = dangChep();
			if (moi != chep) {
				chep = moi;
				if (iconChep != null) t.boVat(iconChep);
				iconChep = moi < 0 ? null : hinhMon(MON[moi], cho(1.7), 0.9);
				Ve.am(t.w, t.boss.position(), SoundEvents.BOOK_PAGE_TURN, 1.4, 1.4);
			}
			if (tra < 0 || nay % 10 != 0 || nay < nhuong) return;
			boolean doi = khongKhop(tra, chep);
			MdKyTheEndLongMau.nhac(t, "Sắp trả " + TEN[tra] + ": " + NE[tra] + ". Đang chép: " + (chep < 0 ? "chưa có gì" : TEN[chep]), doi ? ChatFormatting.GREEN : ChatFormatting.RED);
		}

		/** Món treo trên đầu boss, luôn quay mặt về người đang nhìn: đứng phía nào cũng đọc được, không bị nhìn trúng cạnh mỏng. */
		private Entity hinhMon(String id, Vec3 v, double co) {
			return t.vatBao(Ve.tao(t.w, EntityTypes.ITEM_DISPLAY, "{item:{id:\"minecraft:" + id + "\",count:1},billboard:\"vertical\",transformation:{left_rotation:[0f,0f,0f,1f],"
				+ "right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:" + Ve.so(co, co, co) + "},brightness:{sky:15,block:15},view_range:2f,teleport_duration:2,Tags:[\""
				+ DqBoss.VAT + "\"]}", v, 0), song);
		}

		private Vec3 cho(double lech) {
			Vec3 ngang = Mau.xoayNgang(huong, 90).scale(lech);
			return t.dinh().add(ngang.x, 1.4, ngang.z);
		}

		private void doiSach() {
			dat(sach, cho(0));
			dat(iconTra, cho(-1.9));
			dat(iconChep, cho(1.7));
		}

		private static void dat(@Nullable Entity e, Vec3 v) {
			if (e != null) e.setPos(v.x, v.y, v.z);
		}

		// ---------- Trả ----------
		/** Đóng trang vừa chép, dựng hình của đòn sắp trả. */
		private void moTrang() {
			int moi = dangChep();
			tra = moi >= 0 ? moi : t.rnd.nextInt(SO); // trang trắng thì nó tự viết bừa một điều
			buoc.clear();
			List<List<double[]>> doi = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (so.get(p.getUUID()) instanceof So s) {
				if (s.buoc.isEmpty()) s.buoc.add(new double[] {p.getX(), p.getZ(), p.getY()});
				doi.add(s.buoc);
			}
			buoc.addAll(chonBuoc(doi, BUOC_DOI));
			if (tra == CHAY) for (double[] b : buoc) b[2] = Mau.nen(t, new Vec3(b[0], b[2], b[1])).y; // chép lúc đang nhảy thì vòng vẫn nằm sát đất
			for (So s : so.values()) {
				java.util.Arrays.fill(s.diem, 0);
				s.buoc.clear();
			}
			c = Mau.nen(t, t.boss.position());
			if (t.muc != null) huong = Mau.huong(c, t.muc.position());
			if (iconTra != null) t.boVat(iconTra);
			iconTra = hinhMon(MON[tra], cho(-1.9), 1.7);
			int lau = nhip + 4;
			switch (tra) {
				case CHEM -> hinh.addAll(MdKyTheEndLongMau.vong(t, c, gan, DO_TUOI, lau));
				case DO -> {
					for (int n = -2; n <= 2; n++) hinh.add(t.vatBao(Ve.dai(t.w, c, Ve.yaw(Mau.xoayNgang(huong, n * goc / 2)), TAM_DO, 1.4, DO_TUOI), lau));
				}
				case CHAY -> {
					for (double[] b : buoc) hinh.addAll(MdKyTheEndLongMau.vong(t, new Vec3(b[0], b[2], b[1]), dau, DO_TUOI, lau));
				}
				case AN -> hinh.addAll(MdKyTheEndLongMau.vong(t, c, sat, XANH, lau));
				default -> {}
			}
			Ve.am(t.w, c, SoundEvents.BOOK_PAGE_TURN, 3, 0.8);
			t.vungTay();
		}

		private void veTrang(int u, int con) {
			if (u % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + 1.0 * u / nhip);
			if (tra == DO) t.nhinVe(c.add(huong));
			if (tra == BAN) nhamVet(con);
			if (u % 4 != 0) return;
			switch (tra) {
				case CHEM -> Ve.vong(t.w, Ve.bui(DO_TUOI, 1.6), c, gan);
				case CHAY -> {
					for (double[] b : buoc) Ve.hat(t.w, ParticleTypes.SQUID_INK, new Vec3(b[0], b[2] + 0.2, b[1]), 2, 0.3, 0);
				}
				case AN -> {
					Ve.vong(t.w, Ve.bui(XANH, 1.8), c, sat);
					Ve.vong(t.w, Ve.bui(MUC, 1.8), c, NGOAI - (NGOAI - sat) * u / nhip); // mực dâng dần vào mép vòng yên
				}
				case DO -> {
					for (int d = -1; d <= 1; d += 2) Ve.duong(t.w, Ve.bui(DO_TUOI, 1.5), c.add(0, 0.6, 0), c.add(Mau.xoayNgang(huong, d * goc).scale(TAM_DO)).add(0, 0.6, 0), 0.8);
				}
				default -> {}
			}
		}

		private void nhamVet(int con) {
			if (con > KHOA) {
				if (con % 4 == 0) for (ServerPlayer p : t.gan) Ve.duong(t.w, Ve.bui(MUC, 1.2), t.bung(), p.position().add(0, 1, 0), 1);
				return;
			}
			if (con < KHOA) return;
			vet.clear();
			for (ServerPlayer p : t.gan) if (vet.size() < 8 && t.trongTran(p)) vet.add(Mau.huong(c, p.position()));
			for (Vec3 h : vet) hinh.add(t.vatBao(Ve.dai(t.w, c, Ve.yaw(h), DAI, rong * 2, DO_TUOI), KHOA + 3));
			nhuong = nay + 14; // để câu gấp này không bị câu nhắc đều đè mất
			MdKyTheEndLongMau.nhac(t, "Vệt mực đã khoá, bước ngang!", ChatFormatting.RED);
			Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BELL, 2, 1.6);
		}

		private boolean trung(ServerPlayer p) {
			double dx = p.getX() - c.x, dz = p.getZ() - c.z, dy = p.getY() - c.y;
			if (dy < -5 || dy > 6) return false; // đứng hẳn ở tầng khác
			return switch (tra) {
				case CHEM -> trungChem(dx, dz, gan);
				case BAN -> vet.stream().anyMatch(h -> trungBan(dx, dz, h.x, h.z, rong));
				case DO -> trungDo(dx, dz, huong.x, huong.z, goc);
				case CHAY -> trungChay(p.getX(), p.getZ(), buoc, dau);
				default -> trungAn(dx, dz, sat);
			};
		}

		/** Đánh đòn của trang đang trả. Trả false nếu trận vừa hết giữa chừng. */
		private boolean dongTrang() {
			int dang = dangChep();
			boolean lech = khongKhop(tra, dang);
			nhuong = nay + 12;
			t.vungTay();
			t.tqVung();
			no();
			MdKyTheEndLongMau.go(t, hinh);
			if (lech) {
				soDoi++;
				MdKyTheEndLongMau.matMau(t, mauBoss, null);
				MdKyTheEndLongMau.nhac(t, "Trang không khớp! Bạn đã đổi lối đánh. " + soDoi + "/" + chuong, ChatFormatting.GREEN);
				Ve.hat(t.w, ParticleTypes.ENCHANT, t.dinh().add(0, 1.4, 0), 40, 0.8, 0.6);
				Ve.am(t.w, c, SoundEvents.SHIELD_BREAK, 1.6, 1.3);
			} else MdKyTheEndLongMau.nhac(t, dang < 0 ? "Bạn chưa làm gì nên nó vẫn trả đủ. Đánh kiểu khác đi!" : "Nó thuộc lòng rồi. Đổi kiểu khác đi!", ChatFormatting.RED);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				So s = so.get(p.getUUID());
				if (!t.trongTran(p) || s == null || s.tu > 0 && nay - s.tu < QUEN_SAN || !trung(p)) continue; // vừa vào sân thì chưa kịp thấy báo
				Ve.hat(t.w, ParticleTypes.SQUID_INK, p.position().add(0, 1, 0), 14, 0.4, 0.05);
				l.trung(t, p, lech ? 0.5 : 1);
				if (don || t.xong || t.boss == null) return false; // gai giáp có thể hạ boss hoặc đổi giai đoạn, cắt chính chiêu này
			}
			vet.clear();
			return true;
		}

		private void no() {
			switch (tra) {
				case CHEM -> {
					Ve.am(t.w, c, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5);
					for (double r = 2; r <= gan; r += 1.5) Ve.vong(t.w, ParticleTypes.SWEEP_ATTACK, c.add(0, 0.8, 0), r);
				}
				case BAN -> {
					Ve.am(t.w, c, SoundEvents.ARROW_SHOOT, 2, 0.6);
					for (Vec3 h : vet) Ve.duong(t.w, ParticleTypes.SQUID_INK, c.add(0, 1, 0), c.add(h.scale(DAI)).add(0, 1, 0), 0.7);
				}
				case DO -> {
					Ve.am(t.w, c, SoundEvents.SHIELD_BLOCK, 2.5, 0.5);
					for (int n = -3; n <= 3; n++) Ve.duong(t.w, l.he.hat(), c.add(0, 0.8, 0), c.add(Mau.xoayNgang(huong, n * goc / 3).scale(TAM_DO)).add(0, 0.8, 0), 0.9);
				}
				case CHAY -> {
					Ve.am(t.w, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.8);
					for (double[] b : buoc) Ve.hat(t.w, l.he.hat(), new Vec3(b[0], b[2] + 0.5, b[1]), 14, dau * 0.4, 0.05);
				}
				default -> {
					Ve.am(t.w, c, SoundEvents.PLAYER_BURP, 2.5, 0.5);
					for (double r = sat + 1.5; r <= NGOAI; r += 2.5) Ve.vong(t.w, ParticleTypes.SQUID_INK, c, r);
				}
			}
			Ve.am(t.w, c, l.he.tieng(), 1.2, 0.8);
		}

		// ---------- Kết ----------
		/** Mọi trang đều không khớp thì nó lật tìm rồi đứng choáng; còn một trang khớp thì nó gấp sách bỏ đi. */
		private boolean ket(int i, int k) {
			tra = -1;
			if (k == 0) Ve.am(t.w, t.boss.position(), SoundEvents.BOOK_PAGE_TURN, 3, soDoi >= chuong ? 1.6 : 0.5);
			if (k < KET && soDoi >= chuong) {
				if (k % 3 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.BOOK_PAGE_TURN, 2, 0.8 + 0.05 * k);
				return true;
			}
			xoaHet();
			if (soDoi < chuong) return false;
			String loi = "Không trang nào khớp! Nó lật tìm trong hoang mang, đánh đi!";
			if (t.pha(60, loi, null)) return false;
			MdKyTheEndLongMau.nhac(t, loi, ChatFormatting.YELLOW);
			choang = i;
			return true;
		}

		private void xoaHet() {
			don = true;
			MdKyTheEndLongMau.go(t, hinh);
			for (Entity e : new Entity[] {sach, iconTra, iconChep}) if (e != null) t.boVat(e);
			sach = iconTra = iconChep = null;
		}

		@Override
		public void dut() {
			xoaHet();
			choang = -1;
		}
	}
}
