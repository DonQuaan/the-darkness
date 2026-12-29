package dqmay;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dqmay.mixin.KhoThucTheAccessor;
import dqmay.mixin.QuanLyThucTheAccessor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

/**
 * Dời một máy sang chỗ khác: dựng máy mới, chuyển đồ trong kho sang, rồi gỡ máy cũ CHỈ ở ô còn đúng khối của máy. Ô đã bị xây đè, rương
 * người chơi đặt thêm và mọi ô ngoài bản vẽ giữ nguyên. Khác Viec.go: gỡ thường trả cả hộp về đất cũ nên sẽ xoá nhà xây chồng lên máy.
 * Sập giữa chừng thì lần bật sau làm tiếp; gọi lại lệnh khi đã dời xong thì không làm gì.
 */
final class Doi {
	private static final TicketType VE = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);
	private static final int CO = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	/** Máy cũ còn chừng này phần khối đặc trở lên là còn nguyên: trả luôn cả đất cũ. Ít hơn là đã bị xây đè: chỉ bỏ khối của máy. */
	static final double NGUYEN = 0.9;
	/** Quanh ô bị xây đè chừng này khối thì không lấp đất cũ vào khoảng trống, kẻo chôn nhà. */
	private static final int CACH_LA = 3;
	/** Tắt cần xong đợi chừng này tick cho mạch đứng yên rồi mới dọn kho. */
	private static final int CHO_MACH = 200;
	/** Đợi điều kiện bên ngoài (chunk nạp, sao lưu xong) tối đa chừng này tick rồi dừng, kẻo chặn sao lưu mãi. */
	private static final int CHO_TOI_DA = 1200;
	/** Đợi người ra khỏi hộp máy cũ: ngắn, vì trong lúc đợi thì sao lưu cũng phải đợi. */
	private static final int CHO_NGUOI = 400;
	/** Ghi đĩa hỏng thì thử lại sau chừng này tick. */
	private static final int THU_LAI = 100;
	/** Hỏng chừng này lần liền thì nhả ra và báo: mỗi lần thử là một lần lưu cả thế giới, và sao lưu phải đợi lệnh dời. */
	private static final int THU_TOI_DA = 5;

	private enum Buoc { NAP, NGHI, DAT, CHO_DAT, CHUYEN, CHOT, GO, XONG }

	/** Cách xử lý một ô của máy cũ. */
	enum O { GIU, TRA }

	static Doi dang;
	static JsonObject ketQua;
	/** Chỉ bộ tự kiểm đặt: số lần ghi đĩa sắp tới giả vờ hỏng. */
	static int giaHong;
	/** Chỉ bộ tự kiểm đặt: chỉ giả hỏng ở bước này, chỉ vùng của máy này; null = mọi bước, mọi máy. */
	static String giaBuoc, giaMay;
	/** Chỉ bộ tự kiểm đặt: giả hỏng ở kho thực thể thay vì kho khối; người coi như đang có mặt. */
	static boolean giaThucThe;
	static final List<net.minecraft.server.level.ServerPlayer> giaNguoi = new ArrayList<>();

	private final ServerLevel w;
	private final So.May cu;
	private final BlockPos toi;
	private final List<ChunkPos> chunk = new ArrayList<>();
	private So.May moi;
	private Khoi mau, nen;
	private Buoc buoc = Buoc.NAP;
	private int cho, i, bo, giu, hong;
	/** Rương có đồ trong đất cũ mà ô đó nay là của người chơi: không trả được, chỉ báo chỗ. */
	private final JsonArray ruongKet = new JsonArray();
	private int thuTra;
	/** Đồ rơi của máy cũ đã cất sang kho mới. */
	private final List<UUID> roiDaSang = new ArrayList<>();
	/** Lúc chuyển đồ máy cũ còn nguyên không; lúc gỡ thì hỏi lại (cu.conNguyen), giữa hai lúc có thể đã có người xây. */
	private boolean nguyenLuc;
	private O[] viec;

	private Doi(ServerLevel w, So.May cu, So.May moi, BlockPos toi) {
		this.w = w;
		this.cu = cu;
		this.moi = moi;
		this.toi = toi;
		for (int x = cu.x >> 4; x <= (cu.x + cu.dx - 1) >> 4; x++)
			for (int z = cu.z >> 4; z <= (cu.z + cu.dz - 1) >> 4; z++) chunk.add(new ChunkPos(x, z));
		chunk.forEach(c -> w.getChunkSource().addTicketWithRadius(VE, c, 2));
	}

	/** Máy là một đầu của lượt dời chưa xong: không gạt, không gỡ lẻ, chỉ làm tiếp bằng lệnh doi. */
	static boolean doDang(So.May m) {
		return dich(m.id) != null || m.tuMay != null && So.may.containsKey(m.tuMay);
	}

	/**
	 * Ô thuộc máy của lượt dời dang dở mà đồ đã bắt đầu sang: người chơi không mở rương, không gạt, không đặt khối ở đó. Đồ chưa sang thì
	 * không khoá, kẻo lượt dời dừng vì kho đầy mà không ai lấy bớt ra được.
	 */
	static boolean khoa(net.minecraft.world.level.Level w, BlockPos p) {
		if (w.isClientSide()) return false;
		for (So.May m : So.may.values()) if (m.chua(p, 0) && doDang(m) && daSang(m) && w.dimension().identifier().toString().equals(m.chieu)) return true;
		return false;
	}

	private static boolean daSang(So.May m) {
		So.May n = dich(m.id) == null ? m : dich(m.id);
		return n.daChuyen || Files.exists(So.banChup("doi-" + n.tuMay));
	}

	private static So.May dich(String cu) {
		for (So.May m : So.may.values()) if (cu.equals(m.tuMay)) return m;
		return null;
	}

	static JsonObject lenh(MinecraftServer s, String id, BlockPos toi) {
		if (dang != null) return Lenh.kq("dang doi may " + dang.cu.id);
		So.May sang = dich(id), m = So.may.get(id);
		ServerLevel w = m == null ? null : Canh.chieu(s, m.chieu);
		if (m == null) {
			if (sang == null) return Lenh.kq("khong co may " + id);
			JsonObject o = Lenh.kq(null); // gọi lại sau khi đã dời xong
			o.addProperty("id", sang.id);
			o.addProperty("trangThai", "da-doi");
			return o;
		}
		if (Viec.ban()) return Lenh.kq("dang ban voi mot may khac");
		if (So.hong) return Lenh.kq("so may hong, xem log");
		if (!"xong".equals(m.trangThai)) return Lenh.kq("may chua dat xong");
		// dời tiếp đầu mới của lượt dở là máy cũ mất đầu kia: tệp chuyển kho không còn khớp máy nào
		if (m.tuMay != null && So.may.containsKey(m.tuMay)) return Lenh.kq("luot doi " + m.tuMay + " sang " + id + " chua xong, go lai lenh doi cho " + m.tuMay + " truoc");
		if (w.noSave) return Lenh.kq("server dang sao luu hoac dang tat luu, thu lai sau");
		if (sang != null) { // lượt trước dừng giữa chừng: làm tiếp sang đúng chỗ đã dựng, bỏ qua toạ độ vừa gõ
			if (!"xong".equals(sang.trangThai)) return Lenh.kq("may moi dung do, khoi dong lai server de don");
			ketQua = null;
			dang = new Doi(w, m, sang, sang.goc());
			JsonObject o = Lenh.kq(null);
			o.addProperty("trangThai", "lam-tiep");
			return o;
		}
		// hỏi chỗ mới trước khi đụng vào máy cũ; không có "ep": chỗ mới có đồ người chơi là từ chối
		JsonObject thu = Lenh.thu(w, m.ten, toi);
		if (!thu.get("ok").getAsBoolean()) return thu;
		if (coNguoi(w, m)) return Lenh.kq("co nguoi choi trong hop");
		ketQua = null;
		dang = new Doi(w, m, null, toi);
		JsonObject o = Lenh.kq(null);
		o.addProperty("trangThai", "dang-doi");
		return o;
	}

	private static boolean coNguoi(ServerLevel w, So.May m) {
		AABB h = hop(m);
		return nguoi(w).stream().anyMatch(p -> !p.isSpectator() && h.intersects(p.getBoundingBox()));
	}

	private static List<net.minecraft.server.level.ServerPlayer> nguoi(ServerLevel w) {
		List<net.minecraft.server.level.ServerPlayer> r = new ArrayList<>(w.players());
		r.addAll(giaNguoi);
		return r;
	}

	private static AABB hop(So.May m) {
		return new AABB(m.x, m.y, m.z, m.x + m.dx, m.y + m.dy, m.z + m.dz);
	}

	/** Server vừa bật: có máy đang dời dở thì làm tiếp. */
	static void tiep(MinecraftServer s) {
		dang = null;
		ketQua = null;
		for (So.May n : List.copyOf(So.may.values())) {
			So.May c = n.tuMay == null ? null : So.may.get(n.tuMay);
			if (c == null) continue;
			DqMay.LOG.warn("[Doi] {} sang {} con do, lam tiep (da chuyen do: {})", c.id, n.id, n.daChuyen);
			if (!"xong".equals(n.trangThai)) { // sập lúc đang dựng: bỏ bản dựng dở, máy cũ còn nguyên, quản trị gõ lại lệnh
				boBanDo(s, n);
				return;
			}
			dang = new Doi(Canh.chieu(s, c.chieu), c, n, n.goc());
			return;
		}
	}

	/** Gỡ bản dựng dở của máy mới; chỉ quên cặp dời khi lệnh gỡ đã nhận. */
	private static boolean boBanDo(MinecraftServer s, So.May n) {
		JsonObject o = Lenh.goThang(s, n.id);
		if (o.get("ok").getAsBoolean()) n.tuMay = null;
		else DqMay.LOG.error("[Doi] chua go duoc ban dung do {}: {}", n.id, o);
		return n.tuMay == null;
	}

	static void tick(MinecraftServer s) {
		Doi d = dang;
		if (d == null) return;
		try {
			if (d.chay(s)) d.dong();
		} catch (Exception e) {
			DqMay.LOG.error("[Doi] {} loi o buoc {}", d.cu.id, d.buoc, e);
			loi(d.cu.id + ": " + e.getMessage());
			d.dong();
		}
	}

	private static void loi(String cau) {
		ketQua = Lenh.kq(cau);
		Viec.loiCuoi = "doi " + cau;
	}

	private void dong() {
		chunk.forEach(c -> w.getChunkSource().removeTicketWithRadius(VE, c, 2));
		dang = null;
	}

	static void huy() {
		if (dang != null) dang.dong();
	}

	private boolean chay(MinecraftServer s) throws Exception {
		switch (buoc) {
			case NAP -> {
				for (ChunkPos c : chunk) if (!w.getChunkSource().hasChunk(c.x(), c.z()) || !w.areEntitiesLoaded(c.pack())) {
					if (++cho > CHO_TOI_DA) throw new IllegalStateException("khong nap duoc chunk cua may cu");
					return false;
				}
				if (w.noSave) { // đang sao lưu: bản lưu phải thấy trọn trước hoặc trọn sau khi dời
					if (++cho > CHO_TOI_DA) throw new IllegalStateException("server dang tat luu");
					return false;
				}
				mau = Mau.doc(s, cu.ten).khoi();
				if (mau.dx != cu.dx || mau.dy != cu.dy || mau.dz != cu.dz) throw new IllegalStateException("ban ve trong mod khac co voi may da dat");
				nen = Khoi.doc(s, So.banChup(cu.id));
				cho = 0;
				cu.ngatLag = false; // bộ canh không được bật lại máy đang dời
				if (Boolean.TRUE.equals(Canh.dangBat(s, cu))) {
					Canh.gat(s, cu, false);
					cho = CHO_MACH;
				}
				buoc = moi == null ? Buoc.NGHI : Buoc.CHO_DAT;
			}
			case NGHI -> {
				if (cho-- <= 0) buoc = Buoc.DAT;
			}
			case DAT -> {
				JsonObject o = Lenh.dat(w, cu.ten, toi, false);
				if (!o.get("ok").getAsBoolean()) throw new IllegalStateException("khong dung duoc may moi: " + o);
				moi = So.may.get(o.get("id").getAsString());
				moi.tuMay = cu.id;
				So.luu();
				buoc = Buoc.CHO_DAT;
			}
			case CHO_DAT -> {
				if (Viec.dang != null) return false;
				if (!So.may.containsKey(moi.id) || !"xong".equals(moi.trangThai)) throw new IllegalStateException("dung may moi hong: " + Viec.loiCuoi);
				for (int x = moi.x >> 4; x <= (moi.x + moi.dx - 1) >> 4; x++)
					for (int z = moi.z >> 4; z <= (moi.z + moi.dz - 1) >> 4; z++) {
						ChunkPos c = new ChunkPos(x, z);
						if (!chunk.contains(c)) {
							chunk.add(c);
							w.getChunkSource().addTicketWithRadius(VE, c, 2);
						}
						if (!w.getChunkSource().hasChunk(x, z) || !w.areEntitiesLoaded(c.pack())) {
							if (++cho > CHO_TOI_DA) throw new IllegalStateException("khong nap duoc chunk cua may moi");
							return false;
						}
					}
				cho = 0;
				if (moi.daChuyen) {
					// đồ đã sang và đã xuống đĩa, kho khoá từ đó tới giờ: xe còn đồ là bản cũ trên đĩa
					xeCu().forEach(ContainerEntity::clearContent);
					buoc = Buoc.GO;
					return false;
				}
				// sổ ghi "xong" ngay lúc dựng, khối thì đợi lần lưu thế giới: sập ở giữa thì sổ có máy mà đĩa không có
				if (tyLe(w, moi, mau) < NGUYEN) {
					if (Files.exists(So.banChup("doi-" + cu.id))) throw new IllegalStateException("may moi " + moi.id + " khong con tren the gioi, do trong kho nam o tep doi-" + cu.id + ".nbt");
					dong();
					loi(cu.id + (boBanDo(s, moi) ? ": may moi chua kip luu xuong dia, da bo; go lai lenh doi" : ": may moi khong nguyen ma chua go duoc, xem log"));
					return false;
				}
				buoc = Buoc.CHUYEN;
			}
			case CHUYEN -> {
				if (cho-- > 0) return false;
				if (!moi.daXep && Boolean.TRUE.equals(Canh.dangBat(s, cu))) { // có người gạt lại trong lúc đang dựng máy mới
					Canh.gat(s, cu, false);
					cho = CHO_MACH;
					return false;
				}
				cho = 0;
				// máy mới phải nằm trên đĩa trước khi món đồ đầu tiên rời kho cũ; kho cũ trên đĩa phải đúng như lúc xếp thì napLai mới biết món nào đã sang
				if (!moi.daXep) {
					if (!luuDia(s, moi, cu)) throw new IllegalStateException(Files.exists(So.banChup("doi-" + cu.id)) ? DO_DA_SANG : "khong ghi duoc the gioi, chua dong vao kho; go lai lenh doi");
					dongRuong();
					chuyen();
				}
				else docRoi(NbtIo.readCompressed(So.banChup("doi-" + cu.id), NbtAccounter.unlimitedHeap()));
				moi.daXep = true;
				buoc = Buoc.CHOT;
			}
			case CHOT -> {
				// đồ đã sang kho mới và đã có tệp chuyển kho: chưa ghi được thì thử lại, chưa được gỡ máy cũ
				if (cho-- > 0) return false;
				// kho cũ cũng phải trống trên đĩa: nếu không, bật lại server là cả hai kho cùng đầy
				if (!luuDia(s, moi, cu) || !ghiDaChuyen()) return thuLai(DO_DA_SANG);
				cho = hong = 0;
				buoc = Buoc.GO;
			}
			case GO -> {
				if (viec == null) {
					if (coNguoi(w, cu)) { // đợi người ra khỏi hộp, kẻo hụt sàn
						if (++cho > CHO_NGUOI) throw new IllegalStateException("do da sang may moi, con nguoi dung trong may cu nen chua go; go lai lenh de go not");
						return false;
					}
					if (cu.conNguyen == null) { // ghi lại trước khi gỡ ô đầu tiên: sập giữa lúc gỡ thì tỉ lệ không còn đúng
						cu.conNguyen = tyLe(w, cu, mau) >= NGUYEN;
						if (!So.luu()) throw new IllegalStateException("khong ghi duoc so");
					}
					viec = phan(w, cu, mau, nen, cu.conNguyen);
				}
				long han = System.nanoTime() + CauHinh.msMoiTick * 1_000_000L;
				while (i < viec.length) {
					tra(i++);
					if ((i & 63) == 0 && System.nanoTime() > han) {
						cuu();
						return false;
					}
				}
				donCu();
				if (!cu.daTraThu && !cu.thuTrenDia) traThu();
				cu.daTraThu = true;
				cuu();
				cu.daTraDat = true;
				So.luu();
				cho = 0;
				buoc = Buoc.XONG;
			}
			case XONG -> {
				if (cho-- > 0) return false;
				// đất cũ xuống đĩa rồi mới xoá máy cũ khỏi sổ, ngược lại mà sập thì khối máy hiện lại không ai gỡ
				if (!luuDia(s, cu) || !xongViec()) return thuLai("may cu da go nhung chua ghi duoc xuong dia, sua dia roi go lai lenh doi");
				return true;
			}
		}
		return false;
	}

	private static final String DO_DA_SANG = "do da sang may moi nhung chua ghi duoc xuong dia; hai may tam khoa, sua dia roi go lai dung lenh doi nay";

	private boolean thuLai(String cau) {
		DqMay.LOG.error("[Doi] {} khong ghi duoc dia, lan {}", cu.id, hong + 1);
		if (++hong >= THU_TOI_DA) throw new IllegalStateException(cau);
		cho = THU_LAI;
		return false;
	}

	/**
	 * Lưu thế giới rồi đọc lại từ đĩa vùng của các máy. Không tin lời báo của lệnh lưu: saveEverything luôn trả true, còn C2ME chỉ ghi lỗi
	 * chunk ra log. Đọc lại đi qua bộ đệm của hệ điều hành: bắt được lần ghi bị nuốt, không bắt được ổ đĩa mất điện trước khi xả bộ đệm.
	 * gia = true (bộ tự kiểm): lưu xong trả tệp vùng về nội dung trước đó, như thể đĩa nuốt mất lần ghi.
	 */
	private boolean luuDia(MinecraftServer s, So.May... may) {
		boolean gia = hongGia();
		hanDoc = System.nanoTime() + TimeUnit.SECONDS.toNanos(HAN_DOC);
		SimpleRegionStorage kho = gia && giaThucThe ? khoThucThe().dqmay$kho() : w.getChunkSource().chunkMap;
		Map<ChunkPos, CompoundTag> xua = new HashMap<>();
		try {
			for (So.May m : may)
				for (int x = m.x >> 4; x <= (m.x + m.dx - 1) >> 4; x++)
					for (int z = m.z >> 4; z <= (m.z + m.dz - 1) >> 4; z++) {
						ChunkPos c = new ChunkPos(x, z);
						w.getChunk(x, z).markUnsaved(); // lần trước ghi hỏng mà game tưởng đã ghi thì nó không ghi lại
						if (gia && (giaMay == null || giaMay.equals(m.id))) xua.put(c, kho.read(c).get(conHan(), TimeUnit.NANOSECONDS).orElse(null));
						khoThucThe().dqmay$rong().remove(c.pack());
					}
			s.saveEverything(true, true, true);
			hanDoc = System.nanoTime() + TimeUnit.SECONDS.toNanos(HAN_DOC);
			for (var e : xua.entrySet()) {
				CompoundTag t = e.getValue();
				if (buoc == Buoc.CHUYEN) { // chưa có gì đổi để mà cũ đi: giả một bản cũ hơn, rương chưa có đồ
					t = kho.read(e.getKey()).get(conHan(), TimeUnit.NANOSECONDS).orElseThrow();
					ListTag b = t.getListOrEmpty("block_entities");
					for (int n = 0; n < b.size(); n++) b.getCompoundOrEmpty(n).remove("Items");
				}
				CompoundTag cuoi = t;
				kho.write(e.getKey(), () -> cuoi).get(conHan(), TimeUnit.NANOSECONDS);
			}
			String thu = lechThucThe();
			if (thu != null) {
				DqMay.LOG.error("[Doi] {} thuc the tren dia khac trong bo nho: {}", cu.id, thu);
				return false;
			}
			for (So.May m : may) {
				String lech = lechDia(m);
				if (lech == null) continue;
				DqMay.LOG.error("[Doi] {} tren dia khac trong bo nho: {}", m.id, lech);
				return false;
			}
			return true;
		} catch (Exception e) {
			DqMay.LOG.error("[Doi] luu the gioi loi", e);
			return false;
		}
	}

	/** Giây chờ cho mọi lần đọc lại của một lượt lưu, tính từ lúc lưu xong; dưới 60 giây của bộ canh treo server. */
	private static final int HAN_DOC = 40;
	private long hanDoc;

	private long conHan() {
		return Math.max(1, hanDoc - System.nanoTime());
	}

	private KhoThucTheAccessor khoThucThe() {
		return (KhoThucTheAccessor) ((QuanLyThucTheAccessor) w.getEntityManager()).dqmay$kho();
	}

	/** Mọi thực thể trong một chunk trên đĩa, kể cả con đang được chở. */
	private Map<UUID, CompoundTag> thucTheDia(ChunkPos c) throws Exception {
		Map<UUID, CompoundTag> r = new HashMap<>();
		CompoundTag t = khoThucThe().dqmay$kho().read(c).get(conHan(), TimeUnit.NANOSECONDS).orElse(null);
		if (t != null) gom(t.getListOrEmpty("Entities"), r);
		return r;
	}

	private static void gom(ListTag ds, Map<UUID, CompoundTag> r) {
		for (int n = 0; n < ds.size(); n++) {
			CompoundTag t = ds.getCompoundOrEmpty(n);
			t.getIntArray("UUID").ifPresent(u -> r.put(net.minecraft.core.UUIDUtil.uuidFromIntArray(u), t));
			gom(t.getListOrEmpty("Passengers"), r);
		}
	}

	/** Kho thực thể nằm ở tệp khác và được ghi sau kho khối: đồ rơi đã sang phải mất, xe phải trống, thú vừa trả phải có trên đĩa. */
	private String lechThucThe() throws Exception {
		if (buoc == Buoc.CHUYEN) return null;
		khoThucThe().dqmay$kho().synchronize(true).get(conHan(), TimeUnit.NANOSECONDS);
		if (buoc == Buoc.CHOT) {
			List<ContainerEntity> xe = xeCu();
			if (roiDaSang.isEmpty() && xe.isEmpty()) return null;
			for (int x = cu.x >> 4; x <= (cu.x + cu.dx - 1) >> 4; x++)
				for (int z = cu.z >> 4; z <= (cu.z + cu.dz - 1) >> 4; z++) {
					Map<UUID, CompoundTag> dia = thucTheDia(new ChunkPos(x, z));
					for (UUID u : roiDaSang) if (dia.containsKey(u)) return "do roi da sang van con";
					for (ContainerEntity k : xe) if (dia.get(((Entity) k).getUUID()) instanceof CompoundTag t && !t.getListOrEmpty("Items").isEmpty()) return "xe van con do";
				}
			return null;
		}
		for (CompoundTag n : nen.thucThe) {
			int[] u = n.getIntArray("UUID").orElse(null);
			Entity e = u == null ? null : w.getEntity(net.minecraft.core.UUIDUtil.uuidFromIntArray(u));
			if (e == null || !e.isAlive() || !e.getRootVehicle().shouldBeSaved()) continue; // đã chết, hoặc đang chở người chơi nên lưu theo người đó
			if (!thucTheDia(e.getRootVehicle().chunkPosition()).containsKey(e.getUUID())) return e.toString();
		}
		if (!cu.thuTrenDia) {
			cu.thuTrenDia = true;
			So.luu();
		}
		return null;
	}

	private record Dia(Map<Integer, LevelChunkSection> tang, Map<BlockPos, CompoundTag> be) {}

	/** Ô đầu tiên của máy m mà khối hoặc đồ trong rương trên đĩa khác thế giới đang chạy; null = đĩa đã giữ đúng. Gọi ngay sau khi lưu, trong cùng tick. */
	private String lechDia(So.May m) throws Exception {
		var kho = w.getChunkSource().chunkMap;
		kho.synchronize(true).get(conHan(), TimeUnit.NANOSECONDS);
		Map<ChunkPos, Dia> doc = new HashMap<>();
		for (int n = 0; n < mau.o.length; n++) {
			if (mau.o[n] == null) continue;
			BlockPos p = mau.vi(m.goc(), n);
			ChunkPos c = new ChunkPos(p.getX() >> 4, p.getZ() >> 4);
			Dia d = doc.get(c);
			if (d == null) {
				CompoundTag t = kho.read(c).get(conHan(), TimeUnit.NANOSECONDS).orElse(null);
				SerializableChunkData k = t == null ? null : SerializableChunkData.parse(w, w.palettedContainerFactory(), t);
				if (k == null) return "chunk " + c + " khong co tren dia";
				d = new Dia(new HashMap<>(), new HashMap<>());
				for (var g : k.sectionData()) if (g.chunkSection() != null) d.tang.put(g.y(), g.chunkSection());
				for (CompoundTag b : k.blockEntities()) d.be.put(new BlockPos(b.getIntOr("x", 0), b.getIntOr("y", 0), b.getIntOr("z", 0)), b);
				doc.put(c, d);
			}
			LevelChunkSection g = d.tang.get(p.getY() >> 4);
			BlockState nay = w.getBlockState(p), dia = g == null ? Blocks.AIR.defaultBlockState() : g.getBlockState(p.getX() & 15, p.getY() & 15, p.getZ() & 15);
			if (nay != dia) return p.toShortString() + " " + dia + " / " + nay;
			if (!(w.getBlockEntity(p) instanceof BlockEntity b && b instanceof Container)) continue;
			CompoundTag x = d.be.get(p);
			if (x == null || !Objects.equals(x.get("Items"), b.saveWithFullMetadata(w.registryAccess()).get("Items"))) return p.toShortString() + " do trong ruong";
		}
		return null;
	}

	private boolean hongGia() {
		return (giaBuoc == null || giaBuoc.equals(buoc.name())) && giaHong > 0 && giaHong-- > 0;
	}

	private List<ContainerEntity> xeCu() {
		List<ContainerEntity> r = new ArrayList<>();
		for (Entity e : w.getEntities((Entity) null, hop(cu), e -> e.entityTags().contains("dqmay." + cu.id))) if (e instanceof ContainerEntity k) r.add(k);
		return r;
	}

	/** Ai mở rương từ trước khi khoá thì đóng lại, kẻo bỏ đồ vào kho đang chuyển. */
	private void dongRuong() {
		for (var p : nguoi(w)) if (p.containerMenu != p.inventoryMenu && (cu.chua(p.blockPosition(), 16) || moi.chua(p.blockPosition(), 16))) p.closeContainer();
	}

	private static boolean cotCua(So.May m, BlockPos p, BlockState s) {
		return m.cot != null && p.getX() == m.cot[0] && p.getZ() == m.cot[2] && (p.getY() == m.cot[1] || p.getY() == m.cot[1] + 1) && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("waystones");
	}

	/** Khối mà riêng từng máy làm ra lúc chạy; máy khác có những khối này là người chơi đặt. */
	private static final Map<String, Set<Block>> TU_SINH = Map.of(
		"da", Set.of(Blocks.COBBLESTONE, Blocks.STONE),
		"bot-xuong", Set.of(Blocks.COBBLESTONE, Blocks.STONE, Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.AZALEA, Blocks.FLOWERING_AZALEA),
		"go", Set.of(Blocks.MANGROVE_ROOTS, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.NETHERRACK, Blocks.BAMBOO, Blocks.MOSS_CARPET, Blocks.BEE_NEST, Blocks.COCOA, Blocks.SHROOMLIGHT),
		"ngoc", Set.of(Blocks.PUMPKIN, Blocks.MELON, Blocks.DIRT));
	private static final Set<Block> PISTON = Set.of(Blocks.PISTON, Blocks.STICKY_PISTON, Blocks.PISTON_HEAD, Blocks.MOVING_PISTON);

	/** Khối máy tự sinh ra lúc chạy: cây lớn lên, rêu lan, nước chảy, piston đẩy. Chỉ hỏi khi máy còn nguyên. */
	private static boolean tuSinh(String may, BlockState mau, BlockState nay) {
		String ten = BuiltInRegistries.BLOCK.getKey(nay.getBlock()).getPath();
		if (ten.startsWith("stripped_") || ten.endsWith("_wood")) return false; // cây không tự mọc ra gỗ bốn mặt vỏ
		return nay.canBeReplaced() || TU_SINH.getOrDefault(may, Set.of()).contains(nay.getBlock())
			|| may.equals("go") && (ten.equals("shelf_mushroom") || nay.is(BlockTags.LOGS) || nay.is(BlockTags.LEAVES) || nay.is(BlockTags.SAPLINGS) || nay.is(BlockTags.WART_BLOCKS))
			|| PISTON.contains(nay.getBlock()) && !may.equals("sach")
			|| ten.endsWith("lightning_rod") && BuiltInRegistries.BLOCK.getKey(mau.getBlock()).getPath().endsWith("lightning_rod"); // đồng gỉ đổi tên khối
	}

	/** Phần khối đặc của bản vẽ còn đúng loại trên thế giới. */
	static double tyLe(ServerLevel w, So.May m, Khoi mau) {
		int dac = 0, khop = 0;
		for (int n = 0; n < mau.o.length; n++) if (mau.o[n] != null && !mau.o[n].isAir()) {
			dac++;
			if (w.getBlockState(mau.vi(m.goc(), n)).is(mau.o[n].getBlock())) khop++;
		}
		return dac == 0 ? 1 : (double) khop / dac;
	}

	/** Quyết từng ô của máy cũ; null = bản vẽ không đụng tới ô này. Chỉ đọc. */
	static O[] phan(ServerLevel w, So.May m, Khoi mau, Khoi nen, boolean nguyen) {
		BlockPos g = m.goc();
		O[] r = new O[mau.o.length];
		List<BlockPos> la = new ArrayList<>();
		for (int n = 0; n < r.length; n++) {
			BlockState t = mau.o[n];
			if (t == null) continue;
			BlockPos p = mau.vi(g, n);
			BlockState nay = w.getBlockState(p);
			boolean dung = !t.isAir() && nay.is(t.getBlock()) || cotCua(m, p, nay);
			if (dung) r[n] = O.TRA;
			else if (!nguyen) r[n] = O.GIU;
			else if (nay == nen.o[n] || nay.isAir() || tuSinh(m.ten, t, nay)) r[n] = O.TRA; // đúng đất cũ: lượt trước đã trả rồi
			else {
				r[n] = O.GIU;
				la.add(p);
			}
		}
		// máy còn nguyên mà có vài khối người chơi: quanh đó chỉ bỏ khối của máy, không lấp đất cũ vào khoảng trống
		for (BlockPos p : la) for (BlockPos q : BlockPos.betweenClosed(p.offset(-CACH_LA, -CACH_LA, -CACH_LA), p.offset(CACH_LA, CACH_LA, CACH_LA))) {
			int x = q.getX() - m.x, y = q.getY() - m.y, z = q.getZ() - m.z;
			if (x < 0 || y < 0 || z < 0 || x >= m.dx || y >= m.dy || z >= m.dz) continue;
			int n = (y * mau.dz + z) * mau.dx + x;
			if (r[n] == O.TRA && w.getBlockState(q).isAir()) r[n] = O.GIU;
		}
		return r;
	}

	private void tra(int n) {
		if (viec[n] == null) return;
		BlockPos p = mau.vi(cu.goc(), n);
		BlockState nay = w.getBlockState(p), xua = nen.o[n];
		if (viec[n] == O.GIU) {
			giuLai(n, p, nay, xua);
			return;
		}
		// người chơi có thể xây trong lúc đang gỡ: hỏi lại đúng lúc sửa
		boolean dung = !mau.o[n].isAir() && nay.is(mau.o[n].getBlock()) || nay.isAir() || cotCua(cu, p, nay) || nay == xua || tuSinh(cu.ten, mau.o[n], nay);
		if (!dung) {
			giuLai(n, p, nay, xua);
			return;
		}
		if (nay == xua && (!nay.hasBlockEntity() || cu.daTraDat)) { // rương đã trả ở lượt trước: đồ trong đó là chuyện của chủ nó
			return;
		}
		if (nay.hasBlockEntity()) {
			if (w.getBlockEntity(p) instanceof Container c && !c.isEmpty()) { // không bao giờ có sau khi chuyển kho; có là đồ vừa bỏ thêm
				giuLai(n, p, nay, xua);
				return;
			}
			w.setBlock(p, Blocks.AIR.defaultBlockState(), CO);
		}
		w.setBlock(p, xua, CO);
		bo++;
		CompoundTag c = nen.be.get(n);
		BlockEntity b = c == null ? null : w.getBlockEntity(p);
		if (b != null) try (var loi = new ProblemReporter.ScopedCollector(DqMay.LOG)) {
			b.loadWithComponents(TagValueInput.create(loi, w.registryAccess(), c));
			b.setChanged();
		}
	}

	private void giuLai(int n, BlockPos p, BlockState nay, BlockState xua) {
		giu++;
		CompoundTag c = nen.be.get(n);
		if (nay != xua && c != null && !c.getListOrEmpty("Items").isEmpty()) ruongKet.add(p.toShortString());
	}

	/** Thú, dân làng, giá áo giáp đứng ở đây trước khi đặt máy: trả lại như lệnh go. Con nào đang còn trên thế giới là lượt trước đã trả rồi. */
	private void traThu() {
		try (var loi = new ProblemReporter.ScopedCollector(DqMay.LOG)) {
			for (CompoundTag n : nen.thucThe) {
				Entity e = Viec.nap(w, n, loi);
				if (e == null || w.getEntity(e.getUUID()) != null) continue;
				if (w.tryAddFreshEntityWithPassengers(e)) thuTra++;
				else DqMay.LOG.warn("[Doi] khong tra lai duoc {}", e);
			}
		}
	}

	private static boolean kho(BlockState s) {
		return s.getBlock() instanceof ChestBlock || s.getBlock() instanceof BarrelBlock;
	}

	/** Xô nước và xô rỗng trong máng nhả đổi qua đổi lại theo nhịp máy: tính là một món. */
	private static boolean cung(ItemStack a, ItemStack b) {
		return ItemStack.isSameItemSameComponents(a, b) || xo(a) && xo(b);
	}

	private static boolean xo(ItemStack a) {
		return a.is(Items.BUCKET) || a.is(Items.WATER_BUCKET);
	}

	/** Phần trong cu nhiều hơn moi; moi luôn là đồ chứa đúng như bản vẽ. */
	private static List<ItemStack> du(Container cu, Container moi) {
		List<ItemStack> r = new ArrayList<>();
		int[] con = new int[moi.getContainerSize()];
		for (int k = 0; k < con.length; k++) con[k] = moi.getItem(k).getCount();
		for (int k = 0; k < cu.getContainerSize(); k++) {
			ItemStack a = cu.getItem(k).copy();
			for (int t = 0; t < con.length && !a.isEmpty(); t++) if (con[t] > 0 && cung(a, moi.getItem(t))) {
				int bot = Math.min(con[t], a.getCount());
				con[t] -= bot;
				a.shrink(bot);
			}
			if (!a.isEmpty()) r.add(a);
		}
		return r;
	}

	/**
	 * Chuyển đồ trong đúng một tick rồi ghi đĩa ngay. Rương, thùng: chép từng ô. Phễu, máng nhả là ruột máy: máy mới có sẵn phần của nó,
	 * chỉ phần dôi ra (đồ đang chạy dở) được cất vào rương trống. Ai đó đã bỏ đồ vào rương máy mới thì món đó cũng được giữ.
	 * Không đủ chỗ hoặc không ghi được tệp chuyển kho thì dừng khi chưa món nào rời chỗ cũ.
	 */
	private void chuyen() throws Exception {
		Path so = So.banChup("doi-" + cu.id);
		nguyenLuc = tyLe(w, cu, mau) >= NGUYEN;
		if (Files.exists(so)) {
			napLai(so);
			return;
		}
		ListTag khoCu = new ListTag();
		List<Container> rongCu = new ArrayList<>(), khoMoi = new ArrayList<>();
		List<BlockPos> cho = new ArrayList<>();
		List<ItemStack[]> anh = new ArrayList<>();
		List<ItemStack> thua = new ArrayList<>();
		List<Entity> roi = new ArrayList<>();
		long truoc = 0, coSan = 0;
		for (int n = 0; n < mau.o.length; n++) {
			if (mau.o[n] == null || !mau.o[n].hasBlockEntity()) continue;
			BlockPos p = mau.vi(cu.goc(), n), q = mau.vi(moi.goc(), n);
			if (!(w.getBlockEntity(q) instanceof Container m)) continue;
			boolean con = w.getBlockState(p).is(mau.o[n].getBlock()) && w.getBlockEntity(p) instanceof Container c && !(c instanceof RandomizableContainer r && r.getLootTable() != null);
			Container c = con ? (Container) w.getBlockEntity(p) : null;
			if (kho(mau.o[n])) {
				ItemStack[] a = new ItemStack[m.getContainerSize()];
				for (int k = 0; k < a.length; k++) a[k] = (c == null ? m.getItem(k) : c.getItem(k)).copy();
				khoMoi.add(m);
				cho.add(q);
				anh.add(a);
				if (c != null) {
					for (ItemStack t : a) truoc += t.getCount();
					thua.addAll(du(m, banVe(n)));
				} else for (ItemStack t : a) coSan += t.getCount(); // rương cũ đã mất: rương mới giữ phần có sẵn của nó
			} else if (c != null) thua.addAll(du(c, banVe(n))); // so với bản vẽ, không so với máy mới: nó có thể đã chạy và đầy lên
			if (c == null) continue;
			rongCu.add(c);
			if (!c.isEmpty()) khoCu.add(w.getBlockEntity(p).saveWithFullMetadata(w.registryAccess()));
		}
		String dau = "dqmay." + cu.id;
		for (Entity e : w.getEntities((Entity) null, hop(cu), Entity::isAlive)) {
			if (e instanceof ContainerEntity c && e.entityTags().contains(dau)) for (int k = 0; k < c.getContainerSize(); k++) if (!c.getItem(k).isEmpty()) thua.add(c.getItem(k).copy());
			if (e instanceof ItemEntity r && phaCua(r.blockPosition())) {
				thua.add(r.getItem().copy());
				roi.add(r);
			}
		}
		for (ItemStack t : thua) truoc += t.getCount();
		int ket = 0;
		for (ItemStack t : thua) ket += xep(t, anh);
		if (ket > 0) throw new IllegalStateException("kho may moi khong du cho cho " + ket + " mon, chua dong vao may cu; lay bot do roi go lai lenh");
		long sau = -coSan;
		for (ItemStack[] a : anh) for (ItemStack t : a) sau += t.getCount();
		List<ItemStack[]> lui = new ArrayList<>();
		for (Container c : khoMoi) {
			ItemStack[] a = new ItemStack[c.getContainerSize()];
			for (int k = 0; k < a.length; k++) a[k] = c.getItem(k).copy();
			lui.add(a);
		}
		bo(khoMoi, anh);
		try {
			ghiLai(so, cho, khoCu, roi);
		} catch (java.io.IOException | RuntimeException e) {
			bo(khoMoi, lui); // kho cũ chưa bị đụng tới: trả kho mới về như trước rồi báo lỗi
			throw e;
		}
		rongCu.forEach(c -> {
			c.clearContent();
			c.setChanged();
		});
		xeCu().forEach(ContainerEntity::clearContent);
		roi.forEach(e -> roiDaSang.add(e.getUUID()));
		roi.forEach(Entity::discard);
		ketQua = Lenh.kq(null);
		ketQua.addProperty("monTruoc", truoc);
		ketQua.addProperty("monSau", sau);
		DqMay.LOG.info("[Doi] {} sang {}: {} mon trong kho cu, {} mon trong kho moi", cu.id, moi.id, truoc, sau);
	}

	private static void bo(List<Container> kho, List<ItemStack[]> anh) {
		for (int a = 0; a < kho.size(); a++) {
			for (int k = 0; k < anh.get(a).length; k++) kho.get(a).setItem(k, anh.get(a)[k]);
			kho.get(a).setChanged();
		}
	}

	/** Đồ chứa thứ n đúng như trong bản vẽ, để biết món nào là dôi ra. */
	private Container banVe(int n) {
		CompoundTag c = mau.be.get(n);
		BlockEntity b = c == null ? null : BlockEntity.loadStatic(mau.vi(moi.goc(), n), mau.o[n], c, w.registryAccess());
		return b instanceof Container k ? k : new net.minecraft.world.SimpleContainer(27);
	}

	private boolean ghiDaChuyen() {
		moi.daChuyen = true;
		if (So.luu()) {
			moi.daXep = false; // từ đây sổ đã nhớ
			return true;
		}
		moi.daChuyen = false;
		return false;
	}

	/** Đồ rơi của máy: máy còn nguyên thì mọi món trong hộp (cả món đang trôi trong nước), máy đã bị xây đè thì chỉ món nằm ở ô còn khối máy. */
	private boolean phaCua(BlockPos p) {
		int x = p.getX() - cu.x, y = p.getY() - cu.y, z = p.getZ() - cu.z;
		if (x < 0 || y < 0 || z < 0 || x >= cu.dx || y >= cu.dy || z >= cu.dz) return false;
		if (nguyenLuc) return true;
		BlockPos.MutableBlockPos q = p.mutable();
		for (int d = 0; d <= 1; d++) { // đứng trên khối của máy, hoặc nằm lọt trong khối của máy
			if (y - d < 0) break;
			BlockState t = mau.o[((y - d) * mau.dz + z) * mau.dx + x];
			if (t != null && !t.isAir() && w.getBlockState(q.set(p.getX(), p.getY() - d, p.getZ())).is(t.getBlock())) return true;
		}
		return false;
	}

	/** Xếp một chồng vào ảnh kho: dồn vào chồng cùng loại trước, rồi tới ô trống ở rương đã có loại đó, rồi ô trống bất kỳ. Trả số không còn chỗ. */
	private static int xep(ItemStack t, List<ItemStack[]> anh) {
		ItemStack a = t.copy();
		for (ItemStack[] r : anh) for (ItemStack o : r) if (!a.isEmpty() && !o.isEmpty() && ItemStack.isSameItemSameComponents(a, o)) {
			int them = Math.min(a.getCount(), o.getMaxStackSize() - o.getCount());
			if (them <= 0) continue;
			o.grow(them);
			a.shrink(them);
		}
		for (boolean cungLoai : new boolean[] {true, false}) for (ItemStack[] r : anh) {
			if (a.isEmpty()) return 0;
			boolean co = false;
			for (ItemStack o : r) co |= ItemStack.isSameItemSameComponents(a, o);
			if (cungLoai && !co) continue;
			for (int k = 0; k < r.length && !a.isEmpty(); k++) if (r[k].isEmpty()) r[k] = a.split(a.getMaxStackSize());
		}
		return a.getCount();
	}

	/** Ghi nội dung kho mới ra tệp riêng: sập đúng lúc thế giới đang ghi dở thì lần sau dựng lại từ đây, không mất cũng không nhân đôi. */
	private void ghiLai(Path f, List<BlockPos> cho, ListTag khoCu, List<Entity> roi) throws java.io.IOException {
		ListTag ds = new ListTag();
		for (BlockPos p : cho) ds.add(w.getBlockEntity(p).saveWithFullMetadata(w.registryAccess()));
		CompoundTag t = new CompoundTag();
		t.put("be", ds);
		t.put("cu", khoCu);
		ListTag r = new ListTag();
		for (Entity e : roi) r.add(net.minecraft.nbt.StringTag.valueOf(e.getStringUUID()));
		t.put("roi", r);
		Path tam = f.resolveSibling(f.getFileName() + ".tmp");
		NbtIo.writeCompressed(t, tam);
		Files.move(tam, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
	}

	/**
	 * Lượt trước đã xếp xong nhưng sập lúc ghi đĩa: đĩa có thể còn cả hai bên hoặc thiếu một bên. Kho mới dựng lại từ tệp. Kho cũ và đồ rơi
	 * chỉ bỏ đúng những món đã sang; món nào vào sau (phễu người chơi gắn ngoài, đồ mới rơi) thì giữ. Đếm theo loại trên cả máy chứ không
	 * theo từng rương: server vừa bật thì phễu của máy đã chuyền vài món sang ô bên cạnh. Món vào sau mà cùng loại với món đã sang thì bị trừ nhầm.
	 */
	private void napLai(Path f) throws java.io.IOException {
		CompoundTag tep = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
		ListTag ds = tep.getListOrEmpty("be"), khoCu = tep.getListOrEmpty("cu");
		for (int n = 0; n < ds.size(); n++) {
			CompoundTag c = ds.getCompoundOrEmpty(n);
			BlockPos p = new BlockPos(c.getIntOr("x", 0), c.getIntOr("y", 0), c.getIntOr("z", 0));
			if (!moi.chua(p, 0) || !(w.getBlockEntity(p) instanceof Container k)) throw new IllegalStateException("tep chuyen kho khong khop may moi");
			k.clearContent();
			try (var loi = new ProblemReporter.ScopedCollector(DqMay.LOG)) {
				w.getBlockEntity(p).loadWithComponents(TagValueInput.create(loi, w.registryAccess(), c));
				w.getBlockEntity(p).setChanged();
			}
		}
		List<ItemStack> daDi = new ArrayList<>();
		for (int n = 0; n < khoCu.size(); n++) {
			CompoundTag c = khoCu.getCompoundOrEmpty(n);
			BlockPos p = new BlockPos(c.getIntOr("x", 0), c.getIntOr("y", 0), c.getIntOr("z", 0));
			int o = cu.chua(p, 0) ? ((p.getY() - cu.y) * mau.dz + p.getZ() - cu.z) * mau.dx + p.getX() - cu.x : -1;
			if (o >= 0 && mau.o[o] != null && BlockEntity.loadStatic(p, mau.o[o], c, w.registryAccess()) instanceof Container k) for (int j = 0; j < k.getContainerSize(); j++) daDi.add(k.getItem(j).copy());
		}
		for (int n = 0; n < mau.o.length; n++) {
			if (mau.o[n] == null || !mau.o[n].hasBlockEntity()) continue;
			BlockPos p = mau.vi(cu.goc(), n);
			if (!w.getBlockState(p).is(mau.o[n].getBlock()) || !(w.getBlockEntity(p) instanceof Container k) || k.isEmpty()) continue;
			for (int j = 0; j < k.getContainerSize(); j++) for (ItemStack d : daDi) {
				ItemStack a = k.getItem(j);
				if (a.isEmpty() || d.isEmpty() || !cung(a, d)) continue;
				int bot = Math.min(a.getCount(), d.getCount());
				d.shrink(bot);
				k.setItem(j, a.copyWithCount(a.getCount() - bot));
			}
			k.setChanged();
		}
		xeCu().forEach(ContainerEntity::clearContent);
		docRoi(tep);
		for (UUID u : roiDaSang) if (w.getEntity(u) instanceof ItemEntity e) e.discard();
		DqMay.LOG.info("[Doi] {} sang {}: dung lai {} ruong tu tep chuyen kho", cu.id, moi.id, ds.size());
	}

	private void docRoi(CompoundTag tep) {
		ListTag roi = tep.getListOrEmpty("roi");
		for (int n = 0; n < roi.size(); n++) roiDaSang.add(UUID.fromString(roi.getStringOr(n, "")));
	}

	/** Sàn máy mất dần: người và thú trong hộp cũ mà bị đất lấp hoặc hụt chân thì đưa lên chỗ đứng được. Thực thể của máy thì kệ. */
	private void cuu() {
		String dau = "dqmay." + cu.id;
		for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, hop(cu), e -> e.isAlive() && !e.isSpectator() && !e.entityTags().contains(dau))) {
			if (w.noCollision(e, e.getBoundingBox())) continue;
			AABB h = e.getBoundingBox();
			for (int d = 1; d < 128; d++) if (w.noCollision(e, h.move(0, d, 0))) {
				e.teleportTo(e.getX(), e.getY() + d, e.getZ());
				e.resetFallDistance();
				break;
			}
		}
	}

	/** Bỏ dân làng, xe và cột dịch chuyển của máy cũ. */
	private void donCu() {
		String dau = "dqmay." + cu.id;
		List<Entity> dan = new ArrayList<>();
		for (Entity e : w.getAllEntities()) if (e.entityTags().contains(dau)) dan.add(e);
		for (Entity e : dan) {
			if (e instanceof ContainerEntity c && !c.isEmpty()) e.removeTag(dau); // xe vừa có thêm đồ: để lại cho chủ, không huỷ
			else e.discard();
		}
		Cot.goRieng(w, cu);
		// tên cột của máy cũ vừa trống: máy mới lấy lại đúng tên đó
		Cot.doiTen(w, moi);
	}

	/** false = sổ chưa ghi được, máy cũ vẫn còn trong sổ. */
	private boolean xongViec() {
		So.may.remove(cu.id);
		if (!So.luu()) {
			So.may.put(cu.id, cu);
			return false;
		}
		ketQua = ketQua == null ? Lenh.kq(null) : ketQua;
		ketQua.addProperty("tu", cu.id);
		ketQua.addProperty("sang", moi.id);
		ketQua.addProperty("oDaGo", bo);
		ketQua.addProperty("oGiuNguyen", giu);
		ketQua.addProperty("thuTraLai", thuTra);
		if (!ruongKet.isEmpty()) ketQua.add("ruongDatCuChuaTra", ruongKet);
		JsonArray hop = new JsonArray();
		for (int v : new int[] {moi.x, moi.y, moi.z, moi.x + moi.dx - 1, moi.y + moi.dy - 1, moi.z + moi.dz - 1}) hop.add(v);
		ketQua.add("hop", hop);
		ketQua.addProperty("trangThai", "xong");
		DqMay.LOG.info("[Doi] XONG {} sang {}: go {} o, giu nguyen {} o da bi xay de, tra {} thu, ruong dat cu chua tra {}", cu.id, moi.id, bo, giu, thuTra, ruongKet);
		return true;
	}
}
