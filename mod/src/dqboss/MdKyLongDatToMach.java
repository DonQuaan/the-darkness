package dqboss;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chữ ký của Địa Tâm Cổ Mẫu. Báo: các mạch quặng sáng toả ra từ tim, chia sàn thành từng múi, mỗi mạch có một nút để đập. Trong chiêu boss bọc kín, chỉ mất
 * máu khi mạch đứt. Căng: mỗi nhịp tim có mạch hoá đỏ rồi phun dọc vệt; đập đứt mạch đỏ kịp lúc thì khỏi phun và boss đau gấp đôi, nhưng mạch nào đứt thì múi
 * sàn ấy sụt tới hết chiêu. Lật kèo: đứt từ nửa số mạch thì boss quỵ; không đủ thì nhịp cuối mọi mạch còn lại cùng phun, phải đứng giữa hai vệt.
 */
final class MdKyLongDatToMach implements MoDun {
	/** Từ lúc mạch đứt tới lúc múi sàn sụt. */
	static final int SUT_BAO = 26;
	/** Đứng trong chỗ sụt quá bấy nhiêu tick mới mất máu, rồi cứ SUT_NHIP tick một lần: chạy băng qua thì không sao. */
	static final int SUT_CHO = 10, SUT_NHIP = 20;
	/** Sàn sát tim boss không bao giờ sụt; nút mạch nằm cách tim NUT khối. */
	static final double VUNG = 3, NUT = 5.5;
	/** Luôn còn bấy nhiêu mạch không ai cắt được: lúc nào cũng còn múi sàn lành. */
	static final int CON_IT_NHAT = 2;
	private static final int KHUYU = 40, SO_TAM = 6;
	private static final int DO = 0xE53935, TOI = 0x140C08;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Tim(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính. Múi k là hình thang quanh trục goc + k * 2pi / n; mọi toạ độ tính từ tim. ----------
	static double truc(int k, int n, double goc) {
		return goc + Math.PI * 2 * k / n;
	}

	/** Đang đứng trên múi k, phần sụt được. */
	static boolean trongMui(double x, double z, int k, int n, double goc, double dai) {
		double g = truc(k, n, goc), doc = x * Math.cos(g) + z * Math.sin(g), ngang = Math.abs(x * Math.sin(g) - z * Math.cos(g));
		return doc > VUNG && doc < dai && ngang < doc * Math.tan(Math.PI / n);
	}

	/** Đang đứng trên vệt phun của mạch k; rong là nửa bề ngang vệt vẽ trên sàn. */
	static boolean trongVet(double x, double z, int k, int n, double goc, double rong, double dai) {
		double g = truc(k, n, goc), doc = x * Math.cos(g) + z * Math.sin(g), ngang = Math.abs(x * Math.sin(g) - z * Math.cos(g));
		return doc > 0.5 && doc < dai && ngang < rong;
	}

	/** dem: số tick liền nhau đã đứng trong chỗ sụt, tính cả tick này. */
	static boolean anSut(int dem) {
		return dem >= SUT_CHO && (dem - SUT_CHO) % SUT_NHIP == 0;
	}

	/** Số mạch cắt được nhiều nhất, chạm mức này là boss quỵ ngay. */
	static int catHet(int n) {
		return n - CON_IT_NHAT;
	}

	/** Số mạch phải cắt để boss quỵ khi tới nhịp cuối. */
	static int canCat(int n) {
		return Math.min(catHet(n), (n + 1) / 2);
	}

	/** Boss quỵ ngay: cắt hết mức được phép, hoặc đã vào nhịp cuối mà đủ số phải cắt (kể cả mạch vừa đứt giữa nhịp ấy). */
	static boolean duQuy(int daCat, int n, boolean nhipCuoi) {
		return daCat >= (nhipCuoi ? canCat(n) : catHet(n));
	}

	/** Số mạch hoá đỏ ở nhịp thứ d; nhịp cuối thì mọi mạch còn sống. */
	static int soDo(int d, int dap, int song) {
		return d >= dap - 1 ? song : Math.max(1, Math.min(song - 1, d >= 2 ? 2 : 1));
	}

	/** Chọn so mạch còn sống để hoá đỏ; mạch vừa đỏ nhịp trước chỉ dùng lại khi thiếu. */
	static boolean[] chonDo(boolean[] song, boolean[] truoc, int so, IntUnaryOperator boc) {
		boolean[] ra = new boolean[song.length];
		for (boolean lai : new boolean[] {false, true}) {
			List<Integer> ds = new ArrayList<>();
			for (int k = 0; k < song.length; k++) if (song[k] && !ra[k] && truoc[k] == lai) ds.add(k);
			for (; so > 0 && !ds.isEmpty(); so--) ra[ds.remove(boc.applyAsInt(ds.size()))] = true;
		}
		return ra;
	}

	static int tong(int bao, int dap, int nhip) {
		return bao + dap * nhip;
	}

	// ---------- Diễn ----------
	private static final class Mach {
		final int k;
		final Vec3 nut;
		final List<Entity> hinh = new ArrayList<>();
		Entity khung;
		@Nullable Entity vet;
		double ben;
		boolean song = true;
		boolean dut;
		@Nullable ServerPlayer ai;
		int lucSut = -1;

		Mach(int k, Vec3 nut, double ben) {
			this.k = k;
			this.nut = nut;
			this.ben = ben;
		}
	}

	private static final class Tim implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, dap, nhip, n;
		private final double rong, dai, benGoc, mauBoss, hoi;
		private final List<Mach> mach = new ArrayList<>();
		private final List<Entity> sut = new ArrayList<>();
		private final Map<UUID, Integer> dem = new HashMap<>();
		private Vec3 tam = Vec3.ZERO;
		private double goc;
		private boolean[] dangDo;
		private int daCat, khuyu = -1;
		private boolean don;

		Tim(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			n = l.p.nguyen("mach");
			dap = l.p.nguyen("dap");
			nhip = l.p.nguyen("nhip");
			rong = l.p.so("rong");
			dai = l.p.so("dai");
			benGoc = l.p.so("ben");
			mauBoss = l.p.so("mau_boss");
			hoi = l.p.so("hoi");
			dangDo = new boolean[n];
		}

		@Override
		public boolean tick(int i) {
			if (don && khuyu < 0 || t.xong || t.boss == null) return false;
			if (khuyu >= 0) { // công tắc cách phá đang tắt: boss vẫn quỵ tại chỗ một lúc cho người chơi đánh
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
				return i < khuyu + KHUYU;
			}
			if (i == 0) {
				tam = Mau.nen(t, t.boss.position());
				goc = t.rnd.nextDouble() * Math.PI * 2;
				MdKyLongDatGanhVom.nhac(t, "Nó bọc kín quặng! Đập đứt mạch sáng nó mới đau, nhưng sàn chỗ đó sẽ sụt.", ChatFormatting.GOLD);
				Ve.am(t.w, tam, SoundEvents.WARDEN_HEARTBEAT, 3, 0.5);
			}
			t.batTu = Math.max(t.batTu, 2); // bọc kín quặng; tự hết sau hai tick nên bị cắt ngang cũng không phải trả lại
			if (i % 2 == 0 && i / 2 < n) moc(i / 2);
			if (i % 6 == 0) for (Mach m : mach) if (m.song) Ve.hat(t.w, Ve.bui(dangDo[m.k] ? DO : 0xFFC83D, 1.5), m.nut.add(0, 1.1, 0), 4, 0.3, 0.01);
			for (Mach m : mach) if (m.dut && m.song) cat(m, i);
			if (duQuy(daCat, n, i >= bao + (dap - 1) * nhip)) return quy(i);
			if (!xetSut(i)) {
				xoaHet();
				return false;
			}
			if (i < bao) return true;
			int d = (i - bao) / nhip, k = (i - bao) % nhip;
			if (k == 0) moNhip(d);
			veVet(i, nhip - k);
			if (k < nhip - 1) return true;
			boolean con = phun(d == dap - 1);
			if (con && d < dap - 1) return true;
			xoaHet();
			return false;
		}

		/** Mỗi hai tick mọc một mạch: ba cục quặng chìm nửa vào sàn và một nút để đập. */
		private void moc(int k) {
			double g = truc(k, n, goc);
			Vec3 nut = MdKyLongDatGanhVom.cho(t, tam, g, NUT);
			if (nut == null) nut = tam.add(Math.cos(g) * VUNG, 0, Math.sin(g) * VUNG);
			Mach m = new Mach(k, nut, benGoc);
			int song = tong(bao, dap, nhip) + 200;
			for (double r : new double[] {3.2, 0.5 * (NUT + dai), dai - 0.8}) {
				Vec3 c = Mau.nen(t, tam.add(Math.cos(g) * r, 0, Math.sin(g) * r));
				m.hinh.add(t.vatBao(Ve.khoi(t.w, "raw_gold_block", c.add(0, -0.3, 0), 0.6), song));
			}
			m.hinh.add(t.vatBao(Ve.khoi(t.w, "gold_block", nut, 0.9), song));
			m.khung = VatCham.dat(t, nut, 1.2, 1.4, song, (p, luc, bam) -> danh(m, p, MdKyLongDatGanhVom.nhat(luc, bam)));
			mach.add(m);
			Ve.duong(t.w, Ve.bui(0xFFC83D, 1.4), tam.add(0, 0.3, 0), tam.add(Math.cos(g) * dai, 0.3, Math.sin(g) * dai), 0.8);
			Ve.am(t.w, nut, SoundEvents.NOTE_BLOCK_BELL, 1.4, 0.6 + 0.1 * k);
		}

		/** Chạy ngoài nhịp của trận nên chỉ ghi trạng thái, việc nặng để tick làm. */
		private void danh(Mach m, ServerPlayer p, double nhat) {
			if (don || !m.song || m.dut) return;
			m.ben -= nhat * MdKyLongDatGanhVom.suc(t.gan.size());
			Ve.vo(t.w, m.nut, Blocks.GOLD_ORE, 1.2, 1);
			Ve.hat(t.w, ParticleTypes.CRIT, m.nut.add(0, 0.8, 0), 8, 0.3, 0.15);
			if (m.ben > 1e-6) return;
			m.dut = true;
			m.ai = p;
		}

		private void cat(Mach m, int i) {
			boolean luDo = dangDo[m.k];
			m.song = false;
			m.lucSut = i + SUT_BAO;
			dangDo[m.k] = false;
			daCat++;
			xoa(m);
			trai(m.k, 0xFFB74D, SUT_BAO);
			MdKyLongDatGanhVom.matMau(t, luDo ? mauBoss * 2 : mauBoss, m.ai);
			Ve.duong(t.w, Ve.bui(luDo ? DO : 0xFFC83D, 1.8), m.nut.add(0, 0.6, 0), t.bung(), 0.5);
			Ve.vo(t.w, m.nut, Blocks.GOLD_ORE, 2, 0.6);
			Ve.am(t.w, t.boss.position(), SoundEvents.IRON_GOLEM_HURT, 2, luDo ? 0.5 : 0.8);
			if (m.ai == null || !t.gan.contains(m.ai)) return;
			dq2nen.Chu.nhanh(m.ai, luDo ? "Đứt đúng lúc đỏ, quặng dội ngược! Chạy, sàn sắp sụt." : "Mạch đứt! Chạy, sàn sắp sụt.", ChatFormatting.GREEN);
			DlNghe.viec(t, "cat_mach", m.ai);
		}

		/** Trải tấm màu kín múi k, mỗi tấm một khoảng dọc trục; mép bậc thang lệch vùng của trongMui dưới một khối. */
		private void trai(int k, int rgb, int song) {
			double g = truc(k, n, goc), buoc = (dai - VUNG) / SO_TAM;
			Vec3 h = new Vec3(Math.cos(g), 0, Math.sin(g));
			for (int j = 0; j < SO_TAM; j++) {
				double r = VUNG + j * buoc;
				double y = Mau.nen(t, tam.add(h.scale(r + buoc / 2))).y;
				Vec3 c = tam.add(h.scale(r));
				sut.add(t.vatBao(Ve.dai(t.w, new Vec3(c.x, y, c.z), Ve.yaw(h), buoc, 2 * (r + buoc / 2) * Math.tan(Math.PI / n), rgb), song));
			}
		}

		/** Múi tới lúc thì sụt; ai đứng lâu trong múi đã sụt thì mất máu theo nhịp. Trả false nếu trận vừa hết. */
		private boolean xetSut(int i) {
			boolean co = false;
			for (Mach m : mach) {
				if (m.lucSut < 0 || i < m.lucSut) continue;
				co = true;
				double g = truc(m.k, n, goc);
				if (i == m.lucSut) {
					trai(m.k, TOI, tong(bao, dap, nhip) + 200);
					Ve.vo(t.w, m.nut, Blocks.DEEPSLATE, 2.5, 0.5);
				}
				if (i % 6 == 0) Ve.hat(t.w, Ve.bui(TOI, 2), tam.add(Math.cos(g) * dai * 0.65, 0.3, Math.sin(g) * dai * 0.65), 12, 1.8, 0.15, 1.8, 0);
			}
			if (!co) return true;
			Set<UUID> o = new HashSet<>();
			for (ServerPlayer p : t.trong(tam, dai * 1.3)) {
				double x = p.getX() - tam.x, z = p.getZ() - tam.z;
				if (mach.stream().noneMatch(m -> m.lucSut >= 0 && i >= m.lucSut && trongMui(x, z, m.k, n, goc, dai))) continue;
				o.add(p.getUUID());
				if (!anSut(dem.merge(p.getUUID(), 1, Integer::sum))) continue;
				l.trung(t, p, 0.35);
				if (don || t.xong || t.boss == null) return false;
			}
			dem.keySet().retainAll(o);
			return true;
		}

		private void moNhip(int d) {
			boolean[] song = new boolean[n];
			int con = 0;
			for (Mach m : mach) if (song[m.k] = m.song) con++;
			boolean cuoi = d == dap - 1;
			dangDo = chonDo(song, dangDo, soDo(d, dap, con), t.rnd::nextInt);
			for (Mach m : mach) {
				if (!dangDo[m.k]) continue;
				double g = truc(m.k, n, goc);
				m.vet = t.vatBao(Ve.dai(t.w, tam, Ve.yaw(new Vec3(Math.cos(g), 0, Math.sin(g))), dai, rong * 2, DO), nhip + 200);
			}
			MdKyLongDatGanhVom.nhac(t, cuoi ? "Mọi mạch sắp phun! Đứng giữa hai vệt đỏ." : "Mạch đỏ sắp phun! Đập đứt nó hoặc tránh vệt.", ChatFormatting.RED);
			Ve.am(t.w, tam, SoundEvents.WARDEN_HEARTBEAT, 3, cuoi ? 0.5 : 0.9);
		}

		/** Đốm đỏ chạy từ đầu mạch về tim, tới nơi là phun: nhìn đốm biết còn bao lâu. */
		private void veVet(int i, int con) {
			if (i % 3 == 0) for (Mach m : mach) {
				if (!m.song || !dangDo[m.k]) continue;
				double g = truc(m.k, n, goc), r = dai * con / nhip;
				Ve.hat(t.w, Ve.bui(DO, 2), tam.add(Math.cos(g) * r, 0.5, Math.sin(g) * r), 6, 0.25, 0.01);
			}
			if (con <= 20 && con % 5 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASEDRUM, 2, 1.5 - 0.04 * con);
		}

		/** Mạch đỏ nào chưa đứt thì phun dọc vệt, mỗi người trúng tối đa một lần. Trả false nếu trận vừa hết. */
		private boolean phun(boolean cuoi) {
			t.vungTay();
			int phun = 0;
			for (Mach m : mach) {
				if (!m.song || !dangDo[m.k]) continue;
				phun++;
				double g = truc(m.k, n, goc);
				Ve.duong(t.w, l.he.hat(), tam.add(Math.cos(g), 0.8, Math.sin(g)), tam.add(Math.cos(g) * dai, 0.8, Math.sin(g) * dai), 0.7);
				if (m.vet != null) t.boVat(m.vet);
				m.vet = null;
			}
			if (phun == 0) return true;
			Ve.am(t.w, tam, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.8);
			for (ServerPlayer p : t.trong(tam, dai)) {
				double x = p.getX() - tam.x, z = p.getZ() - tam.z;
				if (mach.stream().noneMatch(m -> m.song && dangDo[m.k] && trongVet(x, z, m.k, n, goc, rong, dai))) continue;
				l.trung(t, p);
				if (don || t.xong || t.boss == null) return false;
			}
			float max = t.boss.getMaxHealth(), tran = max * t.loai.tranHoi(t.gd), nay = t.boss.getHealth();
			if (!cuoi && hoi > 0 && nay < tran) t.boss.setHealth(DlBen.hoi(t, nay, Math.min(tran, nay + (float) (max * hoi * phun)))); // mạch đập trọn nhịp thì nuôi được tim
			return true;
		}

		private boolean quy(int i) {
			xoaHet();
			t.batTu = 0;
			String loi = "Mạch cạn, nó quỵ xuống lộ tim! Đánh đi!";
			Ve.am(t.w, t.boss.position(), SoundEvents.IRON_GOLEM_DEATH, 2, 0.6);
			if (t.pha(60, loi, null)) return false;
			MdKyLongDatGanhVom.nhac(t, loi, ChatFormatting.YELLOW);
			khuyu = i;
			return true;
		}

		private void xoa(Mach m) {
			m.hinh.forEach(t::boVat);
			m.hinh.clear();
			if (m.khung != null) t.boVat(m.khung);
			if (m.vet != null) t.boVat(m.vet);
			m.vet = null;
		}

		private void xoaHet() {
			don = true;
			mach.forEach(this::xoa);
			sut.forEach(t::boVat);
			sut.clear();
			Arrays.fill(dangDo, false);
		}

		@Override
		public void dut() {
			xoaHet();
			khuyu = -1;
		}
	}
}
