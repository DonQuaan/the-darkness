package dq2congtrinh;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2nen.mixin.ItemEntity2Accessor;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Util;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Dán một sân đấu vào một ô của chiều thapdem:san, chia lát theo tick: nạp chunk có vé, xoá khối thừa, đặt mảnh, kiểm lại.
 * Chỉ đổi ô khác với khuôn, nên dán đè lên chính sân ấy (sửa chỗ bị đụng) gần như không tốn gì.
 * Sổ thế giới "san" ghi ô nào đang có sân nào, phiên bản nào, kèm tổng kiểm của cả hộp; lần mượn sau tính lại tổng, khớp thì khỏi dán.
 */
final class DanSan {
	static final String SO = "san";
	/** Số ô sân, khoảng cách giữa hai tâm, và y của lớp thấp nhất trong khuôn: bốn lớp nền rồi tới mặt sàn ở y = 64, người đứng ở y = 65. */
	static final int O_SAN = 4, CACH = 512, DAY = 60;
	/** Chín mảnh 33 x 30 x 33, mảnh i ở cột i % 3, hàng i / 3. */
	static final int SO_MANH = 9, MANH = 33, CAO = 30, RONG = 3 * MANH;
	static final int O_MANH = MANH * CAO * MANH, TONG = SO_MANH * O_MANH;
	/** Còn sai quá chừng này ô sau hai lượt đặt thì coi là dán hỏng (vài ô tự đổi như lửa tắt, băng tan thì bỏ qua). */
	private static final int SAI_TOI_DA = TONG / 1000;
	private static final int CHO_TOI_DA = 1200;
	/** Máy thử: lát dán nặng hơn một tick thì in ra nó đang ở bước nào. */
	private static final long LAT_NANG_NS = 50_000_000L;
	private static final Set<String> KHONG_KHI = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");
	private static final int CO = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	private static final TicketType VE = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);

	/** Chunk nạp quá lâu: lỗi của lúc này, không phải của sân. */
	static final class ChuaNap extends IllegalStateException {
		private static final long serialVersionUID = 1;

		ChuaNap(String loi) {
			super(loi);
		}
	}

	/** Lúc dọn sân thì làm gì với một thực thể: để yên, xoá, đưa tới chân chủ, hay đưa ra điểm sinh chung. */
	enum Di { YEN, XOA, VE_CHU, VE_SINH }

	enum Buoc { NAP, SOAT, XOA, DAT, KIEM, XONG }

	/** Cả sân đã giải nén: ô null là để trống. */
	record Khuon(BlockState[] o, Map<Integer, CompoundTag> be) {}

	private final ServerLevel w;
	private final int so;
	private final String ma, ban;
	private final BlockPos goc;
	/** Cửa và bệ, toạ độ thật: phải có sàn dưới chân. */
	private final List<Vec3> moc;
	private final List<ChunkPos> chunk = new ArrayList<>();
	private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
	private @Nullable CompletableFuture<Khuon> doc;
	private @Nullable Khuon khuon;
	private Buoc buoc = Buoc.NAP;
	private int i, cho, sai, luot;
	private long tong, tongSo;
	private boolean coVe;
	/** Lát nặng nhất của lần dán này (chỉ đo trên máy thử): thời gian, bước lúc vào lát và lúc ra. */
	private long nangNs;
	private Buoc nangTu, nangDen;

	DanSan(ServerLevel w, int so, String ma, String ban, List<Vec3> moc) {
		this.w = w;
		this.so = so;
		this.ma = ma;
		this.ban = ban;
		this.moc = moc;
		goc = goc(so);
		for (int x = goc.getX() >> 4; x <= (goc.getX() + RONG - 1) >> 4; x++)
			for (int z = goc.getZ() >> 4; z <= (goc.getZ() + RONG - 1) >> 4; z++) chunk.add(new ChunkPos(x, z));
		chunk.forEach(c -> w.getChunkSource().addTicketWithRadius(VE, c, 2));
		coVe = true;
		if (canDan(muc(so), ma, ban)) docKhuon();
	}

	// ---------- Tính toán thuần ----------
	/** Góc nhỏ nhất của ô sân; tâm các ô ở (0, 0), (512, 0), (0, 512), (512, 512). */
	static BlockPos goc(int so) {
		return new BlockPos(so % 2 * CACH - RONG / 2, DAY, so / 2 * CACH - RONG / 2);
	}

	/** Ô thứ n của cả sân nằm cách góc bao nhiêu: x, y, z. Chạy hết mảnh này mới sang mảnh kia, trong mảnh thì từng lớp từ dưới lên. */
	static int dx(int n) {
		return n / O_MANH % 3 * MANH + n % MANH;
	}

	static int dy(int n) {
		return n % O_MANH / (MANH * MANH);
	}

	static int dz(int n) {
		return n / O_MANH / 3 * MANH + n % (MANH * MANH) / MANH;
	}

	/** Ngược lại của dx, dy, dz: ô (x, y, z) trong mảnh thứ manh. */
	static int o(int manh, int x, int y, int z) {
		return manh * O_MANH + y * MANH * MANH + z * MANH + x;
	}

	/** Mốc trong bang/san.json ra toạ độ thật. Số nguyên là số của ô khối nên lấy giữa ô; số lẻ là toạ độ sẵn. */
	static Vec3 that(BlockPos goc, double x, double y, double z) {
		return new Vec3(goc.getX() + giua(x), goc.getY() + y, goc.getZ() + giua(z));
	}

	private static double giua(double v) {
		return v == Math.rint(v) ? v + 0.5 : v;
	}

	/** Làm việc từ ô i, xem giờ sau mỗi nhom ô; trả về ô làm tiếp ở tick sau. Quá hạn rồi vẫn làm một nhóm, để không bao giờ đứng yên. */
	static int lat(int i, int tong, int nhom, LongSupplier gio, long han, IntConsumer viec) {
		while (i < tong) {
			for (int het = Math.min(tong, i + nhom); i < het; i++) viec.accept(i);
			if (gio.getAsLong() >= han) break;
		}
		return i;
	}

	/** Sổ của ô không nói đúng sân này, đúng phiên bản này thì phải dán. */
	static boolean canDan(@Nullable JsonObject muc, String ma, String ban) {
		return muc == null || !muc.has("tong") || !Json2.chu(muc, "ma", "").equals(ma) || !Json2.chu(muc, "ban", "").equals(ban);
	}

	static long cong(long tong, int khoi) {
		return tong * 0x100000001B3L + khoi + 1;
	}

	/** Đổ một mảnh vào đúng chỗ của nó trong sân. */
	static void doMang(CompoundTag t, int manh, Khuon ra) {
		ListTag co = t.getListOrEmpty("size");
		if (co.getIntOr(0, 0) != MANH || co.getIntOr(1, 0) != CAO || co.getIntOr(2, 0) != MANH) throw new IllegalStateException("manh " + manh + " sai co " + co);
		ListTag bang = t.getListOrEmpty("palette");
		BlockState[] loai = new BlockState[bang.size()];
		for (int k = 0; k < loai.length; k++) {
			String ten = bang.getCompoundOrEmpty(k).getStringOr("id", "");
			BlockState s = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, bang.getCompoundOrEmpty(k));
			// tên lạ thì game lặng lẽ cho ra không khí: sân thủng sàn, thà không dán
			if (s.isAir() && !KHONG_KHI.contains(ten)) throw new IllegalStateException("manh " + manh + " co khoi la '" + ten + "'");
			// khối chỉ dùng lúc soạn khuôn thì để trống
			loai[k] = s.isAir() || s.is(Blocks.STRUCTURE_VOID) || s.is(Blocks.JIGSAW) ? null : s;
		}
		ListTag khoi = t.getListOrEmpty("blocks");
		if (loai.length == 0 || khoi.isEmpty()) throw new IllegalStateException("manh " + manh + " rong");
		for (int k = 0; k < khoi.size(); k++) {
			CompoundTag b = khoi.getCompoundOrEmpty(k);
			ListTag c = b.getListOrEmpty("pos");
			int x = c.getIntOr(0, -1), y = c.getIntOr(1, -1), z = c.getIntOr(2, -1);
			if (x < 0 || y < 0 || z < 0 || x >= MANH || y >= CAO || z >= MANH) throw new IllegalStateException("manh " + manh + " co khoi ngoai hop " + c);
			BlockState s = loai[b.getIntOr("state", 0)];
			if (s == null) continue;
			int n = o(manh, x, y, z);
			ra.o[n] = s;
			b.getCompound("nbt").ifPresent(d -> ra.be.put(n, d));
		}
	}

	// ---------- Khuôn trong jar ----------
	static Identifier tep(String ma, int manh) {
		return Identifier.fromNamespaceAndPath("thapdem", "structure/san/" + ma + "/" + manh + ".nbt");
	}

	/** Giải nén ở nhóm luồng đọc sẵn có của game: chín mảnh gần ba trăm nghìn ô, làm trong nhịp thì khựng. */
	private void docKhuon() {
		ResourceManager kho = w.getServer().getResourceManager();
		doc = CompletableFuture.supplyAsync(() -> docHet(kho, ma), Util.ioPool());
	}

	private static Khuon docHet(ResourceManager kho, String ma) {
		Khuon ra = new Khuon(new BlockState[TONG], new HashMap<>());
		int nay = SharedConstants.getCurrentVersion().dataVersion().version();
		for (int m = 0; m < SO_MANH; m++) {
			try (InputStream vao = kho.open(tep(ma, m))) {
				CompoundTag t = NbtIo.readCompressed(vao, NbtAccounter.unlimitedHeap());
				int cu = NbtUtils.getDataVersion(t, nay);
				doMang(cu < nay ? DataFixTypes.STRUCTURE.updateToCurrentVersion(DataFixers.getDataFixer(), t, cu) : t, m, ra);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return ra;
	}

	// ---------- Chạy ----------
	boolean xong() {
		return buoc == Buoc.XONG;
	}

	/** Lần mượn này có phải dán không (chỉ để bài thử trong game xem). */
	boolean daDan() {
		return luot > 0;
	}

	/** Một lát việc, dừng khi tới han (nano giây). Ném lỗi là sân này không dùng được. */
	void chay(long han) {
		if (!BaiThu2.MAY_THU || buoc == Buoc.XONG) {
			lamLat(han);
			return;
		}
		Buoc tu = buoc;
		long dau = System.nanoTime();
		lamLat(han);
		long ns = System.nanoTime() - dau;
		if (ns > nangNs) {
			nangNs = ns;
			nangTu = tu;
			nangDen = buoc;
		}
		if (buoc == Buoc.XONG && nangNs > LAT_NANG_NS) Khoi2.LOG.info("[Thu] ghi chu san {} o {}: lat nang nhat qua 50 ms: {} ms, buoc {} (ra khoi lat o buoc {})",
			ma, so, nangNs / 1_000_000, nangTu, nangDen);
	}

	private void lamLat(long han) {
		if (buoc == Buoc.NAP) {
			for (ChunkPos c : chunk) if (!w.getChunkSource().hasChunk(c.x(), c.z()) || !w.areEntitiesLoaded(c.pack())) {
				quaCho("khong nap duoc chunk");
				return;
			}
			JsonObject m = muc(so);
			if (doc == null && !canDan(m, ma, ban)) {
				tongSo = m.get("tong").getAsLong();
				sang(Buoc.SOAT);
			} else if (!batDauDan()) return;
		}
		if (buoc == Buoc.SOAT) {
			if (!chayHet(han, this::congO)) return;
			if (tong == tongSo) {
				ketThuc();
				return;
			}
			docKhuon(); // đã bị đụng: dán lại, quay về chờ khuôn
			sang(Buoc.NAP);
			return;
		}
		if (buoc == Buoc.XOA) {
			if (!chayHet(han, this::xoa)) return;
			sang(Buoc.DAT);
		}
		if (buoc == Buoc.DAT) {
			if (!chayHet(han, this::dat)) return;
			sang(Buoc.KIEM);
		}
		if (buoc == Buoc.KIEM) {
			if (!chayHet(han, this::kiem)) return;
			if (sai > 0 && luot < 2) {
				batDauXoa();
				return;
			}
			if (sai > SAI_TOI_DA) throw new IllegalStateException("dan xong van sai " + sai + " o");
			for (Vec3 v : moc) if (!dungDuoc(v)) Khoi2.LOG.warn("[San] {}: cua hoac be o {} khong dung duoc", ma, v);
			JsonObject m = new JsonObject();
			m.addProperty("ma", ma);
			m.addProperty("ban", ban);
			m.addProperty("tong", tong);
			SoTG.so(SO).add(Integer.toString(so), m);
			SoTG.ghi(SO);
			ketThuc();
		}
	}

	/** false: khuôn chưa giải nén xong, đợi tiếp. */
	private boolean batDauDan() {
		if (doc == null) docKhuon();
		if (!doc.isDone()) {
			quaCho("doc khuon qua lau");
			return false;
		}
		khuon = doc.join();
		// từ đây ô không còn là sân cũ: sập giữa chừng thì lần sau dán lại từ đầu
		SoTG.so(SO).remove(Integer.toString(so));
		SoTG.ghi(SO);
		batDauXoa();
		return true;
	}

	private void batDauXoa() {
		luot++;
		BoundingBox h = new BoundingBox(goc.getX(), goc.getY(), goc.getZ(), goc.getX() + RONG - 1, goc.getY() + CAO - 1, goc.getZ() + RONG - 1);
		w.getBlockTicks().clearArea(h);
		w.getFluidTicks().clearArea(h);
		w.clearBlockEvents(h);
		sang(Buoc.XOA);
	}

	private void sang(Buoc b) {
		buoc = b;
		i = 0;
		cho = 0;
		tong = 0;
		sai = 0;
	}

	private void quaCho(String loi) {
		if (++cho > CHO_TOI_DA) throw new ChuaNap(loi);
	}

	private void ketThuc() {
		donThucThe();
		doc = null;
		khuon = null;
		buoc = Buoc.XONG;
	}

	private boolean chayHet(long han, IntConsumer viec) {
		i = lat(i, TONG, 64, System::nanoTime, han, viec);
		return i >= TONG;
	}

	private BlockPos vi(int n) {
		return p.set(goc.getX() + dx(n), goc.getY() + dy(n), goc.getZ() + dz(n));
	}

	private void congO(int n) {
		tong = cong(tong, Block.getId(w.getBlockState(vi(n))));
	}

	private void xoa(int n) {
		if (khuon.o[n] != null) return;
		BlockState cu = w.getBlockState(vi(n));
		if (!cu.isAir()) trong(cu);
	}

	/** Để trống ô p đang là cu. Chunk vừa nạp từ đĩa còn giữ ruột (cờ, rương) ở dạng chờ, mà với cờ CO game chỉ gỡ ruột đã dựng: phải gọi ruột ra trước, không thì nó mồ côi hoặc chui vào khối mới. */
	private void trong(BlockState cu) {
		if (cu.hasBlockEntity()) w.getBlockEntity(p);
		w.setBlock(p, Blocks.AIR.defaultBlockState(), CO);
	}

	private void dat(int n) {
		BlockState s = khuon.o[n];
		if (s == null) return;
		CompoundTag c = khuon.be.get(n);
		BlockState cu = w.getBlockState(vi(n));
		if (cu == s && c == null) return;
		// bỏ khối cũ có ruột trước, để rương cùng loại không giữ lại đồ của trận trước
		if (cu.hasBlockEntity()) trong(cu);
		w.setBlock(p, s, CO);
		BlockEntity b = c == null ? null : w.getBlockEntity(p);
		if (b != null) try (var loi = new ProblemReporter.ScopedCollector(Khoi2.LOG)) {
			b.loadWithComponents(TagValueInput.create(loi, w.registryAccess(), c));
			b.setChanged();
		}
	}

	private void kiem(int n) {
		BlockState s = w.getBlockState(vi(n)), can = khuon.o[n];
		if (can == null ? !s.isAir() : s.getBlock() != can.getBlock()) sai++;
		tong = cong(tong, Block.getId(s));
	}

	/** Người đứng ở đây có sàn dưới chân và không kẹt đầu; sàn thấp nửa khối cũng được. */
	private boolean dungDuoc(Vec3 v) {
		return w.noBlockCollision(null, new AABB(v.x - 0.3, v.y + 0.55, v.z - 0.3, v.x + 0.3, v.y + 1.8, v.z + 0.3))
			&& !w.noBlockCollision(null, new AABB(v.x - 0.3, v.y - 1.05, v.z - 0.3, v.x + 0.3, v.y + 0.5, v.z + 0.3));
	}

	// ---------- Dọn và trả ----------
	/** Cả cột trên và dưới sân, để tính cả người đang rơi hay đang bay. */
	private static AABB cot(ServerLevel w, BlockPos goc) {
		return new AABB(goc.getX(), w.getMinY() - 128, goc.getZ(), goc.getX() + RONG, w.getMaxY() + 256, goc.getZ() + RONG);
	}

	boolean coNguoi() {
		return coNguoi(w, so);
	}

	static boolean coNguoi(ServerLevel w, int so) {
		AABB h = cot(w, goc(so));
		for (Player q : w.players()) if (h.contains(q.position())) return true;
		return false;
	}

	private static final ResourceKey<Level> CHIEU = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("thapdem", "san"));
	/** Đồ rơi ra từ xác quái trong sân mang thẻ này: của trận đấu, dọn sân thì xoá. DoQuaiGopMixin giữ cho chồng mang thẻ không gộp với chồng khác. */
	static final String DO_QUAI = "dq2.san.doquai";
	/** Sau mọi người nghe khác của AFTER_DEATH: hệ khác còn nhả thêm đồ ở xác, đăng ký trước hay sau lớp này đều phải kịp gắn thẻ. */
	private static final Identifier SAU_CUNG = Identifier.fromNamespaceAndPath("dq2", "san_do_quai");
	private static final int CACH_THU = 20, LAN_THU = 5;

	static void dangKy() {
		// quái trong sân không nhặt đồ dưới đất: món của người chơi mà nó cầm lúc chết sẽ rơi ra lẫn với đồ quái rồi bị xoá
		ServerEntityEvents.ENTITY_LOAD.register((e, l) -> {
			if (e instanceof Mob m && e instanceof Enemy && l.dimension().equals(CHIEU)) m.setCanPickUpLoot(false);
		});
		// chạy ngay sau khi xác nhả đồ, lúc món đồ còn nằm đúng x, z của xác
		ServerLivingEntityEvents.AFTER_DEATH.addPhaseOrdering(Event.DEFAULT_PHASE, SAU_CUNG);
		ServerLivingEntityEvents.AFTER_DEATH.register(SAU_CUNG, (e, nguon) -> {
			if (!(e instanceof Mob) || !e.level().dimension().equals(CHIEU) || cuaNguoi(e) && !cuaTran(e.entityTags())) return;
			for (ItemEntity i : e.level().getEntitiesOfClass(ItemEntity.class, e.getBoundingBox().inflate(1), x -> x.tickCount == 0 && x.getOwner() == null && x.getX() == e.getX() && x.getZ() == e.getZ()))
				i.addTag(DO_QUAI);
		});
		BaiThu2.dang("san-don", DanSan::baiThu);
	}

	static Di di(boolean nguoi, boolean cuaTran, boolean cuaNguoi, boolean chuONgoai) {
		return nguoi ? Di.YEN : cuaTran || !cuaNguoi ? Di.XOA : chuONgoai ? Di.VE_CHU : Di.VE_SINH;
	}

	/** Thẻ của trận đấu: quái raid, vật cảnh của chiến dịch, đồ quái nhả. */
	static boolean cuaTran(Set<String> the) {
		return the.stream().anyMatch(t -> t.startsWith("dq2raid") || t.startsWith("dqraid") || t.startsWith("dqboss") || t.startsWith("dq2.cd.") || t.equals(DO_QUAI));
	}

	/** Thứ người chơi mất thật nếu bị xoá: đồ rơi, đinh ba đã phóng, thú có chủ. */
	private static boolean cuaNguoi(Entity e) {
		return e instanceof ItemEntity i ? !i.getItem().isEmpty()
			: e instanceof ThrownTrident t ? t.pickup == AbstractArrow.Pickup.ALLOWED
			: e instanceof OwnableEntity o && o.getOwnerReference() != null;
	}

	private static @Nullable ServerPlayer chu(Entity e) {
		Entity c = e instanceof ItemEntity i ? i.getOwner() : e instanceof ThrownTrident t ? t.getOwner() : e instanceof OwnableEntity o ? o.getOwner() : null;
		return c instanceof ServerPlayer p && p.isAlive() && !p.isRemoved() ? p : null;
	}

	/** Dọn mọi thực thể trong ô, trừ người chơi. Đồ và thú của người chơi được đưa ra khỏi sân chứ không xoá; món có người ném là của người ấy dù mang thẻ trận. */
	void donThucThe() {
		List<Entity> dua = new ArrayList<>();
		for (Entity e : w.getEntities((Entity) null, cot(w, goc), x -> true)) {
			boolean cuaTran = cuaTran(e.entityTags()) && !(e instanceof ItemEntity i && i.getOwner() != null);
			switch (di(e instanceof Player, cuaTran, cuaNguoi(e), false)) {
				case YEN -> { }
				case XOA -> e.discard();
				default -> dua.add(e);
			}
		}
		duaRa(w, dua, 1);
	}

	/** Đưa chính những thực thể này ra ngoài. Con nào trục trặc thì để nguyên, một giây sau thử lại; hết lượt thì nó nằm lại trong ô tới lần dọn sau. */
	private static void duaRa(ServerLevel w, List<Entity> ds, int lan) {
		List<Entity> con = new ArrayList<>();
		Set<ServerPlayer> bao = new HashSet<>(), baoXa = new HashSet<>();
		for (Entity e : ds) {
			if (e.isRemoved() || e.level() != w) continue;
			ServerPlayer c = chu(e);
			boolean gan = di(false, false, true, c != null && c.level() != w) == Di.VE_CHU;
			try {
				if (!duaRa(w, e, gan ? c : null)) throw new IllegalStateException("game khong nhan");
				if (c != null) (gan ? bao : baoXa).add(c);
			} catch (RuntimeException loi) {
				Khoi2.LOG.warn("[San] chua dua duoc {} ra khoi san, lan {}", e, lan, loi);
				if (e.isRemoved()) continue;
				w.getChunkSource().addTicketWithRadius(TicketType.PORTAL, e.chunkPosition(), 0); // giữ nó còn đó tới lượt sau
				con.add(e);
			}
		}
		for (ServerPlayer p : bao) Chu.chat(p, "Đồ và thú bạn để lại trong sân đã được đưa tới chân bạn.", ChatFormatting.GREEN);
		for (ServerPlayer p : baoXa) Chu.chat(p, "Đồ và thú bạn để lại trong sân đang ở điểm sinh chung.", ChatFormatting.GREEN);
		if (con.isEmpty()) return;
		if (lan < LAN_THU) Nhip2.sau(CACH_THU, () -> duaRa(w, con, lan + 1));
		else Khoi2.LOG.error("[San] {} thuc the cua nguoi choi con nam lai trong san, lan don sau dua tiep", con.size());
	}

	private static Vec3 diemSinh(ServerLevel ngoai) {
		return Vec3.atBottomCenterOf(ngoai.getRespawnData().pos());
	}

	/** Dịch chuyển qua chiều là cách của game: thực thể cũ rời đi đúng lúc thực thể mới hiện ra, không có hai bản cùng lúc. */
	private static boolean duaRa(ServerLevel w, Entity e, @Nullable ServerPlayer c) {
		ServerLevel ngoai = w.getServer().findRespawnDimension(); // bình thường là overworld
		Vec3 cho = c != null ? c.position() : diemSinh(ngoai);
		e.ejectPassengers();
		e.stopRiding();
		return e.teleport(new TeleportTransition(c != null ? c.level() : ngoai, cho, Vec3.ZERO, e.getYRot(), e.getXRot(), TeleportTransition.PLACE_PORTAL_TICKET)) != null;
	}

	// ---------- Bài thử trong game ----------
	/** Bỏ lại một viên kim cương và một món của quái rồi trả sân: ngoài sân có đúng một viên, món của quái thì mất. */
	private static void baiThu(BaiThu2.Bai b) {
		String ten = "san-don " + System.nanoTime();
		Noi.San[] m = {null};
		ServerLevel ngoai = b.s.findRespawnDimension();
		Vec3 sinh = diemSinh(ngoai);
		boolean cu = Bat.co("mien");
		b.lam(() -> b.lenh("congtac mien bat"));
		if (!cu) b.don(() -> b.lenh("congtac mien tat"));
		b.don(() -> {
			if (m[0] != null) m[0].tra();
			for (ItemEntity i : rac(ngoai, sinh, ten)) i.discard();
			for (ItemEntity i : rac(ngoai, sinh, ten + " gop")) i.discard();
		});
		b.doi("muon duoc san", 40, () -> (m[0] = Noi.san.muon(ngoai, "")) != null);
		b.doi("san xong", 1200, () -> m[0].xong());
		b.lam(() -> {
			ServerLevel w = m[0].w();
			Vec3 v = m[0].be().getFirst();
			w.addFreshEntity(new ItemEntity(w, v.x, v.y + 0.5, v.z, mon(Items.DIAMOND, ten)));
			// món của quái phải do chính con quái chết nhả ra, để thử luôn chỗ gắn thẻ
			var z = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
			z.snapTo(v.x + 3, v.y, v.z, 0, 0);
			z.setItemSlot(EquipmentSlot.MAINHAND, mon(Items.ROTTEN_FLESH, ten));
			z.setDropChance(EquipmentSlot.MAINHAND, 2);
			z.setCanPickUpLoot(true);
			w.addFreshEntity(z);
			b.kiem("quai vao san thi thoi nhat do", !z.canPickUpLoot(), z.canPickUpLoot());
			z.kill(w);
			var roi = rac(w, v, ten);
			b.kiem("do quai nha mang the, do cua nguoi thi khong", roi.size() == 2 && roi.stream().allMatch(i -> i.entityTags().contains(DO_QUAI) == i.getItem().is(Items.ROTTEN_FLESH)), roi);
			// chồng quái to hơn đứng cạnh món người chơi rơi khi chết (không ghi tên người ném): gộp được thì món của người chơi bị xoá theo
			ItemStack nhieu = mon(Items.BONE, ten + " gop"), it = mon(Items.BONE, ten + " gop");
			nhieu.setCount(5);
			it.setCount(2);
			ItemEntity quai = new ItemEntity(w, v.x - 2, v.y + 0.5, v.z, nhieu), nguoi = new ItemEntity(w, v.x - 2, v.y + 0.5, v.z, it);
			quai.addTag(DO_QUAI);
			w.addFreshEntity(quai);
			w.addFreshEntity(nguoi);
			((ItemEntity2Accessor) quai).dq2$gop(nguoi);
			((ItemEntity2Accessor) nguoi).dq2$gop(quai);
			b.kiem("do quai khong gop voi do cua nguoi", quai.isAlive() && nguoi.isAlive() && quai.getItem().getCount() == 5 && nguoi.getItem().getCount() == 2, quai.getItem() + " va " + nguoi.getItem());
			m[0].tra();
		});
		b.doi("trong san het do", 100, () -> rac(m[0].w(), m[0].tam(), ten).isEmpty());
		b.doi("ngoai san co do", 200, () -> !rac(ngoai, sinh, ten).isEmpty());
		b.lam(() -> {
			var ds = rac(ngoai, sinh, ten);
			b.kiem("dung mot vien kim cuong, khong co do cua quai", ds.size() == 1 && ds.getFirst().getItem().is(Items.DIAMOND) && ds.getFirst().getItem().getCount() == 1, ds);
			var gop = rac(ngoai, sinh, ten + " gop");
			b.kiem("mon cua nguoi con du, chong quai da don", gop.size() == 1 && gop.getFirst().getItem().getCount() == 2, gop);
		});
	}

	private static ItemStack mon(Item loai, String ten) {
		ItemStack s = new ItemStack(loai);
		s.set(DataComponents.CUSTOM_NAME, Component.literal(ten));
		return s;
	}

	private static List<ItemEntity> rac(ServerLevel l, Vec3 quanh, String ten) {
		return l.getEntitiesOfClass(ItemEntity.class, new AABB(quanh, quanh).inflate(48), i -> i.getItem().getHoverName().getString().equals(ten));
	}

	void traVe() {
		if (coVe) chunk.forEach(c -> w.getChunkSource().removeTicketWithRadius(VE, c, 2));
		coVe = false;
	}

	static @Nullable JsonObject muc(int so) {
		return lanh(SoTG.so(SO).get(Integer.toString(so)));
	}

	/** Mục trong sổ thiếu hoặc sai kiểu (tệp bị sửa tay, cụt) thì coi như ô chưa có gì, để dán lại chứ không ném lỗi mãi. */
	static @Nullable JsonObject lanh(@Nullable JsonElement e) {
		return e instanceof JsonObject m && m.get("ma") instanceof JsonPrimitive && m.get("ban") instanceof JsonPrimitive && m.get("tong") instanceof JsonPrimitive t && t.isNumber() ? m : null;
	}
}
