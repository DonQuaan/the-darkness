package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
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
 * Chữ ký của Chúa Rễ Ngập Mặn. Báo: bãi chia bốn góc, mỗi góc nhú một gốc rễ. Căng: rễ bò xa dần theo từng con triều, triều lên tới đỉnh thì mọi chỗ
 * rễ đã phủ cùng thít lại. Chặt gốc rồi cắm cây đước thì cả góc ấy thành đất của người chơi: đứng đó yên, boss bước vào đó thì ăn đòn đau hơn, còn
 * đứng trên rễ thì nó hút lại nửa đòn. Mỗi con triều sau có một rễ lấn mọc cạnh một cây, không chặt kịp thì mất góc. Triều chót rễ phủ kín bãi.
 * Lật kèo: lúc triều chót mà giữ đủ góc thì rễ đứt mạch, boss khuỵu. Cắm cây đúng lúc rễ đang căng thì giật cả boss.
 */
final class MdKyRungDamChuaReNgap implements MoDun {
	static final int GOC = 4, DOT = 3;
	/** Cây cắm trong bấy nhiêu tick cuối của con triều thì giật đứt rễ đang căng, boss mất máu. */
	static final int CANG = 16;
	/** Gốc đã chặt mà không ai cắm cây thì sau bấy nhiêu tick rễ mọc lại. */
	static final int MOC_LAI = 60;
	/** Sát lúc thít thì rễ không mọc lại: người đang đứng trên hố còn kịp chạy. */
	static final int KHONG_MOC = 36;
	static final int KET = 10;
	/** Triều chót không có chỗ nào ngoài tầm. */
	static final double KIN_BAI = 999;
	/** Boss chỉ lết quanh giữa bãi, không đè lên các gốc rễ. */
	static final double XA_BOSS = 2.6;
	private static final double DAI_VE = 18, BUOC = 0.09;
	/** Góc còn rễ trải mỗi bên bấy nhiêu dải quanh dải giữa, cách nhau bấy nhiêu độ: gần kín góc, không chừa khe trống trông như chỗ đứng được. */
	static final int DAI_BEN = 2;
	static final double DAI_LECH = 18, DAI_RONG = 3;
	private static final int KHUYU = 40, QUEN_SAN = 40;
	private static final int NAU = 0x8D5A2B, XANH = 0x7CE577, CAM = 0xFF8A3D;

	/** RE: rễ còn sống; TRONG: gốc đã chặt, chờ cắm cây; CAY: đất của người chơi; DA: chỗ không mọc rễ được (tường, vực), luôn yên. */
	enum Dat { RE, TRONG, CAY, DA }

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Bai(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	/** Góc bãi chứa điểm lệch tâm (dx, dz); góc k có trục giữa ở truc + k * 90 độ. */
	static int gocCua(double dx, double dz, double truc) {
		return Math.floorMod((int) Math.floor((Math.atan2(dz, dx) - truc) / (Math.PI / 2) + 0.5), GOC);
	}

	/** Lúc rễ thít: đứng trên góc còn rễ, trong tầm rễ đã bò tới thì trúng. Lệch 0,4 khối về phía người chơi ở ranh giới với góc yên. */
	static boolean trung(double dx, double dz, double truc, boolean[] re, double tam) {
		double xa = Math.hypot(dx, dz);
		int k = gocCua(dx, dz, truc);
		if (!re[k] || xa > tam) return false;
		double lech = Math.IEEEremainder(Math.atan2(dz, dx) - truc - k * Math.PI / 2, Math.PI * 2);
		boolean canhYen = !re[Math.floorMod(k + (lech >= 0 ? 1 : -1), GOC)];
		return !canhYen || xa * Math.sin(Math.PI / 4 - Math.abs(lech)) > 0.4;
	}

	/** Rễ thít xa tới đâu ở con triều thứ d (từ 0). */
	static double tam(int d, double dai) {
		return d >= DOT - 1 ? KIN_BAI : dai * (d + 1) / DOT;
	}

	/** Số tick còn lại tới lúc rễ thít, 1 là đúng tick ấy. Phần báo cộng thẳng vào con triều đầu. */
	static int con(int i, int bao, int nhip) {
		return i < bao + nhip ? bao + nhip - i : nhip - (i - bao) % nhip;
	}

	static int trieu(int i, int bao, int nhip) {
		return i < bao ? 0 : (i - bao) / nhip;
	}

	static int tong(int bao, int nhip) {
		return bao + DOT * nhip + KET;
	}

	/** Số góc phải giữ lúc triều chót: một mình hai, hai người ba, đông hơn thì khép kín cả bốn. Góc không mọc rễ được thì không đòi. */
	static int can(int nguoi, int coGoc) {
		return Math.max(1, Math.min(coGoc, Math.clamp(nguoi + 1, 2, GOC)));
	}

	/** Sức một nhát khi đánh đông, để bốn người không dọn sạch bãi trong một giây. */
	static double suc(int nguoi) {
		return 1 / (1 + 0.35 * Math.max(0, nguoi - 1));
	}

	/**
	 * Máu cộng thêm (dương) hay trừ thêm (âm) cho boss sau khi nó vừa mất mat máu: trên rễ thì hút lại phan của đòn, trên đất người chơi thì đau thêm
	 * phan của đòn, mỗi tick thêm không quá 3 % máu tối đa.
	 */
	static double buMau(double mat, Dat dat, double phan, double toiDa) {
		if (mat <= 0) return 0;
		return switch (dat) {
			case CAY -> -Math.min(mat * phan, toiDa * 0.03);
			case RE -> mat * phan;
			case TRONG, DA -> 0;
		};
	}

	/** Máu boss sau khi cộng bu: không vượt mức trước đòn, không chết vì phần trừ thêm. */
	static float mauSauBu(float mau, double bu, float truoc) {
		return (float) Math.max(Math.min(1, mau), Math.min(mau + bu, truoc));
	}

	/** Góc bị rễ lấn trong con triều này: một góc đang có cây, tránh góc vừa bị lấn nếu còn góc khác. Không có cây nào thì -1. */
	static int chonLan(Dat[] dat, int truoc, IntUnaryOperator rut) {
		List<Integer> ds = new ArrayList<>();
		for (int k = 0; k < dat.length; k++) if (dat[k] == Dat.CAY) ds.add(k);
		if (ds.size() > 1) ds.remove((Integer) truoc);
		return ds.isEmpty() ? -1 : ds.get(rut.applyAsInt(ds.size()));
	}

	// ---------- Phần chung của hai chiêu ký tên vùng Rừng Đầm ----------
	/** Boss mất một phần máu tối đa, không bao giờ chết vì việc này; người làm được đã có trong sổ công thì được ghi thêm. */
	static void matMau(Tran t, double phan, @Nullable ServerPlayer ai) {
		if (t.xong || t.boss == null || !t.boss.isAlive()) return;
		float cu = t.boss.getHealth(), moi = Math.min(cu, Math.max(1, (float) (cu - t.boss.getMaxHealth() * phan)));
		t.boss.setHealth(moi);
		if (ai != null) t.gop.computeIfPresent(ai.getUUID(), (u, st) -> st + cu - moi);
		Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 24, 0.8, 0.3);
	}

	static void nhac(Tran t, String loi, ChatFormatting mau) {
		for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, mau);
	}

	// ---------- Diễn ----------
	private static final class O {
		final double g;
		Dat dat = Dat.RE;
		@Nullable Vec3 c;
		final List<Entity> hinh = new ArrayList<>();
		final List<Entity> nen = new ArrayList<>();
		@Nullable Entity khung;
		double ben;
		int lucChat;
		/** Người vừa chặt đứt gốc, vừa cắm cây; tick của chiêu đọc rồi xoá. */
		@Nullable ServerPlayer chat, cam;
		int khoaNen = -1;

		O(double g) {
			this.g = g;
		}
	}

	private static final class Bai implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip;
		private final double xa, dai, benGoc, mauBoss, hoi, phan;
		private final O[] o = new O[GOC];
		private final Map<UUID, Integer> gap = new HashMap<>();
		private final List<Entity> lanHinh = new ArrayList<>();
		private int lan = -1, lanTruoc = -1, khuyu = -1, nhacLai;
		private double lanBen;
		private @Nullable ServerPlayer chatLan;
		private Vec3 tam = Vec3.ZERO;
		private double truc, suc = 1;
		private float mauCu;
		private boolean don, datNguoi, daNhacRe;

		Bai(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			nhip = l.p.nguyen("nhip");
			xa = l.p.so("xa");
			dai = l.p.so("dai");
			benGoc = l.p.so("ben");
			mauBoss = l.p.so("mau_boss");
			hoi = l.p.so("hoi");
			phan = l.p.so("phan");
		}

		@Override
		public boolean tick(int i) {
			if (don && khuyu < 0 || t.xong || t.boss == null) return false;
			if (khuyu >= 0) { // công tắc cách phá đang tắt: boss vẫn khuỵu tại chỗ một lúc cho người chơi đánh
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
				return i < khuyu + KHUYU;
			}
			if (i == 0) moDau();
			for (ServerPlayer p : t.gan) gap.putIfAbsent(p.getUUID(), i);
			if (i % 2 == 0 && i / 2 < GOC) mocGoc(i / 2);
			if (i == 12) nhac(t, "Chặt gốc rễ rồi cắm cây đước vào hố! Góc có cây là đất của bạn.", ChatFormatting.GOLD);
			tinhDon(i);
			if (i < bao + DOT * nhip) {
				int con = con(i, bao, nhip), d = trieu(i, bao, nhip);
				if (d > 0 && con == nhip) moLan(d);
				for (int k = 0; k < GOC; k++) xetGoc(k, i, con);
				xetLan();
				theoNguoi(i);
				ve(i, con, d);
				if (con == 1 && !thit(i, d)) {
					xoaHet();
					return false;
				}
			}
			return i < tong(bao, nhip) || ket(i);
		}

		private void moDau() {
			tam = Mau.nen(t, t.boss.position());
			truc = t.rnd.nextDouble() * Math.PI / 2;
			for (int k = 0; k < GOC; k++) o[k] = new O(truc + k * Math.PI / 2);
			suc = suc(t.gan.size());
			mauCu = t.boss.getHealth();
			Ve.am(t.w, tam, SoundEvents.WARDEN_ROAR, 2, 0.7);
		}

		/** Gốc rễ nhú lên ở giữa góc k; quanh đó không có sàn đứng được thì góc ấy không có rễ. */
		private void mocGoc(int k) {
			O x = o[k];
			for (double lui : new double[] {0, -1, 1, -2, 2}) {
				Vec3 c = Mau.nen(t, tam.add(Math.cos(x.g) * (xa + lui), 0, Math.sin(x.g) * (xa + lui)));
				if (Math.abs(c.y - tam.y) >= 3 || !Ve.dungDuoc(t.w, c)) continue;
				x.c = c;
				break;
			}
			if (x.c == null) {
				x.dat = Dat.DA;
				return;
			}
			hienRe(x);
		}

		private int song() {
			return tong(bao, nhip) + 200;
		}

		private void hienRe(O x) {
			x.dat = Dat.RE;
			x.ben = benGoc;
			if (x.khung == null) x.khung = VatCham.dat(t, x.c, 1.6, 2.2, song(), (p, luc, bam) -> cham(x, p, bam ? 0 : luc));
			thay(x, "mangrove_roots", 1.15, 2);
		}

		private void thay(O x, String khoi, double co, int tang) {
			x.hinh.forEach(t::boVat);
			x.hinh.clear();
			for (int y = 0; y < tang; y++) x.hinh.add(t.vatBao(Ve.khoi(t.w, khoi, x.c.add(0, y * co, 0), co), song()));
			Ve.vo(t.w, x.c, Blocks.MANGROVE_ROOTS, 1.6, 0.7);
		}

		/** Chạy ngoài nhịp của trận nên chỉ ghi trạng thái, việc nặng để tick làm. */
		private void cham(O x, ServerPlayer p, double luc) {
			if (don || x.chat != null || x.cam != null) return;
			if (x.dat == Dat.TRONG) x.cam = p;
			if (x.dat != Dat.RE) return;
			x.ben -= VatCham.nhat(luc) * suc;
			Ve.vo(t.w, x.c, Blocks.MANGROVE_ROOTS, 1.2, 1);
			Ve.hat(t.w, ParticleTypes.CRIT, x.c.add(0, 1.2, 0), 8, 0.4, 0.15);
			if (x.ben <= 1e-6) x.chat = p;
		}

		private void xetGoc(int k, int i, int con) {
			O x = o[k];
			if (x.c == null) return;
			if (x.chat != null) {
				x.dat = Dat.TRONG;
				x.lucChat = i;
				thay(x, "mud", 0.5, 1);
				Chu.nhanh(x.chat, "Đứt gốc rồi! Đánh hoặc bấm vào hố để cắm cây đước.", ChatFormatting.YELLOW);
				x.chat = null;
			} else if (x.cam != null) {
				x.dat = Dat.CAY;
				t.boVat(x.khung); // cây không cần đánh nữa: để khung lại thì nó nuốt đòn và tên bắn về phía boss
				x.khung = null;
				thay(x, "mangrove_propagule", 2, 1);
				Ve.am(t.w, x.c, SoundEvents.BONE_MEAL_USE, 2, 1);
				Ve.hat(t.w, ParticleTypes.HAPPY_VILLAGER, x.c.add(0, 1, 0), 24, 1, 0.1);
				if (con <= CANG && i >= bao) {
					Chu.nhanh(x.cam, "Đúng lúc rễ đang căng! Nó bị giật cả người.", ChatFormatting.GREEN);
					Ve.duong(t.w, ParticleTypes.CRIT, x.c.add(0, 0.6, 0), t.bung(), 0.6);
					matMau(t, mauBoss, x.cam);
					mauCu = t.boss.getHealth();
				} else Chu.nhanh(x.cam, "Đất của bạn đây (" + Math.min(dem(true), can(t.gan.size(), dem(false))) + "/" + can(t.gan.size(), dem(false)) + " góc). Dụ nó bước vào mà đánh!", ChatFormatting.GREEN);
				DlNghe.viec(t, "cam_cay", x.cam);
				x.cam = null;
			} else if (x.dat == Dat.TRONG) {
				if ((i - x.lucChat) % 8 == 0) Ve.hat(t.w, Ve.bui(XANH, 1.4), x.c.add(0, 1.2, 0), 6, 0.15, 0.6, 0.15, 0);
				if (i - x.lucChat >= MOC_LAI && con > KHONG_MOC) hienRe(x);
			}
		}

		// ---------- Rễ lấn ----------
		private void moLan(int d) {
			Dat[] dat = new Dat[GOC];
			for (int k = 0; k < GOC; k++) dat[k] = o[k].dat;
			lan = chonLan(dat, lanTruoc, t.rnd::nextInt);
			if (d == DOT - 1) nhac(t, lan < 0 ? "Triều chót! Chặt gốc ngay, góc nào còn rễ cũng thít." : "Triều chót! Chặt rễ lấn ở góc cam, góc nào còn rễ cũng thít.", ChatFormatting.RED);
			if (lan < 0) return;
			lanTruoc = lan;
			O x = o[lan];
			Vec3 c = choLan(x);
			lanBen = 1;
			lanHinh.add(t.vatBao(Ve.khoi(t.w, "muddy_mangrove_roots", c, 0.9), nhip + 4));
			lanHinh.add(VatCham.dat(t, c, 1.3, 1.4, nhip + 4, (p, luc, bam) -> {
				if (lanBen <= 1e-6) return;
				lanBen -= VatCham.nhat(bam ? 0 : luc);
				Ve.vo(t.w, c, Blocks.MANGROVE_ROOTS, 1.2, 1.2);
				if (lanBen <= 1e-6) chatLan = p;
			}));
			Ve.am(t.w, c, SoundEvents.WARDEN_ANGRY, 1.6, 1.2);
			if (d < DOT - 1) nhac(t, "Rễ lấn mọc cạnh cây đước ở góc cam, chặt nó trước khi triều lên đỉnh!", ChatFormatting.RED);
		}

		/** Chỗ rễ lấn mọc: cạnh cây, phải là chỗ trống có sàn để người chơi với tới mà chặt. */
		private Vec3 choLan(O x) {
			for (int k : new int[] {1, 3, 2, 0}) {
				double g = x.g + k * Math.PI / 2;
				Vec3 c = Mau.nen(t, x.c.add(Math.cos(g) * 1.9, 0, Math.sin(g) * 1.9));
				if (Math.abs(c.y - x.c.y) < 2.5 && Ve.dungDuoc(t.w, c)) return c;
			}
			return x.c;
		}

		private void xetLan() {
			if (chatLan == null) return;
			if (lan >= 0) {
				Ve.vo(t.w, o[lan].c, Blocks.MANGROVE_ROOTS, 2, 1.2);
				Chu.nhanh(chatLan, "Giữ được góc bãi!", ChatFormatting.GREEN);
				xoaLan();
			}
			chatLan = null;
		}

		private void xoaLan() {
			lanHinh.forEach(t::boVat);
			lanHinh.clear();
			lan = -1;
		}

		// ---------- Boss ----------
		/** Boss lết theo người bị nhắm trong vòng nhỏ giữa bãi: đứng trên góc của mình là dụ được nó bước vào. */
		private void theoNguoi(int i) {
			if (t.muc == null || i < bao || t.chieuDang != null && t.chieuDang.diDuoc()) return;
			Vec3 b = t.boss.position(), h = t.muc.position().subtract(tam).horizontal();
			Vec3 dich = tam.add(h.length() > XA_BOSS ? h.normalize().scale(XA_BOSS) : h), v = dich.subtract(b).horizontal();
			if (v.length() > 0.15) t.boss.move(MoverType.SELF, v.normalize().scale(Math.min(BUOC, v.length())).add(0, -0.08, 0));
			t.nhinVe(t.muc.position());
		}

		private void tinhDon(int i) {
			Vec3 b = t.boss.position();
			int k = gocCua(b.x - tam.x, b.z - tam.z, truc);
			boolean nay = o[k].dat == Dat.CAY;
			if (nay && !datNguoi && i >= nhacLai) {
				nhac(t, "Nó đang đứng trên đất của bạn, đánh mạnh vào!", ChatFormatting.GREEN);
				nhacLai = i + 60;
			}
			datNguoi = nay;
			float mau = t.boss.getHealth(), max = t.boss.getMaxHealth();
			double bu = buMau(mauCu - mau, o[k].dat, phan, max);
			if (bu != 0 && t.boss.isAlive()) {
				t.boss.setHealth(mauSauBu(mau, bu, mauCu));
				if (bu > 0) {
					Ve.hat(t.w, Ve.bui(NAU, 1.6), b.add(0, 0.6, 0), 10, 0.9, 0);
					if (!daNhacRe && i > 50) { // sau câu dặn mở đầu, kẻo đè mất nó
						daNhacRe = true;
						nhac(t, "Nó đứng trên rễ nên hút lại một phần đòn. Dụ nó sang góc có cây!", ChatFormatting.GOLD);
					}
				} else Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 10, 0.7, 0.2);
			}
			mauCu = t.boss.getHealth();
		}

		// ---------- Hình ----------
		private boolean[] re() {
			boolean[] ra = new boolean[GOC];
			for (int k = 0; k < GOC; k++) ra[k] = o[k].dat == Dat.RE;
			return ra;
		}

		private void ve(int i, int con, int d) {
			double truoc = d == 0 ? 2 : tam(d - 1, dai), sau = Math.min(DAI_VE, tam(d, dai));
			double toi = truoc + (sau - truoc) * (1 - (con - 1.0) / (d == 0 ? bao + nhip : nhip));
			O x = o[i % GOC]; // mỗi tick xét lại nền của một góc: không dồn việc tạo vật vào một nhịp
			if (i >= GOC * 2) veNen(x, i % GOC, sau);
			if (i % 4 == 0) {
				for (int k = 0; k < GOC; k++) if (o[k].dat == Dat.RE) for (int j = -4; j <= 4; j++) {
					double g = o[k].g + j * Math.PI / 18;
					Ve.hat(t.w, Ve.bui(NAU, 2), tam.add(Math.cos(g) * toi, 0.25, Math.sin(g) * toi), 1, 0, 0);
				}
				Ve.vong(t.w, Ve.bui(datNguoi ? XANH : NAU, 1.6), t.boss.position(), t.boss.getBbWidth() * 0.6 + 0.4);
			}
			if (i % 10 == 0) for (ServerPlayer p : t.gan) // rễ ghìm chân người đứng trên nó
				if (t.trongTran(p) && trung(p.getX() - tam.x, p.getZ() - tam.z, truc, re(), toi)) p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 0));
			if (con == 24) Ve.am(t.w, tam, SoundEvents.RAVAGER_ROAR, 2, 0.5);
			if (con <= 24 && con % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASEDRUM, 2.5, 1.5 - 0.9 * con / 24);
		}

		/** Các dải nằm trên sàn cho mỗi góc: nâu là rễ (dài tới đúng chỗ sắp thít), xanh là đất người chơi, cam là đất đang bị lấn. */
		private void veNen(O x, int k, double tamRe) {
			int rgb = x.dat == Dat.RE ? NAU : x.dat != Dat.CAY ? 0 : k == lan ? CAM : XANH;
			double dai = x.dat == Dat.RE ? tamRe : DAI_VE * 0.7;
			int khoa = rgb == 0 ? 0 : rgb * 31 + (int) dai;
			if (khoa == x.khoaNen) return;
			x.khoaNen = khoa;
			x.nen.forEach(t::boVat);
			x.nen.clear();
			if (rgb == 0) return;
			int ben = x.dat == Dat.RE ? DAI_BEN : 1; // đất yên vẽ hẹp hơn đất thật, đất có rễ vẽ gần kín
			for (int j = -ben; j <= ben; j++) {
				double g = x.g + j * Math.toRadians(ben == 1 ? 29 : DAI_LECH);
				x.nen.add(t.vatBao(Ve.dai(t.w, tam.add(0, 0.01 * (j + 2), 0), Ve.yaw(new Vec3(Math.cos(g), 0, Math.sin(g))), dai, ben == 1 ? 2.6 : DAI_RONG, rgb), song()));
			}
		}

		// ---------- Triều lên đỉnh ----------
		/** Rễ thít. Trả false nếu trận vừa hết hoặc chiêu bị cắt giữa chừng. */
		private boolean thit(int i, int d) {
			if (lan >= 0) {
				O x = o[lan];
				hienRe(x);
				nhac(t, "Mất một góc bãi rồi!", ChatFormatting.RED);
				xoaLan();
			}
			boolean[] re = re();
			double tamRe = tam(d, dai);
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tam, l.he.tieng(), 2, 0.6);
			Ve.am(t.w, tam, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.5, 0.6);
			int song = 0;
			for (int k = 0; k < GOC; k++) if (re[k]) {
				song++;
				for (double r = 3; r <= Math.min(DAI_VE, tamRe); r += 3) for (int j = -1; j <= 1; j++) {
					double g = o[k].g + j * 0.5;
					Ve.hat(t.w, l.he.hat(), tam.add(Math.cos(g) * r, 0.5, Math.sin(g) * r), 5, 0.5, 0.05);
				}
			}
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p) || i - gap.getOrDefault(p.getUUID(), i) < QUEN_SAN || Math.abs(p.getY() - tam.y) > 7) continue; // vừa vào sân, chưa kịp thấy báo
				if (!trung(p.getX() - tam.x, p.getZ() - tam.z, truc, re, tamRe)) continue;
				l.trung(t, p, d == DOT - 1 ? 1 : 0.7);
				if (don || t.xong || t.boss == null) return false;
			}
			if (song > 0) {
				float nay = t.boss.getHealth(), sau = DlBen.hoi(t, nay, MdMamHoiMau.mauSauHoi(nay, t.boss.getMaxHealth(), hoi, t.loai.tranHoi(t.gd), song));
				if (sau > nay) {
					t.boss.setHealth(sau);
					Ve.hat(t.w, ParticleTypes.HEART, t.dinh().add(0, 0.3, 0), 2 * song, 0.6, 0);
				}
			}
			mauCu = t.boss.getHealth();
			return true;
		}

		/** Số góc đang có cây, hoặc số góc mọc rễ được. */
		private int dem(boolean coCay) {
			int ra = 0;
			for (O x : o) if (coCay ? x.dat == Dat.CAY : x.c != null) ra++;
			return ra;
		}

		/** Triều chót đã qua: giữ đủ góc thì boss khuỵu. Trả true khi còn phải đứng khuỵu bằng chính chiêu này. */
		private boolean ket(int i) {
			int giu = dem(true), coGoc = dem(false);
			xoaHet();
			if (coGoc == 0 || giu < can(t.gan.size(), coGoc)) return false;
			Ve.am(t.w, t.boss.position(), SoundEvents.IRON_GOLEM_DEATH, 2, 0.6);
			String loi = "Rễ đứt mạch, nó khuỵu xuống bùn! Đánh đi!";
			if (t.pha(60, loi, null)) return false;
			nhac(t, loi, ChatFormatting.YELLOW);
			khuyu = i;
			return true;
		}

		private void xoaHet() {
			don = true;
			for (O x : o) {
				if (x == null) continue;
				x.hinh.forEach(t::boVat);
				x.hinh.clear();
				x.nen.forEach(t::boVat);
				x.nen.clear();
				if (x.khung != null) t.boVat(x.khung);
			}
			xoaLan();
		}

		@Override
		public void dut() {
			xoaHet();
			khuyu = -1;
		}
	}
}
