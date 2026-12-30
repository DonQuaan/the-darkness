package dq2congtrinh;

import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Ngay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Khung việc trong công trình: mở phiên khi có người bước vào, gọi nhịp, trao thưởng, giữ hồi mở lại, dựng và dọn các mốc bấm được.
 * Luật chơi của từng kiểu nằm ở KieuViec.SO.
 */
public final class ViecCT implements Goi2 {
	/** Mọi thực thể tạm của công trình mang thẻ này: mốc bấm và quái của ổ. Nạp lên mà không thuộc phiên nào thì xoá. */
	static final String THE = "dq2.giu.ct";
	static final int NGAY_MO_LAI = 3, VANG = 1200, XA = 96;
	/** Lúc xong việc mà đứng ngoài hộp không quá chừng này khối thì vẫn là người trong cuộc (bị đánh văng ra ngoài). */
	static final int SAT_HOP = 16;
	private static final String KHOA = "nd.congtrinh", SO = "ctviec";
	private static final int HUT_MOC = 5, NHAC_LAI = 600, CACH_BAM = 5, DOI_DAY = 300;
	private static final String SANG = "brightness:{sky:15,block:15}";

	/** Một phiên đang mở. */
	private static final class Mo {
		final KieuViec.Cho c;
		final int tu = Nhip2.tick();
		/** Lần cuối còn người ở trong. */
		int coNguoi = tu;
		KieuViec.Phien v;
		/** Ai đã từng bước vào trong phiên này. */
		final Set<UUID> thay = new HashSet<>();

		Mo(KieuViec.Cho c) {
			this.c = c;
		}
	}

	/** Một mốc: khối trưng bày, chữ, khung bấm. id rỗng khi chưa dựng được (chunk chưa nạp xong). */
	private static final class Nut {
		final KieuViec.Cho c;
		final int i;
		final Vec3 cho;
		final BlockState khoi;
		final String nhan;
		List<UUID> id = List.of();
		int hut;

		Nut(KieuViec.Cho c, int i, Vec3 cho, BlockState khoi, String nhan) {
			this.c = c;
			this.i = i;
			this.cho = cho;
			this.khoi = khoi;
			this.nhan = nhan;
		}
	}

	private static final Map<String, Mo> PHIEN = new LinkedHashMap<>();
	private static final Map<String, Map<Integer, Nut>> NUT = new HashMap<>();
	private static final Map<UUID, Nut> CHAM = new HashMap<>();
	private static final Set<UUID> CUA_SO = new HashSet<>();
	private static final List<Entity> MO_COI = new ArrayList<>();
	/** Người -> công trình -> lần nhắc gần nhất, để đi ra đi vào không bị nhắc liên tục. */
	private static final Map<UUID, Map<String, Integer>> NHAC = new HashMap<>();
	private static final Map<UUID, Integer> VUA_BAM = new HashMap<>();

	private ViecCT() {}

	@Override
	public void dangKy() {
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> {
			try {
				vao(p, ma, hop, quay, khoa);
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[2.0] khong mo duoc viec o cong trinh {}", ma, e);
			}
		});
		Nhip2.moi(10, s -> nhip());
		Nhip2.RA.add(p -> {
			NHAC.remove(p.getUUID());
			VUA_BAM.remove(p.getUUID());
			PHIEN.values().forEach(m -> m.thay.remove(p.getUUID()));
		});
		UseEntityCallback.EVENT.register(ViecCT::cham);
		AttackEntityCallback.EVENT.register(ViecCT::cham);
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE) && !CUA_SO.contains(e.getUUID())) MO_COI.add(e);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> List.copyOf(PHIEN.values()).forEach(ViecCT::bo));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			PHIEN.clear();
			NUT.clear();
			CHAM.clear();
			CUA_SO.clear();
			MO_COI.clear();
			NHAC.clear();
			VUA_BAM.clear();
		});
	}

	// ---------- Phiên ----------
	static void vao(ServerPlayer p, String ma, BoundingBox hop, int quay, String khoa) {
		if (!Bat.co(KHOA) || p.isSpectator()) return;
		JsonObject o = Kho2.mot("congtrinh", ma);
		KieuViec k = o == null ? null : KieuViec.SO.get(Json2.chu(o, "kieu", ""));
		if (k == null) return;
		int con = conNgay(SoTG.so(SO), khoa, Ngay.homNay(p.level().getServer()));
		if (con > 0) {
			if (nhacDuoc(p, khoa)) Chu.chat(p, Json2.chu(o, "ten", ma) + " đang vắng lặng. Còn " + con + " ngày game nữa mới có việc mới.", ChatFormatting.GRAY);
			return;
		}
		Mo m = PHIEN.get(khoa);
		if (m == null) {
			m = new Mo(new KieuViec.Cho(p.level(), khoa, ma, o, hop, quay));
			try {
				m.v = k.mo(m.c, p);
			} catch (RuntimeException | LinkageError e) {
				goMoc(m.c);
				throw e;
			}
			if (m.v == null) {
				goMoc(m.c);
				return;
			}
			PHIEN.put(khoa, m);
		}
		m.thay.add(p.getUUID());
		m.coNguoi = Nhip2.tick();
		if (nhacDuoc(p, khoa)) Chu.chat(p, m.v.nhac(), ChatFormatting.GOLD);
	}

	private static boolean nhacDuoc(ServerPlayer p, String khoa) {
		int nay = Nhip2.tick();
		Map<String, Integer> cua = NHAC.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
		cua.values().removeIf(luc -> nay - luc >= NHAC_LAI);
		return cua.putIfAbsent(khoa, nay) == null;
	}

	private static void nhip() {
		if (!MO_COI.isEmpty()) {
			// một con vừa vào sổ sau khi nạp thì tha
			for (Entity e : List.copyOf(MO_COI)) if (!CUA_SO.contains(e.getUUID())) e.discard();
			MO_COI.clear();
		}
		boolean bat = Bat.co(KHOA);
		for (Mo m : List.copyOf(PHIEN.values())) {
			if (PHIEN.get(m.c.khoa()) != m) continue;
			try {
				if (bat) nhip(m);
				else bo(m);
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[2.0] viec o cong trinh {} hong, dong phien", m.c.ma(), e);
				bo(m);
			}
		}
		for (Map<Integer, Nut> ds : List.copyOf(NUT.values())) for (Nut n : List.copyOf(ds.values())) {
			try {
				dung(n);
			} catch (RuntimeException | LinkageError e) {
				// một mốc hỏng không được chặn các mốc khác, cũng không ghi lỗi lại mỗi nhịp
				n.hut = HUT_MOC;
				Khoi2.LOG.error("[2.0] dung moc {} cua {} loi", n.i, n.c.ma(), e);
			}
		}
	}

	private static void nhip(Mo m) {
		int nay = Nhip2.tick();
		List<ServerPlayer> trong = new ArrayList<>();
		double gan = Double.MAX_VALUE;
		for (ServerPlayer p : m.c.w().players()) {
			if (p.isSpectator()) continue;
			gan = Math.min(gan, xa(m.c.hop(), p.position()));
			BlockPos o = p.blockPosition();
			if (!p.isAlive()) continue;
			// đứng ở mép thì ChiMuc vẫn coi là chưa rời: bỏ phiên lúc này thì bước vào lại sẽ không được báo để mở phiên mới
			if (ChiMuc.conTrong(m.c.hop(), o.getX(), o.getY(), o.getZ())) m.coNguoi = nay;
			if (!m.c.hop().isInside(o)) continue;
			trong.add(p);
			m.thay.add(p.getUUID());
		}
		if (nenBo(nay - m.coNguoi, gan)) {
			bo(m);
			return;
		}
		switch (m.v.nhip(nay - m.tu, trong)) {
			case XONG -> xong(m, trong);
			case HONG -> {
				bo(m);
				for (ServerPlayer p : trong) Chu.chat(p, ten(m.c) + ": việc chưa thành. Đi ra rồi quay lại là làm lại được từ đầu.", ChatFormatting.YELLOW);
			}
			default -> {}
		}
	}

	private static void xong(Mo m, List<ServerPlayer> trong) {
		List<ServerPlayer> nhan = new ArrayList<>(trong);
		boolean vang = nhan.isEmpty();
		for (ServerPlayer p : m.c.w().players())
			if (p.isAlive() && !p.isSpectator() && !nhan.contains(p) && ngoaiVanNhan(m.thay.contains(p.getUUID()), xa(m.c.hop(), p.position()), vang)) nhan.add(p);
		ghiNgay(m.c.khoa());
		bo(m);
		for (ServerPlayer p : nhan) {
			if (Guc.dangGuc(p)) doiDay(p, m.c);
			else thuong(p, m.c);
		}
	}

	/** Người đang gục chưa nhận thưởng; được đỡ dậy thì nhận ngay, chết hẳn hoặc thoát thì thôi. */
	private static void doiDay(ServerPlayer p, KieuViec.Cho c) {
		Chu.chat(p, ten(c) + " đã xong. Có người đỡ bạn dậy là nhận được phần thưởng.", ChatFormatting.YELLOW);
		Nhip2.lap(20, DOI_DAY, i -> {
			if (p.isRemoved() || !p.isAlive()) return false;
			if (Guc.dangGuc(p)) return true;
			thuong(p, c);
			return false;
		});
	}

	/** Việc xong sau khi phiên của nó đã đóng (boss kéo đi xa rồi mới bị hạ): ghi ngày, và phiên vừa mở lại ở đó cũng tính là xong. */
	static void xongMuon(String khoa) {
		Mo m = PHIEN.get(khoa);
		if (m == null) {
			ghiNgay(khoa);
			return;
		}
		List<ServerPlayer> trong = new ArrayList<>();
		for (ServerPlayer p : m.c.w().players()) if (p.isAlive() && !p.isSpectator() && m.c.hop().isInside(p.blockPosition())) trong.add(p);
		xong(m, trong);
	}

	private static void bo(Mo m) {
		if (!PHIEN.remove(m.c.khoa(), m)) return;
		try {
			m.v.don();
		} catch (RuntimeException | LinkageError e) {
			Khoi2.LOG.error("[2.0] don viec o cong trinh {} hong", m.c.ma(), e);
		}
		goMoc(m.c);
	}

	/** Kiểu việc gọi khi trận đang dở kéo ra ngoài hộp: phiên không bị tính là vắng người (vẫn bỏ khi mọi người đi quá 96 khối). */
	static void giuPhien(String khoa) {
		Mo m = PHIEN.get(khoa);
		if (m != null) m.coNguoi = Nhip2.tick();
	}

	/** Ghi công trình này đã xong hôm nay. Bỏ qua khi server đã đóng. */
	static void ghiNgay(String khoa) {
		MinecraftServer s = Nhip2.server();
		if (s == null) return;
		ghiNgay(SoTG.so(SO), khoa, Ngay.homNay(s));
		SoTG.ghi(SO);
	}

	private static void thuong(ServerPlayer p, KieuViec.Cho c) {
		String ten = ten(c);
		Chu.chat(p, ten + " đã xong. " + NGAY_MO_LAI + " ngày game nữa nơi này mới có việc mới.", ChatFormatting.GREEN);
		am(c.w(), p.position(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), 0.7, 1);
		try {
			phanThuong(Json2.chu(c.o(), "kieu", ""), Json2.nguyen(c.o(), "hang_ruong", 1)).forEach((nl, so) -> {
				long n = NguyenLieu.roi(p, nl, so);
				if (n > 0) Chu.chat(p, "+" + n + " " + NguyenLieu.ten(nl) + " (" + ten + ")", ChatFormatting.AQUA);
			});
			Mon2.thuTrao(p, "congtrinh", Json2.chu(c.o(), "mat_bang", c.ma()), 0.12, 12, ten);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong trao du thuong cong trinh {}", c.ma(), e);
		}
	}

	// ---------- Phần thuần ----------
	/** Còn mấy ngày game nữa mới mở lại; 0 là mở. Đồng hồ bị chỉnh lùi về trước ngày đã ghi thì coi như mở. */
	static int conNgay(JsonObject so, String khoa, long nay) {
		if (!so.has(khoa)) return 0;
		long xong = so.get(khoa).getAsLong();
		return nay < xong ? 0 : (int) Math.max(0, xong + NGAY_MO_LAI - nay);
	}

	/** Ghi ngày xong. Dòng cũ giữ nguyên dù đã hết hồi: hệ khác hỏi sổ này để biết nơi nào từng dọn xong. */
	static void ghiNgay(JsonObject so, String khoa, long nay) {
		so.addProperty(khoa, nay);
	}

	static int soThuong(int hangRuong) {
		return 5 * Math.clamp(hangRuong, 1, 5) + 4;
	}

	/** Nguyên liệu theo kiểu việc; tổng luôn là soThuong. Ổ quái: một phần tư là Than Hồn. Sân boss thì boss đã tự trao. */
	static Map<String, Integer> phanThuong(String kieu, int hangRuong) {
		int so = soThuong(hangRuong);
		Map<String, Integer> ra = new LinkedHashMap<>();
		switch (kieu) {
			case "o_quai" -> {
				ra.put("dong_an", so - so / 4);
				ra.put("than_hon", so / 4);
			}
			case "di_tich", "bia" -> ra.put("trang_su", so);
			case "hiem" -> ra.put("dong_an", so);
			default -> {}
		}
		return ra;
	}

	/** Vắng quá 60 giây, hoặc người gần nhất đã cách hộp quá 96 khối. */
	static boolean nenBo(int vang, double gan) {
		return vang >= VANG || gan > XA;
	}

	/** Người đứng ngoài hộp lúc xong có được phần không: phải đã vào trong phiên này và còn sát hộp; hộp không còn ai thì tính rộng tới 96 khối. */
	static boolean ngoaiVanNhan(boolean daVao, double xa, boolean hopTrong) {
		return daVao && xa <= (hopTrong ? XA : SAT_HOP);
	}

	/** Khoảng cách từ một điểm tới hộp, 0 khi ở trong. */
	static double xa(BoundingBox h, Vec3 p) {
		double x = Math.max(Math.max(h.minX() - p.x, p.x - h.maxX() - 1), 0), y = Math.max(Math.max(h.minY() - p.y, p.y - h.maxY() - 1), 0),
			z = Math.max(Math.max(h.minZ() - p.z, p.z - h.maxZ() - 1), 0);
		return Math.sqrt(x * x + y * y + z * z);
	}

	/** n điểm cách đều trên vòng tròn quanh tâm, điểm đầu lệch 45 độ. */
	static List<Vec3> vong(Vec3 tam, double r, int n) {
		List<Vec3> ra = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			double g = Math.PI / 4 + Math.PI * 2 * i / n;
			ra.add(tam.add(Math.cos(g) * r, 0, Math.sin(g) * r));
		}
		return ra;
	}

	/** Bán kính vòng mốc vừa với lòng công trình. */
	static double banKinh(BoundingBox h) {
		return Math.clamp(Math.min(h.getXSpan(), h.getZSpan()) / 4.0, 3, 12);
	}

	/**
	 * Từ goc toả ra n hướng, mỗi hướng đi từng bước tới khi hết r ô hoặc gặp tường, nước, mép vực; trả chỗ xa nhất đi bộ tới được của mỗi hướng.
	 * Nhờ vậy quái không ra trong tường, trên nóc hay ngoài đảo. Hướng nào chưa đi nổi itNhat bước thì bỏ.
	 */
	static List<Vec3> toa(DoSan san, Vec3 goc, double r, int n, int itNhat) {
		List<Vec3> ra = new ArrayList<>();
		for (Vec3 h : vong(Vec3.ZERO, 1, n)) {
			Vec3 xa = null;
			double y = goc.y;
			for (int d = 1; d <= r; d++) {
				Vec3 o = san.tim(goc.x + h.x * d, goc.z + h.z * d, y);
				if (o == null || Math.abs(o.y - y) > 1) break;
				y = o.y;
				if (d >= itNhat) xa = o;
			}
			if (xa != null && !ra.contains(xa)) ra.add(xa);
		}
		return ra;
	}

	private static final List<String> TAM_HUONG = List.of("bắc", "đông bắc", "đông", "đông nam", "nam", "tây nam", "tây", "tây bắc");
	/** Hướng trong lời kể chỉ tính khi đứng sau một từ chỉ chỗ, để "đông cứng", "bắc cầu" không bị đổi. */
	private static final Pattern HUONG = Pattern.compile("(?<=(?iu:phía|hướng|về|cửa|cổng|vách|góc|lối|nhánh|cầu|trụ|cọc|tường|thân|tháp|khe|lồng|chái|bên|gian|nửa|chân|can|dãy|từ|sang|và|đầu|hầm|sườn) )"
		+ "(đông bắc|đông nam|tây bắc|tây nam|đông|tây|nam|bắc)(?![\\p{L}])(?! (?:cứng|đá|cầu|ngang|nhịp))");

	/** Khuôn vẽ theo bốn hướng cố định nhưng game đặt xuống thì xoay: đổi "cửa nam", "phía đông" trong lời kể theo số lần xoay 90 độ. */
	static String xoay(String chu, int quay) {
		if (Math.floorMod(quay, 4) == 0) return chu;
		return HUONG.matcher(chu).replaceAll(m -> TAM_HUONG.get((TAM_HUONG.indexOf(m.group(1)) + 2 * Math.floorMod(quay, 4)) % 8));
	}

	// ---------- Đồ dùng chung của các kiểu ----------
	/** Tìm chỗ đứng ở cột (x, z) gần độ cao y nhất; null khi không có. */
	interface DoSan {
		@Nullable Vec3 tim(double x, double z, double y);
	}

	/** Giữa công trình ở ngang mặt đất. Khuôn ăn sâu xuống đất ("chim" lớp) thì đáy hộp là đáy hầm, không phải chỗ người đứng. */
	static Vec3 tam(KieuViec.Cho c) {
		return c.tam().add(0, Json2.nguyen(c.o(), "chim", 0), 0);
	}

	/** Chỗ đứng khô ráo trong công trình, dùng cho chỗ thả quái. */
	static DoSan sanKho(KieuViec.Cho c) {
		return (x, z, y) -> {
			Vec3 o = san(c.w(), c.hop(), x, z, y);
			return o == null || !c.w().getFluidState(BlockPos.containing(o)).isEmpty() ? null : o;
		};
	}

	static String ten(KieuViec.Cho c) {
		return Json2.chu(c.o(), "ten", c.ma());
	}

	/** Dòng nhắc việc: tên công trình và câu "viec" của tệp. */
	static String nhac(KieuViec.Cho c, String macDinh) {
		return ten(c) + ": " + xoay(Json2.chu(c.o(), "viec", macDinh), c.quay());
	}

	static void am(ServerLevel w, Vec3 c, SoundEvent s, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, s, SoundSource.HOSTILE, (float) to, (float) cao);
	}

	/** Chỗ đứng được gần độ cao y nhất trong cột (x, z), không ra khỏi hộp; null khi cột đặc hoặc chunk chưa nạp. */
	static @Nullable Vec3 san(ServerLevel w, BoundingBox hop, double x, double z, double y) {
		int ox = Mth.floor(x), oz = Mth.floor(z), goc = Mth.floor(y);
		if (ox < hop.minX() || ox > hop.maxX() || oz < hop.minZ() || oz > hop.maxZ()) return null;
		if (w.getChunkSource().getChunkNow(ox >> 4, oz >> 4) == null) return null;
		int cao = caoSan(oy -> ran(w, ox, oy, oz), hop.minY(), hop.maxY(), goc);
		return cao == KHONG_SAN ? null : new Vec3(ox + 0.5, cao, oz + 0.5);
	}

	static final int KHONG_SAN = Integer.MIN_VALUE;

	/** Độ cao gần goc nhất trong [duoi, tren] có nền rắn và hai ô trống bên trên; cùng khoảng cách thì lấy chỗ cao hơn. Thuần. */
	static int caoSan(IntPredicate ran, int duoi, int tren, int goc) {
		for (int d = 0; d <= tren - duoi + 1; d++) for (int oy : d == 0 ? new int[] {goc} : new int[] {goc + d, goc - d}) {
			if (oy >= duoi && oy <= tren && ran.test(oy - 1) && !ran.test(oy) && !ran.test(oy + 1)) return oy;
		}
		return KHONG_SAN;
	}

	private static boolean ran(ServerLevel w, int x, int y, int z) {
		BlockPos o = new BlockPos(x, y, z);
		return !w.getBlockState(o).getCollisionShape(w, o).isEmpty();
	}

	/** Nhận một thực thể tạm về phiên: gắn thẻ, vào sổ. */
	static void giu(Entity e) {
		CUA_SO.add(e.getUUID());
		e.addTag(THE);
	}

	/** Thôi giữ; con nào đã rời vùng nạp thì lúc nạp lại sẽ bị xoá như đồ mồ côi. */
	static void quen(Entity e) {
		CUA_SO.remove(e.getUUID());
	}

	// ---------- Mốc bấm được ----------
	/** Dựng mốc thứ i: khối trưng bày (mã khối của game gốc, ví dụ "lantern"), chữ nhan phía trên, bấm vào thì gọi Phien.bam(p, i). Gọi lại cùng i là thay mốc cũ. */
	public static void moc(KieuViec.Cho c, int i, Vec3 cho, String khoi, String nhan) {
		Map<Integer, Nut> ds = NUT.computeIfAbsent(c.khoa(), k -> new HashMap<>());
		Nut cu = ds.get(i);
		if (cu != null) go(cu);
		Nut n = new Nut(c, i, cho, khoi(khoi), nhan);
		ds.put(i, n);
		dung(n);
	}

	/** Gỡ mọi mốc của công trình này. */
	public static void goMoc(KieuViec.Cho c) {
		Map<Integer, Nut> ds = NUT.remove(c.khoa());
		if (ds != null) ds.values().forEach(ViecCT::go);
	}

	/** "lantern", "minecraft:lantern" hoặc kèm trạng thái "campfire[lit=false]". Mã sai thì về đèn lồng. */
	static BlockState khoi(String ma) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, ma, false).blockState();
		} catch (CommandSyntaxException e) {
			Khoi2.LOG.error("[2.0] moc cong trinh: khong co khoi {}", ma);
			return Blocks.LANTERN.defaultBlockState();
		}
	}

	/** Còn đủ thì thôi, thiếu thì dựng lại; chunk chưa nạp xong thì đợi nhịp sau, dựng bừa sẽ thành hai bộ chồng nhau. */
	private static void dung(Nut n) {
		ServerLevel w = n.c.w();
		BlockPos o = BlockPos.containing(n.cho);
		if (n.hut >= HUT_MOC || !w.areEntitiesLoaded(ChunkPos.pack(o)) || !w.isPositionEntityTicking(o)) return;
		if (!n.id.isEmpty() && n.id.stream().allMatch(u -> w.getEntity(u) != null)) return;
		go(n);
		var ops = w.registryAccess().createSerializationContext(NbtOps.INSTANCE);
		List<UUID> id = new ArrayList<>();
		boolean du = them(n, id, EntityTypes.BLOCK_DISPLAY, 0,
			"{transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[-0.4f,0f,-0.4f],scale:[0.8f,0.8f,0.8f]}," + SANG + "}",
			t -> t.put("block_state", BlockState.CODEC.encodeStart(ops, n.khoi).getOrThrow()));
		if (!n.nhan.isBlank()) du &= them(n, id, EntityTypes.TEXT_DISPLAY, 1.15, "{billboard:\"center\"," + SANG + "}",
			t -> t.put("text", ComponentSerialization.CODEC.encodeStart(ops, Component.literal(n.nhan)).getOrThrow()));
		du &= them(n, id, EntityTypes.INTERACTION, 0, "{width:1.2f,height:1.3f,response:1b}", t -> {});
		n.id = id;
		if (du) {
			n.hut = 0;
			CHAM.put(id.getLast(), n);
			return;
		}
		go(n);
		if (++n.hut >= HUT_MOC) Khoi2.LOG.error("[2.0] khong dung duoc moc {} cua {}", n.i, n.c.ma());
	}

	private static boolean them(Nut n, List<UUID> id, EntityType<?> loai, double cao, String snbt, Consumer<CompoundTag> nap) {
		CompoundTag t;
		try {
			t = TagParser.parseCompoundFully(snbt);
		} catch (CommandSyntaxException e) {
			throw new IllegalStateException(snbt, e);
		}
		nap.accept(t);
		Entity e = EntityType.loadEntityRecursive(loai, t, n.c.w(), EntitySpawnReason.COMMAND, x -> x);
		if (e == null) return false;
		e.setUUID(UUID.randomUUID());
		e.snapTo(n.cho.x, n.cho.y + cao, n.cho.z, 0, 0);
		// vào sổ TRƯỚC khi thêm, để ENTITY_LOAD không coi là mồ côi
		giu(e);
		id.add(e.getUUID());
		return n.c.w().addFreshEntity(e);
	}

	private static void go(Nut n) {
		for (UUID u : n.id) {
			CUA_SO.remove(u);
			CHAM.remove(u);
			Entity e = n.c.w().getEntity(u);
			if (e != null) e.discard();
		}
		n.id = List.of();
	}

	private static InteractionResult cham(Player ai, Level w, InteractionHand tay, Entity e, @Nullable EntityHitResult hit) {
		if (!(ai instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
		Nut n = CHAM.get(e.getUUID());
		if (n == null) return InteractionResult.PASS;
		// một cú bấm có thể tới hai lần (hai tay, hai kiểu gói tin)
		int nay = Nhip2.tick();
		Integer vua = VUA_BAM.put(p.getUUID(), nay);
		if (vua != null && nay - vua < CACH_BAM) return InteractionResult.FAIL;
		if (Guc.dangGuc(p)) {
			Chu.nhanh(p, Guc.CHUA_DUNG, ChatFormatting.YELLOW);
			return InteractionResult.FAIL;
		}
		Mo m = PHIEN.get(n.c.khoa());
		if (m == null) return InteractionResult.FAIL;
		try {
			m.v.bam(p, n.i);
		} catch (RuntimeException | LinkageError x) {
			Khoi2.LOG.error("[2.0] bam moc {} cua {} loi", n.i, n.c.ma(), x);
		}
		return InteractionResult.FAIL;
	}
}
