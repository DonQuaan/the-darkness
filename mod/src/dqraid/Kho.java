package dqraid;

import dqduan.DuAnApi;
import dqraid.mixin.GhiChunkMixin;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jspecify.annotations.Nullable;

/** Kho chiến lợi phẩm: bốn rương đôi cạnh thùng góp của Bảng Dự Án, không phá được. Đồ rơi từ quái raid, quà thắng raid, quà boss trong raid vào thẳng đây; đầy thì đi đường cũ. */
final class Kho {
	/** Đồ vừa rơi từ quái raid, đợi gom. */
	private static final List<ItemEntity> CHO = new ArrayList<>();
	private static int daCat;

	private Kho() {}

	static boolean co() {
		return DauTruong.cho != null && DauTruong.cho.ruong.size() == 8;
	}

	private static @Nullable ServerLevel w(MinecraftServer s) {
		return co() ? Raid.san(s, DauTruong.cho.chieuRuong) : null;
	}

	/** Ô rương, ô ngay dưới và ngay trên (nắp phải mở được, đáy không bị rút mất). */
	static boolean giu(Level w, BlockPos p) {
		DauTruong.Cho c = DauTruong.cho;
		if (c == null || c.ruong.size() != 8) return false;
		int[] a = c.ruong.getFirst();
		if (Math.abs(p.getX() - a[0]) > 4 || Math.abs(p.getZ() - a[2]) > 4 || Math.abs(p.getY() - a[1]) > 3) return false;
		for (int[] o : c.ruong) if (p.getX() == o[0] && p.getZ() == o[2] && Math.abs(p.getY() - o[1]) <= 1) return w.dimension().identifier().toString().equals(c.chieuRuong);
		return false;
	}

	// ---------- Đặt ----------
	/** Mỏ neo: thùng góp, không có thì chuông raid, không có nữa thì trước cổng nam của đấu trường. */
	private static BlockPos neo(MinecraftServer s, String[] chieu) {
		var t = DuAnApi.thungGop();
		if (t != null) {
			chieu[0] = t.chieu();
			return t.o();
		}
		Chuong.ViTri c = Raid.so.chuong;
		if (c != null) {
			chieu[0] = c.chieu();
			return c.o();
		}
		chieu[0] = DauTruong.cho.chieu;
		return DauTruong.cho.o(12, DauTruong.cho.bac[2] + 1, BanVe.R + 4);
	}

	/** Đặt bốn rương nếu chưa có, hay đặt lại rương bị mất. Trả lời báo lỗi, null nếu được. */
	static @Nullable String dat(MinecraftServer s) {
		DauTruong.Cho c = DauTruong.cho;
		if (c == null) return "Chưa có đấu trường.";
		if (!co()) {
			String[] chieu = new String[1];
			BlockPos o = neo(s, chieu);
			ServerLevel w = Raid.san(s, chieu[0]);
			if (w == null) return "Không thấy thế giới có thùng góp.";
			for (int cx = (o.getX() >> 4) - 1; cx <= (o.getX() >> 4) + 1; cx++) for (int cz = (o.getZ() >> 4) - 1; cz <= (o.getZ() >> 4) + 1; cz++) w.getChunk(cx, cz);
			Direction[] huong = new Direction[1];
			BlockPos goc = tim(w, o, huong);
			if (goc == null) return "Quanh thùng góp không còn chỗ trống cho bốn rương.";
			c.chieuRuong = chieu[0];
			c.huong = huong[0].getSerializedName();
			c.ruong = oRuong(goc, huong[0]);
			DauTruong.luu();
			DqRaid.LOG.info("[DauTruong] kho chien loi pham dat canh {}", o.toShortString());
		}
		ServerLevel w = w(s);
		if (w == null) return "Không thấy thế giới có rương.";
		doiTem(s);
		return dungRuong(w);
	}

	private static List<int[]> oRuong(BlockPos goc, Direction f) {
		Direction doc = f.getClockWise();
		List<int[]> ds = new ArrayList<>();
		for (int y = 0; y < 2; y++) for (int k = 0; k < 4; k++) {
			BlockPos o = goc.relative(doc, k).above(y);
			ds.add(new int[] {o.getX(), o.getY(), o.getZ()});
		}
		return ds;
	}

	private static @Nullable String dungRuong(ServerLevel w) {
		DauTruong.Cho c = DauTruong.cho;
		Direction f = Direction.byName(c.huong);
		if (f == null) return "Hướng rương trong sổ bị hỏng.";
		// rương đặt lại nhận mã của các lần đã trao: để mã 0 thì cả kho coi như chưa có gì, sập là trả quà lần hai
		long ma = 0;
		for (int[] o : c.ruong) ma = Math.max(ma, ma(w.getBlockEntity(new BlockPos(o[0], o[1], o[2]))));
		for (Lan l : Raid.so.choKho) ma = Math.max(ma, l.ma);
		DauTruong.duocDoi = true;
		try {
			for (int i = 0; i < 8; i++) {
				int[] o = c.ruong.get(i);
				BlockPos p = new BlockPos(o[0], o[1], o[2]);
				if (w.getBlockEntity(p) instanceof Container) continue;
				BlockState s = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, f).setValue(ChestBlock.TYPE, i % 2 == 0 ? ChestType.LEFT : ChestType.RIGHT);
				w.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				ItemStack ten = new ItemStack(Items.CHEST);
				ten.set(DataComponents.CUSTOM_NAME, Component.literal("Kho chiến lợi phẩm " + (i / 2 + 1)));
				var be = w.getBlockEntity(p);
				if (be == null) return "Không đặt được rương ở " + p.toShortString() + ".";
				be.applyComponentsFromItemStack(ten);
				if (ma > 0) dongMa(be, ma);
				be.setChanged();
			}
		} finally {
			DauTruong.duocDoi = false;
		}
		return null;
	}

	/** Dãy 4 x 1 cao 2, sàn cứng, trước mặt trống, gần mỏ neo nhất nhưng chừa lối quanh nó. */
	static @Nullable BlockPos tim(ServerLevel w, BlockPos neo, Direction[] huong) {
		BlockPos tot = null;
		double diem = Double.MAX_VALUE;
		List<BlockPos> tranh = new ArrayList<>(DuAnApi.diaDiem(w.dimension().identifier().toString()));
		tranh.add(neo);
		if (Raid.so.chuong != null && Raid.so.chuong.chieu().equals(w.dimension().identifier().toString())) tranh.add(Raid.so.chuong.o());
		for (Direction f : Direction.Plane.HORIZONTAL) {
			Direction doc = f.getClockWise();
			for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) for (int dy = -4; dy <= 4; dy++) {
				BlockPos g = neo.offset(dx, dy, dz);
				BlockPos giua = g.relative(doc, 1);
				double d = giua.distSqr(neo) + Math.abs(dy) * 6;
				// mặt rương quay về phía mỏ neo thì hơn
				d += Integer.signum(f.getStepX() * (neo.getX() - giua.getX()) + f.getStepZ() * (neo.getZ() - giua.getZ())) < 0 ? 30 : 0;
				if (d >= diem || !vua(w, g, f, doc, tranh)) continue;
				diem = d;
				tot = g;
				huong[0] = f;
			}
		}
		return tot;
	}

	private static boolean vua(ServerLevel w, BlockPos g, Direction f, Direction doc, List<BlockPos> tranh) {
		for (int k = 0; k < 4; k++) {
			BlockPos o = g.relative(doc, k);
			if (o.getX() >> 4 != g.getX() >> 4 || o.getZ() >> 4 != g.getZ() >> 4) return false; // cả kho trong một chunk: đồ và mã của mọi rương xuống đĩa cùng một lần
			for (BlockPos t : tranh) if (Math.abs(t.getX() - o.getX()) < 2 && Math.abs(t.getZ() - o.getZ()) < 2 && Math.abs(t.getY() - o.getY()) < 4) return false;
			if (DauTruong.khoa(w, o) || !w.getBlockState(o.below()).isFaceSturdy(w, o.below(), Direction.UP)) return false;
			if (w.getBlockState(o.below()).getBlock() instanceof net.minecraft.world.level.block.FallingBlock) return false; // cát bị khoá mà mất chân thì rơi mãi, mỗi lần thêm một khối
			for (int y = 0; y < 3; y++) if (!trong(w, o.above(y), y < 2)) return false;
			for (int r = 1; r <= 2; r++) for (int y = 0; y < 2; y++) if (!trong(w, o.relative(f, r).above(y), false)) return false;
			// không chắn cửa, lối đi hẹp: sau lưng hoặc là tường, hoặc còn thoáng cả hai ô
			if (w.getBlockEntity(o.relative(f.getOpposite())) != null) return false;
		}
		return w.getBlockEntity(g.relative(doc, -1)) == null && w.getBlockEntity(g.relative(doc, 4)) == null;
	}

	/** Trống: không khí hay cỏ, hoa mọc dại (dat: ô sẽ đặt rương, không được là đuốc hay thảm của ai). */
	private static boolean trong(ServerLevel w, BlockPos p, boolean dat) {
		BlockState s = w.getBlockState(p);
		if (!s.getFluidState().isEmpty()) return false;
		return s.isAir() || (dat ? s.canBeReplaced() : s.getCollisionShape(w, p).isEmpty());
	}

	// ---------- Cất ----------
	/** Cất vào kho, trả về phần không vừa. Đồ đưa vào bị trừ dần trong chính các chồng này. */
	static List<ItemStack> cat(MinecraftServer s, List<ItemStack> ds) {
		int truoc = dem(ds);
		List<ItemStack> con = cat(ruong(s), ds);
		daCat += truoc - dem(con);
		return con;
	}

	private static int dem(List<ItemStack> ds) {
		return ds.stream().mapToInt(ItemStack::getCount).sum();
	}

	private static List<Container> ruong(MinecraftServer s) {
		List<Container> ds = new ArrayList<>();
		ServerLevel w = w(s);
		if (w != null) for (int[] o : DauTruong.cho.ruong) if (w.getBlockEntity(new BlockPos(o[0], o[1], o[2])) instanceof Container r) ds.add(r);
		return ds;
	}

	private static List<ItemStack> cat(List<? extends Container> ruong, List<ItemStack> ds) {
		List<ItemStack> con = new ArrayList<>();
		for (ItemStack m : ds) {
			for (int luot = 0; luot < 2; luot++) for (Container r : ruong) if (!m.isEmpty()) bo(r, m, luot == 0);
			if (!m.isEmpty()) con.add(m);
		}
		return con;
	}

	/** Cất cả món quà của một người, hoặc không cất gì nếu kho không chứa hết: món nằm trọn một nơi thì sập lúc nào cũng biết còn nợ gì. false = không cất. */
	static boolean catTron(ServerPlayer p, List<ItemStack> ds, Thuong.No n) {
		MinecraftServer s = p.level().getServer();
		List<Container> that = ruong(s);
		if (that.size() != 8 || ds.isEmpty()) return false; // thiếu rương thì không biết chắc món nào đã xuống đĩa: vào túi như cũ
		List<SimpleContainer> thu = new ArrayList<>();
		for (Container r : that) {
			SimpleContainer t = new SimpleContainer(r.getContainerSize());
			for (int i = 0; i < r.getContainerSize(); i++) t.setItem(i, r.getItem(i).copy());
			thu.add(t);
		}
		if (!cat(thu, ds.stream().map(ItemStack::copy).toList()).isEmpty()) return false;
		doiTem(s); // mã cũ phải đối chiếu xong trước khi đóng mã mới
		dongNap(s, that);
		cat(s, ds);
		long ma = tem(that) + 1;
		for (Container r : that) if (r instanceof BlockEntity b) dongMa(b, ma);
		Raid.so.choKho.add(new Lan(p.getStringUUID(), n, ma));
		doiGhi = 0;
		thuGhi = 0;
		return true;
	}

	private static void dongMa(BlockEntity b, long ma) {
		CompoundTag t = new CompoundTag();
		t.putLong(TEM, ma);
		b.setComponents(DataComponentMap.builder().addAll(b.components()).set(DataComponents.CUSTOM_DATA, CustomData.of(t)).build());
		b.setChanged();
	}

	private static long ma(@Nullable Object r) {
		return r instanceof BlockEntity b ? b.components().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLongOr(TEM, 0) : 0;
	}

	/** Ai đang mở kho thì đóng lại: từ giờ tới khi rương xuống đĩa không được lấy ra. */
	private static void dongNap(MinecraftServer s, List<Container> ruong) {
		for (ServerPlayer x : Raid.online(s)) {
			if (x.containerMenu == x.inventoryMenu) continue;
			for (var o : x.containerMenu.slots) if (ruong.contains(o.container) || o.container instanceof CompoundContainer d && ruong.stream().anyMatch(d::contains)) {
				x.closeContainer();
				break;
			}
		}
	}

	/**
	 * Kho đang đợi xuống đĩa. Lúc này mà lấy đồ ra, túi được ghi trước rồi sập thì rương trên đĩa chưa có mã, món ấy bị trả thêm lần nữa: nên khoá nắp, thường chưa tới một giây.
	 */
	static boolean dangGhi() {
		return canDoi || !Raid.so.choKho.isEmpty();
	}

	/** Một lần trao quà vào kho. */
	record Lan(String ai, Thuong.No no, long ma) {}

	private static final String TEM = "dqraid_lan";
	/** Vừa đọc sổ có món chờ ghi: đợi đối chiếu với mã trong rương. */
	static boolean canDoi;

	/** Mã của lần trao gần nhất mà rương nào cũng đã có. */
	private static long tem(List<Container> ruong) {
		long it = Long.MAX_VALUE;
		for (Container r : ruong) it = Math.min(it, ma(r));
		return ruong.isEmpty() ? 0 : it;
	}

	/** Sau khi bật lại: món nào rương trên đĩa chưa có thì thành nợ, món đã có thì thôi. Không còn rương để nhìn thì coi như còn nợ. */
	static void doiTem(MinecraftServer s) {
		if (!canDoi) return;
		canDoi = false;
		long co = tem(ruong(s));
		for (Lan l : Raid.so.choKho) if (l.ma > co) Raid.so.noDo.merge(l.ai, l.no, Thuong::gop);
		DqRaid.LOG.info("[DauTruong] doi chieu kho: {} lan trao cho ghi, ruong da co toi lan {}", Raid.so.choKho.size(), co);
		Raid.so.choKho.clear();
		Raid.luu();
	}

	/** gop: chỉ dồn vào chồng cùng loại; không thì đặt vào ô trống. */
	private static void bo(Container r, ItemStack m, boolean gop) {
		boolean doi = false;
		for (int i = 0; i < r.getContainerSize() && !m.isEmpty(); i++) {
			ItemStack c = r.getItem(i);
			int cho = Math.min(r.getMaxStackSize(), m.getMaxStackSize());
			if (gop) {
				if (c.isEmpty() || !ItemStack.isSameItemSameComponents(c, m) || c.getCount() >= cho) continue;
				int n = Math.min(cho - c.getCount(), m.getCount());
				c.grow(n);
				m.shrink(n);
			} else {
				if (!c.isEmpty()) continue;
				r.setItem(i, m.split(cho));
			}
			doi = true;
		}
		if (doi) r.setChanged();
	}

	/** Món vừa rơi từ quái raid đang chết trong trận ở đấu trường. */
	static void nhan(ItemEntity e) {
		if (!DauTruong.coPhien() || !co()) return;
		e.setPickUpDelay(60);
		CHO.add(e);
	}

	/** Mỗi giây. Hết trận mà rương đầy thì món còn lại nằm trên sàn cho ai nhặt cũng được. */
	static void gom(MinecraftServer s, boolean het) {
		if (!CHO.isEmpty()) {
			for (ItemEntity e : List.copyOf(CHO)) {
				if (e.isRemoved()) continue;
				ItemStack m = e.getItem().copy();
				List<ItemStack> con = cat(s, List.of(m));
				if (con.isEmpty()) e.discard();
				else e.setItem(con.getFirst());
			}
			CHO.clear();
		}
		if (het && daCat > 0) {
			if (co()) Raid.noi(s, "📦 " + daCat + " món chiến lợi phẩm đã nằm trong Kho chiến lợi phẩm, cạnh thùng góp ở căn cứ.", ChatFormatting.GOLD);
			daCat = 0;
		}
	}

	static void quen() {
		CHO.clear();
		daCat = 0;
		ghi = null;
		doiGhi = 0;
	}

	/** Đợi chừng này tick rồi mới ghi lần nữa. */
	private static int doiGhi;
	/** Số lần đã ghi mà đọc lại chưa thấy mã, tính từ lần trao gần nhất. */
	static int thuGhi;
	/** Số tick kho phải đợi vì thế giới đang tắt lưu. */
	private static int tatLuu;
	/** Đang ghi: xong thì cho biết rương TRÊN ĐĨA đã có tới mã nào. */
	private static @Nullable CompletableFuture<Long> ghi;

	/** Mỗi tick: quà đã vào rương thì ghi ngay chunk có rương, đọc lại từ đĩa, thấy đúng mã mới thôi nợ. Không đoán theo thời gian. */
	static void daGhi(MinecraftServer s) {
		if (Raid.so.choKho.isEmpty() || canDoi) {
			ghi = null;
			return;
		}
		if (ghi != null) {
			if (!ghi.isDone()) return;
			long co = ghi.isCompletedExceptionally() ? -1 : ghi.join();
			ghi = null;
			if (Raid.so.choKho.removeIf(l -> l.ma <= co)) {
				Raid.luu();
				DqRaid.LOG.info("[DauTruong] kho da xuong dia toi lan {}, con {} lan cho", co, Raid.so.choKho.size());
			}
			if (!Raid.so.choKho.isEmpty() && ++thuGhi % 30 == 0) DqRaid.LOG.error("[DauTruong] ghi kho {} lan ma doc lai chua thay ma, kho van khoa. Xem dia co day khong", thuGhi);
			doiGhi = 20;
			return;
		}
		if (doiGhi > 0) {
			doiGhi--;
			return;
		}
		ServerLevel w = w(s);
		if (w == null) return;
		if (w.noSave) { // đang đóng gói bản lưu: không được đụng tệp vùng
			if (++tatLuu % 2400 == 0) DqRaid.LOG.warn("[DauTruong] the gioi dang tat luu da {} giay nen kho van khoa. Neu do /save-off thi go /save-on", tatLuu / 20);
			return;
		}
		tatLuu = 0;
		List<int[]> o = List.copyOf(DauTruong.cho.ruong);
		var m = w.getChunkSource().chunkMap;
		Set<ChunkPos> cs = new LinkedHashSet<>(); // sổ cũ hay sửa tay có thể để kho vắt hai chunk
		for (int[] r : o) cs.add(ChunkPos.containing(new BlockPos(r[0], r[1], r[2])));
		for (ChunkPos p : cs) {
			var c = w.getChunk(p.x(), p.z());
			if (thuGhi > 0) c.markUnsaved(); // game gỡ dấu bẩn trước khi ghi, ghi hỏng cũng không đánh dấu lại: phải tự đánh dấu mới ghi thật lần nữa
			if (c.isUnsaved()) ((GhiChunkMixin) m).dqraid$ghi(c);
		}
		ghi = m.synchronize(true).thenCompose(x -> {
			CompletableFuture<List<CompoundTag>> ds = CompletableFuture.completedFuture(List.of());
			for (ChunkPos p : cs) ds = ds.thenCombine(m.read(p), (truoc, t) -> {
				List<CompoundTag> sau = new ArrayList<>(truoc);
				t.ifPresent(sau::add);
				return sau;
			});
			return ds;
		}).thenApply(ds -> temDia(ds, o));
	}

	/** Mã nhỏ nhất của các rương trong dữ liệu các chunk đọc từ đĩa; thiếu rương nào thì -1. */
	static long temDia(List<CompoundTag> chunk, List<int[]> ruong) {
		long it = Long.MAX_VALUE;
		int co = 0;
		for (CompoundTag k : chunk) for (var t : k.getListOrEmpty("block_entities")) if (t instanceof CompoundTag b)
			for (int[] o : ruong) if (b.getIntOr("x", 0) == o[0] && b.getIntOr("y", 0) == o[1] && b.getIntOr("z", 0) == o[2]) {
				co++;
				it = Math.min(it, b.getCompoundOrEmpty("components").getCompoundOrEmpty("minecraft:custom_data").getLongOr(TEM, 0));
			}
		return co == ruong.size() ? it : -1;
	}

	/** Trong trận thì giữ chunk có rương luôn nạp. */
	static void giuNap(MinecraftServer s) {
		ServerLevel w = w(s);
		if (w == null) return;
		int[] o = DauTruong.cho.ruong.getFirst();
		w.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(new BlockPos(o[0], o[1], o[2])), 1);
	}

	static boolean rong(MinecraftServer s) {
		ServerLevel w = w(s);
		if (w == null) return true;
		for (int[] o : DauTruong.cho.ruong) if (w.getBlockEntity(new BlockPos(o[0], o[1], o[2])) instanceof Container r && !r.isEmpty()) return false;
		return true;
	}

	/** Gỡ rương rỗng khi gỡ đấu trường. */
	static void go(MinecraftServer s) {
		ServerLevel w = w(s);
		if (w == null) return;
		DauTruong.duocDoi = true;
		try {
			for (int[] o : DauTruong.cho.ruong) w.setBlock(new BlockPos(o[0], o[1], o[2]), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		} finally {
			DauTruong.duocDoi = false;
		}
		DauTruong.cho.ruong = new ArrayList<>();
	}
}
