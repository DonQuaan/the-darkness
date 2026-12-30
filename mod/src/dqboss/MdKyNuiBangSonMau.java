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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lời ru của núi, chiêu ký tên của Sơn Mẫu Ru Tuyết. Báo: các tảng đá trồi lên, ba cọc neo giữ ba sườn tuyết quanh sân. Căng: từng sườn lở quét hết sân theo
 * một hướng, chỉ dải khuất sau lưng đá là yên, đá che người thì mòn dần. Cọc của sườn sắp lở sáng cam, cọc của sườn kế sáng xanh. Lật kèo: đập gãy cọc
 * cam trước lúc tuyết đổ thì cả đợt ấy trút vào chính bà, gãy đúng lúc núi ầm thì đau gấp đôi; gãy từ hai cọc thì bà bị vùi.
 */
final class MdKyNuiBangSonMau implements MoDun {
	static final int SO_DOT = 3;
	/** Tuyết chạy từ TU tới TOI khối dọc hướng lở (tâm sân là 0), mỗi tick TOC khối. */
	static final double TU = -24, TOI = 24, TOC = 2;
	/** Nửa bề ngang mặt tuyết: ngoài vệt báo thì tuyết không tới. */
	static final double NGANG = 24;
	/** Dải khuất sau đá dài bấy nhiêu khối. */
	static final double DAI_KHUAT = 5;
	/** Núi ầm trong bấy nhiêu tick cuối trước lúc lở; gãy cọc lúc này thì đau gấp đôi. */
	static final int AM = 20;
	/** Từ đầu chiêu tới lúc đá, cọc và vệt báo đã hiện đủ. */
	static final int DUNG_XONG = 10;
	static final int BEN_DA = 2, CAN_GAY = 2, BAY = 14, KHUYU = 36;
	private static final int QUEN_SAN = 40, SO_KHOI = 8;
	private static final double MEP = 0.3;
	private static final int XANH = 0xB2FF9E, CAM = 0xFF9E40;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	static double doc(double x, double z, double hx, double hz) {
		return x * hx + z * hz;
	}

	/** Chỗ cách tâm sân (x, z) có nằm trong vệt báo của sườn đổ theo hướng (hx, hz) không. */
	static boolean trongVet(double x, double z, double hx, double hz) {
		double d = doc(x, z, hx, hz);
		return d >= TU && d <= TOI && Math.abs(x * hz - z * hx) <= NGANG;
	}

	/** Người cách đá (dx, dz) có nằm trong dải khuất khi tuyết lở theo hướng (hx, hz) dài 1. Mép lệch về phía người chơi. */
	static boolean khuat(double dx, double dz, double hx, double hz, double che) {
		double d = doc(dx, dz, hx, hz);
		return d >= -MEP && d <= DAI_KHUAT + MEP && Math.abs(dx * hz - dz * hx) <= che + MEP;
	}

	/** Tảng đá còn đứng đang che chỗ (x, z), gần nhất; -1 là trống trải. ben: sức còn lại của từng tảng. */
	static int nup(double x, double z, double[][] da, int[] ben, double hx, double hz, double che) {
		int ra = -1;
		double gan = Double.MAX_VALUE;
		for (int k = 0; k < da.length; k++) {
			double dx = x - da[k][0], dz = z - da[k][1], xa = Math.hypot(dx, dz);
			if (ben[k] <= 0 || xa >= gan || !khuat(dx, dz, hx, hz, che)) continue;
			gan = xa;
			ra = k;
		}
		return ra;
	}

	/** Mặt tuyết ở đâu sau k tick lở. */
	static double matTuyet(int k) {
		return Math.min(TOI, TU + k * TOC);
	}

	static int lauLo() {
		return (int) Math.ceil((TOI - TU) / TOC);
	}

	/** Mặt tuyết đã tới chỗ người đứng cách tâm doc khối dọc hướng lở. */
	static boolean toi(double doc, double mat) {
		return doc <= mat;
	}

	/** Đá vừa che người mất một nấc sức. Tảng cuối cùng của sân thì nứt chứ không vỡ, để đợt sau luôn còn một chỗ núp. */
	static int[] mon(int[] ben, boolean[] che) {
		int[] ra = ben.clone();
		int giu = -1;
		boolean con = false;
		for (int k = 0; k < ra.length; k++) {
			if (ra[k] <= 0) continue;
			if (che[k]) ra[k]--;
			if (ra[k] > 0) con = true;
			else giu = k;
		}
		if (!con && giu >= 0) ra[giu] = 1;
		return ra;
	}

	/** Thứ tự ba sườn lở, mỗi sườn đúng một lần. */
	static int[] thuTu(int a) {
		int dau = Math.floorMod(a, 3), chieu = Math.floorMod(a, 6) < 3 ? 1 : 2;
		return new int[] {dau, (dau + chieu) % 3, (dau + 2 * chieu) % 3};
	}

	/** Sức một nhát lên cọc khi đi đông. */
	static double suc(int nguoi) {
		return 1 / (1 + 0.35 * Math.max(0, nguoi - 1));
	}

	/** Đợt trút vào bà đau gấp mấy khi cọc gãy lúc còn con tick là lở. */
	static int heSo(int con) {
		return con <= AM ? 2 : 1;
	}

	static double[] choVong(int k, int so, double goc, double xa) {
		double g = goc + Math.PI * 2 * k / so;
		return new double[] {Math.cos(g) * xa, Math.sin(g) * xa};
	}

	/** Dài nhất có thể: ba đợt đều lở hết, bà bị vùi tại chỗ. */
	static int tong(int bao, int nhip) {
		return bao + (SO_DOT - 1) * nhip + SO_DOT * (lauLo() + 2) + KHUYU;
	}

	// ---------- Diễn ----------
	private static final class Coc {
		final Vec3 c;
		/** Hướng tuyết của sườn này đổ. */
		final Vec3 h;
		final List<Entity> than = new ArrayList<>(), suon = new ArrayList<>();
		@Nullable Entity mu;
		double ben;
		boolean gay;

		Coc(Vec3 c, Vec3 h, double ben) {
			this.c = c;
			this.h = h;
			this.ben = ben;
		}
	}

	private enum Pha { CHO, LO, TRUT }

	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip, soDa;
		private final double xaDa, xaCoc, che, benCoc, mauBoss;
		private final int[] thu;
		private final List<Vec3> da = new ArrayList<>();
		private final List<Entity> hinhDa = new ArrayList<>();
		private final List<Coc> coc = new ArrayList<>();
		private final List<Entity> vet = new ArrayList<>(), tuyet = new ArrayList<>();
		private final Map<UUID, Integer> gap = new HashMap<>();
		private final Set<UUID> xet = new HashSet<>();
		private int[] ben = {};
		private boolean[] cheo = {};
		private Vec3 tam = Vec3.ZERO;
		private double goc, suc = 1;
		private Pha pha = Pha.CHO;
		private int nay, dot, lucMo, daGay, manh, khuyu = -1;
		private boolean don;

		Luot(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			nhip = l.p.nguyen("nhip");
			soDa = l.p.nguyen("da");
			xaDa = l.p.so("xa_da");
			xaCoc = l.p.so("xa_coc");
			che = l.p.so("che");
			benCoc = l.p.so("ben");
			mauBoss = l.p.so("mau_boss");
			thu = thuTu(t.rnd.nextInt(6));
		}

		@Override
		public boolean tick(int i) {
			nay = i;
			if (t.xong || t.boss == null) return false;
			if (khuyu >= 0) { // công tắc cách phá đang tắt: bà vẫn bị vùi tại chỗ một lúc cho người chơi đánh
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CLOUD, t.bung(), 10, 0.8, 0.02);
				return i < khuyu + KHUYU;
			}
			if (don) return false;
			if (i == 0) mo();
			for (ServerPlayer p : t.gan) gap.putIfAbsent(p.getUUID(), i);
			dungSan(i);
			int k = i - lucMo;
			return switch (pha) {
				case CHO -> cho(k);
				case LO -> lo(k);
				case TRUT -> trut(k);
			};
		}

		private void mo() {
			tam = Mau.nen(t, t.boss.position());
			goc = t.rnd.nextDouble() * Math.PI * 2;
			suc = suc(t.gan.size());
			ben = new int[soDa];
			MdKyNuiBangCoLong.nhac(t, "Núi sắp lở! Núp trong dải xanh sau đá, hoặc đập gãy cọc sáng cam", ChatFormatting.GOLD);
			Ve.am(t.w, tam, SoundEvents.BELL_RESONATE, 3, 0.5);
		}

		private int song() {
			return tong(bao, nhip) + 20 - nay;
		}

		/** Mỗi tick dựng một tảng đá, rồi mỗi tick một cọc. */
		private void dungSan(int i) {
			if (i < soDa) {
				double[] v = choVong(i, soDa, goc, xaDa);
				Vec3 c = MdKyNuiBangCoLong.cho(t, tam, v[0], v[1]);
				da.add(c);
				ben[i] = BEN_DA;
				hinhDa.add(t.vat(Ve.khoi(t.w, "stone", c.add(0, -0.1, 0), 2.4), song()));
				Ve.vo(t.w, c, Blocks.STONE, 1.6, 0.6);
				Ve.hat(t.w, ParticleTypes.CLOUD, c.add(0, 0.3, 0), 10, 0.8, 0.04);
			} else if (i < soDa + SO_DOT) {
				double[] v = choVong(i - soDa, SO_DOT, goc + 0.5, xaCoc);
				Coc o = new Coc(MdKyNuiBangCoLong.cho(t, tam, v[0], v[1]), new Vec3(-v[0], 0, -v[1]).normalize(), benCoc);
				for (int y = 0; y < 2; y++) o.than.add(t.vat(Ve.khoi(t.w, "spruce_log", o.c.add(0, y, 0), y == 0 ? 0.8 : 0.6), song()));
				o.than.add(VatCham.dat(t, o.c, 1.4, 2.8, song(), (p, luc, bam) -> danh(o, p, bam ? VatCham.nhat(0) : VatCham.nhat(luc))));
				Vec3 ngang = new Vec3(-o.h.z, 0, o.h.x);
				for (int s = -1; s <= 1; s += 2) o.suon.add(t.vat(Ve.khoi(t.w, "snow_block", o.c.subtract(o.h.scale(5)).add(ngang.scale(2.5 * s)).add(0, 2.5, 0), 4.5), song()));
				coc.add(o);
				mu(o, "snow_block");
			}
		}

		/** Chóp cọc: cam là sắp lở, xanh là đợt kế, trắng là đang yên. */
		private void mu(Coc o, String khoi) {
			if (o.mu != null) t.boVat(o.mu);
			o.mu = t.vat(Ve.khoi(t.w, khoi, o.c.add(0, 1.6, 0), 1), song());
		}

		private int hen() {
			return dot == 0 ? bao : nhip;
		}

		private Coc dang() {
			return coc.get(thu[dot]);
		}

		// ---------- Chờ lở ----------
		private boolean cho(int k) {
			int con = hen() - k;
			if (coc.size() < SO_DOT) return true;
			if (dot == 0 ? k == DUNG_XONG : k == 0) baoDot();
			if (dot == 0 && k < DUNG_XONG) return true;
			Coc o = dang();
			if (o.gay) {
				batTrut(con);
				return true;
			}
			if (con <= 0) {
				batLo();
				return true;
			}
			if (k % 3 == 0) { // bụi tuyết trôi theo hướng sẽ lở, nhanh dần
				Vec3 ngang = new Vec3(-o.h.z, 0, o.h.x);
				double v = con <= AM ? 0.9 : 0.4;
				for (int j = 0; j < 12; j++) {
					Vec3 a = tam.add(o.h.scale(TU * 0.8 + t.rnd.nextDouble() * 28)).add(ngang.scale((t.rnd.nextDouble() - 0.5) * 2 * NGANG)).add(0, 0.6, 0);
					t.w.sendParticles(ParticleTypes.CLOUD, true, true, a.x, a.y, a.z, 0, o.h.x, 0, o.h.z, v);
				}
			}
			if (k % 4 == 0) Ve.hat(t.w, Ve.bui(CAM, 1.8), o.c.add(0, 2.2, 0), 4, 0.4, 0);
			if (con == AM) {
				Ve.am(t.w, tam, SoundEvents.RAVAGER_ROAR, 2.5, 0.5);
				MdKyNuiBangCoLong.nhac(t, "Núi ầm rồi! Vào sau đá!", ChatFormatting.RED);
			}
			if (con <= AM && con % 5 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASEDRUM, 2.5, 1.3 - 0.8 * con / AM);
			else if (k % 8 == 0) Ve.am(t.w, o.c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + 0.9 * k / hen());
			return true;
		}

		/** Vệt báo của đợt: cả sân nhuốm màu tuyết, sau mỗi tảng đá là một dải xanh đúng bằng chỗ khuất. */
		private void baoDot() {
			Coc o = dang();
			xet.clear();
			cheo = new boolean[ben.length];
			int song = hen() + lauLo() + 5;
			vet.add(t.vatBao(Ve.dai(t.w, tam.add(o.h.scale(TU)), Ve.yaw(o.h), TOI - TU, NGANG * 2, l.rgb), song));
			for (int k = 0; k < da.size(); k++) if (ben[k] > 0) vet.add(t.vatBao(Ve.dai(t.w, da.get(k).add(0, 0.05, 0), Ve.yaw(o.h), DAI_KHUAT, che * 2, XANH), song));
			mu(o, "shroomlight");
			if (dot + 1 < SO_DOT) mu(coc.get(thu[dot + 1]), "sea_lantern");
			if (dot == 1) MdKyNuiBangCoLong.nhac(t, "Sườn khác sắp lở, đổi hướng núp!", ChatFormatting.AQUA);
			if (dot == SO_DOT - 1) MdKyNuiBangCoLong.nhac(t, daGay == 1 ? "Đợt cuối! Gãy cọc này là bà bị vùi" : "Đợt cuối, lớn nhất! Vào sau đá!", ChatFormatting.GOLD);
		}

		/** Chạy ngoài nhịp của trận nên chỉ ghi trạng thái, việc nặng để tick làm. */
		private void danh(Coc o, ServerPlayer p, double nhat) {
			if (don || o.gay || !t.trongTran(p)) return;
			if (pha != Pha.CHO || coc.size() < SO_DOT || dot >= SO_DOT || o != dang() || dot == 0 && nay < DUNG_XONG) {
				Chu.nhanh(p, "Cọc này đang yên, đợi nó sáng cam", ChatFormatting.GRAY);
				return;
			}
			o.ben -= nhat * suc;
			Ve.vo(t.w, o.c, Blocks.SPRUCE_LOG, 1.4, 0.8);
			Ve.hat(t.w, ParticleTypes.CRIT, o.c.add(0, 1.4, 0), 8, 0.4, 0.15);
			if (o.ben > 1e-6) {
				Chu.nhanh(p, "Cọc lung lay! Còn " + (int) Math.ceil(o.ben / suc - 1e-6) + " nhát mạnh", ChatFormatting.YELLOW);
				return;
			}
			o.gay = true;
			Chu.nhanh(p, "Cọc gãy! Tuyết đổ về phía bà!", ChatFormatting.GREEN);
		}

		// ---------- Lở quét sân ----------
		private void batLo() {
			pha = Pha.LO;
			lucMo = nay + 1;
			Coc o = dang();
			boCoc(o);
			for (int j = 0; j < SO_KHOI; j++) tuyet.add(t.vat(Ve.khoi(t.w, j % 2 == 0 ? "snow_block" : "powder_snow", o.c, 4.8), lauLo() + 5));
			xepTuyet(o, 0);
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tam, l.he.tieng(), 2, 0.5);
			Ve.am(t.w, tam, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5);
		}

		private void xepTuyet(Coc o, int k) {
			double m = matTuyet(k);
			Vec3 ngang = new Vec3(-o.h.z, 0, o.h.x), dau = tam.add(o.h.scale(m)).add(0, Math.max(0, -m - 16) * 0.5 - 0.6, 0);
			for (int j = 0; j < tuyet.size(); j++) {
				double lech = (j - (SO_KHOI - 1) / 2.0) * NGANG * 2 / SO_KHOI;
				Vec3 c = dau.add(ngang.scale(lech)).subtract(o.h.scale(1 + j % 2));
				tuyet.get(j).setPos(c.x, c.y, c.z);
				if (k % 2 == 0) Ve.hat(t.w, ParticleTypes.CLOUD, c.add(0, 1.2, 0), 4, 2.2, 0.8, 1.6, 0.06);
			}
		}

		private boolean lo(int k) {
			Coc o = dang();
			xepTuyet(o, k);
			double m = matTuyet(k);
			double[][] cho = new double[da.size()][];
			for (int j = 0; j < cho.length; j++) cho[j] = new double[] {da.get(j).x, da.get(j).z};
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p) || xet.contains(p.getUUID()) || !toi(doc(p.getX() - tam.x, p.getZ() - tam.z, o.h.x, o.h.z), m)) continue;
				xet.add(p.getUUID()); // mặt tuyết đi qua ai thì xét người ấy đúng một lần
				if (!trongVet(p.getX() - tam.x, p.getZ() - tam.z, o.h.x, o.h.z) || Math.abs(p.getY() - tam.y) > 10 || nay - gap.getOrDefault(p.getUUID(), nay) < QUEN_SAN) continue;
				int n = nup(p.getX(), p.getZ(), cho, ben, o.h.x, o.h.z, che);
				if (n >= 0) {
					cheo[n] = true;
					Ve.am(t.w, p.position(), SoundEvents.SHIELD_BLOCK, 0.8, 0.7);
					continue;
				}
				Ve.hat(t.w, ParticleTypes.SNOWFLAKE, p.position().add(0, 1, 0), 20, 0.5, 0.06);
				l.trung(t, p, dot == SO_DOT - 1 ? 1 : 0.7);
				if (don || t.xong || t.boss == null) return false; // gai giáp có thể làm boss đổi giai đoạn: chiêu đã bị cắt và dọn
				if (t.trongTran(p)) Tran.day(p, o.h.scale(0.7).add(0, 0.3, 0));
			}
			if (m < TOI) return true;
			monDa();
			return sangDot();
		}

		private void monDa() {
			int[] moi = mon(ben, cheo);
			for (int k = 0; k < moi.length; k++) {
				if (!cheo[k]) continue;
				t.boVat(hinhDa.get(k));
				Ve.vo(t.w, da.get(k), Blocks.STONE, 2, moi[k] > 0 ? 0.8 : 0.5);
				if (moi[k] > 0) hinhDa.set(k, t.vat(Ve.khoi(t.w, "cobblestone", da.get(k).add(0, -0.1, 0), 1.9), song()));
				else Ve.hat(t.w, ParticleTypes.POOF, da.get(k).add(0, 0.8, 0), 24, 0.7, 0.05);
			}
			ben = moi;
		}

		// ---------- Trút vào bà ----------
		private void batTrut(int con) {
			manh = heSo(con);
			daGay++;
			pha = Pha.TRUT;
			lucMo = nay + 1;
			Coc o = dang();
			boVet();
			boCoc(o);
			for (int j = 0; j < 3; j++) tuyet.add(t.vat(Ve.khoi(t.w, "snow_block", o.c.subtract(o.h.scale(5)).add(0, 2.5, 0), 3.2 - 0.6 * j), BAY + 5));
			Ve.am(t.w, tam, SoundEvents.RAVAGER_ROAR, 2, 0.8);
			MdKyNuiBangCoLong.nhac(t, manh > 1 ? "Đúng lúc núi ầm! Cả sườn tuyết trút vào bà!" : "Cọc gãy, tuyết trút vào bà!", ChatFormatting.GREEN);
		}

		private boolean trut(int k) {
			Coc o = dang();
			Vec3 a = o.c.subtract(o.h.scale(5)).add(0, 2.5, 0), b = t.boss.position();
			for (int j = 0; j < tuyet.size(); j++) {
				double q = Math.clamp((k - j) / (double) (BAY - 2), 0, 1);
				Vec3 c = a.lerp(b, q).add(0, 8 * q * (1 - q), 0);
				tuyet.get(j).setPos(c.x, c.y, c.z);
				if (k % 2 == 0) Ve.hat(t.w, ParticleTypes.CLOUD, c.add(0, 1, 0), 6, 0.8, 0.05);
			}
			if (k < BAY) return true;
			MdKyNuiBangCoLong.matMau(t, mauBoss * manh);
			Ve.vo(t.w, b, Blocks.SNOW_BLOCK, 3, 0.5);
			Ve.am(t.w, b, SoundEvents.IRON_GOLEM_HURT, 2, 0.6);
			Ve.hat(t.w, ParticleTypes.SNOWFLAKE, t.bung(), 50, 1.2, 0.1);
			return sangDot();
		}

		private boolean sangDot() {
			boVet();
			tuyet.forEach(t::boVat);
			tuyet.clear();
			pha = Pha.CHO;
			lucMo = nay + 1;
			if (++dot < SO_DOT) return true;
			boolean vui = daGay >= CAN_GAY;
			dut();
			if (!vui) return false;
			String loi = "Bà bị chính tuyết của mình vùi kín! Đánh đi!";
			Ve.am(t.w, t.boss.position(), SoundEvents.IRON_GOLEM_DEATH, 2, 0.6);
			if (t.pha(60, loi, null)) return false;
			MdKyNuiBangCoLong.nhac(t, loi, ChatFormatting.YELLOW);
			khuyu = nay;
			return true;
		}

		private void boVet() {
			vet.forEach(t::boVat);
			vet.clear();
		}

		private void boCoc(Coc o) {
			if (o.mu != null) t.boVat(o.mu);
			o.mu = null;
			o.than.forEach(t::boVat);
			o.than.clear();
			o.suon.forEach(t::boVat);
			o.suon.clear();
		}

		@Override
		public void dut() {
			don = true;
			khuyu = -1;
			boVet();
			tuyet.forEach(t::boVat);
			tuyet.clear();
			hinhDa.forEach(t::boVat);
			hinhDa.clear();
			coc.forEach(this::boCoc);
		}
	}
}
