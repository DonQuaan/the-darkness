package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.HoiChieu;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dq2nen.loi.ThamSo;
import dqchung.Guc;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Chạy các dòng của món 2.0 đang cầm tay chính: chia sự kiện của Nhip2 tới từng Dong, lo hồi chiêu, gộp hệ số sát thương.
 * Đối tượng Dong và tham số dựng một lần rồi giữ; trạng thái từng người nằm trong Cam, mất khi thoát. Chỉ chạy ở luồng server.
 */
public final class ChayDong implements Goi2 {
	/** Nhóm của thành phần use_cooldown trên món: vòng hồi vẽ ở nhóm này. */
	static final Identifier NHOM = Identifier.fromNamespaceAndPath("thapdem", "chieu");
	/** Pha chạy sau mọi bên nghe việc bấm vào khối: trạm, chuông, mốc giải đố, cách phá boss được hỏi trước rồi mới tới chiêu trên món. */
	private static final Identifier SAU_CUNG = Identifier.fromNamespaceAndPath("thapdem", "dong_bam_khoi");
	static final double HE_IT = 0.8, HE_NHIEU = 1.5;
	/** Dòng chỉ ăn khi vào đúng thế (sau lưng, mình sắp gục, nó sắp gục): được vượt HE_NHIEU tới mức cao nhất khuôn của nó cho khai. */
	private static final Set<String> DUNG_THE = Set.of("dam_lung", "cuong_mau", "ket_lieu");
	/** Dòng đọc món ở tay phụ làm mẫu: khối quặng mẫu ở tay phụ thì không bao giờ bị đặt nhầm xuống. */
	private static final String DOC_TAY_PHU = "do_quang";
	/** Tra lại món đang cầm sau từng này tick, để đổi công tắc hay đổi dấu trên món có hiệu lực. */
	private static final int NHO_MON = 10;

	/** Một dòng trên một món. bam: chuột phải dùng được (khuôn có "hoi" và lớp có cài dung). */
	static final class DongCam {
		final String ma, ten;
		final Dong dong;
		final ThamSo p;
		final int hoi;
		final boolean bam;
		/** Hệ số lớn nhất dòng này được đưa ra. */
		final double tran;
		/** Đang ở trong ha hoặc phaKhoi của chính dòng này: khối, quái do nó hạ thêm không gọi lại nó. */
		private boolean dangHa, dangPha;

		DongCam(JsonObject khai, JsonObject so, Dong dong, int rgb) {
			ma = Json2.chu(khai, "ma", "?");
			ten = Json2.chu(khai, "ten", ma);
			this.dong = dong;
			p = new ThamSo(khai, so, rgb);
			hoi = p.co("hoi") ? p.nguyen("hoi") : 0;
			bam = hoi > 0 && coDung(dong);
			tran = tran(ma, khai);
		}
	}

	/** Một mã món đã dựng xong các dòng; bam là các dòng chuột phải theo thứ tự trong tệp. */
	record Mon(String ma, boolean congCu, int bac, He he, List<DongCam> dong, List<DongCam> bam) {}

	/** Một người: món đang cầm (nhớ NHO_MON tick) và bốn số riêng của từng dòng. */
	static final class Cam {
		final UUID ai;
		final Map<String, double[]> nho = new HashMap<>();
		private @Nullable ServerPlayer nguoi;
		private @Nullable ItemStack vat;
		private int luc;
		@Nullable Mon mon;
		Dong.Dung[] dung = {};
		/** Món và bảng hồi đã vẽ vòng lần cuối; khác đi là vẽ lại. */
		private @Nullable Mon vongMon;
		private @Nullable ItemCooldowns vongBang;
		/** Tick chiêu ra gần nhất, và tick khung nhận hộ một lần bấm vào khối. */
		private int lucChieu = -10, lucKhoi = -10;

		Cam(UUID ai) {
			this.ai = ai;
		}

		void dat(@Nullable ServerPlayer p, @Nullable ItemStack s, @Nullable Mon m, int bac) {
			mon = m;
			dung = new Dong.Dung[m == null ? 0 : m.dong.size()];
			for (int i = 0; i < dung.length; i++) {
				DongCam c = m.dong.get(i);
				dung[i] = new Dong.Dung(p, s, m.ma, bac, m.he, c.p, nho.computeIfAbsent(c.ma, k -> new double[4]));
			}
		}
	}

	/** Kết quả một lần chuột phải: dong null là món không có gì để dùng; con là số tick còn phải đợi. */
	record Bam(@Nullable DongCam dong, int con, boolean xong) {}

	private interface Viec {
		void chay(DongCam c, Dong.Dung d);
	}

	private static final Bam KHONG = new Bam(null, 0, false);
	private static final Map<String, Mon> MON = new HashMap<>();
	private static final Map<String, Dong> LOP = new HashMap<>();
	private static final Set<String> DA_BAO = new HashSet<>();
	private static final Map<UUID, Cam> CAM = new HashMap<>();
	private static final Map<Class<?>, Boolean> KHOI_CO_VIEC = new HashMap<>();
	/** Thoát ra vào lại vẫn còn hồi; mục hết hạn được dọn mỗi phút. */
	static final HoiChieu HOI = new HoiChieu();

	@Override
	public void dangKy() {
		Nhip2.DANH_TRUNG.add((p, nan, s, st) -> {
			if (st > 0 && cuaMon(p, s) && conDanh(p)) moi(camCua(p, s), "trung", (c, d) -> c.dong.trung(d, nan, s, st));
		});
		Nhip2.HA_QUAI.add((p, nan, s) -> {
			if (cuaMon(p, s) && conDanh(p)) ha(camCua(p, s), nan);
		});
		Nhip2.BI_DANH.add((p, ke, s, st) -> {
			if (conDanh(p)) moi(cam(p), "biDanh", (c, d) -> c.dong.biDanh(d, ke, st));
		});
		Nhip2.PHA_KHOI.add((p, o, cu) -> {
			if (conDanh(p)) phaKhoi(cam(p), o, cu);
		});
		Nhip2.DUNG_MON.add(ChayDong::chuotPhai);
		UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, SAU_CUNG);
		UseBlockCallback.EVENT.register(SAU_CUNG, (ai, w, tay, o) -> {
			if (!(ai instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
			try {
				return bamKhoi(p, tay, o);
			} catch (RuntimeException x) {
				bao("bam khoi", "loi luc bam mon vao khoi", x);
				return InteractionResult.PASS;
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			try {
				tenBan(e);
			} catch (RuntimeException x) {
				bao("ten ban", "khong dat duoc sat thuong mui ten", x);
			}
		});
		Nhip2.moiNguoi(20, ChayDong::nhipCam);
		Nhip2.moi(1200, s -> {
			HOI.don(Nhip2.tick());
			CAM.keySet().removeIf(u -> s.getPlayerList().getPlayer(u) == null);
		});
		Nhip2.RA.add(p -> CAM.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> xoaHet());
		LopDon.them("dong", LuatDon.VAI, d -> d.nguoiDanh() && cuaMon(d.nguoi(), d.nguon()) ? he(camCua(d.nguoi(), d.nguon()), d.doi()) : 1);
	}

	static void xoaHet() {
		CAM.clear();
		HOI.xoa();
	}

	// ---- tính toán, thử được ngoài game

	/** Dòng chuột phải thứ mấy: đứng là 0, ngồi là 1; món chỉ có một dòng thì đứng hay ngồi đều là nó; không có dòng nào thì -1. */
	static int chon(int soDong, boolean ngoi) {
		return soDong <= 0 ? -1 : ngoi && soDong > 1 ? 1 : 0;
	}

	/** Nhân thêm hệ số của một dòng; số lạ (NaN, vô cực, không dương) coi là 1. */
	static double gop(double dangCo, double them) {
		return Double.isFinite(them) && them > 0 ? dangCo * them : dangCo;
	}

	static double ep(double he) {
		return ep(he, HE_NHIEU);
	}

	static double ep(double he, double tran) {
		return Double.isFinite(he) ? LuatDon.kep(he, HE_IT, tran) : 1;
	}

	/** Trần riêng của một dòng, lấy từ "den" của "he" trong khuôn để số khai trên món luôn là số chơi ra. */
	static double tran(String ma, JsonObject khai) {
		if (!DUNG_THE.contains(ma) || !(khai.get("so") instanceof JsonObject so) || !(so.get("he") instanceof JsonObject he)) return HE_NHIEU;
		return Math.max(HE_NHIEU, 1 + Json2.so(he, "den", 0));
	}

	/**
	 * Sát thương gốc của mũi tên để một phát căng đủ gây khoảng "danh": tên bay 3 khối mỗi tick, phần chí mạng thêm trung bình một phần tư (nên chia 3,75),
	 * game làm tròn lên và cộng thêm chừng 1,5. Kéo non thì tên bay chậm nên vẫn yếu. Không thấp hơn tên thường.
	 */
	static double gocTen(double danh) {
		return Math.max(2, (danh - 1.5) / 3.75);
	}

	/** Nền kéo dây: sát thương nằm ở mũi tên chứ không ở nhát đập. */
	static boolean nenBan(String nen) {
		return nen.equals("bow") || nen.equals("crossbow");
	}

	/**
	 * Nền tự làm việc khác khi bấm vào khối, nên chiêu không tới lượt. Bật lửa thì luôn nhường chiêu; rìu, cuốc đất, xẻng thì chỉ khi là vũ khí,
	 * vì công cụ còn phải tước vỏ, xới đất, làm đường.
	 */
	static boolean nhuongChieu(boolean congCu, String nen) {
		return nen.equals("flint_and_steel") || !congCu && (nen.endsWith("_axe") || nen.endsWith("_hoe") || nen.endsWith("_shovel"));
	}

	/** Loại khối có việc riêng khi bấm chuột phải (rương, cửa, TNT, lửa trại...): lớp của nó tự cài một trong hai hàm dùng khối. Không đọc được thì coi là có. */
	static boolean khoiCoViec(Class<?> khoi) {
		return KHOI_CO_VIEC.computeIfAbsent(khoi, k -> {
			try {
				for (Class<?> c = k; c != null && c != BlockBehaviour.class; c = c.getSuperclass())
					for (Method m : c.getDeclaredMethods()) if (m.getName().equals("useWithoutItem") || m.getName().equals("useItemOn")) return true;
				return false;
			} catch (LinkageError e) {
				return true;
			}
		});
	}

	/** Món ở tay phụ là quặng mẫu của dòng chuột phải đang chọn. Đuốc, đá cuội ở tay phụ thì không phải mẫu. */
	static boolean lamMau(String dong, String tayPhu) {
		return dong.equals(DOC_TAY_PHU) && DongDoQuang.loai(tayPhu) != null;
	}

	/** Số giây hiện cho người chơi: làm tròn lên, còn 1 tick vẫn là 1 giây. */
	static int giay(int tick) {
		return (Math.max(0, tick) + 19) / 20;
	}

	static String khoaHoi(UUID ai, String dong) {
		return dong + "|" + ai;
	}

	/** Lớp có tự cài dung hay chỉ dùng bản rỗng: dòng bị động có "hoi" (đệm rơi) không chiếm chuột phải. */
	static boolean coDung(Dong d) {
		try {
			return d.getClass().getMethod("dung", Dong.Dung.class).getDeclaringClass() != Dong.class;
		} catch (NoSuchMethodException e) {
			return false;
		}
	}

	/**
	 * Đòn phóng bằng món phong có tính cho món mã ma đang cầm không. Tên bắn, đinh ba ném mang theo món đã phóng nó: bắn xong đổi sang món khác
	 * thì món mới không được hưởng. Nguồn không nói món nào thì tính cho món đang cầm.
	 */
	static boolean cungMon(@Nullable ItemStack phong, String ma) {
		return phong == null || phong.isEmpty() || Mon2.ma(phong).equals(ma);
	}

	/** Cho món vào nhóm vòng hồi NHOM, thiếu thì máy người chơi không vẽ gì. Đã có thì thôi; trả true khi vừa gắn. */
	static boolean ganNhom(ItemStack s) {
		UseCooldown c = s.get(DataComponents.USE_COOLDOWN);
		if (c != null && c.cooldownGroup().filter(NHOM::equals).isPresent()) return false;
		s.set(DataComponents.USE_COOLDOWN, new UseCooldown(0.05f, Optional.of(NHOM))); // số giây phải dương; 1 tick là không đáng kể
		return true;
	}

	/** Số tick vòng hồi cần vẽ trên món: dòng chuột phải nào còn lâu nhất. */
	static int vong(Cam n, int nay) {
		int dai = 0;
		if (n.mon != null) for (DongCam c : n.mon.bam) dai = Math.max(dai, HOI.con(khoaHoi(n.ai, c.ma), nay));
		return dai;
	}

	// ---- dựng món và dòng

	/** Món theo mã, dựng lần đầu rồi giữ; null khi không phải món 2.0 hoặc không có dòng nào chạy được. */
	static @Nullable Mon mon(String ma) {
		if (ma.isEmpty()) return null;
		if (!MON.containsKey(ma)) MON.put(ma, dungMon(ma));
		return MON.get(ma);
	}

	private static @Nullable Mon dungMon(String ma) {
		JsonObject o = Mon2.duLieu(ma);
		if (o == null) return null;
		He he = He.cua(Json2.chu(o, "he", ""));
		List<DongCam> ds = new ArrayList<>(), bam = new ArrayList<>();
		for (JsonObject x : Json2.ds(o, "dong")) {
			String m = Json2.chu(x, "ma", "");
			JsonObject khai = Kho2.mot("dong", m);
			Dong d = khai == null ? null : lop(m, Json2.chu(khai, "lop", ""));
			if (khai == null) bao("khuon " + m, "khong co khuon dong " + m + " (mon " + ma + ")", null);
			if (d == null) continue;
			try {
				DongCam c = new DongCam(khai, x.has("so") ? x.getAsJsonObject("so") : new JsonObject(), d, he.rgb());
				ds.add(c);
				if (c.bam) bam.add(c);
			} catch (RuntimeException e) {
				bao("so " + ma + "/" + m, "tham so sai o dong " + m + " cua mon " + ma, e);
			}
		}
		return ds.isEmpty() ? null : new Mon(ma, Kho2.mot("vukhi", ma) == null, Json2.nguyen(o, "bac", 1), he, List.copyOf(ds), List.copyOf(bam));
	}

	/** Mỗi khuôn một đối tượng dùng chung; lớp chưa có hoặc dựng hỏng thì null, ghi log một lần. */
	private static @Nullable Dong lop(String ma, String ten) {
		if (LOP.containsKey(ma)) return LOP.get(ma);
		Dong d = null;
		try {
			d = (Dong) Khoi2.dung(ten);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			bao("lop " + ma, "dong " + ma + " chua dung duoc lop " + ten + ": " + e, null);
		}
		LOP.put(ma, d);
		return d;
	}

	private static void bao(String khoa, String chu, @Nullable Throwable e) {
		if (DA_BAO.add(khoa)) Khoi2.LOG.warn("[2.0] {}", chu, e);
	}

	/** Người này đang cầm gì. Cùng một món trong tay thì nhớ NHO_MON tick; đổi món là tra lại ngay. */
	private static @Nullable Cam cam(ServerPlayer p) {
		if (p.isRemoved() || p.isSpectator()) return null;
		int nay = Nhip2.tick();
		ItemStack s = p.getMainHandItem();
		Cam n = CAM.computeIfAbsent(p.getUUID(), Cam::new);
		if (n.nguoi == p && n.vat == s && nay - n.luc < NHO_MON) return n;
		Mon m = mon(Mon2.ma(s));
		if (m != null && !Bat.co(m.congCu ? "nd.congcu" : "nd.vukhi")) m = null;
		int bac = m == null ? 0 : Mon2.bac(s);
		n.nguoi = p;
		n.vat = s;
		n.luc = nay;
		n.dat(p, s, m, bac > 0 || m == null ? bac : m.bac);
		return n;
	}

	/** Như cam, nhưng null khi đòn này do món khác phóng ra. */
	private static @Nullable Cam camCua(ServerPlayer p, DamageSource s) {
		Cam n = cam(p);
		return n == null || n.mon == null || s.getDirectEntity() == p || cungMon(s.getWeaponItem(), n.mon.ma) ? n : null;
	}

	/** Đòn do chính tay người này gây; thú nuôi đánh hộ và gai của giáp thì không. */
	private static boolean cuaMon(ServerPlayer p, DamageSource s) {
		return s.getEntity() == p && !s.is(DamageTypes.THORNS);
	}

	/** Đã chết hoặc đang gục thì tên bắn trước đó có trúng cũng không gọi dòng nào. */
	private static boolean conDanh(ServerPlayer p) {
		return p.isAlive() && !Guc.dangGuc(p);
	}

	// ---- chạy

	/** Gọi một móc trên mọi dòng; dòng này lỗi thì các dòng sau vẫn chạy. */
	private static void moi(@Nullable Cam n, String moc, Viec v) {
		if (n == null || n.mon == null) return;
		Mon m = n.mon; // dòng có thể làm đổi món giữa chừng, nên giữ lại danh sách lúc bắt đầu
		Dong.Dung[] ds = n.dung;
		for (int i = 0; i < ds.length; i++) mot(m.dong.get(i), ds[i], moc, v);
	}

	private static void mot(DongCam c, Dong.Dung d, String moc, Viec v) {
		try {
			v.chay(c, d);
		} catch (RuntimeException | LinkageError e) {
			bao(c.ma + "." + moc, "dong " + c.ma + " loi o " + moc, e);
		}
	}

	static void ha(@Nullable Cam n, LivingEntity nan) {
		moi(n, "ha", (c, d) -> {
			if (c.dangHa) return;
			c.dangHa = true;
			try {
				c.dong.ha(d, nan);
			} finally {
				c.dangHa = false;
			}
		});
	}

	static void phaKhoi(@Nullable Cam n, BlockPos o, BlockState cu) {
		moi(n, "phaKhoi", (c, d) -> {
			if (c.dangPha) return;
			c.dangPha = true;
			try {
				c.dong.phaKhoi(d, o, cu);
			} finally {
				c.dangPha = false;
			}
		});
	}

	/**
	 * Hệ số của mọi dòng nhân lại, đã ép. Trần là HE_NHIEU, hoặc hệ số của dòng mạnh nhất đang ăn khi dòng ấy có trần riêng: dòng đứng một mình ra đúng
	 * số khai, nhiều dòng chồng nhau không vượt dòng mạnh nhất. Đường nóng: chỉ lặp trên mảng có sẵn.
	 */
	static double he(@Nullable Cam n, LivingEntity nan) {
		if (n == null || n.mon == null) return 1;
		List<DongCam> ds = n.mon.dong;
		Dong.Dung[] dung = n.dung;
		double he = 1, tran = HE_NHIEU;
		for (int i = 0; i < dung.length; i++) {
			DongCam c = ds.get(i);
			try {
				double h = c.dong.he(dung[i], nan);
				he = gop(he, h);
				if (h > tran && h < Double.POSITIVE_INFINITY) tran = Math.max(tran, Math.min(h, c.tran));
			} catch (RuntimeException | LinkageError e) {
				bao(c.ma + ".he", "dong " + c.ma + " loi o he", e);
			}
		}
		return ep(he, tran);
	}

	/** Bấm chuột phải lúc tick nay: còn hồi thì không gọi dòng; dòng nói đã dùng thì mới đặt hồi. */
	static Bam bam(@Nullable Cam n, boolean ngoi, int nay) {
		if (n == null || n.mon == null) return KHONG;
		int i = chon(n.mon.bam.size(), ngoi);
		if (i < 0) return KHONG;
		DongCam c = n.mon.bam.get(i);
		String khoa = khoaHoi(n.ai, c.ma);
		int con = HOI.con(khoa, nay);
		if (con > 0) return new Bam(c, con, false);
		boolean[] xong = {false};
		mot(c, n.dung[n.mon.dong.indexOf(c)], "dung", (x, d) -> xong[0] = x.dong.dung(d));
		if (xong[0]) HOI.dung(khoa, nay, c.hoi);
		return new Bam(c, 0, xong[0]);
	}

	private static InteractionResult chuotPhai(ServerPlayer p, InteractionHand tay, ItemStack s) {
		if (tay != InteractionHand.MAIN_HAND || !conDanh(p)) return InteractionResult.PASS;
		Cam n = cam(p);
		if (n == null || n.mon == null) return InteractionResult.PASS;
		// một lần bấm vào khối, máy người chơi gửi thêm gói dùng món: khung đã xử lý ở bamKhoi rồi
		if (vuaXong(n.lucKhoi, Nhip2.tick())) return InteractionResult.FAIL;
		Mon m = n.mon;
		Bam b = raChieu(p, n);
		if (!b.xong) return InteractionResult.PASS;
		// cung, nỏ, khiên, đinh ba, cần câu: chiêu ra rồi vẫn kéo, đỡ, ném, câu như thường
		if (dongTacRieng(p, s)) return InteractionResult.PASS;
		if (n.mon == m) veVong(p, n);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static Bam raChieu(ServerPlayer p, Cam n) {
		int nay = Nhip2.tick();
		Bam b = bam(n, p.isShiftKeyDown(), nay);
		if (b.con > 0) Chu.nhanh(p, b.dong.ten + ": đợi " + giay(b.con) + " giây nữa", ChatFormatting.GRAY);
		if (b.xong) n.lucChieu = nay;
		return b;
	}

	/** Việc lúc tick luc còn thuộc cùng một lần bấm với tick nay: các gói của một lần bấm có thể rơi sang tick kế. */
	static boolean vuaXong(int luc, int nay) {
		return nay >= luc && nay - luc <= 1;
	}

	/**
	 * Bấm vào khối. Tay chính: nền là bật lửa, hoặc vũ khí nền rìu, cuốc đất, xẻng thì ra chiêu thay cho nhóm lửa, tước vỏ, xới đất. Tay phụ: chiêu vừa ra
	 * trong lần bấm này, hoặc món tay phụ là quặng đang làm mẫu cho Dò Quặng, thì không đặt khối ấy xuống. Đuốc và khối khác vẫn đặt như thường.
	 */
	private static InteractionResult bamKhoi(ServerPlayer p, InteractionHand tay, BlockHitResult o) {
		if (!conDanh(p)) return InteractionResult.PASS;
		Cam n = cam(p);
		if (n == null || n.mon == null || n.vat == null || n.mon.bam.isEmpty()) return InteractionResult.PASS;
		int nay = Nhip2.tick();
		if (tay == InteractionHand.OFF_HAND) {
			if (!(p.getOffhandItem().getItem() instanceof BlockItem k)) return InteractionResult.PASS;
			String dong = n.mon.bam.get(chon(n.mon.bam.size(), p.isShiftKeyDown())).ma;
			if (!lamMau(dong, BuiltInRegistries.ITEM.getKey(k).getPath()) && !vuaXong(n.lucChieu, nay)) return InteractionResult.PASS;
			p.containerMenu.sendAllDataToRemote(); // máy người chơi đã tự trừ khối ở tay phụ, gửi lại túi cho khớp
			return InteractionResult.FAIL;
		}
		if (!nhuongChieu(n.mon.congCu, BuiltInRegistries.ITEM.getKey(n.vat.getItem()).getPath())) return InteractionResult.PASS;
		// ngồi mà bấm thì game bỏ qua việc riêng của khối
		if (!p.isSecondaryUseActive() && khoiCoViec(p.level().getBlockState(o.getBlockPos()).getBlock().getClass())) return InteractionResult.PASS;
		Mon m = n.mon;
		Bam b = raChieu(p, n);
		n.lucKhoi = nay;
		if (b.xong && n.mon == m) veVong(p, n);
		return b.xong ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}

	/** Mũi tên vừa rời cung, nỏ 2.0: ĐẶT sát thương gốc theo món đã bắn, nên khúc đất nạp lại cũng không cộng dồn. */
	private static void tenBan(Entity e) {
		if (!(e instanceof AbstractArrow a) || a instanceof ThrownTrident || a.tickCount > 0 || !(a.getOwner() instanceof ServerPlayer)) return;
		if (a.getDeltaMovement().lengthSqr() < 0.01) return; // tên cũ cắm đất nạp lại
		double danh = danhBan(a.getWeaponItem());
		if (danh > 0) a.setBaseDamage(gocTen(danh));
	}

	/** "danh" của cung, nỏ 2.0 đã bắn; 0 khi là cung thường, món nền khác hoặc loại món ấy đang tắt công tắc. */
	static double danhBan(@Nullable ItemStack s) {
		if (s == null || s.isEmpty() || !nenBan(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath())) return 0;
		String ma = Mon2.ma(s);
		return ma.isEmpty() || !DqVuKhi.bat(ma) ? 0 : Json2.so(Mon2.duLieu(ma), "danh", 0);
	}

	/** Món tự có việc khi bấm chuột phải. Vòng hồi của game khoá luôn việc ấy, nên món loại này chỉ báo hồi bằng chữ. */
	private static boolean dongTacRieng(ServerPlayer p, ItemStack s) {
		return s.getItem() instanceof FishingRodItem || s.getUseDuration(p) > 0;
	}

	private static void nhipCam(ServerPlayer p) {
		if (!conDanh(p)) return;
		Cam n = cam(p);
		if (n == null || n.mon == null) return;
		// đổi món, vào lại server hay hồi sinh thì vẽ lại vòng cho đúng món đang cầm
		if (n.vongMon != n.mon || n.vongBang != p.getCooldowns()) veVong(p, n);
		moi(n, "cam", (c, d) -> c.dong.cam(d));
	}

	private static void veVong(ServerPlayer p, Cam n) {
		n.vongMon = n.mon;
		n.vongBang = p.getCooldowns();
		boolean ve = n.mon != null && !n.mon.bam.isEmpty() && n.vat != null && !dongTacRieng(p, n.vat);
		if (ve) ganNhom(n.vat);
		int con = ve ? vong(n, Nhip2.tick()) : 0;
		if (con > 0) n.vongBang.addCooldown(NHOM, con);
		else n.vongBang.removeCooldown(NHOM);
	}
}
