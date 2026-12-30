package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chữ ký của Long Mẫu Vỏ Rỗng. Báo: bốn đảo neo bằng xích hiện quanh người bị nhắm, mỗi đảo một lợi thế. Căng: rồng giật hai neo đối diện cùng lúc, hai đợt;
 * chém đứt mắt xích đỏ thì giữ được đảo ấy, đảo kia luôn sập, nên phải chọn. Lật kèo: rồng kéo cả trời xuống, chỉ đứng trên đảo đã giữ mới yên; vách chắn gió,
 * cột nhảy hất người lên tầm rồng, suối hồi máu, nỏ bắn thẳng vào họng nó. Giữ được đảo ở cả hai đợt thì rồng bị chính sợi xích quật xuống đảo.
 */
final class MdKyTheEndLongMau implements MoDun {
	static final int VACH = 0, NHAY = 1, SUOI = 2, NO = 3;
	private static final String[] TEN = {"vách đá", "cột nhảy", "dòng suối", "cây nỏ"};
	private static final String[] LOI_THE = {"nấp sau vách, gió không thổi được bạn", "giẫm lên khối nhờn để bật lên tầm rồng", "đứng đây thì được hồi máu", "bấm vào nỏ để bắn rồng"};
	private static final int[] MAU = {0xB0BEC5, 0x9CCC65, 0x4DD0E1, 0xFFCA28};
	/** Đảo sập và trời sập đều nhắc gấp khi còn bấy nhiêu tick. */
	static final int GIUC = 24;
	/** Họng rồng mở trong bấy nhiêu tick cuối trước khi trời sập: nỏ bắn lúc này thì đau gấp đôi. */
	static final int HONG_MO = 16;
	static final int NAP = 30;
	/** Gió: mỗi GIO_CACH tick đẩy một nhịp, chỉ người đang chạm đất; GIO_CHO tick đầu còn lặng để kịp chạy. */
	static final int GIO_CACH = 4, GIO_CHO = 16;
	static final double GIO = 0.1;
	/** Phần vận tốc còn lại sau một tick đi trên đất: cộng gió vào đúng chừng này thì bước chân của người chơi không bị ăn mất. */
	static final double MA_SAT = 0.546;
	static final double BAT = 0.95, TREO = 4.5;
	static final int KET = 20;
	/** Vừa bật khỏi cột nhảy thì bấy nhiêu tick gió không đẩy: máy chủ chưa kịp biết người ấy đã rời đất, gió tới là mất cú nhảy. */
	private static final int VUA_BAT = 10;
	private static final double BIEU_TUONG = 1.4;
	private static final int QUEN_SAN = 60, NGA = 40, XICH = 3;
	private static final int DO = 0xE53935, HO = 0x101010, TRO = 0xFFFFFF;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Neo(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	static int tong(int bao, int nhip, int sap) {
		return bao + 2 * nhip + sap + KET;
	}

	/** Đứng trong vòng của đảo đang rơi. Lệch 0,2 khối về phía người chơi. */
	static boolean rot(double dx, double dz, double r) {
		return Math.hypot(dx, dz) <= r - 0.2;
	}

	/** Đảo còn neo mà người ở (x, z) đang đứng, -1 là không có. Lệch 0,3 khối về phía người chơi. */
	static int dao(double x, double z, double[][] cho, boolean[] con, double r) {
		for (int i = 0; i < cho.length; i++) if (con[i] && Math.hypot(x - cho[i][0], z - cho[i][1]) <= r + 0.3) return i;
		return -1;
	}

	/**
	 * Hết một đợt giật hai đảo: còn đảo nào. giu: 0 hoặc 1 là đảo được cứu, -1 là không ai cứu kịp. cuu: ngoài hai đảo này không còn đảo nào,
	 * nên nếu không ai cứu thì một đảo vẫn mắc lại làm chỗ đứng (đảo trơ, không còn lợi thế).
	 */
	static boolean[] ketDot(boolean coA, boolean coB, int giu, boolean cuu) {
		boolean a = coA && (giu == 0 || giu < 0 && cuu);
		return new boolean[] {a, coB && (giu == 1 || giu < 0 && cuu && !a)};
	}

	/** Sức một nhát khi đánh đông: đội đông vẫn phải dồn vào một đảo. */
	static double suc(int nguoi) {
		return 1 / (1 + 0.5 * Math.max(0, nguoi - 1));
	}

	static int heSoNo(int con) {
		return con <= HONG_MO ? 2 : 1;
	}

	/** Khối bị gió đẩy đi mỗi tick (tính trung bình) khi đứng yên trên đất. */
	static double troi() {
		return GIO / (1 - MA_SAT) / GIO_CACH;
	}

	/** Độ cao cột nhảy hất tới, theo trọng lực của người chơi. */
	static double caoBat(double v) {
		double y = 0;
		for (; v > 0; v = (v - 0.08) * 0.98) y += v;
		return y;
	}

	// ---------- Phần chung của hai chiêu ký tên vùng Hư Vô ----------
	/** Máu boss còn sau khi mất phan phần máu tối đa. Không xuống quá san: ngưỡng của giai đoạn đang đánh (dưới đó thì nhát kế trả máu về ngưỡng), giai đoạn cuối là 1. */
	static float mauCon(float cu, float toiDa, double phan, double san) {
		return Math.min(cu, (float) Math.max(Math.max(1, san), cu - toiDa * phan));
	}

	/** Boss mất một phần máu tối đa, không bao giờ chết vì việc này; người làm được đã có trong sổ công thì được ghi thêm. */
	static void matMau(Tran t, double phan, @Nullable ServerPlayer ai) {
		if (t.xong || t.boss == null || !t.boss.isAlive()) return;
		float toiDa = t.boss.getMaxHealth(), cu = t.boss.getHealth(), moi = mauCon(cu, toiDa, phan, t.gd < t.loai.soGd ? toiDa * t.loai.nguong(t.gd) : 1);
		t.boss.setHealth(moi);
		if (ai != null) t.gop.computeIfPresent(ai.getUUID(), (u, st) -> st + cu - moi);
		Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 24, 0.8, 0.3);
	}

	static void nhac(Tran t, String loi, ChatFormatting mau) {
		for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, mau);
	}

	/** Vòng màu nằm sát đất (hai ô vuông lệch nhau 45 độ), trả vật về để tự gỡ. */
	static List<Entity> vong(Tran t, Vec3 c, double r, int rgb, int song) {
		List<Entity> ra = new ArrayList<>();
		for (int n = 0; n < 2; n++) ra.add(t.vatBao(Ve.dai(t.w, c.add(0, 0.015 * n, 0).subtract(Vec3.directionFromRotation(0, 45 * n).scale(r * 1.55 / 2)), 45 * n, r * 1.55, r * 1.55, rgb), song));
		return ra;
	}

	static void go(Tran t, List<Entity> ds) {
		ds.forEach(t::boVat);
		ds.clear();
	}

	// ---------- Diễn ----------
	private static final class Dao {
		final int loai;
		final Vec3 c, bieuTuong;
		final List<Entity> san = new ArrayList<>(), xich = new ArrayList<>(), hinh = new ArrayList<>();
		/** mat: khung nhận đòn; moc: khối đỏ cho thấy chỗ phải chém. */
		@Nullable Entity mat, moc;
		boolean con = true, giu, tro;
		double ben;
		@Nullable ServerPlayer cuu, ban;
		int nap;

		Dao(int loai, Vec3 c, Vec3 ngoai) {
			this.loai = loai;
			this.c = c;
			bieuTuong = c.add(ngoai.scale(BIEU_TUONG));
		}
	}

	private static final class Neo implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip, sap, song;
		private final double xa, r, mau, mauBoss;
		/** Theo vòng tròn; null là chỗ ấy không có sàn. Hai đảo đối diện (0 và 2, 1 và 3) bị giật cùng đợt. */
		private final @Nullable Dao[] dao = new Dao[4];
		private final Map<UUID, Integer> gap = new HashMap<>();
		private final Map<UUID, Integer> bat = new HashMap<>();
		private Vec3 tam = Vec3.ZERO;
		private double suc = 1;
		private int nay, soGiu, cuu = -1, nga = -1;
		private boolean don;

		Neo(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			nhip = l.p.nguyen("nhip");
			sap = l.p.nguyen("sap");
			xa = l.p.so("xa");
			r = l.p.so("ban_kinh");
			mau = l.p.so("mau");
			mauBoss = l.p.so("mau_boss");
			song = tong(bao, nhip, sap) + 40;
		}

		@Override
		public boolean tick(int i) {
			if (don && nga < 0 || t.xong || t.boss == null) return false;
			nay = i;
			if (nga >= 0) return namPhoi(i);
			if (i == 0 && !chonCho()) return false;
			for (ServerPlayer p : t.gan) gap.putIfAbsent(p.getUUID(), i);
			if (i < 8 && i % 2 == 0) hien(dao[i / 2]);
			int k = i - bao;
			if (i % 4 == 0) for (Dao o : dao) if (o != null && o.con && !o.san.isEmpty()) Ve.vong(t.w, Ve.bui(o.mat != null ? DO : o.tro ? TRO : MAU[o.loai], 1.5), o.c, r);
			if (k < 0) {
				t.luot(tam.add(0, TREO + 2.5, 0), 0.5);
				if (i % 10 == 0) Ve.vo(t.w, tam, Blocks.IRON_CHAIN, 2, 0.5 + 0.5 * i / bao);
				return true;
			}
			if (k < 2 * nhip) giat(k / nhip, k % nhip);
			else if (k < 2 * nhip + sap) troiSap(k - 2 * nhip);
			if (don || t.xong || t.boss == null) { // gai giáp hạ boss hoặc đổi giai đoạn ngay trong đòn vừa rồi
				xoaHet();
				return false;
			}
			if (k < 2 * nhip + sap) loiThe(i, 2 * nhip + sap - k);
			return k < 2 * nhip + sap || ket(i, k - 2 * nhip - sap);
		}

		/** Bốn đảo quanh người bị nhắm; đất ở đó xấu thì lấy tâm sân. Không có chỗ nào đứng được thì bỏ chiêu. */
		private boolean chonCho() {
			int[] loai = {VACH, NHAY, SUOI, NO};
			for (int n = 3; n > 0; n--) {
				int m = t.rnd.nextInt(n + 1), x = loai[n];
				loai[n] = loai[m];
				loai[m] = x;
			}
			int nhat = 0;
			List<Vec3> thuTam = t.muc == null ? List.of(t.nha) : List.of(t.muc.position(), t.nha);
			for (Vec3 v : thuTam) for (int g = 0; g < 6 && nhat < 4; g++) {
				Vec3 c = Mau.nen(t, v);
				Dao[] thu = new Dao[4];
				int co = 0;
				for (int n = 0; n < 4; n++) {
					Vec3 h = Mau.xoayNgang(new Vec3(0, 0, 1), 90 * n + 15 * g);
					Vec3 o = Mau.nen(t, c.add(h.scale(xa)));
					if (Math.abs(o.y - c.y) > 3 || !Ve.dungDuoc(t.w, o)) continue;
					thu[n] = new Dao(loai[n], o, h);
					co++;
				}
				if (co <= nhat) continue;
				nhat = co;
				tam = c;
				System.arraycopy(thu, 0, dao, 0, 4);
			}
			if (nhat == 0) return false;
			suc = suc(t.gan.size());
			nhac(t, "Bốn đảo, bốn sợi neo. Nhìn kỹ rồi chọn đảo muốn giữ!", ChatFormatting.GOLD);
			Ve.am(t.w, tam, SoundEvents.ENDER_DRAGON_GROWL, 3, 0.6);
			return true;
		}

		private void hien(@Nullable Dao o) {
			if (o == null) return;
			o.san.addAll(vong(t, o.c, r, MAU[o.loai], song));
			for (int y = 0; y < XICH; y++) o.xich.add(t.vatBao(Ve.khoi(t.w, "iron_chain", o.c.add(0, 1.2 * y, 0), 1.2), song));
			Vec3 b = o.bieuTuong;
			switch (o.loai) {
				case VACH -> {
					o.hinh.add(t.vatBao(Ve.khoi(t.w, "end_stone_bricks", b, 1.1), song));
					o.hinh.add(t.vatBao(Ve.khoi(t.w, "end_stone_bricks", b.add(0, 1.1, 0), 1.1), song));
				}
				case NHAY -> o.hinh.add(t.vatBao(Ve.khoi(t.w, "slime_block", b.add(0, -0.85, 0), 1.2), song));
				case SUOI -> o.hinh.add(t.vatBao(Ve.khoi(t.w, "sea_lantern", b, 0.8), song));
				default -> {
					o.hinh.add(t.vatBao(Ve.mon(t.w, "crossbow", b.add(0, 1.1, 0), Ve.yaw(tam.subtract(b)), 1.8), song));
					o.hinh.add(VatCham.dat(t, b, 1.3, 1.9, song, (p, luc, bam) -> {
						if (o.giu) o.ban = p;
						else Chu.nhanh(p, "Giữ được đảo này đã, nỏ mới bắn được.", ChatFormatting.GRAY);
					}));
				}
			}
			Ve.hat(t.w, ParticleTypes.REVERSE_PORTAL, o.c.add(0, 0.5, 0), 20, 0.8, 0.05);
		}

		// ---------- Căng: giật neo ----------
		private void giat(int dot, int u) {
			Dao a = dao[dot], b = dao[dot + 2];
			if (u == 0) {
				cuu = -1;
				for (Dao o : new Dao[] {a, b}) if (o != null) moXich(o);
				if (a != null && b != null) nhac(t, "Rồng giật đảo " + TEN[a.loai] + " và đảo " + TEN[b.loai] + "! Chỉ cứu được một, chém mắt xích đỏ!", ChatFormatting.RED);
				else if (a != null || b != null) nhac(t, "Rồng giật đảo " + TEN[(a != null ? a : b).loai] + "! Chém mắt xích đỏ!", ChatFormatting.RED);
				Ve.am(t.w, tam, SoundEvents.ENDER_DRAGON_FLAP, 3, 0.5);
			}
			for (int n = 0; n < 2 && cuu < 0; n++) {
				Dao o = n == 0 ? a : b;
				if (o != null && o.cuu != null) cat(o, n, n == 0 ? b : a);
			}
			t.luot(tam.add(0, TREO + 1.5 + Math.sin(u * 0.5) * 0.8, 0), 0.5); // giật lên giật xuống theo nhịp xích
			if (u % 4 == 0) for (Dao o : new Dao[] {a, b}) if (o != null && o.con && !o.giu) Ve.duong(t.w, Ve.bui(DO, 1.3), o.c.add(0, 1.2 * XICH, 0), t.bung(), 1);
			if (u % 8 == 0) Ve.vo(t.w, tam, Blocks.IRON_CHAIN, 2.5, 0.6 + 0.8 * u / nhip);
			if (nhip - u == GIUC) for (Dao o : new Dao[] {a, b}) if (o != null && !o.giu) for (ServerPlayer p : t.trong(o.c, r + 0.3)) Chu.nhanh(p, cuu < 0 ? "Đảo này sắp sập, chém nốt hoặc nhảy khỏi vòng đỏ!" : "Đảo này sắp sập, nhảy khỏi vòng đỏ!", ChatFormatting.RED);
			if (u < nhip - 1) return;
			boolean cuuCanh = true;
			for (int n = 0; n < 4; n++) if (n != dot && n != dot + 2 && dao[n] != null && dao[n].con) cuuCanh = false;
			boolean[] con = ketDot(a != null, b != null, cuu, cuuCanh);
			for (int n = 0; n < 2; n++) {
				Dao o = n == 0 ? a : b;
				if (o == null || o.giu) continue;
				if (con[n]) deTro(o);
				else if (!roi(o)) return;
			}
		}

		private void moXich(Dao o) {
			o.ben = mau;
			go(t, o.san);
			o.san.addAll(vong(t, o.c, r, DO, song));
			o.moc = t.vatBao(Ve.khoi(t.w, "red_stained_glass", o.c.add(0, 0.9, 0), 0.8), song);
			o.mat = VatCham.dat(t, o.c, 1.3, 2.6, nhip + 4, (p, luc, bam) -> {
				if (don || o.giu || !o.con || o.cuu != null) return;
				o.ben -= (bam ? VatCham.nhat(0) : VatCham.nhat(luc)) * suc;
				Ve.vo(t.w, o.c, Blocks.IRON_CHAIN, 1.5, 1.4);
				Ve.hat(t.w, ParticleTypes.CRIT, o.c.add(0, 1.4, 0), 8, 0.3, 0.15);
				if (o.ben <= 1e-6) o.cuu = p; // chạy ngoài nhịp của trận nên chỉ ghi lại, tick kế mới xử lý
			});
		}

		/** Đứt đầu xích rồng đang ngậm: đảo này ở lại, rồng dồn hết sức sang đảo kia. */
		private void cat(Dao o, int n, @Nullable Dao kia) {
			cuu = n;
			o.giu = true;
			soGiu++;
			dongXich(o);
			go(t, o.san);
			o.san.addAll(vong(t, o.c, r, MAU[o.loai], song));
			if (kia != null) dongXich(kia);
			Ve.am(t.w, o.c, SoundEvents.SHIELD_BREAK, 2.5, 0.7);
			Ve.hat(t.w, ParticleTypes.END_ROD, o.c.add(0, 1.5, 0), 30, 0.6, 0.1);
			matMau(t, mauBoss, o.cuu);
			nhac(t, "Giữ được đảo " + TEN[o.loai] + ": " + LOI_THE[o.loai] + "!", ChatFormatting.GREEN);
			if (o.cuu != null && t.gan.contains(o.cuu)) DlNghe.viec(t, "giu_dao", o.cuu);
		}

		/** Gỡ khung nhận đòn và khối đỏ; hình sợi xích chỉ mất ở đảo đã cứu. */
		private void dongXich(Dao o) {
			if (o.mat != null) t.boVat(o.mat);
			if (o.moc != null) t.boVat(o.moc);
			o.moc = null;
			if (!o.giu) return;
			o.mat = null;
			go(t, o.xich);
		}

		/** Trả false nếu trận vừa hết giữa chừng. */
		private boolean roi(Dao o) {
			o.con = false;
			xoa(o);
			o.san.addAll(vong(t, o.c, r, HO, song));
			t.tqVung();
			Ve.vo(t.w, o.c, Blocks.END_STONE, 3, 0.5);
			Ve.am(t.w, o.c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.5);
			Ve.hat(t.w, ParticleTypes.POOF, o.c.add(0, 0.4, 0), 40, r * 0.4, 0.4, r * 0.4, 0.05);
			for (ServerPlayer p : t.trong(o.c, r)) {
				if (moiVao(p) || !rot(p.getX() - o.c.x, p.getZ() - o.c.z, r)) continue;
				l.trung(t, p, 0.8);
				if (don || t.xong || t.boss == null) return false;
			}
			return true;
		}

		private void deTro(Dao o) {
			dongXich(o);
			o.mat = null;
			o.tro = true;
			go(t, o.xich);
			go(t, o.hinh);
			go(t, o.san);
			o.san.addAll(vong(t, o.c, r, TRO, song));
			nhac(t, "Mất hết đảo! Còn một mảnh trơ mắc lại, chạy vào vòng trắng!", ChatFormatting.RED);
		}

		// ---------- Lật kèo: trời sập ----------
		private void troiSap(int u) {
			int con = sap - u;
			if (u == 0) {
				nhac(t, "Nó kéo cả trời xuống! Lên đảo còn neo, ngược gió mà đứng!", ChatFormatting.LIGHT_PURPLE);
				Ve.am(t.w, tam, SoundEvents.ENDER_DRAGON_GROWL, 4, 0.5);
			}
			Dao treo = null;
			for (Dao o : dao) if (o != null && o.con && (treo == null || o.loai == NHAY)) treo = o;
			if (treo != null) t.luot(treo.c.add(0, TREO, 0), 0.7); // rồng bám ngay trên đảo đã giữ, ưu tiên đảo cột nhảy để người cầm kiếm với tới
			if (u % 4 == 0) for (ServerPlayer p : t.gan) Ve.hat(t.w, Ve.bui(l.rgb, 1.4), p.position().add(0, 2 + 6.0 * con / sap, 0), 6, 3, 0.2, 3, 0);
			if (u % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASEDRUM, 2.5, 0.6 + 0.9 * u / sap);
			if (con == GIUC) for (ServerPlayer p : t.gan) if (dungTren(p) == null) Chu.nhanh(p, "Trời sắp chạm đất, lên đảo ngay!", ChatFormatting.RED);
			if (con == HONG_MO) {
				Ve.am(t.w, t.bung(), SoundEvents.WARDEN_ANGRY, 2.5, 1.5);
				Ve.vong(t.w, Ve.bui(MAU[NO], 2), t.bung(), 1.8);
				for (ServerPlayer p : t.gan) if (dungTren(p) instanceof Dao o && o.loai == NO && o.giu) Chu.nhanh(p, "Họng nó mở rồi, bắn đi!", ChatFormatting.GOLD);
			}
			if (u >= GIO_CHO && u % GIO_CACH == 0) for (ServerPlayer p : List.copyOf(t.gan)) thoi(p);
			if (con > 1) return;
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tam, SoundEvents.GENERIC_EXPLODE, 3, 0.5);
			for (double x = 3; x <= xa + r + 4; x += 3) Ve.vong(t.w, l.he.hat(), tam, x);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p) || moiVao(p) || dungTren(p) != null) continue;
				Ve.hat(t.w, l.he.hat(), p.position().add(0, 1, 0), 16, 0.5, 0.05);
				l.trung(t, p);
				if (don || t.xong || t.boss == null) return;
			}
		}

		private void thoi(ServerPlayer p) {
			Dao o = dungTren(p);
			if (!t.trongTran(p) || !p.onGround() || o != null && o.loai == VACH && !o.tro || nay - bat.getOrDefault(p.getUUID(), -NAP) < VUA_BAT) return;
			Vec3 di = p.getKnownMovement().horizontal().scale(MA_SAT);
			Tran.day(p, di.add(Mau.huong(tam, p.position()).scale(GIO)));
			Ve.hat(t.w, ParticleTypes.CLOUD, p.position().add(0, 1, 0), 2, 0.4, 0.02);
		}

		// ---------- Lợi thế của đảo đã giữ ----------
		private void loiThe(int i, int con) {
			for (Dao o : dao) {
				if (o == null || !o.con || !o.giu) continue;
				if (o.loai == NO) no(o, i, con);
				if (o.loai == SUOI && i % 20 == 0) for (ServerPlayer p : t.gan) if (dungTren(p) == o && p.getHealth() < p.getMaxHealth()) {
					p.heal(1);
					Ve.hat(t.w, ParticleTypes.HEART, p.position().add(0, 2, 0), 1, 0.2, 0);
				}
				if (o.loai == NHAY) for (ServerPlayer p : t.gan) {
					if (!p.onGround() || Math.abs(p.getY() - o.bieuTuong.y) > 1.5 || Math.hypot(p.getX() - o.bieuTuong.x, p.getZ() - o.bieuTuong.z) > 0.9 || !t.trongTran(p) || i - bat.getOrDefault(p.getUUID(), -NAP) < NAP) continue;
					bat.put(p.getUUID(), i);
					Tran.day(p, new Vec3(0, BAT, 0));
					p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
					Ve.am(t.w, o.bieuTuong, SoundEvents.SLIME_JUMP, 1.6, 0.8);
				}
			}
		}

		private void no(Dao o, int i, int con) {
			ServerPlayer p = o.ban;
			o.ban = null;
			if (i == o.nap && o.nap > 0) Ve.am(t.w, o.c, SoundEvents.CROSSBOW_LOADING_END, 1.5, 1);
			if (p == null || !t.gan.contains(p)) return;
			if (i < o.nap) {
				Chu.nhanh(p, "Nỏ đang lên dây.", ChatFormatting.GRAY);
				return;
			}
			o.nap = i + NAP;
			int he = heSoNo(con);
			Ve.am(t.w, o.c, SoundEvents.CROSSBOW_SHOOT, 2, 0.6);
			Ve.duong(t.w, he > 1 ? ParticleTypes.END_ROD : ParticleTypes.CRIT, o.bieuTuong.add(0, 1.2, 0), t.bung(), 0.6);
			matMau(t, mauBoss * he, p);
			if (he > 1) Chu.nhanh(p, "Trúng ngay họng nó!", ChatFormatting.GREEN);
			DlNghe.viec(t, "ban_no", p);
		}

		// ---------- Kết ----------
		/** Giữ được đảo ở cả hai đợt: xích quật rồng xuống đúng đảo ấy. */
		private boolean ket(int i, int k) {
			if (k < KET && soGiu >= 2) {
				if (k % 4 == 0) for (Dao o : dao) if (o != null && o.giu) Ve.duong(t.w, Ve.bui(MAU[o.loai], 1.5), o.c, t.bung(), 0.8);
				return true;
			}
			xoaHet();
			if (soGiu < 2) return false;
			Ve.am(t.w, t.boss.position(), SoundEvents.ENDER_DRAGON_HURT, 3, 0.6);
			String loi = "Hai sợi neo quật nó xuống đảo! Xông vào cổ nó!";
			if (t.pha(60, loi, null)) return false;
			nhac(t, loi, ChatFormatting.YELLOW);
			nga = i;
			return true;
		}

		/** Công tắc cách phá đang tắt: rồng vẫn nằm phơi cổ một lúc bằng chính chiêu này. */
		private boolean namPhoi(int i) {
			double cao = t.boss.getY() - Ve.san(t.w, t.boss.getX(), t.boss.getY(), t.boss.getZ());
			if (cao > 0.05) t.boss.move(MoverType.SELF, new Vec3(0, -Math.min(0.6, cao), 0));
			if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
			return i < nga + NGA;
		}

		private @Nullable Dao dungTren(ServerPlayer p) {
			double[][] cho = new double[4][];
			boolean[] con = new boolean[4];
			for (int n = 0; n < 4; n++) {
				Dao o = dao[n];
				cho[n] = o == null ? new double[2] : new double[] {o.c.x, o.c.z};
				con[n] = o != null && o.con && p.getY() > o.c.y - 2.5;
			}
			int n = dao(p.getX(), p.getZ(), cho, con, r);
			return n < 0 ? null : dao[n];
		}

		private boolean moiVao(ServerPlayer p) {
			Integer tu = gap.get(p.getUUID());
			return tu == null || tu > 0 && nay - tu < QUEN_SAN; // vừa vào sân, chưa kịp thấy báo
		}

		private void xoa(Dao o) {
			go(t, o.san);
			go(t, o.xich);
			go(t, o.hinh);
			if (o.mat != null) t.boVat(o.mat);
			if (o.moc != null) t.boVat(o.moc);
			o.mat = o.moc = null;
		}

		private void xoaHet() {
			don = true;
			for (Dao o : dao) if (o != null) xoa(o);
		}

		@Override
		public void dut() {
			xoaHet();
			nga = -1;
		}
	}
}
