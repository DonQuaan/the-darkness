package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2raid.MoRaid.DeBai;
import dq2raid.MoRaid.Dot;
import dq2raid.MoRaid.KetQua;
import dq2uyhiep.CongThuc;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Ngay;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm raid và Uy Hiếp, phần 3: dòng 25 tới 35 của bảng 4A. Chạy bằng /dq20 thu raid-3, chỉ có trên máy thử.
 * Mỗi dòng là một đoạn riêng: đoạn này hỏng thì đoạn sau vẫn chạy. Lúc đánh thì tăng nhịp server cho kịp giờ, đồng hồ chờ của trận được bấm nhanh;
 * mọi số giây in ra đổi từ tick (20 tick một giây) nên không lệch theo nhịp.
 */
public final class Thu2C implements Goi2 {
	private static final String A = "ThuRaid3A", B = "ThuRaid3B", BUA = "qn_bua_dung_day";
	private static final Identifier MAU = Identifier.fromNamespaceAndPath("thapdem", "thu3_mau"), MAU_LA = Identifier.fromNamespaceAndPath("thapdem", "thu3_la");
	/** Đúng mã mà cơ chế Trao Tế Lực gắn lên người nhận (CcTraoTeLuc). */
	private static final Identifier TE_LUC = Identifier.fromNamespaceAndPath("the-darkness", "trao_te_luc_nhan");
	/** Khoá cha đứng trước khoá con: bật cha rồi mới đọc được khoá con đang đặt gì. */
	private static final List<String> KHOA = List.of("mien", "nd", "nd.quai", "nd.boss", "raid2", "raid2.sau", "raid2.ruong", "uyhiep", "uyhiep.the");
	private static final List<String> SO = List.of("raid_dot", "raid_ruong", "raid_huancong", "raid2_sau", "raid_tuong", "uyhiep");
	private static final String DINH = "uyhiep.dinh", THU = "uyhiep.thu", PHEP = "uyhiep.phep", KHE = "uyhiep.khe", KHE_LUC = "uyhiep.khe.luc";
	private static final List<String> THUC = List.of(DINH, THU, PHEP, "raid.ve.x", "raid.ve.y", "raid.ve.z", "raid.ve.huong", "raid.ve.nghieng"), CHU = List.of("raid2.mang", "raid.ve.chieu", "raid.ve.ma");
	private static final List<String> SAN = List.of("vuon_da", "cau_vuc", "rung_cot", "hai_tang", "dam_nong", "lo_nung");
	private static final List<String> NAM_KHE = List.of("khe_khat_chien", "khe_con_mat", "khe_giap_day", "khe_gio_xoay", "khe_nhin_mieng");
	/** Quá chừng này giây thật thì bỏ các sân còn lại của dòng 26, để cả bài dưới 10 phút. */
	private static final int HAN_GIAY = 480;
	/** Tick một lượt quan sát trong sân: quái đi tới nơi, rồi đủ hơn 20 giây để con kẹt lộ ra. */
	private static final int LUOT = 700;
	/** Một con bị đưa về cửa quá số lượt này trong một đợt là đang ra vào vòng quanh. */
	private static final int VE_TOI_DA = 2;
	/** Bộ chạy bài coi log im 30 giây là đã xong, nên lúc phải đợi lâu thì cứ chừng này giây thật lại in một dòng. */
	private static final int NHAC_GIAY = 12;
	private static @Nullable Luot dang;
	/** Lúc tick đang chạy bắt đầu, nano giây. */
	private static long dauTick;

	@Override
	public void dangKy() {
		BaiThu2.dang("raid-3", b -> {
			dang = new Luot(b);
			dang.soanBai();
		});
		if (!BaiThu2.MAY_THU) return;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((nan, nguon, st) -> dang == null || !dang.doKhien(nan));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			if (dang != null) dang.traMoc();
			dang = null;
		});
		// Sổ tickTimes của game chốt trước END_SERVER_TICK nên không thấy việc của Nhip2: đo từ đầu tick tới sau mọi việc cuối tick, chỉ ghi khi bài đang chạy
		Identifier cuoi = Identifier.fromNamespaceAndPath("thapdem", "thu3_cuoi_tick");
		ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, cuoi);
		ServerTickEvents.END_SERVER_TICK.register(cuoi, s -> {
			if (dang != null) dang.ghiTick(System.nanoTime() - dauTick);
		});
	}

	// ---------- Tính toán thuần ----------
	/** Số nhát để hết mau. */
	static int soNhat(double mau, double moiNhat) {
		return moiNhat > 0 ? (int) Math.ceil(mau / moiNhat - 1e-6) : Integer.MAX_VALUE;
	}

	/** Lệch không quá phan (0,15 là 15 %) so với số mong. */
	static boolean gan(double thay, double mong, double phan) {
		return mong != 0 && Math.abs(thay / mong - 1) <= phan;
	}

	/** Đứng đúng chính giữa một cửa: chỉ có khi vừa được thả ra hay vừa bị đưa về, con đang đi không bao giờ khớp tới từng phần nghìn. */
	static boolean oCua(Vec3 v, List<Vec3> cua) {
		return cua.stream().anyMatch(c -> c.distanceToSqr(v) < 1e-6);
	}

	/** Chỗ ngang hông một thân quay yaw độ, bên gần tu hơn và cách nó bằng tu (ít nhất 1 khối), cùng độ cao với tu. */
	static Vec3 choHong(Vec3 quai, float yaw, Vec3 tu) {
		double r = Math.toRadians(yaw), dx = tu.x - quai.x, dz = tu.z - quai.z, xa = Math.max(1, Math.hypot(dx, dz));
		int ben = dx * Math.cos(r) + dz * Math.sin(r) < 0 ? -1 : 1;
		return new Vec3(quai.x + ben * Math.cos(r) * xa, tu.y, quai.z + ben * Math.sin(r) * xa);
	}

	/** Hệ số máu trùm phải nhận: tầng sâu nhân mọi phần máu của ngã rẽ. */
	static double heTrum(int tang, double mau, double mauHet, double mauTrum) {
		return TangSau.heMau(tang) * mau * mauHet * mauTrum;
	}

	/** Một loài xác sống không có nết làm lệch phép đo (không lao, không ẩn, không đỡ mặt trước); rỗng khi không có. */
	static String chonCon(Map<String, JsonObject> quai) {
		Set<String> hien = Set.of("theo_dan", "chua_ban", "manh_dem");
		for (var e : new TreeMap<>(quai).entrySet()) {
			JsonObject o = e.getValue();
			if (!Json2.chu(o, "loai", "").equals("thu_dich") || Json2.co(o, "nhap", false) || !Set.of("zombie", "husk").contains(Json2.chu(o, "than", ""))) continue;
			if (Json2.ds(o, "net").stream().allMatch(n -> hien.contains(Json2.chu(n, "ma", "")))) return e.getKey();
		}
		return "";
	}

	private static String so(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}

	private static void ghi(String chu) {
		Khoi2.LOG.info("[Thu] GHI {}", chu);
	}

	private static void boQua(String dong, String vi) {
		Khoi2.LOG.info("[Thu] BO QUA {}: {}", dong, vi);
	}

	/** Mọi thứ của một lượt chạy. */
	private static final class Luot implements MoRaid.Nghe {
		private final BaiThu2.Bai b;
		private final CauThu cau = new CauThu("raid-3", CauThu.RAID3);
		private final CongThuc.So cong = CongThuc.So.doc(Kho2.mot("bang", "uyhiep"));
		private final double mu = cong.mu(90);
		private final Set<String> bo = new HashSet<>();
		private final Map<String, Boolean> khoaCu = new LinkedHashMap<>();
		private final Map<String, JsonObject> soCu = new HashMap<>();
		private final Map<String, Map<String, Object>> hoSoCu = new HashMap<>();
		private final List<Entity> rac = new ArrayList<>();
		private final UUID chuKhoi = UUID.randomUUID(), tranRieng = UUID.randomUUID();
		private final long tu = System.nanoTime();
		private long nhacLuc = tu;
		private final float nhipCu;
		private final String khoCu;
		// móc của raid, trả về như cũ khi dọn
		private MoRaid.@Nullable VaoRa vaoCu;
		private MoRaid.@Nullable SoanDot soanCu;
		private Noi.@Nullable GoiBoss bossCu;
		private boolean daMoc;
		// trận đang thử
		private final SoanDot soan = new SoanDot();
		private DeBai de = new DeBai("", "tro", 2, "");
		private IntFunction<@Nullable Dot> dotRieng = d -> null;
		private @Nullable TranRaid t;
		private @Nullable KetQua kq;
		private List<UUID> phan = List.of();
		private List<String> khe = List.of(), kheGoc = List.of();
		private boolean hai, daMo, danh, camBoss, khoe;
		private final Map<UUID, Mob> quai = new HashMap<>();
		private final Map<UUID, Vec3> cuoi = new HashMap<>();
		/** Mã con quái -> số lượt bị đưa về cửa trong đợt đang đánh. */
		private final Map<UUID, Integer> veCua = new HashMap<>();
		private final Set<UUID> dangDap = new HashSet<>();
		/** Con bị đưa về nhiều lượt nhất trong một đợt của trận này, và số lượt ấy. */
		private int luotVe;
		private String conVe = "";
		private final Map<Integer, Double> giay = new TreeMap<>();
		private int tong, maxSong, dapNhip, dotLuc, luotNhot, nhotLuc;
		private double msDong, msMax;
		/** Thời gian trọn tick của 100 tick gần nhất, cùng cửa sổ với số trung bình của game. */
		private final long[] tickNs = new long[100];
		private int soTick;
		/** Tick nặng nhất của trận đang thử, nano giây. */
		private long tickNang;
		private @Nullable Mob nhot, tuongDaIn;
		private Vec3 choNhot = Vec3.ZERO;
		// trùm
		private String bossMa = "";
		private double bossHe;
		private @Nullable Vec3 bossCho;
		// gió và mắt
		private int gioTruoc;
		private boolean gioXong, matXong, matDay;
		/** Lần mở mắt mà bài đã dịch người đứng; lần khác thì không được chấm. */
		private int matMoc;
		private Vec3 gioA = Vec3.ZERO, gioB = Vec3.ZERO;
		private String matThay = "";

		Luot(BaiThu2.Bai b) {
			this.b = b;
			nhipCu = b.s.tickRateManager().tickrate();
			khoCu = b.s.overworld().getDifficulty().getSerializedName();
		}

		void ghiTick(long ns) {
			tickNs[soTick++ % tickNs.length] = ns;
			tickNang = Math.max(tickNang, ns);
		}

		/** Mili giây trung bình mỗi tick trong 100 tick gần nhất, gồm cả việc chạy ở END_SERVER_TICK. */
		private double msTick() {
			long tong = 0;
			for (long x : tickNs) tong += x;
			return tong / 1e6 / Math.clamp(soTick, 1, tickNs.length);
		}

		// ---------- Khung: bước lỗi chỉ bỏ đoạn của nó ----------
		private void hong(String d, Exception e) {
			bo.add(d);
			b.kiem(d + " chay khong loi", false, e);
			Khoi2.LOG.error("[Thu] HONG {}: nem loi", d, e);
			cau.bo(d, "nem loi " + e);
		}

		private void kiem(String y, boolean dung, Object thay) {
			b.kiem(y, dung, thay);
			cau.cham(y);
		}

		/** Bỏ một đoạn mà không phải do nó hỏng: vẫn kê đủ các câu không chạy. */
		private void boDoan(String d, String vi) {
			bo.add(d);
			boQua(d, vi);
			cau.bo(d, vi);
		}

		void lam(String d, BaiThu2.Viec v) {
			b.lam(() -> {
				if (bo.contains(d)) return;
				try {
					v.chay();
				} catch (Exception e) {
					hong(d, e);
				}
			});
		}

		/** Đang đợi: thỉnh thoảng in một dòng để bộ chạy bài biết bài còn sống. */
		private void nhac(String y) {
			if (System.nanoTime() - nhacLuc < NHAC_GIAY * 1_000_000_000L) return;
			nhacLuc = System.nanoTime();
			ghi("dang doi: " + y + ", " + so(phutThat()) + " phut that");
		}

		void cho(String d, String y, int han, BooleanSupplier xong) {
			cho(d, y, han, xong, () -> t == null ? "khong co tran" : "buoc " + t.may.gd() + ", dot " + t.may.dot() + ", con song " + t.conSong());
		}

		/** Đợi trong han tick; quá hạn thì đoạn d dừng ở đây, in ke cùng những câu của đoạn chưa kịp chấm. */
		void cho(String d, String y, int han, BooleanSupplier xong, Supplier<String> ke) {
			int[] n = {0};
			b.doi(y, han + 20, () -> {
				if (bo.contains(d)) return true;
				nhac(d + " " + y);
				try {
					if (xong.getAsBoolean()) return true;
				} catch (RuntimeException e) {
					hong(d, e);
					return true;
				}
				if (++n[0] < han) return false;
				bo.add(d);
				String thay;
				try {
					thay = ke.get();
				} catch (RuntimeException e) {
					thay = "khong ta duoc tinh hinh: " + e;
				}
				b.kiem(d + ": " + y, false, "qua " + han + " tick; " + thay);
				cau.bo(d, "qua " + han + " tick ma chua thay: " + y);
				return true;
			});
		}

		void nghi(String d, int tick) {
			int[] n = {0};
			b.doi("nghi", tick + 20, () -> {
				nhac(d);
				return bo.contains(d) || ++n[0] >= tick;
			});
		}

		ServerPlayer a() {
			return b.nguoi(A);
		}

		ServerPlayer b() {
			return b.nguoi(B);
		}

		private List<ServerPlayer> caHai() {
			return List.of(a(), b());
		}

		private void toc(float r) {
			b.s.tickRateManager().setTickRate(r);
		}

		private double phutThat() {
			return (System.nanoTime() - tu) / 60e9;
		}

		void soanBai() {
			b.don(cau::ket);
			b.don(this::dongVoi);
			b.don(this::traMoc);
			b.don(() -> {
				for (Entity e : rac) e.discard();
				KhoiTam.go(chuKhoi);
			});
			b.don(this::traNguoi);
			b.don(() -> {
				soCu.forEach((ma, cu) -> {
					JsonObject o = SoTG.so(ma);
					for (String k : List.copyOf(o.keySet())) o.remove(k);
					cu.entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
					SoTG.ghi(ma);
				});
				List<String> nguoc = new ArrayList<>(khoaCu.keySet()).reversed();
				for (String k : nguoc) CongTac.dat(k, khoaCu.get(k));
				toc(nhipCu);
				b.lenh("difficulty " + khoCu);
				dang = null;
			});
			b.goiNguoi(A);
			b.goiNguoi(B);
			b.nghi(20); // hồ sơ của người giả nạp sau lúc vào
			b.lam(this::chuanBi);
			dong31();
			dong32();
			dong33();
			dong34();
			dong35();
			b.lam(() -> CongTac.dat("uyhiep", false));
			b.nghi(25);
			dong30();
			dong28();
			dong29(3, "nr_da_day"); // hai cửa này cho hệ số khác hẳn 1: Mài Mòn ở tầng 3 ra 0,99, có áp hay không cũng như nhau
			dong27(1);
			dong27(6);
			dong25("cd_giu_thanh");
			dong25("cd_ho_tong");
			for (int i = 0; i < SAN.size(); i++) dong26(SAN.get(i), i);
			b.lam(() -> ghi("ca bai het " + so(phutThat()) + " phut that"));
		}

		private void chuanBi() {
			for (String k : KHOA) {
				khoaCu.put(k, Bat.co(k));
				CongTac.dat(k, true);
			}
			CongTac.dat("raid2.ruong", false);
			CongTac.dat("uyhiep", false);
			CongTac.dat("uyhiep.the", false);
			b.lenh("difficulty normal");
			for (String ma : SO) soCu.put(ma, SoTG.so(ma).deepCopy());
			List<String> dem = new ArrayList<>(List.of("uyhiep.tuoi", "uyhiep.thu.tuoi", "uyhiep.phep.tuoi", KHE, KHE_LUC, HuanCong.CONG, HuanCong.TANG, "raid2.co." + BUA, "raid2.xem"));
			Kho2.tatCa("quai").keySet().forEach(ma -> dem.add(Mon2.khoa("quai." + ma)));
			if (Kho2.mot("bang", "nguyenlieu") instanceof JsonObject o && o.get("muc") instanceof JsonObject m) m.keySet().forEach(ma -> dem.add("nl." + ma));
			for (ServerPlayer p : caHai()) {
				Map<String, Object> cu = new HashMap<>();
				for (String k : dem) cu.put(k, HoSo.docSo(p, k));
				for (String k : THUC) cu.put(k, HoSo.docThuc(p, k));
				for (String k : CHU) cu.put(k, HoSo.docChu(p, k));
				hoSoCu.put(p.getGameProfile().name(), cu);
				sanSang(p);
			}
			SoTG.so("uyhiep").addProperty("ngay_bat", Ngay.homNay(b.s) - 90); // bước cuối của lịch: quái theo sát sức người chơi nhất
			ghi("so mu dang thu " + mu + ", mcendgame " + (FabricLoader.getInstance().isModLoaded("mcendgame") ? "co" : "khong co"));
		}

		private static void sanSang(ServerPlayer p) {
			p.setGameMode(GameType.SURVIVAL);
			p.setPermanentlyInvulnerable(true);
			p.setHealth(p.getMaxHealth());
		}

		private void traNguoi() {
			for (String ten : List.of(A, B)) {
				ServerPlayer p = b.nguoi(ten);
				if (p == null) continue;
				p.setPermanentlyInvulnerable(false);
				p.setShiftKeyDown(false);
				for (Identifier ma : List.of(MAU, MAU_LA, TE_LUC)) p.getAttribute(Attributes.MAX_HEALTH).removeModifier(ma);
				p.removeAllEffects();
				p.getInventory().clearContent();
				if (Guc.dangGuc(p)) Guc.ep(p, false);
				if (p.isAlive()) p.setHealth(p.getMaxHealth());
				hoSoCu.getOrDefault(ten, Map.of()).forEach((k, v) -> {
					if (k.startsWith("raid.ve.") && oSan(p)) return; // còn kẹt trong sân thì giữ dấu, lần vào sau tự về
					if (v instanceof Long x && HoSo.docSo(p, k) != x) HoSo.ghiSo(p, k, x);
					else if (v instanceof Double x && HoSo.docThuc(p, k) != x) HoSo.ghiThuc(p, k, x);
					else if (v instanceof String x && !HoSo.docChu(p, k).equals(x)) HoSo.ghiChu(p, k, x);
				});
			}
		}

		// ---------- Uy Hiếp ----------
		private Mob khoiDam(ServerPlayer p, Vec3 lech) {
			Mob m = EntityTypes.HUSK.create(p.level(), EntitySpawnReason.COMMAND);
			m.setPos(p.position().add(lech));
			m.setNoAi(true);
			m.noPhysics = true; // chỗ sinh có thể vướng khối: không để nó ngạt mất máu, lệch số đo
			m.setPersistenceRequired();
			rac.add(m);
			p.level().addFreshEntity(m);
			return m;
		}

		/** Gỡ mọi thứ mod khác gắn thêm, để con nào cũng như con nào. */
		private static void chinh(Mob m, double mau) {
			for (EquipmentSlot o : EquipmentSlot.values()) m.setItemSlot(o, ItemStack.EMPTY);
			for (var a : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.MAX_HEALTH)) m.getAttribute(a).removeModifiers();
			m.getAttribute(Attributes.ARMOR).setBaseValue(0);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau);
			m.setHealth(m.getMaxHealth());
		}

		private static double don(ServerPlayer p, LivingEntity e, double dame) {
			float cu = e.getHealth();
			GayDon.don(p, e, dame);
			return cu - Math.max(0, e.getHealth());
		}

		/** Tắt Uy Hiếp để đỉnh đang nhớ được cất vào hồ sơ, làm viec rồi bật lại. */
		private void catDinh(String d, boolean batLai, BaiThu2.Viec viec) {
			b.lam(() -> CongTac.dat("uyhiep", false));
			nghi(d, 24);
			lam(d, () -> {
				viec.chay();
				if (batLai) CongTac.dat("uyhiep", true);
			});
		}

		/** Đặt hai đỉnh sức. Đỉnh độ bền trước đòn giáp không đỡ thì luôn xoá: nó phải tự đo lại từ máu và Bảo Vệ thật của người thử. */
		private static void datDinh(ServerPlayer p, double dinh, double thu) {
			HoSo.ghiThuc(p, DINH, dinh);
			HoSo.ghiThuc(p, THU, thu);
			HoSo.ghiThuc(p, PHEP, 0);
			HoSo.ghiSo(p, "uyhiep.phep.tuoi", 0);
			HoSo.ghiSo(p, "uyhiep.tuoi", 0);
			HoSo.ghiSo(p, "uyhiep.thu.tuoi", 0);
		}

		private void xoaDinh() {
			for (ServerPlayer p : caHai()) datDinh(p, 0, 0);
		}

		private static void mac(ServerPlayer p, boolean co) {
			Item[] mon = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, Items.NETHERITE_SWORD};
			EquipmentSlot[] o = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
			for (int i = 0; i < o.length; i++) p.setItemSlot(o[i], co ? new ItemStack(mon[i]) : ItemStack.EMPTY);
		}

		private void dong31() {
			String d = "4A-31";
			Mob[] m = new Mob[2];
			int[] n = {0, 0};
			lam(d, () -> {
				mac(a(), true);
				m[0] = khoiDam(a(), new Vec3(2, 0, 0));
			});
			nghi(d, 5);
			lam(d, () -> chinh(m[0], 500));
			catDinh(d, true, this::xoaDinh);
			cho(d, "chem 18 nhat day luc", 400, () -> {
				if (n[0]++ % 13 != 0) return false;
				m[0].setHealth(m[0].getMaxHealth());
				a().attack(m[0]);
				return ++n[1] >= 18;
			});
			catDinh(d, false, () -> {
				double c = cong.c(HoSo.docThuc(a(), DINH)), t = cong.t(HoSo.docThuc(a(), THU));
				kiem(d + " do netherite khong phu phep, kiem netherite: C quanh 1", c >= 0.7 && c <= 1.4, "C " + so(c) + ", suc danh " + so(c * cong.mocCong()));
				kiem(d + " do ben cua bo do ay: T quanh 1", gan(t, 1, 0.15), "T " + so(t) + ", diem " + Math.round(CongThuc.diem(c, t)));
				m[0].discard();
				mac(a(), false);
			});
			// người mạnh và người yếu cùng hạ một loại quái: đo từng nhát lúc tắt, rồi so thời gian hạ lúc bật với công thức
			double[] dame = {40, 10}, goc = new double[2];
			int[] ha = {0, 0}, nhip = {0};
			lam(d, () -> {
				for (int i = 0; i < 2; i++) m[i] = khoiDam(caHai().get(i), i == 0 ? new Vec3(2, 0, 0) : new Vec3(-2, 0, 0));
			});
			nghi(d, 5);
			lam(d, () -> {
				xoaDinh();
				for (int i = 0; i < 2; i++) {
					chinh(m[i], 500);
					goc[i] = don(caHai().get(i), m[i], dame[i]);
				}
				CongTac.dat("uyhiep", true);
			});
			cho(d, "danh lien 12 giay de lap dinh", 300, () -> {
				if (nhip[0]++ % 10 == 0) for (int i = 0; i < 2; i++) {
					m[i].setHealth(m[i].getMaxHealth());
					don(caHai().get(i), m[i], dame[i]);
				}
				return nhip[0] > 240;
			});
			lam(d, () -> {
				nhip[0] = 0;
				for (Mob x : m) chinh(x, 150);
			});
			cho(d, "ha xong hai con", 1200, () -> {
				if (++nhip[0] % 10 == 0) for (int i = 0; i < 2; i++) if (ha[i] == 0) {
					don(caHai().get(i), m[i], dame[i]);
					if (!m[i].isAlive()) ha[i] = nhip[0];
				}
				return ha[0] > 0 && ha[1] > 0;
			});
			lam(d, () -> {
				double[] mong = new double[2];
				for (int i = 0; i < 2; i++) {
					mong[i] = 10.0 * soNhat(150, goc[i] / CongThuc.dai(cong.c(goc[i] * 2), mu)); // hai nhát mỗi giây
					kiem(d + (i == 0 ? " nguoi manh" : " nguoi yeu") + ": thoi gian ha lech cong thuc duoi 15 %", gan(ha[i], mong[i], 0.15),
						"moi nhat " + so(goc[i]) + ", ha trong " + ha[i] / 20.0 + " giay, cong thuc " + mong[i] / 20 + " giay");
				}
				double thay = (double) ha[1] / ha[0];
				kiem(d + " ti so yeu tren manh dung cong thuc", gan(thay, mong[1] / mong[0], 0.15) && thay > 1, so(thay) + " so voi " + so(mong[1] / mong[0]));
			});
			boolean co = FabricLoader.getInstance().isModLoaded("mcendgame");
			b.lam(() -> boQua(d, "phan so sanh luc " + (co ? "khong co" : "co") + " MCEndgame: mod khong them bot duoc khi may dang chay, chay lai bai nay tren may thu " + (co ? "khong cai" : "co cai") + " mod ay"));
		}

		private void dong32() {
			String d = "4A-32";
			Mob[] m = new Mob[8];
			double[] mat = new double[2], dinh = new double[2];
			int[] nhip = {0};
			lam(d, () -> {
				for (int i = 0; i < 8; i++) m[i] = khoiDam(a(), new Vec3(2.5 * Math.cos(i * Math.PI / 4), 0, 2.5 * Math.sin(i * Math.PI / 4)));
			});
			nghi(d, 5);
			catDinh(d, true, () -> {
				xoaDinh();
				for (Mob x : m) chinh(x, 500);
			});
			for (int l = 0; l < 2; l++) {
				int luot = l;
				// chém thường 12,8 mỗi giây; lượt sau thêm Lốc Thép của Cuồng Chiến: 5 nhịp, mỗi nhịp 45 % đòn lên cả bầy
				cho(d, "danh 12 giay", 300, () -> {
					if (nhip[0] % 10 == 0) {
						for (Mob x : m) x.setHealth(x.getMaxHealth());
						don(a(), m[0], 6.4);
						if (luot == 1 && nhip[0] < 50) for (Mob x : m) don(a(), x, 3.6);
					}
					return ++nhip[0] > 240;
				});
				lam(d, () -> {
					nhip[0] = 0;
					mat[luot] = don(a(), m[1], 6.4);
				});
				catDinh(d, true, () -> dinh[luot] = HoSo.docThuc(a(), DINH));
			}
			lam(d, () -> {
				double lan = mat[0] / mat[1], mong = CongThuc.dai(cong.c(dinh[1]), mu) / CongThuc.dai(cong.c(dinh[0]), mu);
				kiem(d + " sau khi quet mot bay 8 con, quai don khong dai qua 2 lan", lan <= 2 && lan >= 1,
					"diem cong " + so(dinh[0]) + " len " + so(dinh[1]) + ", quai don dai gap " + so(lan) + " lan");
				kiem(d + " muc dai them dung cong thuc", gan(lan, mong, 0.15), so(lan) + " so voi " + so(mong));
				StringBuilder s = new StringBuilder();
				for (var x : cong.lich()) s.append(" ngay ").append((int) x.tuNgay()).append(": ").append(so(CongThuc.dai(cong.c(dinh[1]), x.mu())));
				ghi(d + " voi diem cong nay, do dai theo lich" + s);
				for (Mob x : m) x.discard();
			});
		}

		/** Phần máu một đòn lấy đi, người thử đầy máu trước và sau. */
		private double phanMat(String kieu, Mob ke, double st) {
			ServerPlayer p = a();
			float day = p.getMaxHealth();
			p.setHealth(day);
			p.damageCooldownTime = 0;
			// có MCEndgame thì đòn đánh tay tính theo sức đánh của quái và bỏ qua con số của lệnh: đặt cả hai cho máy nào cũng ra đúng st
			ke.getAttribute(Attributes.ATTACK_DAMAGE).removeModifiers();
			ke.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(st);
			b.lenh(String.format(Locale.ROOT, "damage %s %.3f minecraft:%s by %s", A, st, kieu, ke.getStringUUID()));
			double mat = (day - p.getHealth()) / day;
			p.setHealth(day);
			return mat;
		}

		/**
		 * Phần đau phải đến từ thứ còn được tính cho cả ba kiểu đòn. Đòn giáp không đỡ (chiêu phép của boss) chỉ chấm theo máu riêng, Bảo Vệ và bậc món
		 * (vòng 11), nên cho người thử máu thật gấp 10 mốc thủ: không giáp thì hai đỉnh độ bền bằng nhau và Uy Hiếp tự đo ra, không ghi tay vào hồ sơ.
		 */
		private void dong33() {
			String d = "4A-33";
			double[] doDuoc = new double[2];
			String[] ten = {"don thuong", "chieu bao truoc cua boss", "don phan cua boss"}, kieu = {"mob_attack", "indirect_magic", "thorns"};
			double[] tran = {cong.tran(false), cong.tran(true), cong.tran(false)}, st = new double[3], goc = new double[3];
			Mob[] m = new Mob[2];
			lam(d, () -> {
				for (int i = 0; i < 2; i++) m[i] = khoiDam(a(), new Vec3(i == 0 ? 2 : -2, 0, 0));
			});
			nghi(d, 5);
			catDinh(d, true, () -> {
				chinh(m[0], 100);
				chinh(m[1], 100);
				m[1].addTag("dqboss");
				a().setPermanentlyInvulnerable(false);
				var mau = a().getAttribute(Attributes.MAX_HEALTH);
				mau.addOrUpdateTransientModifier(new AttributeModifier(MAU, 10 * cong.mocThu() - a().getMaxHealth(), AttributeModifier.Operation.ADD_VALUE));
				a().setHealth(a().getMaxHealth());
				for (int i = 0; i < 3; i++) {
					double thu = phanMat(kieu[i], m[i == 0 ? 0 : 1], 6);
					st[i] = thu > 0 ? 3 / thu : 10; // chỉnh theo độ khó để đòn gốc đúng nửa thanh máu
					goc[i] = phanMat(kieu[i], m[i == 0 ? 0 : 1], st[i]);
				}
				datDinh(a(), 0, 0);
			});
			nghi(d, 25);
			lam(d, () -> {
				ghi(d + " mau rieng cua nguoi thu " + so(a().getMaxHealth()) + ", bang " + so(cong.t(a().getMaxHealth())) + " lan moc thu");
				for (int i = 0; i < 3; i++) {
					double mat = phanMat(kieu[i], m[i == 0 ? 0 : 1], st[i]);
					kiem(d + " " + ten[i] + " dung o tran " + Math.round(tran[i] * 100) + " %", gan(goc[i], 0.5, 0.05) && gan(mat, tran[i], 0.03) && mat <= tran[i] + 0.002,
						"goc " + so(goc[i] * 100) + " % mau, Dau " + so(CongThuc.dau(cong.t(a().getMaxHealth()), mu)) + ", mat " + so(mat * 100) + " %");
				}
			});
			catDinh(d, false, () -> {
				doDuoc[0] = HoSo.docThuc(a(), THU);
				doDuoc[1] = HoSo.docThuc(a(), PHEP);
				ghi(d + " Uy Hiep tu do: do ben " + so(doDuoc[0]) + ", do ben truoc don giap khong do " + so(doDuoc[1]));
			});
			b.lam(() -> {
				for (Mob x : m) if (x != null) x.discard();
				if (a() == null) return;
				a().getAttribute(Attributes.MAX_HEALTH).removeModifier(MAU);
				sanSang(a());
			});
		}

		private void dong34() {
			String d = "4A-34";
			double[] v = new double[4];
			catDinh(d, true, () -> datDinh(a(), 40, 100));
			nghi(d, 25);
			lam(d, () -> {
				v[0] = Noi.the.the(a());
				b.lenh("player " + A + " kill");
			});
			cho(d, "nguoi gia thoat", 200, () -> a() == null);
			b.lam(() -> {
				if (a() == null) b.lenh("player " + A + " spawn");
			});
			cho(d, "nguoi gia vao lai", 200, () -> a() != null);
			nghi(d, 45);
			lam(d, () -> {
				sanSang(a());
				v[1] = Noi.the.the(a());
			});
			catDinh(d, true, () -> {
				double dinh = HoSo.docThuc(a(), DINH), thu = HoSo.docThuc(a(), THU);
				kiem(d + " thoat ra vao lai thi dinh con nguyen", gan(dinh, 40, 0.02) && gan(thu, 100, 0.02) && gan(v[1], v[0], 0.02),
					"dinh 40 con " + so(dinh) + ", thu 100 con " + so(thu) + ", he so " + so(v[0]) + " con " + so(v[1]));
				datDinh(a(), 0, 0);
			});
			Identifier[] them = {null, TE_LUC, MAU_LA};
			for (int i = 0; i < 3; i++) {
				int luot = i;
				lam(d, () -> {
					if (them[luot] == null) return;
					a().getAttribute(Attributes.MAX_HEALTH).addOrUpdateTransientModifier(new AttributeModifier(them[luot], 4, AttributeModifier.Operation.ADD_VALUE));
				});
				nghi(d, 25);
				if (i == 1) lam(d, () -> kiem(d + " mo duoc trang Uy Hiep luc dang muon mau", So2.moTrang(a(), "uyhiep"), "mau toi da " + a().getMaxHealth()));
				catDinh(d, true, () -> {
					v[luot + 1] = HoSo.docThuc(a(), THU);
					if (them[luot] != null) a().getAttribute(Attributes.MAX_HEALTH).removeModifier(them[luot]);
					datDinh(a(), 0, 0);
				});
			}
			lam(d, () -> {
				kiem(d + " do ben khong tang theo mau muon cua Trao Te Luc", gan(v[2], v[1], 0.01), so(v[1]) + " va " + so(v[2]));
				kiem(d + " mau that cua rieng minh thi co tinh", v[3] > v[1] * 1.1, so(v[1]) + " len " + so(v[3]));
			});
			b.lam(() -> boQua(d, "phan tat mo server: bai dang chay trong chinh server ay; thu tay bang cach xem /dq15-hoso xem truoc va sau khi mo lai"));
		}

		private void bamKhe(String d, int nac) {
			lam(d, () -> {
				So2.moTrang(a(), "uyhiep");
				b.lenh("execute as " + A + " run dq bam so2.uyhiep khe:" + nac);
			});
			nghi(d, 10); // cửa bấm nút nhận tối đa 5 lần mỗi giây thật
		}

		private void nacLa(String d, String y, int nac) {
			lam(d, () -> kiem(d + " " + y, HoSo.docSo(a(), KHE) == nac, "nac " + HoSo.docSo(a(), KHE) + ", yen " + Nhip2.tuGiaoChien(a()) + " tick, doi khe luc " + HoSo.docSo(a(), KHE_LUC)
				+ ", gio choi " + a().getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME))));
		}

		private void dong35() {
			String d = "4A-35";
			var gio = Stats.CUSTOM.get(Stats.PLAY_TIME);
			int[] gioCu = {-1};
			double[] the = {0};
			Mob[] m = {null};
			lam(d, () -> {
				CongTac.dat("uyhiep.the", true);
				HoSo.ghiSo(a(), KHE, 0);
				HoSo.ghiSo(a(), KHE_LUC, 0);
				m[0] = khoiDam(a(), new Vec3(2, 0, 0));
				toc(100);
			});
			cho(d, "yen 30 giay", 700, () -> Nhip2.tuGiaoChien(a()) >= 600);
			b.lam(() -> toc(20));
			bamKhe(d, 1);
			nacLa(d, "nang lan dau duoc ngay", 1);
			bamKhe(d, 2);
			nacLa(d, "nang lan hai lien tay thi bi tu choi", 1);
			lam(d, () -> {
				gioCu[0] = a().getStats().getValue(gio);
				a().getStats().setValue(a(), gio, gioCu[0] + 11900);
			});
			bamKhe(d, 2);
			nacLa(d, "moi choi 11.900 tick thi van chua duoc", 1);
			lam(d, () -> a().getStats().setValue(a(), gio, a().getStats().getValue(gio) + 100));
			bamKhe(d, 2);
			nacLa(d, "du 12.000 tick choi thi nang duoc", 2);
			lam(d, () -> {
				the[0] = Noi.the.the(a());
				CongTac.dat("uyhiep.the", false);
				double tat = Noi.the.the(a());
				CongTac.dat("uyhiep.the", true);
				kiem(d + " tat uyhiep.the thi nac 2 coi nhu 0, ho so giu nguyen", gan(the[0] / tat, Math.sqrt(1.4 * 1.3), 0.02) && HoSo.docSo(a(), KHE) == 2,
					"he so " + so(the[0]) + " ve " + so(tat) + ", nac trong ho so " + HoSo.docSo(a(), KHE));
				don(a(), m[0], 1);
			});
			bamKhe(d, 0);
			nacLa(d, "vua giao chien thi chua ha duoc", 2);
			b.lam(() -> toc(100));
			cho(d, "yen lai 30 giay", 700, () -> Nhip2.tuGiaoChien(a()) >= 600);
			b.lam(() -> toc(20));
			bamKhe(d, 0);
			nacLa(d, "yen 30 giay thi ha duoc, khong phai cho 12.000 tick", 0);
			b.lam(() -> {
				CongTac.dat("uyhiep.the", false);
				if (a() != null && gioCu[0] >= 0) a().getStats().setValue(a(), gio, gioCu[0]);
				if (m[0] != null) m[0].discard();
			});
		}

		// ---------- Trận thử ----------
		private static boolean oSan(@Nullable ServerPlayer p) {
			return p != null && p.level().dimension().identifier().toString().equals(MoiVao.CHIEU_SAN);
		}

		/** Thay phần mời, phần soạn đợt và cửa gọi trùm bằng bản của bài; đưa vào, đưa về vẫn là mã thật. */
		private void moc() {
			if (daMoc) return;
			daMoc = true;
			vaoCu = MoRaid.vaoRa;
			soanCu = MoRaid.soan;
			bossCu = Noi.boss;
			MoRaid.NGHE.add(this);
			if (vaoCu != null) MoRaid.vaoRa = new MoRaid.VaoRa() {
				@Override public void moi(@Nullable ServerPlayer p, int tang, Consumer<List<ServerPlayer>> xong) { xong.accept(hai ? caHai() : List.of(a())); }

				@Override public void vao(ServerPlayer p, MoRaid.Tran x) { vaoCu.vao(p, x); }

				@Override public void ve(ServerPlayer p) { vaoCu.ve(p); }
			};
			MoRaid.soan = new MoRaid.SoanDot() {
				@Override public DeBai deBai(int n, int tang) { return de; }

				@Override public Dot dot(MoRaid.Tran x, int dot) {
					Dot r = dotRieng.apply(dot);
					return r != null ? r : soan.dot(x, dot);
				}
			};
			Noi.boss = new Noi.GoiBoss() {
				@Override public boolean goi(String ma, ServerLevel w, Vec3 cho, double heMau, double heSt, @Nullable UUID raid, Noi.KhiXong khi) {
					if (camBoss || !bossCu.goi(ma, w, cho, heMau, heSt, raid, khi)) return false;
					bossMa = ma;
					bossHe = heMau;
					bossCho = cho;
					return true;
				}

				@Override public void tan(UUID raid) { bossCu.tan(raid); }
			};
		}

		private void traMoc() {
			if (!daMoc) return;
			daMoc = false;
			MoRaid.NGHE.remove(this);
			MoRaid.vaoRa = vaoCu;
			MoRaid.soan = soanCu;
			Noi.boss = bossCu;
		}

		private void khoeLen(boolean co) {
			khoe = co;
			for (ServerPlayer p : caHai()) {
				p.setPermanentlyInvulnerable(!co); // quái phải nhắm và đánh trúng được thì mới đo được con nào kẹt
				var mau = p.getAttribute(Attributes.MAX_HEALTH);
				if (co) mau.addOrUpdateTransientModifier(new AttributeModifier(MAU, 1000, AttributeModifier.Operation.ADD_VALUE));
				else mau.removeModifier(MAU);
				p.setHealth(p.getMaxHealth());
			}
		}

		/** Bấm nhanh đồng hồ của trận tới bước cần; mọi mốc giữa đường vẫn được gọi như thường. */
		private void tua(TranRaid x, MayTrang.Gd toi) {
			for (int i = 0; i < 200 && x.may.gd() != toi && x.may.gd() != MayTrang.Gd.XONG; i++) x.may.nhip(TranRaid.BUOC);
		}

		private void moTran(String d, DeBai deBai, int tang, boolean haiNguoi, boolean batTu, IntFunction<@Nullable Dot> rieng, List<String> kheThem) {
			lam(d, () -> {
				moc();
				de = deBai;
				hai = haiNguoi;
				dotRieng = rieng;
				khe = kheThem;
				daMo = danh = camBoss = false;
				t = null;
				kq = null;
				phan = List.of();
				bossMa = "";
				bossCho = null;
				giay.clear();
				maxSong = 0;
				msDong = msMax = 0;
				tickNang = 0;
				luotVe = 0;
				conVe = "";
				khoeLen(batTu);
				toc(20); // dán sân đếm bằng tick mà nạp chunk đi theo giờ thật
			});
			cho(d, "mo duoc tran", 400, () -> daMo || (daMo = MoRaid.mo.mo(a(), tang)));
			cho(d, "san dan xong, ca doi vao san", 1500, () -> t != null && t.nguoi().size() == (haiNguoi ? 2 : 1));
			lam(d, () -> {
				tua(t, MayTrang.Gd.DOT);
				toc(100);
				tickNang = 0; // tick dán sân đã có MuonSan2 đo riêng
			});
		}

		/** Bỏ quái còn lại của đợt để sang giờ nghỉ, rồi bấm nhanh tới đợt sau. */
		private void quaDot(String d, MayTrang.Gd toi) {
			lam(d, () -> {
				t.boHangCho();
				quai.values().forEach(Entity::discard);
			});
			cho(d, "het dot", 200, () -> t.may.gd() == MayTrang.Gd.NGHI);
			lam(d, () -> tua(t, toi));
		}

		private void dongVoi() {
			danh = false;
			TranRaid x = t;
			if (x == null) b.lenh("dq20 raid dung");
			else {
				x.dung(KetQua.RUT, "Bài thử dừng trận.");
				tua(x, MayTrang.Gd.XONG);
			}
			if (bossCu != null) bossCu.tan(tranRieng);
		}

		private void dongTran() {
			int[] n = {0};
			b.lam(() -> {
				if (daMo) ghi("tick nang nhat tu luc vao dot dau " + so(tickNang / 1e6) + " ms"); // sân bị bỏ qua thì không có trận nào để nói
				daMo = false;
				toc(20);
				KhoiTam.go(chuKhoi);
				nhot = null;
				dongVoi();
			});
			b.doi("ve cho cu", 700, () -> {
				nhac("ca doi ve cho cu");
				return ++n[0] > 600 || t == null && !oSan(a()) && !oSan(b());
			});
			b.lam(() -> {
				if (n[0] > 600) ghi("sau 30 giay van con nguoi trong san");
				if (a() != null && b() != null) khoeLen(false);
			});
			b.nghi(5);
		}

		// ---------- Nghe trận ----------
		@Override
		public void batDau(MoRaid.Tran x) {
			if (!(x instanceof TranRaid r)) return;
			t = r;
			kheGoc = List.copyOf(r.khe());
			if (!khe.isEmpty()) {
				r.khe().clear();
				r.khe().addAll(khe);
			}
		}

		@Override
		public void moDot(MoRaid.Tran x, int dot) {
			dotLuc = Nhip2.tick();
			quai.clear();
			cuoi.clear();
			veCua.clear();
			dangDap.clear();
			tong = dapNhip = gioTruoc = matMoc = 0;
			gioXong = matXong = matDay = false;
			ghi("dot " + dot + "/" + x.soDot() + " tang " + x.tang() + " san " + x.san().ma() + ", " + so(phutThat()) + " phut that");
		}

		@Override
		public void quaiSinh(MoRaid.Tran x, Mob m) {
			quai.put(m.getUUID(), m);
			tong++;
		}

		@Override
		public void nghi(MoRaid.Tran x, int dot) {
			giay.put(dot, (Nhip2.tick() - dotLuc) / 20.0);
		}

		@Override
		public void het(MoRaid.Tran x, KetQua ket) {
			kq = ket;
			phan = MayTrang.duPhan(x);
		}

		@Override
		public void don(MoRaid.Tran x) {
			if (t == x) t = null;
			for (String ten : List.of(A, B)) if (b.nguoi(ten) instanceof ServerPlayer p) SoTG.so(RuongRaid.SO).remove(p.getStringUUID()); // quà của người giả không để lại cho lượt trao sau trận
		}

		/** Chạy sau mọi gói khác trong cùng nhịp: con vừa bị đưa về cửa còn đứng đúng giữa cửa. */
		@Override
		public void nhip(MoRaid.Tran x, int tuoi) {
			if (x != t) return;
			if (khoe) for (ServerPlayer p : t.nguoi()) p.setHealth(p.getMaxHealth());
			quai.values().removeIf(m -> m.isRemoved() || !m.isAlive());
			Vec3 dich = giuViec();
			for (Mob m : quai.values()) {
				Vec3 v = m.position(), cu = cuoi.put(m.getUUID(), v);
				if (cu == null || cu.distanceToSqr(v) < 0.25 || !oCua(v, x.san().cua())) continue;
				int luot = veCua.merge(m.getUUID(), 1, Integer::sum);
				if (luot > luotVe) {
					luotVe = luot;
					conVe = Noi.quai.ma(m) + " (" + m.getType().toShortString() + ")";
				}
				ghi("dua ve cua: " + ta(m, cu) + ", luot " + luot);
				if (dich != null && cu.distanceTo(dich) <= 8) dangDap.add(m.getUUID());
			}
			double ms = msTick();
			if (quai.size() >= maxSong) {
				maxSong = quai.size();
				msDong = ms;
			}
			msMax = Math.max(msMax, ms);
			xemTuong();
			if (danh) danhThay(tuoi);
			if (TangSau.cuoc(x) instanceof TangSau.Cuoc c && c.dang) xemKhe(c);
		}

		/** Con gì, đứng đâu so với tâm sân, cách người bao xa: đủ để biết nó kẹt vì mặt sân hay vì bầy quanh người đã chật. */
		private String ta(Mob m, Vec3 cho) {
			Vec3 tam = t.san().tam(), o = cho.subtract(tam);
			double nguoi = t.nguoi().stream().mapToDouble(p -> p.position().distanceTo(cho)).min().orElse(-1);
			return Noi.quai.ma(m) + " (" + m.getType().toShortString() + ") o " + Math.round(o.x) + "," + Math.round(o.y) + "," + Math.round(o.z) + (SanRaid.trongSan(cho.x, cho.z, tam, 0) ? "" : " NGOAI SAN")
				+ ", cach nguoi " + so(nguoi) + ", co " + so(m.getBbWidth()) + (m.getTarget() == null ? ", khong nham ai" : "");
		}

		/** Lõi không vỡ, xe không hết giờ, để quái đập được lâu; trả chỗ quái đang nhắm tới. */
		private @Nullable Vec3 giuViec() {
			ChienDich.Cuoc c = ChienDich.cuoc(t);
			if (c == null || !c.dang || c.luat.dich() == null) return null;
			c.luat.gio = Math.min(c.luat.gio, 1);
			if (c.luat instanceof LuatCD.GiuThanh l) {
				l.mau = l.day;
				if (l.canh > 0) dapNhip += TranRaid.BUOC;
			} else if (c.luat instanceof LuatCD.HoTong l && l.ket == 2) dapNhip += TranRaid.BUOC;
			LuatCD.Cho o = c.luat.dich();
			return new Vec3(o.x(), o.y(), o.z());
		}

		/**
		 * Đánh thay người giả: 24 sát thương mỗi giây vào con trong 5 khối, không có thì bắn 8 mỗi giây vào con gần nhất.
		 * Người giả đứng yên giữa sân nên phải làm hộ hai việc mà người chơi nào cũng làm: vòng ra hông con mang giáp mặt trước (nhatHong), và đỡ đòn khi
		 * tướng phất Cờ Khát Máu (doKhien). Thiếu một trong hai thì có đợt không bao giờ sạch, tuỳ đợt ấy bốc trúng con nào, cờ nào.
		 */
		private void danhThay(int tuoi) {
			for (ServerPlayer p : t.nguoi()) {
				List<Mob> gan = quai.values().stream().filter(LivingEntity::isAlive).sorted(Comparator.comparingDouble(p::distanceToSqr)).toList();
				for (Mob m : gan) {
					boolean kiem = m.distanceTo(p) <= 5;
					if (!kiem && tuoi % 20 != 0 || nhatHong(p, m, kiem ? 12 : 8)) break;
				}
			}
		}

		/** Một nhát từ ngang hông, cách như chỗ đang đứng: không trúng giáp mặt trước, cũng không ăn thêm phần đánh lưng, nên đúng số sát thương đã ghi. */
		private static boolean nhatHong(ServerPlayer p, Mob m, double dame) {
			Vec3 cu = p.position(), hong = choHong(m.position(), m.yBodyRot, cu);
			p.setPos(hong.x, hong.y, hong.z);
			try {
				return GayDon.don(p, m, dame);
			} finally {
				p.setPos(cu.x, cu.y, cu.z);
			}
		}

		/** Người thử đang đỡ đòn: Cờ Khát Máu cho con nào đánh trúng người lành 35 % máu, tướng từ 69 máu trở lên mà mỗi giây đánh trúng một nhát là hồi nhanh hơn 24 sát thương mỗi giây. */
		boolean doKhien(LivingEntity nan) {
			if (!danh || t == null || !(TuongDich.co(t) instanceof TuongDich.TrangThai x) || x.luat == null || !x.luat.ma().equals("tg_khat_mau")) return false;
			return nan instanceof ServerPlayer p && t.nguoi().contains(p);
		}

		/** Đợt này ai làm tướng, phất cờ gì: in một dòng khi vừa phong, để biết đợt lâu hay kẹt vì đâu. */
		private void xemTuong() {
			TuongDich.TrangThai x = TuongDich.co(t);
			if (x == null || x.tuong == null || x.luat == null || x.tuong == tuongDaIn) return;
			tuongDaIn = x.tuong;
			ghi("tuong dot " + t.dot() + ": " + Noi.quai.ma(x.tuong) + " (" + x.tuong.getType().toShortString() + "), co " + x.luat.ma() + ", " + so(x.tuong.getMaxHealth()) + " mau"
				+ (danh && x.luat.ma().equals("tg_khat_mau") ? ", nguoi gia do khien tron" : ""));
		}

		/** Những con còn sống lúc quá hạn: đủ để biết nó dai, nó lành lại hay không ai với tới. */
		private String conLai() {
			if (t == null) return "khong co tran";
			TuongDich.TrangThai x = TuongDich.co(t);
			StringBuilder ra = new StringBuilder("buoc " + t.may.gd() + ", dot " + t.may.dot() + ", con song " + t.conSong() + ", co " + (x == null || x.luat == null ? "khong" : x.luat.ma()));
			quai.values().stream().filter(LivingEntity::isAlive).limit(8).forEach(m -> ra.append("; ").append(ta(m, m.position())).append(", mau ").append(so(m.getHealth())).append('/').append(so(m.getMaxHealth()))
				.append(x != null && x.tuong == m ? ", la tuong" : "").append(GayDon.duoc(a(), m) ? "" : ", don cua nguoi khong an vao no"));
			return ra.toString();
		}

		// ---------- 25: lõi và xe ----------
		private void dong25(String cd) {
			String d = "4A-25 " + cd;
			moTran(d, new DeBai(cd, "tro", 2, "rung_cot"), 1, false, true, x -> null, List.of());
			cho(d, "quai bat dau ra", 200, () -> tong >= 4);
			lam(d, this::nhotMot);
			cho(d, "quai dap 35 giay", 3000, () -> dapNhip >= LUOT && Nhip2.tick() - nhotLuc >= 700);
			lam(d, () -> {
				Vec3 dich = giuViec();
				int song = 0, toi = 0;
				for (Mob m : quai.values()) if (m != nhot && m.isAlive()) {
					song++;
					if (dich != null && m.position().distanceTo(dich) <= 6) toi++;
					else ghi(d + " chua toi: " + ta(m, m.position()));
				}
				double xa = dich == null ? 0 : a().position().distanceTo(dich);
				kiem(d + " nguoi dung xa ma quai van di toi noi", xa > 6 && song > 0 && toi * 2 >= song, toi + "/" + song + " con trong 6 khoi quanh dich, nguoi cach " + so(xa) + " khoi");
				kiem(d + " con dang dap khong bi dua ve cua", dangDap.isEmpty(), "dap " + dapNhip / 20 + " giay, " + dangDap.size() + " con bi dua ve luc dang o dich, " + veCua.size() + "/" + tong + " con bi dua ve tinh ca duong di");
				kiemLuotVe(d);
				if (nhot == null) boQua(d, "con khong co duong: khong nhot duoc con nao trong san");
				else {
					// Luật kẹt: con bị kéo mà 400 tick không nhích được thì hết được coi là bận và được đưa về cửa đúng một lượt;
					// riêng con đứng trong 8 khối quanh đích (gặm lõi, chắn xe) thì đứng yên là đúng việc, không bị đưa về.
					int ve = veCua.getOrDefault(nhot.getUUID(), 0);
					boolean satDich = dich != null && choNhot.distanceTo(dich) <= 8;
					boolean dung = satDich ? ve == 0 && nhot.position().distanceTo(choNhot) < 1.5 : ve == 1;
					kiem(d + " con khong co duong: xa dich thi duoc dua ve cua dung mot luot, sat dich thi van la dang ban", nhot.isAlive() && dung,
						"nhot " + (Nhip2.tick() - nhotLuc) / 20 + " giay sau " + luotNhot + " khoi, bi dua ve " + ve + " luot, cho nhot cach dich " + (dich == null ? "?" : so(choNhot.distanceTo(dich))) + ", con cach cho nhot " + so(nhot.position().distanceTo(choNhot)));
				}
			});
			dongTran();
		}

		/** Thả một con rồi vây kín bằng khối rào: nó muốn tới đích mà không có lối nào. */
		private void nhotMot() {
			nhot = null;
			nhotLuc = Nhip2.tick();
			luotNhot = 0;
			String ma = chonCon(Kho2.tatCa("quai"));
			ServerLevel w = t.w();
			for (double xa = 0.35; xa < 0.7 && nhot == null; xa += 0.05) for (Vec3 cua : t.san().cua()) {
				BlockPos o = CongSu.san(w, BlockPos.containing(t.san().tam().lerp(cua, xa)));
				if (o == null || !w.getBlockState(o).isAir() || !w.getBlockState(o.above()).isAir() || !CongSu.trong(w, o)) continue;
				if (ma.isEmpty() || !(t.tha(ma, 0) instanceof Mob m)) return;
				choNhot = Vec3.atBottomCenterOf(o);
				m.teleportTo(choNhot.x, choNhot.y, choNhot.z);
				for (int y = 0; y < 2; y++) for (Direction h : Direction.Plane.HORIZONTAL) if (KhoiTam.dat(w, o.relative(h).above(y), Blocks.BARRIER.defaultBlockState(), 20000, chuKhoi)) luotNhot++;
				if (KhoiTam.dat(w, o.above(2), Blocks.BARRIER.defaultBlockState(), 20000, chuKhoi)) luotNhot++;
				nhot = m;
				return;
			}
		}

		// ---------- 26: sáu sân ----------
		private void dong26(String ma, int thu) {
			String d = "4A-26 " + ma;
			int[] ve = {0}, ra = {0};
			b.lam(() -> {
				if (thu == 0) ghi("4A-26 hai tran moi san gop thanh hai dot cua mot tran, moi dot " + LUOT / 20 + " giay, de khoi dan san hai lan");
				if (phutThat() * 60 < HAN_GIAY) return;
				boDoan(d, "da chay " + so(phutThat()) + " phut, bo san nay de ca bai duoi 10 phut");
			});
			moTran(d, new DeBai("", dq2nen.He.TAM_HE.get(thu % dq2nen.He.TAM_HE.size()), 3, ma), 1, false, true, x -> null, List.of());
			for (int l = 0; l < 2; l++) {
				nghi(d, LUOT);
				lam(d, () -> {
					ve[0] += veCua.size();
					ra[0] += tong;
				});
				if (l == 0) quaDot(d, MayTrang.Gd.DOT);
			}
			lam(d, () -> {
				double phanVe = ra[0] == 0 ? 1 : (double) ve[0] / ra[0];
				String thay = ve[0] + "/" + ra[0] + " con phai dua ve cua, " + so(phanVe * 100) + " %";
				if (ma.equals("vuon_da") || ma.equals("cau_vuc")) kiem(d + " khong qua mot phan muoi", ra[0] > 0 && phanVe <= 0.1, thay);
				else kiem(d + " co quai ra de dem", ra[0] > 0, thay);
				kiemLuotVe(d);
			});
			dongTran();
		}

		/** Đếm con khác nhau không thấy được một con bay ra bay vào mãi: đếm lượt theo từng con. */
		private void kiemLuotVe(String d) {
			kiem(d + " khong con nao bi dua ve cua qua " + VE_TOI_DA + " luot mot dot", luotVe <= VE_TOI_DA, "nhieu nhat " + luotVe + " luot " + conVe);
		}

		// ---------- 27: nhịp trận và sức máy ----------
		private void dong27(int tang) {
			String d = "4A-27 tang " + tang;
			moTran(d, new DeBai("", "loi", 3, "rung_cot"), tang, tang > 1, true, x -> null, List.of());
			for (int l = 1; l <= 2; l++) {
				lam(d, () -> {
					Vec3 tam = t.san().tam();
					for (ServerPlayer p : t.nguoi()) p.teleportTo(tam.x, tam.y, tam.z);
					danh = true;
				});
				cho(d, "don xong dot " + l, 3600, () -> t.may.gd() == MayTrang.Gd.NGHI, this::conLai);
				b.lam(() -> danh = false); // cả khi đoạn đã hỏng: để sót thì trận sau cũng bị đánh thay
				if (l == 1) lam(d, () -> tua(t, MayTrang.Gd.DOT));
			}
			lam(d, () -> {
				kiem(d + " khong qua 30 con cung luc", maxSong > 0 && maxSong <= 30, maxSong + " con; giay moi dot " + giay);
				kiem(d + " may theo kip 20 nhip moi giay luc dong nhat", msDong > 0 && msDong < 50, so(msDong) + " ms moi tick luc dong nhat, trung binh cao nhat " + so(msMax) + " ms, tick nang nhat " + so(tickNang / 1e6) + " ms");
			});
			b.lam(() -> boQua(d, "tran that dai 5 toi 7 dot, day chi do 2 dot thuong voi suc danh 24 moi giay moi nguoi; giay cua dot trum phai thu tay"));
			if (tang > 1) phanTrum("4A-29 tang " + tang, d, tang, "nr_mai_mon");
			dongTran();
		}

		// ---------- 28: không trùm nào gọi được ----------
		private void dong28() {
			String d = "4A-28";
			SoanDot rong = new SoanDot(new Random(), List::of); // đúng cái khung thấy khi mọi boss dữ liệu đều tắt
			long[] cong = {0};
			moTran(d, new DeBai("", "tro", 2, "rung_cot"), 1, false, true, x -> rong.dot(t, x), List.of());
			lam(d, () -> {
				camBoss = true;
				cong[0] = HoSo.docSo(a(), HuanCong.CONG);
			});
			quaDot(d, MayTrang.Gd.TRUM);
			cho(d, "tran tu ket thuc", 800, () -> kq != null);
			lam(d, () -> {
				double lau = (Nhip2.tick() - dotLuc) / 20.0;
				long them = HoSo.docSo(a(), HuanCong.CONG) - cong[0];
				kiem(d + " khong co trum thi tran rut lui chu khong treo", kq == KetQua.RUT, kq + " sau " + so(lau) + " giay cua dot cuoi");
				kiem(d + " ca doi giu phan", phan.contains(a().getUUID()) && them > 0, phan.size() + " nguoi co phan, them " + them + " huan cong");
			});
			b.lam(() -> {
				camBoss = false;
				ghi(d + " khong sua config/dq-boss.json duoc luc may chay, nen chan ngay o cua goi trum (tra false nhu khi boss tat)");
			});
			dongTran();
		}

		// ---------- 29: trùm tầng cao và ngã rẽ ----------
		private void dong29(int tang, String nga) {
			String d = "4A-29 tang " + tang;
			String con = chonCon(Kho2.tatCa("quai"));
			moTran(d, new DeBai("", "tro", 3, "rung_cot"), tang, false, true, x -> x < 3 ? new Dot(List.of(con), "") : null, List.of());
			quaDot(d, MayTrang.Gd.DOT);
			lam(d, () -> {
				t.boHangCho();
				quai.values().forEach(Entity::discard);
			});
			cho(d, "nghi sau dot 2", 300, () -> t.may.gd() == MayTrang.Gd.NGHI);
			phanTrum(d, d, tang, nga);
			dongTran();
		}

		private @Nullable Mob timTrum() {
			if (bossCho == null || t == null) return null;
			for (Mob m : t.w().getEntitiesOfClass(Mob.class, new AABB(bossCho, bossCho).inflate(16), x -> x.isAlive() && x.entityTags().contains("dqboss"))) return m;
			return null;
		}

		/** Đang nghỉ sau đợt 2, đợt kế là trùm. truoc: đoạn phải chạy trọn thì mới tới được đây. */
		private void phanTrum(String d, String truoc, int tang, String maNga) {
			NgaRe.Nga nga = NgaRe.Nga.doc(maNga, MoRaid.muc(maNga) instanceof JsonObject o ? o : new JsonObject());
			double[] mau = new double[2], he = {0};
			b.lam(() -> {
				if (bo.contains(truoc) && !bo.contains(d)) boDoan(d, "doan " + truoc + " hong giua chung nen chua toi duoc dot trum");
			});
			lam(d, () -> {
				NgaRe.Trang tr = NgaRe.trang(t);
				kiem(d + " nghi sau dot 2 thi mo nga re", tr.bau != null && tr.bau.cua.size() == 2, tr.bau == null ? "khong mo" : tr.bau.cua.stream().map(NgaRe.Nga::ten).toList());
				tr.bau = null;
				tr.cho = nga; // đội chọn đúng cửa cần đo
				tua(t, MayTrang.Gd.TRUM);
			});
			cho(d, "trum ra san", 500, () -> timTrum() != null);
			nghi(d, 5);
			lam(d, () -> {
				he[0] = bossHe;
				mau[0] = timTrum().getAttribute(Attributes.MAX_HEALTH).getBaseValue();
				double mong = heTrum(tang, nga.mau(), nga.mauHet(), nga.mauTrum());
				kiem(d + " khung dua dung he so mau cho trum", gan(he[0], mong, 0.01), nga.ten() + ": " + so(he[0]) + " so voi " + so(mong));
				Map<String, Integer> hang = new TreeMap<>();
				Object keHoach = t.nho().remove("raid-dot");
				for (int i = 0; i < 40; i++) {
					hang.merge(Kho2.mot("boss", soan.dot(t, t.soDot()).boss()) instanceof JsonObject o ? Json2.chu(o, "hang", "?") : "khong co", 1, Integer::sum);
					t.nho().remove("raid-dot");
				}
				if (keHoach != null) t.nho().put("raid-dot", keHoach);
				kiem(d + (tang >= 6 ? " trum hang A va S deu ra" : " trum hang A ra"), hang.getOrDefault("A", 0) > 0 && (tang < 6 || hang.getOrDefault("S", 0) > 0), "40 lan soan: " + hang);
				t.dung(KetQua.RUT, "Bài thử đã đo xong trùm.");
			});
			nghi(d, 30);
			lam(d, () -> {
				if (!bossCu.goi(bossMa, t.w(), bossCho, 1, 1, tranRieng, (ha, ai) -> { })) throw new IllegalStateException("khong goi lai duoc trum " + bossMa);
			});
			cho(d, "trum doi chung ra san", 100, () -> timTrum() != null);
			lam(d, () -> {
				mau[1] = timTrum().getAttribute(Attributes.MAX_HEALTH).getBaseValue();
				bossCu.tan(tranRieng);
				kiem(d + " mau trum nhan dung he so", gan(mau[0] / mau[1], he[0], 0.02), bossMa + ": " + so(mau[0]) + " mau so voi " + so(mau[1]) + " khi he so 1, gap " + so(mau[0] / mau[1]));
			});
		}

		// ---------- 30: năm khế ----------
		private void dong30() {
			String d = "4A-30";
			String con = chonCon(Kho2.tatCa("quai"));
			Mob[] m = {null};
			double[] st = new double[3];
			JsonObject[] giap = {null};
			int[] guc = {0};
			moTran(d, new DeBai("", "tro", 2, "rung_cot"), 5, true, false, x -> new Dot(List.of(con), ""), NAM_KHE);
			cho(d, "quai ra san", 200, () -> !quai.isEmpty());
			lam(d, () -> {
				kiem(d + " tang 5 tu boc mot khe", kheGoc.size() == 1, kheGoc);
				kiem(d + " du nam khe cung chay", TangSau.cuoc(t).khe.keySet().containsAll(NAM_KHE), TangSau.cuoc(t).khe.keySet());
				toc(20);
				m[0] = quai.values().iterator().next();
				m[0].setNoAi(true);
				chinh(m[0], 1000);
				b.lenh("player " + A + " sneak");
				a().setShiftKeyDown(true);
				b().setShiftKeyDown(false);
				// Nhịn Miệng: đi đúng đường bấm chuột phải của game
				ServerPlayer p = b();
				ItemStack banh = new ItemStack(Items.BREAD, 3);
				p.setItemSlot(EquipmentSlot.MAINHAND, banh);
				p.getFoodData().setFoodLevel(8);
				p.setHealth(p.getMaxHealth());
				InteractionResult chan = p.gameMode.useItem(p, p.level(), banh, InteractionHand.MAIN_HAND);
				kiem(d + " Nhin Mieng: day mau thi khong an duoc, khong mat mon", chan == InteractionResult.FAIL && !p.isUsingItem() && p.getMainHandItem().getCount() == 3,
					chan + ", con " + p.getMainHandItem().getCount() + " o banh, mau " + p.getHealth());
				p.setHealth(p.getMaxHealth() * 0.25f);
				p.gameMode.useItem(p, p.level(), banh, InteractionHand.MAIN_HAND);
				kiem(d + " Nhin Mieng: duoi 30 % mau thi an duoc", p.isUsingItem(), "mau " + p.getHealth() + "/" + p.getMaxHealth());
				p.stopUsingItem();
				a().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
				giap[0] = TangSau.cuoc(t).khe.remove("khe_giap_day");
			});
			for (int i = 0; i < 3; i++) {
				int luot = i;
				nghi(d, 25);
				lam(d, () -> {
					ServerPlayer p = a();
					m[0].teleportTo(p.getX() + 1.5, p.getY(), p.getZ());
					m[0].setHealth(m[0].getMaxHealth());
					m[0].damageCooldownTime = 0;
					p.setOnGround(luot < 2);
					p.fallDistance = luot < 2 ? 0 : 1;
					p.attack(m[0]);
					st[luot] = m[0].getMaxHealth() - m[0].getHealth();
					p.setOnGround(true);
					p.fallDistance = 0;
					if (luot == 0) TangSau.cuoc(t).khe.put("khe_giap_day", giap[0]);
				});
			}
			lam(d, () -> {
				kiem(d + " Giap Day: don dung dat con 55 %", gan(st[1] / st[0], 0.55, 0.15), so(st[0]) + " con " + so(st[1]));
				kiem(d + " Giap Day: nhay bo xuong thi an du", st[2] >= st[0] * 0.95, "bo xuong " + so(st[2]) + ", khong khe " + so(st[0]));
				a().setHealth(6);
			});
			nghi(d, 22);
			lam(d, () -> a().setHealth(16));
			nghi(d, 22);
			lam(d, () -> {
				kiem(d + " Khat Chien: mau hoi tu ngoai bi keo lai", a().getHealth() <= 6.5, "6 len 16 roi con " + a().getHealth());
				HoSo.ghiChu(a(), HuanCong.MANG, BUA);
				HoSo.ghiSo(a(), "raid2.co." + BUA, 1);
				guc[0] = Guc.ep(a(), true) ? Nhip2.tick() : -1;
				if (FabricLoader.getInstance().isModLoaded("hardcorerevival")) kiem(d + " ep guc duoc de thu bua", guc[0] >= 0, "mau " + a().getHealth());
				else boQua(d, "bua dung day: may thu khong co mod guc nen khong ai guc duoc");
			});
			cho(d, "bua keo day", 200, () -> guc[0] < 0 || !Guc.dangGuc(a()));
			lam(d, () -> guc[0] = guc[0] < 0 ? -1 : Nhip2.tick() - guc[0]);
			nghi(d, 30);
			lam(d, () -> {
				if (guc[0] >= 0) kiem(d + " bua day voi 5 tim khong bi Khat Chien keo tut lai", a().isAlive() && a().getHealth() >= 9.9 && HoSo.docSo(a(), "raid2.co." + BUA) == 0,
					"nam " + guc[0] / 20.0 + " giay, 1,5 giay sau khi day con " + a().getHealth() + " mau, bua con " + HoSo.docSo(a(), "raid2.co." + BUA));
				a().setShiftKeyDown(true); // vừa gục dậy thì thế cúi có thể đã mất, mà Gió Xoáy cần người này cúi
				toc(100);
			});
			cho(d, "gio xoay va con mat deu toi luot", 1500, () -> gioXong && matXong);
			lam(d, () -> {
				double cui = gioA.horizontalDistance(), dung = gioB.horizontalDistance();
				kiem(d + " Gio Xoay: cui thi bam dat, dung thang thi bi thoi", cui < 0.3 && dung > 1, "van toc nguoi cui " + so(cui) + ", nguoi dung " + so(dung));
				kiem(d + " Con Mat: dung yen khong bi phat, nhuc nhich thi bi", matDay, matThay);
			});
			dongTran();
		}

		/** Đọc hai lệnh có báo trước đúng nhịp chúng tới lượt. */
		private void xemKhe(TangSau.Cuoc c) {
			ServerPlayer p = a(), q = b();
			if (!hai || p == null || q == null || khe.isEmpty()) return;
			if (gioTruoc > 0 && c.gioNo == 0 && !Guc.dangGuc(p) && !gioXong) {
				gioA = p.getDeltaMovement();
				gioB = q.getDeltaMovement();
				gioXong = true;
			}
			gioTruoc = c.gioNo;
			if (matXong || c.matNo == 0 || c.tuoi < c.matNo || Guc.dangGuc(p)) return;
			if (c.tuoi == c.matNo) {
				matMoc = c.matNo;
				p.removeEffect(MobEffects.SLOWNESS);
				q.removeEffect(MobEffects.SLOWNESS);
				q.teleportTo(q.getX() + 1.5, q.getY(), q.getZ()); // nhịp vừa rồi đã lấy mốc chỗ đứng
			} else if (matMoc == c.matNo && c.tuoi >= c.matNo + 2 * TangSau.BUOC) {
				matDay = !p.hasEffect(MobEffects.SLOWNESS) && !c.ai(p.getUUID()).nguoi && q.hasEffect(MobEffects.SLOWNESS) && c.ai(q.getUUID()).nguoi;
				matThay = "dung yen: cham chan " + p.hasEffect(MobEffects.SLOWNESS) + "; dich 1,5 khoi: cham chan " + q.hasEffect(MobEffects.SLOWNESS);
				matXong = true;
			}
		}
	}
}
