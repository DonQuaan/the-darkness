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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chữ ký của Lực Sĩ Gánh Vòm. Báo: các cột đá mọc quanh boss, vòm hang hiện trên đầu. Căng: vòm sập từng đợt, ai không đứng sát một cột còn nguyên thì
 * trúng; cột vừa che người bị nứt nặng, thêm một đợt nữa là vỡ vụn. Cột do người chơi đập đổ thì đá rơi trúng boss, đổ đúng lúc vòm đang xuống thì đau gấp đôi.
 * Hết cột thì chính boss là cột cuối cùng: chui sát vào nó. Lật kèo: đập đổ từ nửa số cột trở lên thì vòm đè boss khuỵu.
 */
final class MdKyLongDatGanhVom implements MoDun {
	/** Cột bị đập đổ trong bấy nhiêu tick cuối vẫn che hết đợt sập rồi mới đổ: không ai bị đồng đội rút mất chỗ núp khi đã hết đường chạy. */
	static final int GIU = 30;
	/** Vòm rơi xuống trong bấy nhiêu tick cuối của đợt; đập đổ cột đúng lúc này thì đá rơi mạnh gấp đôi. */
	static final int VOM_ROI = 14;
	/** Sau đợt cuối, chờ mảng đá cuối rơi tới boss. */
	static final int KET = 14;
	static final int TRONG = -2, DUOI_BOSS = -1;
	/** Cột dài bấy nhiêu khối, vòm treo cao và chạm thấp nhất tới đâu. */
	private static final double COT_CAO = 3, VOM_CAO = 9, VOM_THAP = 3.2;
	private static final int SO_DA = 10, BAY = 12, KHUYU = 40, QUEN_SAN = 40;
	private static final int XANH = 0xB2FF9E;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Vom(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	/** Số tick còn lại tới lúc vòm chạm đất, 1 là đúng tick sập. Phần báo cộng thẳng vào đợt đầu. */
	static int con(int i, int bao, int nhip) {
		return i < bao + nhip ? bao + nhip - i : nhip - (i - bao) % nhip;
	}

	static int tong(int bao, int dot, int nhip) {
		return bao + dot * nhip + KET;
	}

	/** Chỗ một người đang núp: chỉ số cột còn đứng che người ấy, DUOI_BOSS khi đã hết cột mà đứng sát boss, TRONG là không có gì che. Lệch 0,3 khối về phía người chơi. */
	static int nup(double x, double z, double[][] cot, boolean[] dung, double che, double xBoss, double zBoss, double cheBoss) {
		int ra = TRONG;
		double gan = che + 0.3;
		boolean con = false;
		for (int i = 0; i < cot.length; i++) {
			if (!dung[i]) continue;
			con = true;
			double xa = Math.hypot(x - cot[i][0], z - cot[i][1]);
			if (xa > gan) continue;
			gan = xa;
			ra = i;
		}
		return con ? ra : Math.hypot(x - xBoss, z - zBoss) <= cheBoss + 0.3 ? DUOI_BOSS : TRONG;
	}

	static boolean giuLai(int con) {
		return con <= GIU;
	}

	static int heSo(int con) {
		return con <= VOM_ROI ? 2 : 1;
	}

	/** Độ bền còn lại của cột vừa che người một đợt: mất hai phần ba độ bền gốc, nên cột nguyên chịu được đúng một đợt. */
	static double nut(double ben, double benGoc) {
		return ben - benGoc * 2 / 3;
	}

	/** Số cột phải đập đổ để vòm đè boss khuỵu. */
	static int canDo(int soCot) {
		return Math.max(1, (soCot + 1) / 2);
	}

	/** Sức một nhát khi đánh đông: thêm mỗi người thì cột lâu đổ thêm một nửa, để đội đông vẫn phải chọn cột. */
	static double suc(int nguoi) {
		return 1 / (1 + 0.5 * Math.max(0, nguoi - 1));
	}

	/** Độ cao của vòm so với sàn. dau: chưa sập đợt nào, vòm vẫn treo cao chứ chưa có gì để nhấc lên lại. */
	static double cao(int con, int nhip, boolean dau) {
		if (con <= VOM_ROI) {
			double k = (con - 1.0) / VOM_ROI;
			return VOM_THAP + (VOM_CAO - VOM_THAP) * k * (2 - k);
		}
		int len = nhip - con; // boss nhấc vòm lên lại trong 10 tick đầu đợt sau
		return dau || len >= 10 ? VOM_CAO : VOM_THAP + (VOM_CAO - VOM_THAP) * len / 10;
	}

	// ---------- Phần chung của hai chiêu ký tên vùng Lòng Đất ----------
	/** Boss mất một phần máu tối đa, không bao giờ chết vì việc này; người làm được đã có trong sổ công thì được ghi thêm. */
	static void matMau(Tran t, double phan, @Nullable ServerPlayer ai) {
		if (t.xong || t.boss == null || !t.boss.isAlive()) return;
		float cu = t.boss.getHealth(), moi = Math.min(cu, Math.max(1, (float) (cu - t.boss.getMaxHealth() * phan)));
		t.boss.setHealth(moi);
		if (ai != null) t.gop.computeIfPresent(ai.getUUID(), (u, st) -> st + cu - moi);
		Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 24, 0.8, 0.3);
	}

	/** Nhát của người chơi lên cột hay mạch: chuột phải không có nhịp hồi nên chỉ tính như bấm liên tục. */
	static double nhat(double luc, boolean bam) {
		return bam ? VatCham.nhat(0) : VatCham.nhat(luc);
	}

	/** Chỗ đặt vật cách tâm chừng xa khối theo góc g; null khi quanh đó không có sàn đứng được. */
	static @Nullable Vec3 cho(Tran t, Vec3 tam, double g, double xa) {
		for (double lui : new double[] {0, -1, 1, -2}) {
			Vec3 c = Mau.nen(t, tam.add(Math.cos(g) * (xa + lui), 0, Math.sin(g) * (xa + lui)));
			if (Math.abs(c.y - tam.y) < 3 && Ve.dungDuoc(t.w, c)) return c;
		}
		return null;
	}

	static void nhac(Tran t, String loi, ChatFormatting mau) {
		for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, mau);
	}

	// ---------- Diễn ----------
	private static final class Cot {
		final Vec3 c;
		final List<Entity> hinh = new ArrayList<>();
		Entity khung;
		double ben;
		boolean dung = true;
		/** Đã bị người chơi đập đổ, đang chờ tick xử lý; manh: đá rơi mạnh gấp mấy. */
		boolean gay;
		int manh;
		@Nullable ServerPlayer ai;
		int lucDo = -1;

		Cot(Vec3 c, double ben) {
			this.c = c;
			this.ben = ben;
		}
	}

	private static final class Vom implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, dot, nhip, soCot;
		private final double xa, che, benGoc, mauBoss;
		private final List<Cot> cot = new ArrayList<>();
		private final List<Entity> da = new ArrayList<>();
		private final List<double[]> choDa = new ArrayList<>();
		private final Map<UUID, Integer> gap = new HashMap<>();
		private Vec3 tam = Vec3.ZERO;
		private double goc;
		private int daDo, khuyu = -1;
		private boolean don;

		Vom(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			dot = l.p.nguyen("dot");
			nhip = l.p.nguyen("nhip");
			soCot = l.p.nguyen("cot");
			xa = l.p.so("xa");
			che = l.p.so("che");
			benGoc = l.p.so("ben");
			mauBoss = l.p.so("mau_boss");
		}

		@Override
		public boolean tick(int i) {
			if (don && khuyu < 0 || t.xong || t.boss == null) return false;
			if (khuyu >= 0) { // công tắc cách phá đang tắt: boss vẫn khuỵu tại chỗ một lúc cho người chơi đánh
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
				return i < khuyu + KHUYU;
			}
			if (i == 0) {
				tam = Mau.nen(t, t.boss.position());
				goc = t.rnd.nextDouble() * Math.PI * 2;
				nhac(t, "Núp sát cột! Đập đổ cột thì đá rơi trúng nó.", ChatFormatting.GOLD);
				Ve.am(t.w, tam, SoundEvents.WARDEN_ROAR, 2, 0.6);
			}
			for (ServerPlayer p : t.gan) gap.putIfAbsent(p.getUUID(), i);
			moc(i);
			if (i < bao + dot * nhip) {
				int con = con(i, bao, nhip);
				veVom(i, con);
				xetCot(i, con);
				if (con == 1 && !sap(i, i >= bao + (dot - 1) * nhip)) {
					xoaHet();
					return false;
				}
			}
			for (Cot c : cot) if (c.lucDo >= 0) bay(c, i - c.lucDo);
			return i < tong(bao, dot, nhip) || ket(i);
		}

		/** Mỗi hai tick mọc một cột, rồi mỗi tick một tảng của vòm: không dồn việc tạo vật vào một nhịp. */
		private void moc(int i) {
			if (i % 2 == 0 && i / 2 < soCot) {
				Vec3 c = cho(t, tam, goc + Math.PI * 2 * (i / 2) / soCot, xa);
				if (c == null) return;
				Cot o = new Cot(c, benGoc);
				for (int y = 0; y < COT_CAO; y++) o.hinh.add(t.vatBao(Ve.khoi(t.w, "polished_deepslate", c.add(0, y, 0), 1), tong(bao, dot, nhip) + 200));
				o.khung = VatCham.dat(t, c, 1.3, COT_CAO, tong(bao, dot, nhip) + 200, (p, luc, bam) -> danh(o, p, nhat(luc, bam)));
				cot.add(o);
				Ve.vo(t.w, c, Blocks.DEEPSLATE, 1.6, 0.6);
				Ve.hat(t.w, ParticleTypes.CLOUD, c.add(0, 0.3, 0), 10, 0.5, 0.05);
			}
			int k = i - soCot * 2;
			if (k < 0 || k >= SO_DA) return;
			double g = goc + k * 2.4, r = 2.5 + 9 * Math.sqrt((k + 0.5) / SO_DA);
			choDa.add(new double[] {Math.cos(g) * r, Math.sin(g) * r});
			da.add(t.vat(Ve.khoi(t.w, k % 3 == 0 ? "tuff" : "cobbled_deepslate", tam.add(Math.cos(g) * r, VOM_CAO, Math.sin(g) * r), 2.4), tong(bao, dot, nhip) + 200));
		}

		/** Chạy ngoài nhịp của trận nên chỉ ghi trạng thái, việc nặng để tick làm. */
		private void danh(Cot c, ServerPlayer p, double nhat) {
			if (don || !c.dung) return;
			if (c.gay) {
				Ve.am(t.w, c.c, SoundEvents.ANVIL_LAND, 0.4, 1.8);
				return;
			}
			c.ben -= nhat * suc(t.gan.size()); // tính theo số người còn đứng: đồng đội gục hết thì người cuối vẫn đập kịp
			Ve.vo(t.w, c.c, Blocks.DEEPSLATE, 1.2, 0.8);
			Ve.hat(t.w, ParticleTypes.CRIT, c.c.add(0, 1.3, 0), 8, 0.4, 0.15);
			if (c.ben > 1e-6) return;
			c.gay = true;
			c.ai = p;
		}

		private void veVom(int i, int con) {
			if (i % 2 == 0) {
				double y = cao(con, nhip, i < bao + nhip);
				for (int k = 0; k < da.size(); k++) da.get(k).setPos(tam.x + choDa.get(k)[0], tam.y + y, tam.z + choDa.get(k)[1]);
			}
			if (i % 4 == 0) {
				boolean conCot = false;
				for (Cot c : cot) if (c.dung) {
					conCot = true;
					Ve.vong(t.w, Ve.bui(c.gay ? 0xFFFFFF : c.ben < benGoc * 0.5 ? 0xFFB74D : XANH, 1.5), c.c, che);
				}
				if (!conCot && i > soCot * 2) Ve.vong(t.w, Ve.bui(XANH, 1.9), t.boss.position(), cheBoss());
				for (ServerPlayer p : t.gan) Ve.hat(t.w, Ve.bui(l.rgb, 1.2), p.position().add(0, 3, 0), con <= GIU ? 8 : 3, 1.5, 0.3, 1.5, 0);
			}
			if (con == GIU) {
				boolean conCot = cot.stream().anyMatch(c -> c.dung);
				nhac(t, conCot ? "Vòm sắp sập! Vào sát một cột." : "Hết cột rồi! Chui sát vào chân nó.", ChatFormatting.RED);
				Ve.am(t.w, tam, SoundEvents.RAVAGER_ROAR, 2, 0.5);
			}
			if (con <= GIU && con % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASEDRUM, 2.5, 1.4 - 0.8 * con / GIU);
		}

		private double cheBoss() {
			return t.boss.getBbWidth() / 2 + che;
		}

		private void xetCot(int i, int con) {
			for (Cot c : cot) {
				if (!c.dung || !c.gay) continue;
				if (c.manh == 0) c.manh = heSo(con);
				if (!giuLai(con)) doCot(c, i);
			}
		}

		/** Vòm chạm đất. Trả false nếu trận hết hoặc chiêu bị cắt giữa chừng. */
		private boolean sap(int i, boolean cuoi) {
			double[][] cho = new double[cot.size()][];
			boolean[] dung = new boolean[cot.size()], cheo = new boolean[cot.size()];
			for (int k = 0; k < cho.length; k++) {
				cho[k] = new double[] {cot.get(k).c.x, cot.get(k).c.z};
				dung[k] = cot.get(k).dung;
			}
			Vec3 b = t.boss.position();
			double cheBoss = cheBoss();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tam, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5);
			for (double r = 3; r <= 12; r += 3) Ve.vong(t.w, ParticleTypes.CLOUD, tam, r);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p) || i - gap.getOrDefault(p.getUUID(), i) < QUEN_SAN) continue; // vừa vào sân, chưa kịp thấy báo
				int o = nup(p.getX(), p.getZ(), cho, dung, che, b.x, b.z, cheBoss);
				if (o >= 0) cheo[o] = true;
				if (o != TRONG) {
					Ve.am(t.w, p.position(), SoundEvents.SHIELD_BLOCK, 0.8, 0.7);
					continue;
				}
				Ve.hat(t.w, l.he.hat(), p.position().add(0, 1, 0), 16, 0.5, 0.05);
				l.trung(t, p, cuoi ? 1 : 0.7);
				if (don || t.xong || t.boss == null) return false; // gai giáp có thể làm boss đổi giai đoạn: chiêu đã bị cắt và dọn, đừng dựng thêm hình
			}
			for (int k = 0; k < cheo.length; k++) {
				Cot c = cot.get(k);
				if (!c.dung) continue;
				if (c.gay) {
					doCot(c, i);
					continue;
				}
				if (!cheo[k]) continue;
				c.ben = nut(c.ben, benGoc);
				if (c.ben > 1e-6) nutHinh(c);
				else { // tự vỡ vì sức nặng: đá vụn tại chỗ, boss không đau
					c.dung = false;
					xoa(c);
					Ve.hat(t.w, ParticleTypes.POOF, c.c.add(0, 1.2, 0), 24, 0.5, 0.06);
					Ve.vo(t.w, c.c, Blocks.DEEPSLATE, 2, 0.5);
				}
			}
			return true;
		}

		private void nutHinh(Cot c) {
			c.hinh.forEach(t::boVat);
			c.hinh.clear();
			for (int y = 0; y < COT_CAO; y++) c.hinh.add(t.vatBao(Ve.khoi(t.w, "cracked_deepslate_bricks", c.c.add(0, y, 0), 0.92), tong(bao, dot, nhip) + 200));
			Ve.vo(t.w, c.c, Blocks.DEEPSLATE_BRICKS, 2, 0.6);
		}

		private void doCot(Cot c, int i) {
			c.dung = false;
			c.lucDo = i;
			daDo++;
			if (c.khung != null) t.boVat(c.khung);
			Ve.vo(t.w, c.c, Blocks.DEEPSLATE, 2, 0.6);
			if (c.ai != null && t.gan.contains(c.ai)) {
				if (c.manh > 1) Chu.nhanh(c.ai, "Đúng lúc! Cả mảng vòm rơi trúng nó.", ChatFormatting.GREEN);
				DlNghe.viec(t, "do_cot", c.ai);
			}
		}

		/** Thân cột văng cầu vồng tới boss trong BAY tick. */
		private void bay(Cot c, int k) {
			if (k > BAY || c.hinh.isEmpty()) return;
			Vec3 b = t.boss.position();
			double q = (double) k / BAY;
			for (int y = 0; y < c.hinh.size(); y++) {
				Vec3 v = c.c.add(0, y, 0).lerp(b.add(0, 1 + 0.6 * y, 0), q).add(0, 12 * q * (1 - q), 0);
				c.hinh.get(y).setPos(v.x, v.y, v.z);
			}
			if (k < BAY) return;
			xoa(c);
			matMau(t, mauBoss * c.manh, c.ai);
			Ve.vo(t.w, b, Blocks.DEEPSLATE, 2, 0.7);
			Ve.am(t.w, b, SoundEvents.IRON_GOLEM_HURT, 2, 0.6);
		}

		/** Mọi mảng đá đã rơi xong: đủ cột đổ thì boss khuỵu. Trả true khi còn phải đứng khuỵu bằng chính chiêu này. */
		private boolean ket(int i) {
			for (Cot c : cot) if (c.dung && c.gay) { // đập đổ sau đợt sập cuối vẫn được tính
				c.manh = 1;
				doCot(c, i);
				matMau(t, mauBoss, c.ai);
			}
			boolean du = !cot.isEmpty() && daDo >= canDo(cot.size());
			xoaHet();
			if (!du) return false;
			Ve.am(t.w, t.boss.position(), SoundEvents.IRON_GOLEM_DEATH, 2, 0.6);
			String loi = "Vòm đè lên vai, nó khuỵu rồi! Đánh đi!";
			if (t.pha(60, loi, null)) return false;
			nhac(t, loi, ChatFormatting.YELLOW);
			khuyu = i;
			return true;
		}

		private void xoa(Cot c) {
			c.hinh.forEach(t::boVat);
			c.hinh.clear();
			if (c.khung != null) t.boVat(c.khung);
		}

		private void xoaHet() {
			don = true;
			cot.forEach(this::xoa);
			da.forEach(t::boVat);
			da.clear();
		}

		@Override
		public void dut() {
			xoaHet();
			khuyu = -1;
		}
	}
}
