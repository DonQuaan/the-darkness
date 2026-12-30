package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2raid.MoRaid.DeBai;
import dq2raid.MoRaid.Dot;
import dq2raid.MoRaid.KetQua;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm raid phần 1 (dòng 1 tới 12 của bảng 4A), chỉ chạy trên máy thử: /dq20 thu raid-1. Bốn trận thật với sân, quái, trùm, lời mời thật;
 * chỉ đề bài là của bài thử để trận ngắn. Mỗi nhóm dòng độc lập: nhóm này hỏng thì dọn trận rồi nhóm sau vẫn chạy.
 */
final class Thu2A implements Goi2 {
	private static final String A = "ThuRaid1A", B = "ThuRaid1B", C = "ThuRaid1C", D = "ThuRaid1D", E = "ThuRaid1E";
	private static final List<String> NGUOI = List.of(A, B, C, D, E);
	/** Khoá cha đứng trước khoá con: phải bật cha rồi mới đọc được trạng thái thật của con. */
	private static final List<String> KHOA = List.of("mien", "so2", "nd", "nd.quai", "nd.boss", "raid2", "raid2.ruong", "raid2.sau");
	private static final String QUAI = "q_bai_trieu_giap_ha", TRUM = "sa_mac_linh_gieng";
	private static final String SAN = "dam_nong", SAN_LUA = "lo_nung", SAN_HAO = "cau_vuc";
	/** Hộp khối của một sân: 99 x 30 x 99, mặt sàn ở lớp 4, người đứng ở lớp 5. */
	static final int RONG = 99, CAO = 30, CHAN = 5, O = RONG * RONG * CAO, LAT = 10;
	private static final int SONG = 14000;
	/** Lúc tick đang chạy bắt đầu, tick nặng nhất, tổng (nano giây) và số tick từ lần xoá gần nhất. */
	private static long dauTick, nangNhat, tongTick;
	private static int soTick;

	@Override
	public void dangKy() {
		BaiThu2.dang("raid-1", b -> new Bai(b).soan());
		if (!BaiThu2.MAY_THU) return;
		// đo từ đầu tick tới sau mọi việc cuối tick: việc dán sân chạy ở cuối tick, sổ giờ của game chốt trước đó nên không thấy
		Identifier cuoi = Identifier.fromNamespaceAndPath("thapdem", "thu1_cuoi_tick");
		ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, cuoi);
		ServerTickEvents.END_SERVER_TICK.register(cuoi, s -> {
			long x = System.nanoTime() - dauTick;
			nangNhat = Math.max(nangNhat, x);
			tongTick += x;
			soTick++;
		});
	}

	/** Trung bình và tick nặng nhất từ lần gọi trước, rồi đếm lại từ đầu. */
	private static String docTick() {
		String ra = String.format(Locale.ROOT, "trung binh %.1f ms, nang nhat %.1f ms trong %d tick", tongTick / 1e6 / Math.max(1, soTick), nangNhat / 1e6, soTick);
		nangNhat = tongTick = soTick = 0;
		return ra;
	}

	// ---------- Tính toán thuần ----------
	static int chiSo(int x, int y, int z) {
		return (y * RONG + z) * RONG + x;
	}

	/** Tâm sân nằm ở ô nào trong bốn ô cách nhau 512. */
	static int oSan(double x, double z) {
		return (int) Math.round(x / 512) + 2 * (int) Math.round(z / 512);
	}

	/** Các ô khác nhau giữa hai lần chụp. */
	static <T> List<Integer> khac(T[] cu, T[] moi) {
		List<Integer> ra = new ArrayList<>();
		for (int i = 0; i < cu.length; i++) if (cu[i] != moi[i]) ra.add(i);
		return ra;
	}

	/** Quái thả ra đúng nhịp: mỗi tốp bốn con một cửa, tốp sau đổi cửa và cách tốp trước từ 60 tới 80 tick. Rỗng là đúng, không thì câu nói chỗ sai. */
	static String saiTop(int[] luc, int[] cua) {
		for (int i = 0; i < luc.length; i++) {
			if (i % MayTrang.TOP != 0) {
				if (cua[i] != cua[i - 1]) return "con " + i + " ra khac cua voi top cua no";
			} else if (i > 0) {
				if (cua[i] == cua[i - 1]) return "top bat dau o con " + i + " khong doi cua";
				int cach = luc[i] - luc[i - 1];
				if (cach < MayTrang.GIAN_TOP || cach > MayTrang.GIAN_TOP + 20) return "top bat dau o con " + i + " cach top truoc " + cach + " tick";
			}
		}
		return "";
	}

	/** Lớp thấp nhất từ tu tới den mà người đứng được ở cột (x, z): có sàn, hai ô trống. -1 khi không có. */
	static int chanO(BlockState[] o, int x, int z, int tu, int den) {
		for (int y = Math.max(1, tu); y <= den; y++)
			if (o[chiSo(x, y, z)].isAir() && o[chiSo(x, y + 1, z)].isAir() && !o[chiSo(x, y - 1, z)].isAir() && o[chiSo(x, y - 1, z)].getFluidState().isEmpty()) return y;
		return -1;
	}

	/** Ô dưới hào gần tâm nhất, thấp hơn mặt sàn: {x, y, z}, null khi sân không có hào. */
	static int @Nullable [] hao(BlockState[] o) {
		int[] ra = null;
		int gan = Integer.MAX_VALUE, tam = RONG / 2;
		for (int x = 5; x < RONG - 5; x++) for (int z = 5; z < RONG - 5; z++) {
			int xa = (x - tam) * (x - tam) + (z - tam) * (z - tam);
			int y = xa < gan ? chanO(o, x, z, 1, CHAN - 2) : -1;
			if (y < 0) continue;
			gan = xa;
			ra = new int[] {x, y, z};
		}
		return ra;
	}

	/** Chỗ cách cho chừng xa khối, ở sau lưng một thân quay yaw độ (0 là nhìn về +z, 90 là nhìn về -x). */
	static Vec3 sauLung(Vec3 cho, float yaw, double xa) {
		double r = Math.toRadians(yaw);
		return cho.add(Math.sin(r) * xa, 0, -Math.cos(r) * xa);
	}

	static String ke(List<Integer> ds, BlockState[] cu, BlockState[] moi) {
		StringBuilder s = new StringBuilder(ds.size() + " o");
		for (int i : ds.subList(0, Math.min(6, ds.size())))
			s.append("; ").append(i % RONG).append(',').append(i / RONG / RONG).append(',').append(i / RONG % RONG).append(' ').append(cu[i].getBlock()).append(" thanh ").append(moi[i].getBlock());
		return s.toString();
	}

	// ---------- Một lượt chạy ----------
	private static final class Nhom {
		final String ten;
		/** Nhóm phải chạy trọn thì nhóm này mới có gì để đo; null là nhóm đứng riêng. */
		final @Nullable Nhom cha;
		boolean hong;

		Nhom(String ten) {
			this(ten, null);
		}

		Nhom(String ten, @Nullable Nhom cha) {
			this.ten = ten;
			this.cha = cha;
		}
	}

	private record Con(int luc, int cua, Mob m) {}

	private record Nha(ServerLevel w, Vec3 cho, float huong) {}

	/** Mọi trạng thái nằm trong đối tượng này nên mất theo lượt chạy, không có biến tĩnh nào phải dọn. */
	private static final class Bai implements MoRaid.Nghe {
		final BaiThu2.Bai b;
		final CauThu cau = new CauThu("raid-1", CauThu.RAID1);
		final UUID chu = UUID.randomUUID();
		final String dau = "thu-raid-1 " + System.nanoTime();
		final Map<String, Nha> nha = new HashMap<>();
		final Map<String, UUID> ma = new LinkedHashMap<>();
		final List<Noi.San> sanMuon = new ArrayList<>();
		final List<Entity> rac = new ArrayList<>();
		final Map<String, Boolean> khoaCu = new LinkedHashMap<>();
		final List<Con> con = new ArrayList<>();
		final Map<UUID, Map<RuongRaid.Ruong, Map<String, Long>>> phan = new HashMap<>();
		Nhom nhom = new Nhom("chuan bi");
		@Nullable TranRaid t;
		@Nullable KetQua kq;
		@Nullable Mob trum;
		@Nullable Entity soi;
		/** Trả luật chơi đã đổi; null là chưa đổi gì. */
		@Nullable Runnable traLuat;
		String maTrum = TRUM;
		boolean daDon;
		boolean dungYen;
		int lucHet;
		int lucDon;

		Bai(BaiThu2.Bai b) {
			this.b = b;
		}

		// ---------- Nghe trận ----------
		@Override
		public void batDau(MoRaid.Tran x) {
			t = (TranRaid) x;
		}

		@Override
		public void quaiSinh(MoRaid.Tran x, Mob m) {
			con.add(new Con(Nhip2.tick(), SanRaid.ganNhat(x.san().cua(), m.position()), m));
			if (!dungYen) return;
			m.setNoAi(true);
			m.setPermanentlyInvulnerable(true);
		}

		@Override
		public void het(MoRaid.Tran x, KetQua k) {
			kq = k;
			lucHet = Nhip2.tick();
			for (UUID u : x.doi()) {
				Map<RuongRaid.Ruong, Map<String, Long>> m = new HashMap<>();
				for (RuongRaid.Ruong r : RuongRaid.Ruong.values()) m.put(r, RuongRaid.xem(SoTG.so(RuongRaid.SO), u, r));
				phan.put(u, m);
			}
		}

		@Override
		public void don(MoRaid.Tran x) {
			daDon = true;
			lucDon = Nhip2.tick();
		}

		// ---------- Bước có nhóm ----------
		void lam(BaiThu2.Viec v) {
			Nhom n = nhom;
			b.lam(() -> {
				if (biBo(n)) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					hong(n, "nem loi", e, "");
				}
			});
		}

		void kiem(String y, boolean dung, Object thay) {
			b.kiem(y, dung, thay);
			cau.cham(y);
		}

		/** Nhóm này thôi chạy chưa. Nhóm cha hỏng thì cảnh để đo không có: bỏ cả nhóm và nói rõ, đừng chấm hỏng thứ chưa hề xảy ra. */
		private boolean biBo(Nhom n) {
			if (!n.hong && n.cha != null && n.cha.hong) {
				n.hong = true;
				cau.bo(n.ten, "nhom " + n.cha.ten + " dung giua chung nen khong co canh de do");
			}
			return n.hong;
		}

		void hong(Nhom n, String vi, @Nullable Throwable e, String thay) {
			n.hong = true;
			b.kiem(n.ten + ": " + vi + ", bo phan con lai cua nhom", false, e == null ? thay : e);
			if (e != null) Khoi2.LOG.error("[Thu] raid-1 {}", n.ten, e);
			cau.bo(n.ten, vi);
		}

		/** Câu tả tình hình không được làm gãy cả bài: người giả có thể đã rời máy chủ đúng lúc này. */
		private static String thu(Supplier<String> ke) {
			try {
				return ke.get();
			} catch (RuntimeException e) {
				return "khong ta duoc tinh hinh: " + e;
			}
		}

		void doi(String y, int han, BooleanSupplier dung) {
			doi(y, han, dung, this::tinhHinh);
		}

		private String tinhHinh() {
			return t == null ? "chua co tran" : "buoc " + t.may.gd() + ", dot " + t.may.dot() + ", con song " + t.conSong() + ", " + t.nguoi().size() + " nguoi dung, don xong " + daDon;
		}

		/** Đợi trong han tick, quá hạn thì in ke. Đợi lâu thì cứ 15 giây in một dòng, để bộ chạy không tưởng bài đã im. */
		void doi(String y, int han, BooleanSupplier dung, Supplier<String> ke) {
			Nhom n = nhom;
			int[] d = {0};
			b.doi(y, han + 20, () -> {
				if (biBo(n)) return true;
				try {
					if (dung.getAsBoolean()) return true;
				} catch (RuntimeException e) {
					hong(n, y, e, "");
					return true;
				}
				if (++d[0] % 300 == 0) Khoi2.LOG.info("[Thu] raid-1 dang doi: {}, {} tick", y, d[0]);
				if (d[0] >= han) hong(n, "qua " + han + " tick ma chua thay: " + y, null, thu(ke));
				return n.hong;
			});
		}

		void nghi(int tick) {
			int[] d = {0};
			doi("nghi " + tick, tick + 5, () -> ++d[0] >= tick);
		}

		void boQua(String dong, String vi) {
			Khoi2.LOG.info("[Thu] BO QUA {}: {}", dong, vi);
		}

		/** Khép nhóm trước (trận còn thì cho xong ngay) rồi mở nhóm mới. Chạy cả khi nhóm trước hỏng. */
		void moNhom(String ten) {
			b.lam(this::dongTran);
			int[] d = {0};
			b.doi("dong tran cua nhom " + nhom.ten, 100, () -> ++d[0] > 40 && !dangMo() || d[0] > 90);
			nhom = new Nhom(ten);
			lam(() -> Khoi2.LOG.info("[Thu] raid-1 nhom: {}", ten));
		}

		static boolean dangMo() {
			return SoTG.so("raid2").has("dang");
		}

		void dongTran() {
			if (t != null && !daDon) t.xong();
			else if (dangMo()) b.lenh("dq20 raid dung");
			for (Noi.San s : sanMuon) s.tra();
			sanMuon.clear();
		}

		ServerPlayer p(String ten) {
			ServerPlayer p = b.nguoi(ten);
			if (p == null) throw new IllegalStateException("khong thay nguoi gia " + ten);
			return p;
		}

		// ---------- Soạn bài ----------
		void soan() {
			dungDon();
			for (String x : NGUOI) b.goiNguoi(x);
			b.lam(this::chuanBi);
			b.nghi(20);
			muonSan();
			tranThang();
			tranDai();
			tranCaKho();
			tranTatMay();
			moNhom("ket thuc");
		}

		private void chuanBi() {
			for (String k : KHOA) {
				khoaCu.put(k, Bat.co(k));
				CongTac.dat(k, !k.equals("raid2.sau"));
			}
			if (b.s.overworld().getDifficulty() == Difficulty.PEACEFUL) {
				b.s.setDifficulty(Difficulty.EASY, true);
				khoaCu.put("", true);
			}
			MoRaid.NGHE.add(this);
			for (int i = 0; i < NGUOI.size(); i++) {
				ServerPlayer p = p(NGUOI.get(i));
				ma.put(NGUOI.get(i), p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.getInventory().clearContent();
				p.setPermanentlyInvulnerable(true); // quái và trùm thật sẽ đánh; bài này không đo sát thương
				p.setHealth(p.getMaxHealth());
				datNha(NGUOI.get(i), b.s.overworld(), new BlockPos(104 + 16 * i, 240, 104), 37 + 60 * i);
			}
		}

		/** Dựng một bệ nhỏ giữa trời, đưa người ấy tới và nhớ đó là chỗ cũ. o nằm giữa chunk: bệ lấn sang chunk chưa nạp thì KhoiTam không đặt. */
		private void datNha(String ten, ServerLevel w, BlockPos o, float huong) {
			w.getChunk(o);
			for (BlockPos x : BlockPos.betweenClosed(o.offset(-2, -1, -2), o.offset(2, -1, 2))) KhoiTam.dat(w, x, Blocks.SMOOTH_STONE.defaultBlockState(), SONG, chu);
			Vec3 cho = Vec3.atBottomCenterOf(o);
			ServerPlayer p = p(ten);
			p.teleportTo(w, cho.x, cho.y, cho.z, Set.of(), Mth.wrapDegrees(huong), 10, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
			nha.put(ten, new Nha(w, cho, Mth.wrapDegrees(huong)));
		}

		private boolean oNha(String ten) {
			ServerPlayer p = b.nguoi(ten);
			Nha n = nha.get(ten);
			return p != null && p.isAlive() && p.level() == n.w && p.blockPosition().equals(BlockPos.containing(n.cho)) && Math.abs(Mth.wrapDegrees(p.getYRot() - n.huong)) < 1;
		}

		private String oDau(String ten) {
			ServerPlayer p = b.nguoi(ten);
			return p == null ? ten + " vang" : ten + " o " + p.level().dimension().identifier() + " " + p.blockPosition().toShortString() + " huong " + Math.round(p.getYRot()) + ", mau " + p.getHealth();
		}

		/** Người gọi đứng ra mời, ai trong cung thì nhận lời, người khác ở lại. Đi đúng đường lệnh của người chơi. */
		private void goi(String ai, String san, int soDot, List<Dot> dot, List<String> cung) {
			lam(() -> {
				t = null;
				kq = null;
				trum = null;
				daDon = false;
				con.clear();
				phan.clear();
				MoRaid.soan = new MoRaid.SoanDot() {
					@Override public DeBai deBai(int n, int tang) { return new DeBai("", "tro", soDot, san); }

					@Override public Dot dot(MoRaid.Tran x, int d) { return dot.get(Math.min(d, dot.size()) - 1); }
				};
				boolean nhan = LenhChoi.chay(p(ai), "goiraid 1");
				if (!nhan || !dangMo()) throw new IllegalStateException("goiraid 1 khong mo duoc tran");
				for (String x : NGUOI) if (!x.equals(ai) && b.nguoi(x) != null) LenhChoi.chay(p(x), cung.contains(x) ? "goiraid di" : "goiraid sau");
			});
			doi("ca doi vao san " + san, 1500, () -> t != null && trongTran(ai) && cung.stream().allMatch(this::trongTran));
		}

		private boolean trongTran(String ten) {
			ServerPlayer p = b.nguoi(ten);
			return p != null && t != null && t.doi().contains(p.getUUID()) && t.nguoi().contains(p);
		}

		/**
		 * Đánh tới chết qua đường sát thương thật của người chơi; trùm nhiều giai đoạn thì đánh tiếp ở giai đoạn sau.
		 * Luôn đứng sau lưng con quái: loài của bài mang giáp mặt trước và chỉ yếu ở lưng, đứng một phía cố định thì con nào quay mặt về phía ấy chỉ
		 * mất chừng 0,009 máu một nhát. MCEndgame bỏ qua con số của lệnh damage và tính nhát tay không chưa lấy đà (0,2), nên phần còn lại
		 * không đủ 0,01 máu và đánh mãi không ngã.
		 */
		private void ha(String y, int han, String ai, Supplier<Mob> ai2) {
			int[] d = {0};
			doi(y, han, () -> {
				Mob m = ai2.get();
				if (m.isRemoved() || !m.isAlive()) return true;
				if (d[0]++ % 10 != 0) return false;
				Vec3 sau = sauLung(m.position(), m.yBodyRot, 1.5); // trùm bỏ qua đòn đánh từ quá xa
				p(ai).teleportTo(sau.x, sau.y, sau.z);
				m.setPermanentlyInvulnerable(false);
				m.setHealth(0.01f);
				b.lenh("damage " + m.getUUID() + " 1000 minecraft:player_attack by " + ai);
				return false;
			}, () -> {
				Mob m = ai2.get();
				ServerPlayer p = p(ai);
				return m.getName().getString() + " con " + m.getHealth() + "/" + m.getMaxHealth() + " mau, giap " + m.getArmorValue() + ", o " + m.position() + ", than quay " + Math.round(m.yBodyRot)
					+ " do, bat tu " + m.isInvulnerable() + "; " + ai + " cach " + p.distanceTo(m) + ", o " + p.position() + "; " + tinhHinh();
			});
		}

		// ---------- Chụp khối ----------
		private void chup(Supplier<Noi.San> san, BlockState[] ra) {
			for (int l = 0; l < LAT; l++) {
				int lat = l;
				lam(() -> {
					Noi.San s = san.get();
					BlockPos goc = goc(s);
					BlockPos.MutableBlockPos o = new BlockPos.MutableBlockPos();
					for (int y = lat * CAO / LAT; y < (lat + 1) * CAO / LAT; y++) for (int z = 0; z < RONG; z++) for (int x = 0; x < RONG; x++)
						ra[chiSo(x, y, z)] = s.w().getBlockState(o.set(goc.getX() + x, goc.getY() + y, goc.getZ() + z));
				});
			}
		}

		private static BlockPos goc(Noi.San s) {
			return BlockPos.containing(s.tam()).offset(-(RONG / 2), -CHAN, -(RONG / 2));
		}

		private static @Nullable Object dongSo(int o) {
			return SoTG.so("san").get(Integer.toString(o));
		}

		private static int oSo(Noi.San s) {
			return oSan(s.tam().x, s.tam().z);
		}

		private void muon(String ten, Noi.San[] cho, int i) {
			doi("muon duoc " + ten, 60, () -> {
				cho[i] = Noi.san.muon(b.s.overworld(), ten);
				if (cho[i] != null) sanMuon.add(cho[i]);
				return cho[i] != null;
			});
		}

		// ---------- 4A-1, 4A-8, 4A-9: mượn sân ----------
		private void muonSan() {
			moNhom("4A-8, 4A-9 muon san");
			lam(() -> boQua("4A-1", "dang co bai chay thi khung khong nhan them, nen ba lenh dq20-thu-raid-khung, dq20-thu-san-muon, dq20-thu-chien-dich phai goi rieng; o day chi do so tick dan san"));
			List<String> ten = List.of(SAN, SAN_LUA);
			Noi.San[] s = new Noi.San[2], s2 = new Noi.San[2];
			Object[] so = new Object[2];
			int[] dau = new int[1], tick = new int[2];
			BlockState[][] lan1 = new BlockState[2][O], lan2 = new BlockState[2][O];
			lam(Thu2A::docTick);
			nghi(40);
			lam(() -> {
				Khoi2.LOG.info("[Thu] raid-1 ghi chu 4A-1: truoc khi dan, moi tick {}", docTick());
				dau[0] = Nhip2.tick();
			});
			for (int i = 0; i < 2; i++) muon(ten.get(i), s, i);
			lam(() -> {
				for (int i = 0; i < 2; i++) so[i] = dongSo(oSo(s[i]));
			});
			doi("hai san dan xong", 1500, () -> {
				for (int i = 0; i < 2; i++) if (tick[i] == 0 && s[i].xong()) tick[i] = Math.max(1, Nhip2.tick() - dau[0]);
				return tick[0] > 0 && tick[1] > 0;
			});
			lam(() -> {
				Khoi2.LOG.info("[Thu] raid-1 ghi chu 4A-1: luc dan hai san cung mot luc, moi tick {}", docTick());
				for (int i = 0; i < 2; i++) {
					Object nay = dongSo(oSo(s[i]));
					kiem("4A-1 " + ten.get(i) + " xong trong han 1200 tick cua raid", tick[i] < MayTrang.HAN_SAN, tick[i] + " tick, o " + oSo(s[i]) + (nay == so[i] ? ", san co san" : ", vua dan"));
					so[i] = nay;
				}
			});
			for (int i = 0; i < 2; i++) {
				int k = i;
				chup(() -> s[k], lan1[k]);
			}
			nghi(100); // nước, dung nham, lửa có 5 giây để tự đổi
			for (int i = 0; i < 2; i++) {
				int k = i;
				chup(() -> s[k], lan2[k]);
			}
			lam(() -> {
				for (Noi.San x : s) x.tra();
			});
			nghi(5);
			for (int i = 0; i < 2; i++) muon(ten.get(i), s2, i);
			doi("muon lai xong", 1500, () -> s2[0].xong() && s2[1].xong());
			lam(() -> {
				for (int i = 0; i < 2; i++) {
					boolean cungO = oSo(s2[i]) == oSo(s[i]);
					kiem("4A-8 muon lai " + ten.get(i) + " khong phai dan lai", cungO && dongSo(oSo(s2[i])) == so[i],
						(cungO ? "cung o " : "sang o khac ") + oSo(s2[i]) + ", tu doi trong 5 giay: " + ke(khac(lan1[i], lan2[i]), lan1[i], lan2[i]));
				}
				s2[1].tra();
			});
			danDo(s2, lan1[0], lan2[0]);
		}

		/** Đúng cảnh sau khi máy chết giữa lúc dán: sổ không còn dòng của ô, trong ô thiếu một mảng khối. */
		private void danDo(Noi.San[] s, BlockState[] chuan, BlockState[] sau) {
			Noi.San[] moi = {null};
			int[] o = new int[1], som = new int[1], lo = new int[1];
			lam(() -> {
				o[0] = oSo(s[0]);
				BlockPos goc = goc(s[0]);
				for (BlockPos x : BlockPos.betweenClosed(goc.offset(10, CHAN - 1, 40), goc.offset(40, CHAN + 3, 60))) {
					if (s[0].w().getBlockState(x).isAir()) continue;
					s[0].w().setBlock(x, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
					lo[0]++;
				}
				SoTG.so("san").remove(Integer.toString(o[0]));
				SoTG.ghi("san");
				s[0].tra();
			});
			nghi(5);
			doi("muon lai dung o bi dan do", 60, () -> {
				Noi.San x = Noi.san.muon(b.s.overworld(), SAN);
				if (x == null) return false;
				sanMuon.add(x); // sang ô khác thì giữ lại để lượt sau phải lấy ô kế
				if (oSo(x) == o[0]) moi[0] = x;
				return moi[0] != null;
			});
			doi("va xong san dan do", 1500, () -> {
				if (moi[0].xong()) return true;
				if (dongSo(o[0]) != null) som[0]++;
				return false;
			});
			chup(() -> moi[0], sau);
			lam(() -> {
				kiem("4A-9 chua dan xong thi so chua ghi o ay co san", som[0] == 0 && dongSo(o[0]) != null, "ghi som " + som[0] + " tick, xong roi thi " + dongSo(o[0]));
				List<Integer> lech = khac(chuan, sau);
				kiem("4A-9 san dan do duoc va du khoi", lo[0] > 0 && lech.isEmpty(), "duc " + lo[0] + " o, con lech " + ke(lech, chuan, sau));
				boQua("4A-9", "giet tien trinh giua luc dan phai lam ngoai game; o day chi dung lai canh sau khi mo may: so mat dong, san thieu khoi");
			});
		}

		// ---------- 4A-2: một trận thắng ----------
		private void tranThang() {
			moNhom("4A-2 tran thang");
			Noi.GoiBoss that = Noi.boss;
			b.don(() -> Noi.boss = that);
			List<Dot> dot = new ArrayList<>();
			lam(() -> {
				dungYen = false;
				var dang = dqboss.RaidApi.maDuLieu();
				if (!dang.contains(TRUM)) maTrum = DqRaid2.bocTrum(dang, "", "", new java.util.Random(1));
				dot.add(new Dot(java.util.Collections.nCopies(12, QUAI), maTrum));
				Noi.boss = new Noi.GoiBoss() { // chỉ đứng nghe để biết con nào là trùm
					@Override public boolean goi(String m, ServerLevel w, Vec3 cho, double mau, double st, @Nullable UUID raid, Noi.KhiXong khi) {
						if (!that.goi(m, w, cho, mau, st, raid, khi)) return false;
						for (Mob x : w.getEntitiesOfClass(Mob.class, new AABB(cho, cho).inflate(12), x -> x.entityTags().contains("dq2.boss"))) trum = x;
						return true;
					}

					@Override public void tan(UUID raid) { that.tan(raid); }
				};
			});
			goi(A, SAN, 1, dot, List.of(B));
			lam(() -> {
				List<Vec3> be = t.san().be();
				int x = SanRaid.ganNhat(be, p(A).position()), y = SanRaid.ganNhat(be, p(B).position());
				double xa = Math.max(p(A).position().distanceTo(be.get(x)), p(B).position().distanceTo(be.get(y)));
				kiem("4A-2 hai nguoi dung hai be khac nhau", x != y && xa < 2, "be " + x + " va " + y + ", xa be nhat " + xa);
			});
			doi("du 12 quai va trum", 900, () -> trum != null && con.size() >= 12);
			int[] linh = new int[1];
			lam(() -> {
				int[] luc = con.stream().limit(12).mapToInt(Con::luc).toArray(), cua = con.stream().limit(12).mapToInt(Con::cua).toArray();
				String sai = saiTop(luc, cua);
				kiem("4A-2 ba top quai, moi top mot cua, cach nhau 3 giay", sai.isEmpty(), sai + " cua " + java.util.Arrays.toString(cua) + ", tick " + java.util.Arrays.toString(java.util.Arrays.stream(luc).map(v -> v - luc[0]).toArray()));
				linh[0] = t.conSong();
			});
			ha("ha duoc trum", 1800, A, () -> trum);
			doi("tran biet la da thang", 100, () -> kq != null);
			lam(() -> {
				long con2 = con.stream().filter(c -> !c.m.isRemoved()).count();
				kiem("4A-2 trum " + maTrum + " nga thi thang va linh tan", kq == KetQua.THANG && linh[0] > 0 && con2 == 0 && t.conSong() == 0, kq + ", linh truoc " + linh[0] + ", sau " + con2);
				for (String x : List.of(A, B)) kiem("4A-2 " + x + " co phan trong ruong Ca doi", !phan.get(ma.get(x)).get(RuongRaid.Ruong.DOI).isEmpty(), phan.get(ma.get(x)));
			});
			doi("tran don", 400, () -> daDon);
			lam(() -> kiem("4A-2 xem ket qua 15 giay", Math.abs(lucDon - lucHet - MayTrang.HET) <= 20, lucDon - lucHet + " tick"));
			doi("hai nguoi ve cho cu", 300, () -> oNha(A) && oNha(B));
			lam(() -> kiem("4A-2 ca hai ve dung khoi, dung huong nhin", oNha(A) && oNha(B), oDau(A) + "; " + oDau(B)));
			moRuong();
		}

		/** A bấm nút Mở trong Sổ; B thì tắt công tắc rương để nhận thẳng. */
		private void moRuong() {
			long[] truoc = new long[2];
			lam(() -> {
				truoc[0] = tong(A);
				So2.moTrang(p(A), RuongRaid.TRANG);
				LenhChoi.chay(p(A), "dq bam so2." + RuongRaid.TRANG + " doi");
				long can = nguyenLieu(phan.get(ma.get(A)).get(RuongRaid.Ruong.DOI));
				boolean het = RuongRaid.xem(SoTG.so(RuongRaid.SO), ma.get(A), RuongRaid.Ruong.DOI).isEmpty();
				kiem("4A-2 bam Mo thi ruong trong va nguyen lieu vao ho so", het && can > 0 && tong(A) - truoc[0] == can, "can " + can + ", nhan " + (tong(A) - truoc[0]));
				truoc[1] = tong(B);
				CongTac.dat("raid2.ruong", false);
			});
			doi("tat raid2.ruong thi trao thang", 100, () -> !SoTG.so(RuongRaid.SO).has(ma.get(B).toString()));
			lam(() -> {
				long can = phan.get(ma.get(B)).values().stream().mapToLong(Bai::nguyenLieu).sum();
				kiem("4A-2 tat ruong thi trao thang du phan", can > 0 && tong(B) - truoc[1] == can, "can " + can + ", nhan " + (tong(B) - truoc[1]));
				CongTac.dat("raid2.ruong", true);
			});
		}

		private static long nguyenLieu(Map<String, Long> m) {
			return m.entrySet().stream().filter(e -> e.getKey().startsWith("nl:")).mapToLong(Map.Entry::getValue).sum();
		}

		private static Set<String> maNguyenLieu() {
			JsonObject o = Kho2.mot("bang", "nguyenlieu");
			return o != null && o.get("muc") instanceof JsonObject m ? m.keySet() : Set.of();
		}

		private long tong(String ten) {
			return maNguyenLieu().stream().mapToLong(m -> NguyenLieu.co(p(ten), m)).sum();
		}

		// ---------- 4A-3, 6, 7, 11, 12: một trận ba đợt ở sân có hào ----------
		private void tranDai() {
			moNhom("4A-3, 6, 7, 11, 12 tran ba dot");
			lam(() -> dungYen = true);
			goi(A, SAN_HAO, 3, List.of(new Dot(List.of(QUAI), ""), new Dot(List.of(QUAI, QUAI), "")), List.of());
			BlockState[] goc = new BlockState[O], sau = new BlockState[O];
			chup(() -> t.san(), goc);
			doi("dot 1 co quai", 600, () -> !con.isEmpty());
			ha("don dot 1", 200, A, () -> con.getFirst().m);
			doi("dot 2 du quai", 900, () -> t.dot() == 2 && t.may.dangDanh() && con.size() >= 3);
			lam(() -> {
				kiem("4A-3 truoc khi vao, B chua thuoc tran", !t.doi().contains(ma.get(B)) && oNha(B), oDau(B));
				LenhChoi.chay(p(B), "goiraid di");
			});
			doi("B vao tran o dot 2", 100, () -> trongTran(B));
			lam(() -> kiem("4A-3 B co trong doi va dung trong san", t.dot() == 2 && t.nguoi().size() == 2, "dot " + t.dot() + ", " + t.nguoi().size() + " nguoi; " + oDau(B)));
			giuNguoi();
			quaiVeCua();
			noTrongSan(goc, sau);
			doVaThu();
			doi("B va A ve cho cu", 300, () -> oNha(A) && oNha(B));
			lam(() -> kiem("4A-3 nguoi vao muon duoc dua ve cung doi", oNha(A) && oNha(B), oDau(A) + "; " + oDau(B)));
			Nhom tran = nhom;
			ngoaiSan(tran);
			muonLaiSanNo(tran, goc, sau);
		}

		private void toi(double dx, double y, double dz) {
			Vec3 c = t.san().tam();
			b.lenh("execute in " + MoiVao.CHIEU_SAN + " run tp " + A + " " + (c.x + dx) + " " + y + " " + (c.z + dz));
		}

		private double xaBe() {
			Vec3 v = p(A).position();
			return t.san().be().stream().mapToDouble(v::distanceTo).min().orElse(999);
		}

		/** Bốn chỗ đứng ở mép +x của sân. Sân không ở ô 0 thì tính theo tâm của nó. */
		private void giuNguoi() {
			double[] v = new double[1];
			int[] d = new int[1];
			float[] mau = new float[1];
			lam(() -> toi(45, 65, 0));
			doi("dung trong hoc cua 25 tick", 40, () -> {
				v[0] = Math.min(v[0], p(A).getDeltaMovement().x);
				return ++d[0] >= 25;
			});
			lam(() -> {
				double x = p(A).getX() - t.san().tam().x;
				kiem("4A-11 trong hoc cua (+45) khong bi day", v[0] > -0.1 && Math.abs(x - 45) < 0.6, "van toc x thap nhat " + v[0] + ", dang o +" + x);
				d[0] = 0;
				toi(47, 65, 0);
			});
			doi("bi day o +47", 30, () -> {
				d[0]++;
				v[0] = p(A).getDeltaMovement().x; // nhớ ngay lúc thấy: tick sau va tường là vận tốc đã khác
				return v[0] < -0.2;
			});
			lam(() -> {
				kiem("4A-11 ra mep (+47) thi bi day vao", v[0] < -0.2, "sau " + d[0] + " tick, van toc x " + v[0]);
				p(A).setHealth(p(A).getMaxHealth());
				mau[0] = p(A).getMaxHealth();
				d[0] = 0;
				toi(55, 65, 0);
			});
			doi("tu +55 ve be", 40, () -> {
				d[0]++;
				mau[0] = Math.min(mau[0], p(A).getHealth());
				return xaBe() < 1.5;
			});
			lam(() -> {
				float day = p(A).getMaxHealth();
				kiem("4A-11 lot han ra ngoai (+55) thi ve be, khong mat mau", mau[0] == day && p(A).getHealth() == day, "sau " + d[0] + " tick, mau " + p(A).getHealth() + "/" + day);
				d[0] = 0;
				toi(0, 50, 0);
			});
			doi("roi khoi san thi ve be", 40, () -> {
				d[0]++;
				mau[0] = Math.min(mau[0], p(A).getHealth());
				return xaBe() < 1.5;
			});
			lam(() -> {
				float day = p(A).getMaxHealth();
				kiem("4A-11 roi khoi san (y 50) thi ve be, mat 20 % mau", Math.abs(mau[0] - day * 0.8f) < 0.01, "sau " + d[0] + " tick, mau " + mau[0] + "/" + day);
				p(A).setHealth(day);
			});
		}

		private void quaiVeCua() {
			int[] d = new int[1];
			lam(() -> {
				Vec3 c = t.san().tam();
				b.lenh("execute in " + MoiVao.CHIEU_SAN + " run tp " + con.get(1).m.getUUID() + " " + (c.x + 60) + " 65 " + c.z);
				kiem("4A-12 quai da bi dua ra ngoai san", con.get(1).m.getX() - c.x > 55, con.get(1).m.position());
			});
			doi("quai lot ra ngoai ve cua", 40, () -> {
				d[0]++;
				Mob m = con.get(1).m;
				List<Vec3> cua = t.san().cua();
				return m.position().distanceTo(cua.get(SanRaid.ganNhat(cua, m.position()))) < 2;
			});
			lam(() -> kiem("4A-12 quai lot ra (+60) ve cua trong nua giay", d[0] <= 12 && con.get(1).m.isAlive() && t.conSong() >= 2,
				d[0] + " tick, dang o " + con.get(1).m.position() + ", con song " + t.conSong() + " (tu dot 2 co tuong, co Chieu Quan goi them linh)"));
		}

		private void noTrongSan(BlockState[] goc, BlockState[] sau) {
			List<Vec3> noi = new ArrayList<>();
			Set<UUID> monCu = new HashSet<>();
			lam(() -> {
				List<int[]> cho = new ArrayList<>();
				for (int[] c : new int[][] {{RONG / 2 + 43, RONG / 2 + 12}, {RONG / 2 + 4, RONG / 2 + 41}}) { // sát tường đông, cạnh cửa nam
					int y = chanO(goc, c[0], c[1], CHAN, CHAN + 6);
					if (y > 0) cho.add(new int[] {c[0], y, c[1]});
					else boQua("4A-7", "cot " + c[0] + "," + c[1] + " cua " + SAN_HAO + " khong co cho dung nen khong no o do");
				}
				int[] h = hao(goc);
				if (h != null) cho.add(h);
				else boQua("4A-7", "khong tim ra cho dung duoi hao cua " + SAN_HAO);
				if (cho.isEmpty()) throw new IllegalStateException("khong co cho nao de no");
				GameRules luat = t.w().getGameRules();
				boolean cu = luat.get(GameRules.MOB_GRIEFING); // máy thử có lúc tắt luật này để đo sát thương; tắt thì creeper nổ mà không vỡ gì
				traLuat = () -> luat.set(GameRules.MOB_GRIEFING, cu, b.s);
				luat.set(GameRules.MOB_GRIEFING, true, b.s);
				for (ItemEntity i : monQuanh(t.san().tam(), RONG)) monCu.add(i.getUUID());
				BlockPos o = goc(t.san());
				for (int[] c : cho) {
					Vec3 v = Vec3.atBottomCenterOf(o.offset(c[0], c[1], c[2]));
					noi.add(v);
					b.lenh("execute in " + MoiVao.CHIEU_SAN + " run summon minecraft:creeper " + v.x + " " + v.y + " " + v.z + " {ExplosionRadius:6b,Fuse:1s,ignited:1b}");
				}
			});
			nghi(60); // có ô nào vỡ thì đủ giờ cho dung nham, nước chảy vào
			chup(() -> t.san(), sau);
			lam(() -> {
				traLuat();
				int con2 = 0;
				for (Vec3 v : noi) con2 += t.w().getEntitiesOfClass(Creeper.class, new AABB(v, v).inflate(8)).size();
				kiem("4A-7 creeper 6 khoi da no", con2 == 0, noi.size() + " cho no " + noi + ", con lai " + con2);
				List<Integer> lech = khac(goc, sau);
				kiem("4A-7 no trong san khong pha khoi nao", lech.isEmpty(), ke(lech, goc, sau));
				kiem("4A-7 no trong san khong roi ra mon nao", monMoi(monCu).isEmpty(), monMoi(monCu));
				// nổ không làm vỡ được nữa nên bài tự đục, bằng đúng lối quái phá đường: để thử khối vỡ có rơi món không, và để lần mượn sau có chỗ phải vá
				int duc = 0;
				for (Vec3 v : noi) for (BlockPos o : BlockPos.betweenClosed(BlockPos.containing(v).offset(-1, -1, -1), BlockPos.containing(v).offset(1, 1, 1)))
					if (!t.w().getBlockState(o).isAir() && t.w().destroyBlock(o, true)) duc++;
				List<ItemEntity> roi = monMoi(monCu);
				kiem("4A-7 khoi cua san bi quai pha thi khong roi ra mon nao", duc > 0 && roi.isEmpty(), "duc " + duc + " o, roi " + roi);
				roi.forEach(Entity::discard); // để lại thì lúc trả sân chúng bị đưa ra điểm sinh chung
			});
		}

		private List<ItemEntity> monQuanh(Vec3 v, double xa) {
			return t.w().getEntitiesOfClass(ItemEntity.class, new AABB(v, v).inflate(xa));
		}

		/** Món nằm trong sân mà lúc trước chưa có. */
		private List<ItemEntity> monMoi(Set<UUID> cu) {
			return monQuanh(t.san().tam(), RONG).stream().filter(i -> !cu.contains(i.getUUID())).toList();
		}

		private void traLuat() {
			if (traLuat != null) traLuat.run();
			traLuat = null;
		}

		private ItemStack mon(Item loai) {
			ItemStack s = new ItemStack(loai);
			s.set(DataComponents.CUSTOM_NAME, Component.literal(dau));
			return s;
		}

		private List<ItemEntity> roi(ServerLevel w, Vec3 quanh) {
			return w.getEntitiesOfClass(ItemEntity.class, new AABB(quanh, quanh).inflate(16), i -> i.getItem().getHoverName().getString().equals(dau));
		}

		private void doVaThu() {
			lam(() -> {
				ServerLevel w = t.w();
				Vec3 v = p(A).position();
				ItemEntity i = new ItemEntity(w, v.x, v.y + 0.5, v.z, mon(Items.DIAMOND));
				i.setThrower(p(A));
				i.setNeverPickUp(); // không ai nhặt lại được thì mới đếm được đúng số viên
				w.addFreshEntity(i);
				var x = EntityTypes.WOLF.create(w, EntitySpawnReason.COMMAND);
				x.snapTo(v.x, v.y, v.z, 0, 0);
				x.tame(p(A));
				x.setOrderedToSit(true);
				x.setPermanentlyInvulnerable(true);
				w.addFreshEntity(x);
				rac.add(x);
				soi = x;
				Mob m = con.get(1).m;
				m.setItemSlot(EquipmentSlot.MAINHAND, mon(Items.ROTTEN_FLESH));
				m.setDropChance(EquipmentSlot.MAINHAND, 2);
			});
			ha("ha con quai cam do", 200, A, () -> con.get(1).m);
			lam(() -> {
				List<ItemEntity> nha = roi(t.w(), con.get(1).m.position());
				nha.forEach(ItemEntity::setNeverPickUp); // A đang đứng sát xác: nhặt mất thì không còn gì để xem sân có xoá không
				kiem("4A-6 truoc khi tra san: quai nha mon no cam", nha.stream().anyMatch(i -> i.getItem().is(Items.ROTTEN_FLESH)), nha);
				t.dung(KetQua.RUT, "Bài thử cho dừng trận.");
				kiem("4A-3 nguoi vao muon co phan ruong", phan.containsKey(ma.get(B)) && phan.get(ma.get(B)).values().stream().anyMatch(m -> !m.isEmpty()), phan.get(ma.get(B)));
			});
			doi("tran rut don xong", 400, () -> daDon);
		}

		private void ngoaiSan(Nhom tran) {
			ServerLevel sinhW = b.s.findRespawnDimension();
			Vec3 sinh = Vec3.atBottomCenterOf(sinhW.getRespawnData().pos());
			Supplier<List<ItemEntity>> ngoai = () -> {
				List<ItemEntity> ra = new ArrayList<>(roi(nha.get(A).w, nha.get(A).cho));
				for (ItemEntity i : roi(sinhW, sinh)) if (!ra.contains(i)) ra.add(i);
				return ra;
			};
			nhom = new Nhom("4A-6 do va thu sau tran", tran); // đồ và con sói do trận ấy để lại
			doi("do cua nguoi ra khoi san", 200, () -> !ngoai.get().isEmpty());
			nghi(40);
			lam(() -> {
				List<ItemEntity> ds = ngoai.get();
				rac.addAll(ds);
				int trong = roi(t.w(), t.san().tam()).size();
				for (Vec3 be : t.san().be()) trong += roi(t.w(), be).size();
				kiem("4A-6 ngoai san dung mot vien kim cuong, do cua quai mat", ds.size() == 1 && ds.getFirst().getItem().is(Items.DIAMOND) && ds.getFirst().getItem().getCount() == 1 && trong == 0, "ngoai " + ds + ", trong san " + trong);
				List<Entity> thay = new ArrayList<>();
				for (ServerLevel w : b.s.getAllLevels()) {
					Entity e = w.getEntity(soi.getUUID());
					if (e != null && !e.isRemoved()) thay.add(e);
				}
				rac.addAll(thay);
				kiem("4A-6 con dung mot con soi va o ngoai san", thay.size() == 1 && thay.getFirst().level() != t.w(), thay);
			});
		}

		private void muonLaiSanNo(Nhom tran, BlockState[] goc, BlockState[] sau) {
			nhom = new Nhom("4A-7 muon lai san da vo", tran); // chưa tới bước đục sân, hay trận còn giữ ô, thì lượt mượn này không nói lên gì
			Noi.San[] s = {null};
			muon(SAN_HAO, s, 0);
			doi("va xong san da vo", 1500, () -> s[0].xong());
			chup(() -> s[0], sau);
			lam(() -> {
				List<Integer> lech = khac(goc, sau);
				kiem("4A-7 muon lai dung san ay thi va du", lech.isEmpty() && oSo(s[0]) == oSo(t.san()), "o " + oSo(s[0]) + ", con lech " + ke(lech, goc, sau));
				s[0].tra();
			});
		}

		// ---------- 4A-4, 4A-10: các ca về khó ----------
		private void tranCaKho() {
			moNhom("4A-4, 4A-10 ve cho cu");
			lam(() -> datNha(A, b.s.getLevel(Level.NETHER), new BlockPos(104, 200, 104), -50));
			nghi(10);
			goi(A, SAN, 1, List.of(new Dot(List.of(QUAI), "")), List.of(B, C, D, E));
			boolean[] guc = new boolean[1];
			int[] luc = {-1, -1};
			Entity[] moc = {null};
			lam(() -> {
				Nha n = nha.get(A);
				n.w.getChunk(BlockPos.containing(n.cho));
				BlockPos o = BlockPos.containing(n.cho);
				boolean de = KhoiTam.dat(n.w, o, Blocks.STONE.defaultBlockState(), SONG, chu) & KhoiTam.dat(n.w, o.above(), Blocks.STONE.defaultBlockState(), SONG, chu);
				kiem("4A-4 cho cu cua A o Nether da bi xay de", de, n.w.getBlockState(o) + " " + n.w.getBlockState(o.above()));
				var heo = EntityTypes.PIG.create(t.w(), EntitySpawnReason.COMMAND);
				heo.setPos(p(B).position());
				heo.setNoAi(true);
				t.w().addFreshEntity(heo);
				rac.add(heo);
				kiem("4A-4 B dang cuoi", p(B).startRiding(heo, true, true) && p(B).isPassenger(), p(B).getVehicle());
				var gia = EntityTypes.ARMOR_STAND.create(t.w(), EntitySpawnReason.COMMAND);
				Vec3 v = t.san().be().getFirst();
				gia.setPos(v.x + 2, v.y, v.z);
				t.w().addFreshEntity(gia);
				rac.add(gia);
				moc[0] = gia;
				b.lenh("player " + E + " kill");
			});
			doi("E thoat game giua tran", 60, () -> b.nguoi(E) == null);
			lam(() -> t.dung(KetQua.RUT, "Bài thử cho dừng trận."));
			doi("sap het 15 giay xem ket qua", 400, () -> t.may.gd() == MayTrang.Gd.HET && t.may.conGiay() <= 1);
			nghi(5);
			lam(() -> {
				guc[0] = Guc.ep(p(C), true);
				if (!guc[0]) boQua("4A-4", "may thu khong lam guc duoc C (thieu mod Hardcore Revival), ca dang guc chua thu");
				// người giả của Carpet bị đá ngay khi chết thật, nên đặt máu về 0: với trận và với sân thì giống người ở màn hình chết
				ServerPlayer d = p(D);
				d.setPermanentlyInvulnerable(false);
				d.setHealth(0);
				Nhip2.lap(1, 1200, i -> {
					if (luc[0] < 0 && !t.w().players().contains(d)) luc[0] = Nhip2.tick();
					if (luc[1] < 0 && moc[0].isRemoved()) luc[1] = Nhip2.tick();
					return luc[0] < 0 || luc[1] < 0;
				});
			});
			doi("tran don khi D dang chet", 100, () -> daDon);
			doi("A, B, C ve", 300, () -> p(A).level() == nha.get(A).w && oNha(B) && oNha(C));
			lam(() -> {
				ServerPlayer a = p(A);
				double xa = a.position().distanceTo(nha.get(A).cho);
				boolean lot = a.level().noCollision(a, a.getBoundingBox().deflate(1e-7));
				kiem("4A-4 cho cu bi xay de thi dung cho trong sat do, khong ngat", lot && xa > 0.5 && xa < 6, "xa " + xa + ", lot nguoi " + lot + "; " + oDau(A));
				kiem("4A-4 dang cuoi thi xuong thu va ve dung cho", oNha(B) && !p(B).isPassenger(), oDau(B));
				if (guc[0]) kiem("4A-4 dang guc thi dung day va ve dung cho", oNha(C) && !Guc.dangGuc(p(C)), oDau(C));
				kiem("4A-10 D van o man hinh chet khi doi da ve", !p(D).isAlive(), oDau(D));
			});
			nghi(60);
			lam(() -> {
				kiem("4A-10 o san van ban khi D con o man hinh chet", luc[1] < 0, "tran don o tick 0, game go xac khoi chieu o tick " + (luc[0] < 0 ? "chua" : luc[0] - lucDon)
					+ ", o tra o tick " + (luc[1] < 0 ? "chua" : luc[1] - lucDon));
				ServerPlayer moi = b.s.getPlayerList().respawn(p(D), false, Entity.RemovalReason.KILLED);
				moi.connection.player = moi;
				kiem("4A-10 hoi sinh sau tran thi khong dung day trong san", moi.level() != t.w(), moi.level().dimension().identifier() + " " + moi.blockPosition().toShortString());
			});
			doi("D hoi sinh roi ve cho cu", 200, () -> oNha(D));
			doi("o san duoc tra", 200, () -> luc[1] >= 0);
			lam(() -> {
				kiem("4A-10 hoi sinh xong thi o san da duoc tra", luc[1] >= 0, "sau tran don " + (luc[1] - lucDon) + " tick");
				kiem("4A-4 dang o man hinh chet thi hoi sinh xong ve dung cho", oNha(D), oDau(D));
				Vec3 v = t.san().be().getFirst();
				b.lenh("player " + E + " spawn at " + v.x + " " + v.y + " " + v.z + " facing 0 0 in " + MoiVao.CHIEU_SAN + " in survival");
			});
			doi("E vao lai", 200, () -> b.nguoi(E) != null);
			lam(() -> kiem("4A-4 E vao lai con dau cho cu", !HoSo.docChu(p(E), "raid.ve.chieu").isEmpty() || oNha(E), oDau(E)));
			doi("E tu ve cho cu", 200, () -> oNha(E));
			lam(() -> kiem("4A-4 thoat giua tran, vao lai sau tran thi tu ve", oNha(E), oDau(E)));
		}

		// ---------- 4A-5: tắt máy êm ----------
		private void tranTatMay() {
			moNhom("4A-5 tat may");
			lam(() -> datNha(A, b.s.overworld(), new BlockPos(104, 240, 104), 37));
			nghi(10);
			goi(A, SAN, 1, List.of(new Dot(List.of(QUAI), "")), List.of(B));
			lam(() -> {
				boolean co = SoTG.so("raid2").get("dang") instanceof JsonObject o && o.get("id").getAsString().equals(t.id().toString()) && o.getAsJsonArray("doi").size() == 2;
				kiem("4A-5 dang danh thi so ghi tran voi du hai nguoi", co, SoTG.so("raid2").get("dang"));
				t.tatMay();
				kiem("4A-5 tat em: chia phan nhu rut lui, gach so, lan mo sau khong con gi de huy", kq == KetQua.RUT && daDon && !dangMo(), kq + ", don " + daDon + ", con trong so " + dangMo());
			});
			doi("hai nguoi trong san khong con tran thi tu ve", 200, () -> oNha(A) && oNha(B));
			lam(() -> {
				kiem("4A-5 nguoi con dau cho cu duoc dua ve", oNha(A) && oNha(B), oDau(A) + "; " + oDau(B));
				boQua("4A-5", "tat may that, giet tien trinh va mo lai phai lam ngoai game: tat em thi log khong co dong 'huy tran ... bi cat ngang', giet tien trinh thi co dung mot dong");
			});
		}

		// ---------- Dọn ----------
		/** Đăng ký trước mọi việc khác nên chạy đầu tiên, kể cả khi bài hỏng ở bước gọi người. */
		private void dungDon() {
			var soan = MoRaid.soan;
			b.don(() -> {
				dongTran();
				MoRaid.NGHE.remove(this);
				MoRaid.soan = soan;
			});
			b.don(cau::ket);
			b.don(this::traLuat);
			b.don(() -> rac.forEach(Entity::discard));
			b.don(() -> {
				for (String x : NGUOI) if (b.nguoi(x) != null) donNguoi(b.nguoi(x));
				for (String so : List.of(RuongRaid.SO, HuanCong.SO_NO, "qua", "boss_goi")) for (UUID u : ma.values()) if (SoTG.so(so).remove(u.toString()) != null) SoTG.ghi(so);
			});
			b.don(() -> KhoiTam.go(chu));
			b.don(() -> {
				if (khoaCu.remove("") != null) b.s.setDifficulty(Difficulty.PEACEFUL, true);
				for (String k : khoaCu.keySet().stream().toList().reversed()) CongTac.dat(k, khoaCu.get(k));
			});
		}

		private void donNguoi(ServerPlayer p) {
			for (String k : List.of("raid.ve.chieu", "raid.ve.ma")) if (!HoSo.docChu(p, k).isEmpty()) HoSo.ghiChu(p, k, "");
			List<String> so = new ArrayList<>(List.of("raid2.tang", "raid2.cong", "raid2.xem", "boss2.hang.b", "boss2." + maTrum, "quai." + QUAI));
			maNguyenLieu().forEach(m -> so.add("nl." + m));
			for (String k : so) if (HoSo.docSo(p, k) != 0) HoSo.ghiSo(p, k, 0);
			for (String k : List.of("x", "y", "z", "huong", "nghieng")) if (HoSo.docThuc(p, "raid.ve." + k) != 0) HoSo.ghiThuc(p, "raid.ve." + k, 0);
			p.getInventory().clearContent();
			p.stopRiding();
			p.setPermanentlyInvulnerable(false);
			if (Guc.dangGuc(p)) Guc.ep(p, false);
			if (!p.isAlive()) p.setHealth(p.getMaxHealth()); // lưu lúc máu bằng 0 thì lượt sau vào là chết sẵn
			if (!p.getClass().getName().contains("carpet")) b.s.getPlayerList().remove(p); // hồi sinh xong có thể không còn là người giả của Carpet, lệnh player kill không gỡ được
		}
	}
}
