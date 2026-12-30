package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.KhoiTam;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Mời Vào Tường: đứng trước tường hay cột, chờ boss lao tới rồi né; nó đâm vào khối đặc thì choáng. Boss không biết lao thì cứ 30 giây tự húc một lượt. */
final class CpDuTuong implements CachPha {
	static final double NOI = 0.4;
	static final double CACH_COT = 9;
	private static final int CAO_COT = 3;
	/** Số cột tự dựng, chia đều bốn góc chéo quanh tâm. */
	private static final int SO_COT = 4;
	/** Trong 24 hướng quanh sân mà ít hơn chừng này hướng có tường, đếm thẳng khối của luật sân cũng không đủ, thì coi là sân trống. */
	static final int IT_NHAT = 4;
	private static final int HUONG = 24;
	/** Đầu chiêu boss còn đứng ngắm, đà cũ lúc đi bộ không tính. */
	private static final int BO_DAU = 5;
	private static final double TOC_LAO = 0.2;
	private static final int CACH_HUC = 600;
	private static final double DAI_HUC = 16;
	private static final int TICK_HUC = 24;
	private static final int TICK_PHANH = 12;
	/** Dò lên tối đa chừng này khối để tìm đỉnh của bức tường boss vừa chạm. */
	private static final int CAO_DO = 4;
	/** Sân vốn có tường thì cứ chừng này tick đếm lại một lần. */
	private static final int DEM_LAI = 200;
	private static final Set<String> KHUON = Set.of("lao", "bo_nhao");

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Du(t, p.nguyen("choang"));
	}

	/** Hạt vụn của một loại khối. */
	static ParticleOptions vun(Block b) {
		return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState());
	}

	/** Ở giai đoạn gd boss có chiêu lao hay bổ nhào không, kể cả nằm trong chiêu ghép. */
	static boolean coLao(@Nullable JsonObject boss, int gd) {
		if (boss == null) return false;
		for (JsonObject c : Json2.ds(boss, "chieu")) {
			if (Json2.nguyen(c, "gd", 1) > gd) continue;
			if (KHUON.contains(Json2.chu(c, "modun", "")) || c.has("ghep") && Json2.dsChu(c, "ghep").stream().anyMatch(KHUON::contains)) return true;
		}
		return false;
	}

	/** Hộp của boss kéo dài thêm NOI khối theo hướng đi ngang. */
	static AABB noi(AABB b, Vec3 huong) {
		Vec3 h = huong.horizontal();
		return h.lengthSqr() < 1e-6 ? b : b.expandTowards(h.normalize().scale(NOI));
	}

	/** Khối chiếm từ day tới mat (độ cao) có phải tường với boss đứng ở chan, cao cao không: phải nhô lên ít nhất một khối và chạm thân. */
	static boolean laTuong(double day, double mat, double chan, double cao) {
		return mat >= chan + 0.95 && day < chan + cao - 0.05;
	}

	/**
	 * Đỉnh của chồng khối liền nhau có khối thấp nhất ở lớp y. lop trả {đáy, đỉnh} trong ô của khối thứ k kể từ đó, null là ô trống.
	 * Phải dò cả chồng: thân boss bay thấp chỉ chạm một lớp, xét riêng lớp ấy thì cột cao vẫn bị coi là bậc thềm.
	 */
	static double dinhChong(int y, IntFunction<double @Nullable []> lop) {
		double mat = y + lop.apply(0)[1];
		for (int k = 1; k < CAO_DO; k++) {
			double[] h = lop.apply(k);
			if (h == null || mat < y + k - 1e-6 || h[0] > 1e-6) break;
			mat = y + k + h[1];
		}
		return mat;
	}

	private static double @Nullable [] lop(Tran t, BlockPos o) {
		var h = t.w.getBlockState(o).getCollisionShape(t.w, o);
		return h.isEmpty() ? null : new double[] {h.min(Direction.Axis.Y), h.max(Direction.Axis.Y)};
	}

	static boolean thieuTuong(int soHuong) {
		return soHuong < IT_NHAT;
	}

	/** Các ô này gom thành mấy vật chắn: ô kề nhau, kể cả kề chéo, là một vật. Dò theo tia thì lọt cột rộng một khối nên khối của luật sân phải đếm thẳng. */
	static int demVat(Collection<BlockPos> o) {
		Set<BlockPos> con = new HashSet<>();
		for (BlockPos x : o) con.add(new BlockPos(x.getX(), 0, x.getZ()));
		int n = 0;
		for (; !con.isEmpty(); n++) {
			List<BlockPos> hang = new ArrayList<>(List.of(con.iterator().next()));
			con.remove(hang.getFirst());
			while (!hang.isEmpty()) {
				BlockPos x = hang.removeLast();
				for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (con.remove(x.offset(dx, 0, dz))) hang.add(x.offset(dx, 0, dz));
			}
		}
		return n;
	}

	/**
	 * Dựng cột ở o thì thân boss rộng rong có còn lối ra không. daCo: khối tạm và cột đang có; tam: giữa sân. Thường thì cột phải hở đủ với mọi khối.
	 * Sân chỉ có sàn treo (sanTreo) thì khe giữa hai sàn quá hẹp cho luật ấy: cột được đứng sát đúng một sàn, vì khe bên kia vẫn đủ rộng nên không
	 * khép thành vòng, miễn là từ giữa sân boss lao thẳng tới cột được mà không quệt sàn.
	 */
	static boolean choDuoc(BlockPos o, List<BlockPos> daCo, double rong, boolean sanTreo, Vec3 tam) {
		List<BlockPos> sat = daCo.stream().filter(x -> LsCotSup.khe(o, x) < LsCotSup.loiDi(rong)).toList();
		return sanTreo ? demVat(sat) <= 1 && laoThong(o, daCo, rong, tam) : sat.isEmpty();
	}

	/** Thân vuông rộng rong đi thẳng từ tam tới lúc chạm cột ở o: không quệt khối nào trong daCo. */
	private static boolean laoThong(BlockPos o, List<BlockPos> daCo, double rong, Vec3 tam) {
		Vec3 toi = Vec3.atBottomCenterOf(o).subtract(tam).horizontal();
		int buoc = Mth.ceil(toi.length() * 4);
		for (int i = 0; i <= buoc; i++) {
			double x = tam.x + toi.x * i / buoc, z = tam.z + toi.z * i / buoc;
			for (BlockPos c : daCo) if (cham(c, x, z, rong)) return false;
			if (cham(o, x, z, rong)) return true;
		}
		return true;
	}

	private static boolean cham(BlockPos c, double x, double z, double rong) {
		return Math.max(Math.abs(c.getX() + 0.5 - x), Math.abs(c.getZ() + 0.5 - z)) < rong / 2 + 0.5;
	}

	private static @Nullable BlockPos khoiCham(Tran t, AABB b, double chan) {
		if (!Ve.nap(t.w, b.minX, b.minZ) || !Ve.nap(t.w, b.maxX, b.maxZ) || !Ve.nap(t.w, b.minX, b.maxZ) || !Ve.nap(t.w, b.maxX, b.minZ)) return null;
		for (BlockPos o : BlockPos.betweenClosed(Mth.floor(b.minX), Mth.floor(chan + 0.01), Mth.floor(b.minZ), Mth.floor(b.maxX), Mth.floor(b.maxY - 0.05), Mth.floor(b.maxZ))) {
			var h = t.w.getBlockState(o).getCollisionShape(t.w, o);
			if (h.isEmpty() || !laTuong(o.getY() + h.min(Direction.Axis.Y), dinhChong(o.getY(), k -> lop(t, o.above(k))), chan, b.maxY - chan)) continue;
			for (AABB x : h.toAabbs()) if (x.move(o).intersects(b)) return o.immutable();
		}
		return null;
	}

	private static final class Cot {
		final BlockPos chan;
		boolean vo;

		Cot(BlockPos chan) {
			this.chan = chan;
		}
	}

	private static final class Du implements Dang {
		private final Tran t;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(60);
		private final Set<UUID> daNhac = new HashSet<>();
		/** Chủ riêng của mấy cái cột: luật sân gỡ khối của nó thì cột vẫn còn, và ngược lại. */
		private final UUID chu = UUID.randomUUID();
		private final List<Cot> cot = new ArrayList<>();
		/** Những góc chưa dựng được cột vì sẽ bịt lối của boss: khi cột của luật sân đổ bớt thì dựng bù. */
		private final Set<Integer> gocCho = new HashSet<>();
		private int canCot;
		private int nay;
		/** Số khuôn lao, bổ nhào đang chạy (chiêu ghép có thể hai). */
		private int dangLao;
		private int tuMo;
		/** Khuôn lao tự kết thúc đúng lúc đâm tường, nên xét thêm vài tick sau đó. */
		private int conXet;
		private @Nullable Vec3 truoc;
		private @Nullable Vec3 huong;
		private int huongCu;
		private int lucHuc = CACH_HUC;
		private boolean dangHuc;
		private int gdDaXet = -1;
		private boolean biLao;

		Du(Tran t, int choang) {
			this.t = t;
			this.choang = choang;
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null) {
				truoc = null;
				return;
			}
			theoDa();
			if (t.gan.isEmpty()) return;
			nay++;
			tuMo++;
			boolean mo = sp.duoc(nay, t.mienChoang);
			if (nay >= 40 && nay % 20 == 0 && !sp.het()) nhipCot(mo);
			if (mo) {
				CpCanDu.nhac(t, daNhac, p -> "Đứng trước " + (cot.isEmpty() ? "tường" : "cột") + ", đợi nó lao tới rồi né cho nó đâm vào!");
				if (dangLao > 0 && tuMo > BO_DAU || dangHuc || conXet > 0) xet();
				else if (nay >= lucHuc) tuHuc();
			}
			if (conXet > 0) conXet--;
		}

		/** Nhớ hướng boss vừa lao: lúc đụng tường nó đứng khựng nên phải lấy hướng của mấy tick trước. */
		private void theoDa() {
			Vec3 b = t.boss.position();
			Vec3 di = truoc == null ? Vec3.ZERO : b.subtract(truoc);
			truoc = b;
			huongCu++;
			double toc = di.horizontal().length();
			if (toc < TOC_LAO || toc > 4 || di.y > 0.2) return; // đang bay lên lấy đà thì chưa phải lao
			huong = di.horizontal().normalize();
			huongCu = 0;
		}

		private void xet() {
			if (huong == null || huongCu > 3) return;
			if (nay % 2 == 0) Ve.hat(t.w, Ve.bui(0xFFD54F, 1.6), t.boss.position().add(0, 0.6, 0), 4, 0.4, 0);
			BlockPos o = khoiCham(t, noi(t.boss.getBoundingBox(), huong), t.boss.getY());
			if (o == null) return;
			BlockState k = t.w.getBlockState(o);
			Vec3 c = Vec3.atCenterOf(o);
			if (!t.pha(choang, t.loai.ten + " đâm sầm vào tường, choáng rồi!", null)) return;
			sp.xong(nay, 0);
			lucHuc = Math.max(lucHuc, nay + CACH_HUC);
			conXet = 0;
			Ve.hat(t.w, vun(k.getBlock()), c, 40, 0.6, 0.15);
			Ve.vo(t.w, c, k.getBlock(), 2, 0.7);
			Ve.am(t.w, c, SoundEvents.ANVIL_LAND, 1.5, 0.5);
			for (Cot x : cot) if (!x.vo && x.chan.getX() == o.getX() && x.chan.getZ() == o.getZ()) doCot(x);
		}

		@Override
		public void chieu(String modun, boolean mo) {
			if (!KHUON.contains(modun)) return;
			if (mo) {
				dangLao++;
				tuMo = 0;
				huong = null;
			} else {
				if (dangLao > 0) dangLao--;
				if (dangLao == 0) conXet = 2;
			}
		}

		// ---------- Cột ----------
		private void nhipCot(boolean mo) {
			// tường lúc đầu đủ dùng vẫn có thể sập (cot_sup) hay bị gỡ khi đổi luật sân: đếm lại để còn dựng cột riêng
			if (canCot == 0 || canCot < 0 && nay % DEM_LAI == 0) {
				canCot = thieuTuong(demTuong()) ? 1 : -1;
				if (canCot > 0) for (int i = 0; i < SO_COT; i++) gocCho.add(i);
				if (canCot > 0) dungCho();
			} else if (!gocCho.isEmpty() && nay % DEM_LAI == 0 && thieuTuong(demTuong())) dungCho();
			for (Cot x : cot) {
				if (x.vo) continue;
				dungCot(x);
				if (mo) Ve.vong(t.w, Ve.bui(0xFFD54F, 1.2), Vec3.atBottomCenterOf(x.chan), 1);
			}
		}

		/** Thử dựng cột ở các góc còn chờ. Khối tạm của trận (cột, gò, sàn cao) mà quá sát thì góc ấy đợi tiếp. */
		private void dungCho() {
			boolean truoc = cot.isEmpty();
			gocCho.removeIf(i -> timCot(Math.PI / 4 + Math.PI * 2 / SO_COT * i));
			if (truoc && !cot.isEmpty()) daNhac.clear(); // ai đã nghe câu "đứng trước tường" thì được chỉ lại là giờ đứng trước cột
		}

		/** Khối của luật sân đứng trên đất là tường húc được; sàn treo trên cao thì không tính. */
		private int demKhoiTam() {
			return demVat(KhoiTam.cacO(t.id).stream().filter(o -> Math.abs(o.getY() - t.nha.y) < 6 && !KhoiTam.la(t.w, o.below()) && Ve.ran(t.w, o.getX() + 0.5, o.getY() - 0.5, o.getZ() + 0.5)).toList());
		}

		private int demTuong() {
			int n = demKhoiTam();
			if (!thieuTuong(n)) return n;
			n = 0;
			for (int i = 0; i < HUONG; i++) for (int r = 5; r <= 14; r++) {
				Vec3 c = CpCanDu.choVong(t.nha, i, HUONG, 0, r);
				if (!Ve.ran(t.w, c.x, t.nha.y + 1.2, c.z)) continue;
				n++;
				break;
			}
			return n;
		}

		/** Chỗ đẹp nhất là cách tâm 9 khối; vướng thì nhích vào hoặc ra một chút. false: chỗ nào cũng bịt lối của boss, lát nữa thử lại. */
		private boolean timCot(double goc) {
			double r = Math.min(CACH_COT, t.banKinh() - 3);
			List<BlockPos> daCo = KhoiTam.cacO(t.id);
			for (Cot x : cot) if (!x.vo) daCo.add(x.chan);
			double rong = LsCotSup.rongDi(t);
			boolean sat = false, sanTreo = demKhoiTam() == 0;
			for (double lech : new double[] {0, -1, 1, -2, -3}) {
				Vec3 c = Ve.tren(t.w, CpCanDu.choVong(t.nha, 0, 1, goc, r + lech));
				if (!Ve.ran(t.w, c.x, c.y - 0.2, c.z) || Ve.ran(t.w, c.x, c.y + 0.6, c.z) || Ve.ran(t.w, c.x, c.y + 1.6, c.z) || Ve.ran(t.w, c.x, c.y + 2.6, c.z)) continue;
				BlockPos o = BlockPos.containing(c.x, c.y + 0.01, c.z);
				if (!choDuoc(o, daCo, rong, sanTreo, t.nha)) {
					sat = true;
					continue;
				}
				cot.add(new Cot(o));
				return true;
			}
			return !sat;
		}

		/** Đặt những bậc còn thiếu; có người hoặc boss đang đứng đó thì để lần sau. */
		private void dungCot(Cot x) {
			boolean thieu = false;
			for (int i = 0; i < CAO_COT; i++) thieu |= !KhoiTam.la(t.w, x.chan.above(i));
			AABB hop = new AABB(x.chan).expandTowards(0, CAO_COT - 1, 0).inflate(0.3);
			if (!thieu || hop.intersects(t.boss.getBoundingBox()) || t.w.players().stream().anyMatch(p -> hop.intersects(p.getBoundingBox()))) return;
			boolean moc = false;
			for (int i = 0; i < CAO_COT; i++) moc |= KhoiTam.dat(t.w, x.chan.above(i), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 6000, chu);
			if (!moc) return; // ô vướng bông hoa, ngọn đuốc hoặc hết suất khối tạm: đừng kêu mỗi giây một lần
			Ve.hat(t.w, vun(Blocks.CHISELED_STONE_BRICKS), Vec3.atBottomCenterOf(x.chan), 20, 0.5, 0.1);
			Ve.vo(t.w, Vec3.atBottomCenterOf(x.chan), Blocks.STONE, 1.2, 0.7);
		}

		private void doCot(Cot x) {
			x.vo = true;
			for (int i = 0; i < CAO_COT; i++) {
				KhoiTam.go(t.w, x.chan.above(i));
				Ve.hat(t.w, vun(Blocks.CHISELED_STONE_BRICKS), Vec3.atCenterOf(x.chan.above(i)), 25, 0.4, 0.1);
			}
		}

		// ---------- Tự húc ----------
		private void tuHuc() {
			if (gdDaXet != t.gd) {
				gdDaXet = t.gd;
				biLao = coLao(Kho2.mot("boss", t.loai.ma), t.gd);
			}
			if (biLao || t.dang != null || t.thu || t.batTu > 0 || t.dangChoang() || t.choangTho > 0 || t.dangAn() || t.muc == null) return;
			lucHuc = nay + CACH_HUC;
			t.raChieu(new Chieu("Húc Thẳng", 1, false, x -> new Huc()));
		}

		private final class Huc implements Chieu.Dien {
			private final int bao = Mau.bao(t, 24);
			private final Set<UUID> da = new HashSet<>();
			private Vec3 h = Vec3.ZERO;
			private Vec3 tu = Vec3.ZERO;

			@Override
			public boolean tick(int i) {
				Vec3 b = t.boss.position();
				double rong = t.boss.getBbWidth() / 2;
				if (i == 0) {
					if (t.muc == null) return false;
					tu = b;
					boolean bo = t.loai.kieu == LoaiBoss.Kieu.BO;
					h = bo ? Mau.huong(b, t.muc.position()) : t.muc.position().subtract(b).normalize();
					if (bo) t.vatBao(Ve.dai(t.w, b, Ve.yaw(h), DAI_HUC, rong * 2, t.loai.rgb), bao + TICK_HUC);
					Ve.am(t.w, b, SoundEvents.WARDEN_ANGRY, 1.2, 1.2);
				}
				t.nhinVe(b.add(h));
				if (i < bao) {
					if (i % 4 == 0) Ve.duong(t.w, Ve.bui(t.loai.rgb, 1.5), b.add(0, 0.6, 0), b.add(h.scale(DAI_HUC)).add(0, 0.6, 0), 1);
					if (i % 6 == 0) Ve.am(t.w, b, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.1 * i / bao);
					return true;
				}
				if (i == bao) {
					t.vungTay();
					Ve.am(t.w, b, SoundEvents.RAVAGER_ROAR, 1.3, 1.1);
				}
				if (i >= bao + TICK_HUC || b.distanceTo(tu) >= DAI_HUC || Mau.toiMep(t, h, 0.9)) {
					ngung();
					return false;
				}
				dangHuc = true;
				t.luot(b.add(h.scale(8)), 0.9);
				for (ServerPlayer p : List.copyOf(t.gan)) {
					Vec3 v = p.position().subtract(t.boss.position());
					if (v.horizontal().length() > rong + 0.5 || v.y < -2 || v.y > t.boss.getBbHeight() + 0.5 || !da.add(p.getUUID())) continue;
					if (t.danh(p, t.loai.chem, false)) Tran.day(p, h.horizontal().scale(0.8).add(0, 0.4, 0));
					if (t.xong || t.boss == null) return false; // gai giáp hạ boss ngay trong đòn
				}
				return true;
			}

			@Override
			public void dut() {
				ngung();
			}

			/** Luot giữ đà qua các lần gọi: xả hết, kẻo lượt húc sau xuất phát lệch theo hướng cũ. Boss đứng yên trong lúc xả, không trượt qua chỗ cột vừa đổ. */
			private void ngung() {
				if (!dangHuc) return;
				dangHuc = false;
				conXet = 2;
				if (t.xong || t.boss == null) return;
				t.nenRieng(k -> {
					if (t.boss == null) return false;
					Vec3 cho = t.boss.position();
					t.luot(cho, 0);
					t.boss.setPos(cho);
					return k < TICK_PHANH;
				});
			}
		}

		@Override
		public void don() {
			KhoiTam.go(chu);
			cot.clear();
			dangHuc = false;
			dangLao = conXet = 0;
		}
	}
}
