package dq2congtrinh;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2nen.loi.TuiRut;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Kiểu "san_boss": đốt đủ bốn bệ lửa thì một con boss của vùng ra sân; hạ được là xong. Boss bỏ đi thì lửa tắt, đốt lại từ đầu. */
public final class ViecBoss implements KieuViec, Goi2 {
	private static final String SO_GAP = "ctviec_boss";
	private static final int BE = 4;
	/** Dò chỗ boss ra cách giữa bốn bệ nhiều nhất chừng này ô mỗi chiều. */
	private static final int LECH = 12;
	/** Con bơi trồi lên ngoài biển: xa giữa sân nhiều nhất chừng này ô (sân của boss rộng 48), mặt nước lệch mặt sân nhiều nhất CAO_BIEN khối. */
	static final int XA_BIEN = 40, CAO_BIEN = 6;
	/** Khối nước trống phải có quanh chỗ ra: vuông 2 x NUA_BIEN + 1 ô, sâu SAU_BIEN ô. Con bơi to nhất rộng và cao chừng 4,6 khối. */
	static final int NUA_BIEN = 4, SAU_BIEN = 8;
	static final int KHONG_BIEN = Integer.MIN_VALUE;
	/** Các cột lệch so với giữa sân, gần trước xa sau. */
	private static final List<int[]> COT_BIEN = cotBien();
	private static final List<String> HUONG = List.of("bắc", "đông bắc", "đông", "đông nam", "nam", "tây nam", "tây", "tây bắc");

	@Override
	public void dangKy() {
		KieuViec.SO.put("san_boss", this);
	}

	@Override
	public Phien mo(Cho c, ServerPlayer nguoiDau) {
		return new Dien(c);
	}

	// ---------- Phần thuần ----------
	/** Máy trạng thái của sân, mỗi nhịp 10 tick. */
	static final class May {
		enum Buoc { THAP, GOI, DANH, XONG }

		/** Đủ lửa rồi 3 giây sau boss mới ra; gọi hụt thì 5 giây thử lại, hụt lần thứ 6 thì tắt lửa. */
		static final int CHO_RA = 6, CHO_LAI = 10, LAN_THU = 6;
		private final boolean[] sang = new boolean[BE];
		private Buoc buoc = Buoc.THAP;
		private int cho, lan;

		Buoc buoc() {
			return buoc;
		}

		boolean sang(int i) {
			return sang[i];
		}

		int soSang() {
			int n = 0;
			for (boolean b : sang) if (b) n++;
			return n;
		}

		/** true khi bệ này vừa cháy lên. */
		boolean thap(int i) {
			if (buoc != Buoc.THAP || i < 0 || i >= BE || sang[i]) return false;
			sang[i] = true;
			if (soSang() == BE) {
				buoc = Buoc.GOI;
				cho = CHO_RA;
				lan = 0;
			}
			return true;
		}

		/** true là đúng lúc gọi boss. */
		boolean nhip() {
			return buoc == Buoc.GOI && --cho <= 0;
		}

		/** Kết quả lần gọi; true khi đã thử đủ lần mà không ra, lửa tắt hết. */
		boolean daGoi(boolean duoc) {
			if (duoc) {
				buoc = Buoc.DANH;
				return false;
			}
			cho = CHO_LAI;
			if (++lan < LAN_THU) return false;
			tat();
			return true;
		}

		void het(boolean ha) {
			if (buoc != Buoc.DANH) return;
			if (ha) buoc = Buoc.XONG;
			else tat();
		}

		private void tat() {
			buoc = Buoc.THAP;
			Arrays.fill(sang, false);
		}
	}

	/** Ba vùng chưa có boss riêng thì mượn boss của vùng hợp cảnh nhất. */
	static final Map<String, String> VUNG_THAY = Map.of("bau_troi", "the_end", "co_may", "long_dat", "nghia_dia", "phe_tich");

	/** Boss của vùng này; con bơi chỉ có mặt khi có nước cho nó (coNuoc). Vùng chưa có con nào thì lấy của vùng thay, vẫn không có thì lấy của mọi vùng. */
	static List<String> ungVien(Map<String, JsonObject> tat, String vung, boolean coNuoc) {
		List<String> cung = cuaVung(tat, vung, coNuoc);
		if (cung.isEmpty() && VUNG_THAY.containsKey(vung)) cung = cuaVung(tat, VUNG_THAY.get(vung), coNuoc);
		return cung.isEmpty() ? cuaVung(tat, null, coNuoc) : cung;
	}

	private static boolean boi(JsonObject o) {
		return Json2.chu(o, "kieu", "BO").equals("BOI");
	}

	/** vung null là mọi vùng. */
	private static List<String> cuaVung(Map<String, JsonObject> tat, @Nullable String vung, boolean coNuoc) {
		List<String> ra = new ArrayList<>();
		tat.forEach((ma, o) -> {
			if (Json2.co(o, "nhap", false) || boi(o) && !coNuoc) return;
			if (vung == null || Json2.chu(o, "vung", "").equals(vung)) ra.add(ma);
		});
		return ra;
	}

	/**
	 * Chỗ boss ra: chỗ thoáng (ba nhân ba ô bằng phẳng) gần giữa bốn bệ nhất, ngang mặt sân; không đâu thoáng thì chỗ đứng được gần nhất.
	 * Giữa sân có thể là cột, tháp lửa hay hố, nên không lấy thẳng tâm hộp.
	 */
	static Vec3 giuaSan(List<Vec3> be, Vec3 tam, ViecCT.DoSan san) {
		Vec3 giua = Vec3.ZERO;
		for (Vec3 b : be) giua = giua.add(b.scale(1.0 / be.size()));
		if (be.isEmpty()) giua = tam;
		Vec3 tot = null, thoang = null;
		for (int dx = -LECH; dx <= LECH; dx++) for (int dz = -LECH; dz <= LECH; dz++) {
			Vec3 o = san.tim(giua.x + dx, giua.z + dz, giua.y);
			if (o == null || Math.abs(o.y - giua.y) > ViecQuai.LECH_CAO) continue;
			double xa = o.distanceToSqr(giua);
			if (tot == null || xa < tot.distanceToSqr(giua)) tot = o;
			if ((thoang == null || xa < thoang.distanceToSqr(giua)) && phang(o, san)) thoang = o;
		}
		return thoang != null ? thoang : tot != null ? tot : giua;
	}

	private static boolean phang(Vec3 o, ViecCT.DoSan san) {
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			Vec3 k = san.tim(o.x + x, o.z + z, o.y);
			if (k == null || Math.abs(k.y - o.y) > 1) return false;
		}
		return true;
	}

	/** Biển quanh sân. */
	interface DoBien {
		/** Độ cao ô nước trên cùng của cột khi cột ấy là mặt nước hở trời; KHONG_BIEN khi không phải hoặc chưa nạp. */
		int mat(int x, int z);

		/** Ô nước trống: khối ngậm nước mà có va chạm (hàng rào, bậc thang chìm) thì không tính. */
		boolean nuoc(int x, int y, int z);
	}

	private static List<int[]> cotBien() {
		List<int[]> ra = new ArrayList<>();
		for (int x = -XA_BIEN; x <= XA_BIEN; x++) for (int z = -XA_BIEN; z <= XA_BIEN; z++) if (x * x + z * z <= XA_BIEN * XA_BIEN) ra.add(new int[] {x, z});
		ra.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
		return List.copyOf(ra);
	}

	/**
	 * Sân khô mà nằm giữa biển: chỗ nước hở gần giữa sân nhất đủ rộng, đủ sâu cho con bơi, thân chìm hẳn dưới mặt nước. null khi quanh sân không có.
	 * Sân nằm sâu trong lòng giếng (thấp hơn mặt biển quá CAO_BIEN) thì coi như không có: hai bên cách nhau một vách, không đánh nhau được.
	 */
	static @Nullable Vec3 choBien(Vec3 giua, DoBien bien) {
		int gx = Mth.floor(giua.x), gz = Mth.floor(giua.z);
		for (int[] o : COT_BIEN) {
			int x = gx + o[0], z = gz + o[1], mat = bien.mat(x, z);
			if (mat != KHONG_BIEN && Math.abs(mat + 1 - giua.y) <= CAO_BIEN && rong(bien, x, mat, z)) return new Vec3(x + 0.5, mat + 2 - SAU_BIEN, z + 0.5);
		}
		return null;
	}

	/** Đo từ đáy lên: biển nông thì loại ngay ở ô đầu, không đọc hết cả khối nước cho từng cột. */
	private static boolean rong(DoBien bien, int x, int mat, int z) {
		for (int i = -NUA_BIEN; i <= NUA_BIEN; i++) for (int j = -NUA_BIEN; j <= NUA_BIEN; j++) if (bien.mat(x + i, z + j) != mat) return false;
		for (int y = mat - SAU_BIEN + 1; y < mat; y++) for (int i = -NUA_BIEN; i <= NUA_BIEN; i++) for (int j = -NUA_BIEN; j <= NUA_BIEN; j++) if (!bien.nuoc(x + i, y, z + j)) return false;
		return true;
	}

	/** Từ tu nhìn sang den là hướng nào trong tám hướng. */
	static String huong(Vec3 tu, Vec3 den) {
		return HUONG.get(Math.floorMod(Math.round(Math.toDegrees(Math.atan2(den.x - tu.x, tu.z - den.z)) / 45), 8));
	}

	/** Ưu tiên con chưa gặp trong vòng này; gặp hết rồi thì chỉ tránh con vừa gặp. ung phải khác rỗng. */
	static String boc(List<String> ung, List<String> daGap, RandomGenerator r) {
		List<String> con = ung.stream().filter(x -> !daGap.contains(x)).toList();
		if (con.isEmpty()) con = ung.stream().filter(x -> !x.equals(daGap.getLast())).toList();
		return new TuiRut<>(con.isEmpty() ? ung : con).rut(r);
	}

	/** Danh sách đã gặp sau khi gặp thêm ma; gặp lại con cũ nghĩa là vòng mới bắt đầu. */
	static List<String> nho(List<String> daGap, String ma) {
		if (daGap.contains(ma)) return List.of(ma);
		List<String> ra = new ArrayList<>(daGap);
		ra.add(ma);
		return ra;
	}

	// ---------- Trong game ----------
	private static final class Dien implements Phien {
		private final Cho c;
		private final May may = new May();
		private final List<Vec3> be;
		private final Vec3 giua;
		/** Bốn mốc bệ khai trong tệp (có thể thiếu). */
		private final List<Vec3> co;
		private final Set<String> hut = new HashSet<>();
		private List<ServerPlayer> trong = List.of();
		private boolean daDon;

		Dien(Cho c) {
			this.c = c;
			List<Vec3> san = c.moc("boss"), khai = c.moc("be");
			co = khai.subList(0, Math.min(BE, khai.size()));
			giua = !san.isEmpty() ? matSan(san.getFirst()) : giuaSan(co, ViecCT.tam(c), (x, z, y) -> ViecCT.san(c.w(), c.hop(), x, z, y));
			be = co.size() == BE ? co.stream().map(this::matSan).toList() : quanh();
			for (int i = 0; i < BE; i++) ve(i);
		}

		/** Mốc trong tệp có thể trùng ô khối đặc: đưa lên chỗ trống gần nhất để không chìm trong khối. */
		private Vec3 matSan(Vec3 o) {
			Vec3 s = ViecCT.san(c.w(), c.hop(), o.x, o.z, o.y);
			return s != null ? s : o;
		}

		/** Tệp không khai đủ bốn bệ thì tự đặt quanh lòng sân, mỗi bệ trên mặt sàn gần nhất. */
		private List<Vec3> quanh() {
			double r = ViecCT.banKinh(c.hop());
			List<Vec3> ra = new ArrayList<>();
			for (int i = 0; i < BE; i++) {
				Vec3 dat = null;
				for (double lech : new double[] {0, -1.5, 1.5, -3}) {
					Vec3 o = ViecCT.vong(giua, Math.max(2, r + lech), BE).get(i);
					dat = ViecCT.san(c.w(), c.hop(), o.x, o.z, giua.y);
					if (dat != null && Math.abs(dat.y - giua.y) <= 4) break;
				}
				ra.add(dat != null ? dat : ViecCT.vong(giua, 2, BE).get(i));
			}
			return ra;
		}

		private void ve(int i) {
			boolean s = may.sang(i);
			ViecCT.moc(c, i, be.get(i), s ? "campfire[lit=true]" : "campfire[lit=false]", s ? "Đang cháy" : "Bệ lửa nguội, chạm để đốt");
		}

		@Override
		public void bam(ServerPlayer p, int i) {
			if (!may.thap(i)) return;
			ve(i);
			ViecCT.am(c.w(), be.get(i), SoundEvents.FLINTANDSTEEL_USE, 1.2, 0.9);
			if (may.buoc() != May.Buoc.GOI) {
				bao("Đã cháy " + may.soSang() + " trên " + BE + " bệ lửa.", ChatFormatting.GOLD);
				return;
			}
			bao("Bốn bệ lửa đã cháy. Lùi khỏi giữa sân, boss sắp ra!", ChatFormatting.RED);
			ViecCT.am(c.w(), giua, SoundEvents.RAID_HORN.value(), 3, 0.7);
		}

		@Override
		public KetQua nhip(int tuoi, List<ServerPlayer> trong) {
			this.trong = trong;
			ServerLevel w = c.w();
			for (int i = 0; i < BE; i++) if (may.sang(i)) w.sendParticles(ParticleTypes.FLAME, be.get(i).x, be.get(i).y + 0.6, be.get(i).z, 4, 0.15, 0.15, 0.15, 0.01);
			if (may.buoc() == May.Buoc.GOI) for (Vec3 o : ViecCT.vong(giua, 3, 12)) w.sendParticles(ParticleTypes.LARGE_SMOKE, o.x, o.y + 0.2, o.z, 1, 0.1, 0.1, 0.1, 0.02);
			if (may.nhip()) goi();
			// sân của boss rộng hơn công trình: đánh ở ngoài hộp vẫn là đang làm việc
			if (may.buoc() == May.Buoc.DANH) ViecCT.giuPhien(c.khoa());
			return may.buoc() == May.Buoc.XONG ? KetQua.XONG : KetQua.DANG;
		}

		private void goi() {
			Map<String, JsonObject> tat = Kho2.tatCa("boss");
			List<String> ung = new ArrayList<>(ungVien(tat, c.vung(), true));
			// chỗ cho con bơi: giữa sân khi sân có nước sâu, không thì ngoài biển cạnh sân; cả hai đều không có thì chỉ gọi con đi bộ, con bay
			boolean ho = coNuoc(c.w(), giua);
			Vec3 nuoc = ung.stream().noneMatch(x -> boi(tat.get(x))) ? null : ho ? giua : choBien(giua, bien(c.w()));
			if (nuoc == null) ung = new ArrayList<>(ungVien(tat, c.vung(), false));
			if (hut.containsAll(ung)) hut.clear();
			ung.removeAll(hut);
			List<String> daGap = Json2.dsChu(SoTG.so(SO_GAP), c.vung());
			String ma = ung.isEmpty() ? "" : boc(ung, daGap, ThreadLocalRandom.current());
			boolean boi = nuoc != null && !ma.isEmpty() && boi(tat.get(ma));
			// giữa sân là hồ sâu thì con đi bộ ra ở chỗ khô gần nhất, không chìm dưới đáy hồ
			Vec3 cho = boi ? nuoc : ho ? giuaSan(co, giua, ViecCT.sanKho(c)) : giua;
			boolean duoc = !ma.isEmpty() && Noi.boss.goi(ma, c.w(), cho, 1, 1, null, (ha, duCong) -> het(ha));
			if (duoc) {
				if (boi && !ho) bao("Boss trồi lên ngoài biển, phía " + huong(giua, cho) + " của sân. Ra mép sân mà đánh, coi chừng bị nó kéo xuống nước!", ChatFormatting.RED);
				JsonArray a = new JsonArray();
				nho(daGap, ma).forEach(a::add);
				SoTG.so(SO_GAP).add(c.vung(), a);
				SoTG.ghi(SO_GAP);
			} else hut.add(ma);
			if (may.daGoi(duoc)) {
				tatLua();
				bao("Boss không ra, bốn bệ lửa đã tắt. Có thể gần đây đang có trận khác, đợi một lát rồi đốt lại.", ChatFormatting.YELLOW);
			}
		}

		private void het(boolean ha) {
			// phiên đã đóng mà boss vẫn bị hạ (kéo đi xa rồi mới xong): sân vẫn phải nghỉ đủ ngày
			if (daDon) {
				if (ha) ViecCT.xongMuon(c.khoa());
				return;
			}
			may.het(ha);
			if (ha) return;
			tatLua();
			bao("Boss đã bỏ đi, lửa tắt cả. Đốt lại bốn bệ để gọi con khác.", ChatFormatting.YELLOW);
		}

		private void tatLua() {
			for (int i = 0; i < BE; i++) ve(i);
			ViecCT.am(c.w(), giua, SoundEvents.FIRE_EXTINGUISH, 1.5, 0.8);
		}

		private void bao(String chu, ChatFormatting mau) {
			for (ServerPlayer p : trong) if (!p.isRemoved()) Chu.chat(p, chu, mau);
		}

		@Override
		public String nhac() {
			return switch (may.buoc()) {
				case THAP -> ViecCT.nhac(c, "chạm vào bốn bệ lửa quanh sân để đốt, cháy đủ thì boss ra.");
				case GOI -> ViecCT.ten(c) + ": lửa đã đủ, boss sắp ra.";
				default -> ViecCT.ten(c) + ": trận đang đánh, vào giúp một tay.";
			};
		}

		@Override
		public void don() {
			daDon = true;
			if (may.buoc() == May.Buoc.XONG) ViecCT.ghiNgay(c.khoa());
		}
	}

	private static DoBien bien(ServerLevel w) {
		return new DoBien() {
			@Override
			public int mat(int x, int z) {
				// đọc chunk chưa nạp là game sinh nó ngay trên luồng chính
				if (w.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return KHONG_BIEN;
				int y = w.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
				return nuoc(x, y, z) ? y : KHONG_BIEN;
			}

			@Override
			public boolean nuoc(int x, int y, int z) {
				BlockPos o = new BlockPos(x, y, z);
				BlockState k = w.getBlockState(o);
				return k.getFluidState().getType() == Fluids.WATER && k.getCollisionShape(w, o).isEmpty();
			}
		};
	}

	/** Chín cột quanh giữa sân, quá nửa có nước sâu từ hai khối thì con bơi sống được. */
	private static boolean coNuoc(ServerLevel w, Vec3 giua) {
		int n = 0;
		for (int x = -4; x <= 4; x += 4) for (int z = -4; z <= 4; z += 4) {
			BlockPos o = BlockPos.containing(giua.x + x, giua.y, giua.z + z);
			if (w.getChunkSource().getChunkNow(o.getX() >> 4, o.getZ() >> 4) == null) continue;
			if (w.getFluidState(o).getType() == Fluids.WATER && w.getFluidState(o.above()).getType() == Fluids.WATER) n++;
		}
		return n >= 5;
	}
}
