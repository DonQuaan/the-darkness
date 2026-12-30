package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dq2coche.CcKhoiPhucNhaSauTonHai.KhoiNha;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.Qua2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import dqchung.ManHinh;
import dqchung.SuKien;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.BuriedTreasurePieces;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Bài tự kiểm "co-che-1" (chỉ có trên máy thử): dòng 1 tới 14 của bảng 6A. Hai người giả làm việc trên một sàn đèn biển dựng tạm ở trên cao.
 * Mỗi dòng tự đứng: một dòng hỏng thì bỏ phần còn lại của dòng ấy, dọn, rồi sang dòng sau. Dòng 12 đặt cọc ở đầu bài, xem cọc tan ở cuối bài.
 */
public final class Thu2A implements Goi2 {
	/** Lượt đang chạy, chỉ để nhận số đo tick; nhả khi bài xong. */
	private static LuotThu2A dang;
	/** Lúc tick đang chạy bắt đầu, nano giây. */
	private static long dauTick;

	@Override
	public void dangKy() {
		BaiThu2.dang("co-che-1", b -> {
			LuotThu2A luot = new LuotThu2A(b);
			dang = luot;
			b.don(() -> dang = null);
			luot.soan();
		});
		if (!BaiThu2.MAY_THU) return;
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> dang = null);
		// Sổ tickTimes của game chốt trước END_SERVER_TICK nên không thấy việc của Nhip2: đo từ đầu tick tới sau mọi việc cuối tick, chỉ ghi khi bài đang chạy
		Identifier cuoi = Identifier.fromNamespaceAndPath("thapdem", "thu_cc1_cuoi_tick");
		ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, cuoi);
		ServerTickEvents.END_SERVER_TICK.register(cuoi, s -> {
			if (dang != null) dang.ghiTick(System.nanoTime() - dauTick);
		});
	}

	// ---------- phần tính, thử được ngoài game ----------
	/** Phần vừa thêm vào một đồng hồ cộng dồn; đồng hồ bị đặt lại về 0 giữa chừng thì số đang có là phần vừa thêm. */
	static long them(long truoc, long nay) { return nay >= truoc ? nay - truoc : nay; }

	/** Nút chưa bấm đứng đầu theo tên, bỏ nút quay về của khung; null khi đã bấm hết. */
	static String nutKe(Set<String> dangCo, Set<String> daBam) {
		return new TreeSet<>(dangCo).stream().filter(n -> !n.equals("so2.ve") && !daBam.contains(n)).findFirst().orElse(null);
	}

	/** Phần có trong sau mà không có trong truoc. */
	static Set<String> thua(Set<String> truoc, Set<String> sau) {
		Set<String> ra = new TreeSet<>(sau);
		ra.removeAll(truoc);
		return ra;
	}

	/** Thay ruột một sổ, giữ nguyên đối tượng để ai đang cầm tham chiếu vẫn thấy sổ mới. */
	static void thayRuot(JsonObject so, JsonObject moi) {
		for (String k : List.copyOf(so.keySet())) so.remove(k);
		moi.entrySet().forEach(e -> so.add(e.getKey(), e.getValue()));
	}

	/** Tổng số "so" của mã món trong soNo mục cuối của sổ nợ quà (mục trả rồi đứng trước, còn nằm lại tới khi tệp người chơi được ghi). */
	static int tongNo(JsonArray no, int soNo, String ma) {
		int tong = 0;
		for (int i = Math.max(0, no.size() - soNo); i < no.size(); i++) {
			JsonObject o = no.get(i).getAsJsonObject();
			if (Json2.chu(o, "ma", "").equals(ma)) tong += Json2.nguyen(o, "so", 0);
		}
		return tong;
	}
}

/** Một lượt chạy: mọi trạng thái nằm ở đây, không có gì tĩnh để phải dọn khi đóng server. */
final class LuotThu2A {
	private static final String TEN_A = "ThuCc1A", TEN_B = "ThuCc1B", BOSS = "bai_trieu_quan_luong";
	/** Đặt khối thẳng: không báo khối bên cạnh, không trào đồ trong rương ra khi thay. */
	private static final int CO = 2 | 16 | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
	private static final int NUA = 20;

	private final BaiThu2.Bai b;
	private final MinecraftServer s;
	private final ServerLevel w;
	private final BlockPos san;
	private final Map<BlockPos, BlockState> cu = new LinkedHashMap<>();
	private final Map<String, JsonObject> soCu = new HashMap<>();
	private final List<Dong> dong = new ArrayList<>();
	private Map<String, Boolean> congTacCu;
	private boolean doiKho, daDung;
	private long dau;
	/** Mã người giả, ghi lúc mở bài: cuối bài có thể không còn ai để hỏi. */
	private final Map<String, UUID> maNguoi = new HashMap<>();
	/** Quái do chính bài thả: cơ chế được phép đánh dấu chúng. */
	private final Set<UUID> quaiBai = new HashSet<>();
	/** Thời gian trọn tick của 100 tick gần nhất, cùng cửa sổ với số trung bình của game. */
	private final long[] tickNs = new long[100];
	private int soTick;

	void ghiTick(long ns) {
		tickNs[soTick++ % tickNs.length] = ns;
	}

	/** Mili giây trung bình mỗi tick của cả server trong 100 tick gần nhất, gồm cả việc chạy ở END_SERVER_TICK. */
	private double msServer() {
		long tong = 0;
		for (long x : tickNs) tong += x;
		return tong / 1e6 / Math.clamp(soTick, 1, tickNs.length);
	}

	LuotThu2A(BaiThu2.Bai b) {
		this.b = b;
		s = b.s;
		w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		san = new BlockPos(sinh.getX() + 48, 230, sinh.getZ() + 48);
	}

	// ---------- Khung ----------
	private static void ghi(String chu, Object... so) { Khoi2.LOG.info("[Thu] co-che-1: " + chu, so); }

	private static void boQua(String dong, String vi) { Khoi2.LOG.info("[Thu] BO QUA {}: {}", dong, vi); }

	/** Một dòng của bảng 6A. Bước ném lỗi hay quá hạn thì các bước sau của dòng im, phần dọn vẫn chạy, dòng kế không bị kéo theo. */
	private final class Dong {
		final String ten;
		final String[] cc;
		final List<BaiThu2.Viec> don = new ArrayList<>();
		boolean hong;

		Dong(String ten, String... cc) {
			this.ten = ten;
			this.cc = cc;
			dong.add(this);
			coMat(this);
			lam(() -> {
				ghi("bat dau dong {}", ten);
				bat(true, cc);
				datLai(a());
				datLai(b2());
				dua(a(), 0, 0);
				dua(b2(), 3, 0);
			});
		}

		void kiem(String y, boolean dung, Object thay) { b.kiem(ten + " " + y, dung, thay); }

		private void loi(Throwable e) {
			hong = true;
			kiem("nem loi, bo phan con lai cua dong", false, e);
			Khoi2.LOG.error("[Thu] co-che-1: loi o dong {}", ten, e);
		}

		void lam(BaiThu2.Viec v) {
			b.lam(() -> {
				if (hong) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					loi(e);
				}
			});
		}

		void doi(String y, int han, BooleanSupplier dung) {
			int[] n = {0};
			b.doi(ten + " " + y, han + 100, () -> {
				if (hong) return true;
				try {
					if (dung.getAsBoolean()) return true;
				} catch (RuntimeException | LinkageError e) {
					loi(e);
					return true;
				}
				if (++n[0] % 400 == 0) ghi("dong {} dang doi: {}, {} tick", ten, y, n[0]);
				if (n[0] < han) return false;
				kiem("qua han " + han + " tick: " + y, false, "");
				hong = true;
				return true;
			});
		}

		void nghi(int tick) {
			int[] n = {0};
			doi("nghi " + tick, tick + 5, () -> ++n[0] >= tick);
		}

		/** Bước cuối: cơ chế của dòng không được đếm lỗi nào, rồi dọn. */
		void het() {
			lam(() -> {
				Map<String, Integer> loi = new TreeMap<>();
				for (String ma : cc) if (soLoi(cc(ma)) > 0) loi.put(ma, soLoi(cc(ma)));
				if (cc.length > 0) kiem("co che khong dem loi nao", loi.isEmpty(), loi);
			});
			b.lam(this::donDong);
		}

		void donDong() {
			for (BaiThu2.Viec v : don) thuDon(v);
			don.clear();
			thuDon(() -> {
				bat(false, cc);
				for (String ma : cc) xoaSo(ma);
				vaSan(true);
			});
		}
	}

	/** Một việc dọn hỏng thì tính là hỏng của bài, các việc dọn sau vẫn chạy. */
	private void thuDon(BaiThu2.Viec v) {
		try {
			v.chay();
		} catch (Exception | LinkageError e) {
			b.kiem("mot viec don bi loi", false, e);
			Khoi2.LOG.error("[Thu] co-che-1: don loi", e);
		}
	}

	private ServerPlayer a() { return b.nguoi(TEN_A); }

	private ServerPlayer b2() { return b.nguoi(TEN_B); }

	private void coMat(Dong d) {
		d.lam(() -> { for (String t : List.of(TEN_A, TEN_B)) if (b.nguoi(t) == null) b.lenh("player " + t + " spawn"); });
		d.doi("du hai nguoi gia", 200, () -> a() != null && b2() != null);
	}

	private void roi(Dong d, String ten) {
		d.lam(() -> b.lenh("player " + ten + " kill"));
		d.doi(ten + " thoat", 200, () -> b.nguoi(ten) == null);
	}

	/** Vào lại: túi và hồ sơ giữ nguyên, chỉ đưa về sàn. */
	private void vao(Dong d, String ten) {
		d.lam(() -> b.lenh("player " + ten + " spawn"));
		d.doi(ten + " vao lai", 200, () -> b.nguoi(ten) != null);
		d.nghi(5);
		d.lam(() -> {
			b.nguoi(ten).setGameMode(GameType.SURVIVAL);
			che(b.nguoi(ten));
			dua(b.nguoi(ten), 0, 0);
		});
	}

	private static KhungCoChe cc(String ma) {
		return KhungCoChe.tatCa().stream().filter(k -> k.ma.equals(ma)).findFirst().orElseThrow(() -> new IllegalStateException("chua mo co che " + ma));
	}

	private static void bat(boolean mo, String... ma) {
		for (String m : ma) CongTac.dat("cc." + m, mo);
	}

	private static void xoaSo(String ma) {
		JsonObject o = SoTG.so("cc_" + ma);
		for (String k : List.copyOf(o.keySet())) o.remove(k);
		SoTG.ghi("cc_" + ma);
	}

	private static Field truong(Class<?> lop, String ten) throws ReflectiveOperationException {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static int soLoi(KhungCoChe k) throws ReflectiveOperationException { return truong(KhungCoChe.class, "loi").getInt(k); }

	// ---------- Người, túi, màn hình ----------
	private static void che(ServerPlayer p) { p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1_000_000, 4, false, false)); }

	/** Người giả như mới: túi trống, hồ sơ trống (nên trần mỗi giờ cũng về đầu), không hiệu ứng, không trong giao chiến. */
	private void datLai(ServerPlayer p) throws ReflectiveOperationException {
		p.closeContainer();
		p.getInventory().clearContent();
		p.setGameMode(GameType.SURVIVAL);
		p.setShiftKeyDown(false);
		p.removeAllEffects();
		che(p);
		p.setHealth(p.getMaxHealth());
		p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
		((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
		((Map<?, ?>) truong(Nhip2.class, "DANH_LUC").get(null)).remove(p.getUUID());
		p.setRespawnPosition(null, false);
		TreoMay.ep(p.getUUID(), false);
	}

	private BlockPos o(int x, int y, int z) { return san.offset(x, y, z); }

	private void dua(ServerPlayer p, int x, int z) { dua(p, x, 1, z); }

	private void dua(ServerPlayer p, int x, int y, int z) {
		p.setDeltaMovement(Vec3.ZERO);
		p.teleportTo(w, san.getX() + x + 0.5, san.getY() + y, san.getZ() + z + 0.5, Set.of(), p.getYRot(), p.getXRot(), false);
	}

	private static void nhin(ServerPlayer p, Vec3 cho) { p.lookAt(EntityAnchorArgument.Anchor.EYES, cho); }

	/** Cầm món ở một ô trống của thanh nhanh, không đè lên thứ đang nằm trong túi. */
	private void cam(ServerPlayer p, ItemStack mon) {
		var tui = p.getInventory();
		int o = java.util.stream.IntStream.range(0, 9).filter(i -> tui.getItem(i).isEmpty()).findFirst().orElseThrow(() -> new IllegalStateException("thanh nhanh het o trong"));
		tui.setSelectedSlot(o);
		tui.setItem(o, mon);
	}

	private InteractionResult bamKhoi(ServerPlayer p, BlockPos cho, Direction mat) {
		return p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(cho), mat, cho, false));
	}

	@SuppressWarnings("unchecked")
	private static Set<String> nut(ServerPlayer p, String ma) throws ReflectiveOperationException {
		var m = (Map<UUID, Map<String, Set<String>>>) truong(ManHinh.class, "DA_GUI").get(null);
		return m.getOrDefault(p.getUUID(), Map.of()).getOrDefault("so2.cc." + ma, Set.of());
	}

	/** Vẽ trang rồi bấm một nút, đúng đường của gói nút từ máy người chơi (trừ nhịp 5 gói mỗi giây). */
	private static void bam(ServerPlayer p, String ma, String nut) throws ReflectiveOperationException {
		cc(ma).moTrang(p);
		if (!bamThang(p, ma, nut)) throw new IllegalStateException("trang " + ma + " khong co nut " + nut + ", dang co " + nut(p, ma));
	}

	private static boolean bamThang(ServerPlayer p, String ma, String nut) throws ReflectiveOperationException {
		Method m = ManHinh.class.getDeclaredMethod("bam", ServerPlayer.class, String.class, String.class);
		m.setAccessible(true);
		return (boolean) m.invoke(null, p, "so2.cc." + ma, nut);
	}

	private static ItemStack mon(String ten, int so) { return new ItemStack(CcGiaThuMuaTheoCung.mon("minecraft:" + ten), so); }

	private static void dayTui(ServerPlayer p, int chua) {
		var tui = p.getInventory();
		int trong = 0;
		for (int i = 35; i >= 0; i--) if (tui.getItem(i).isEmpty() && ++trong > chua) tui.setItem(i, new ItemStack(Items.DIRT));
	}

	private static void boDat(ServerPlayer p, int so) {
		for (int i = 0; i < 36 && so > 0; i++) if (p.getInventory().getItem(i).is(Items.DIRT)) {
			p.getInventory().setItem(i, ItemStack.EMPTY);
			so--;
		}
	}

	/** Món dạng json: qua sổ rồi về thì số nguyên trong nhãn riêng đổi cỡ (int thành byte), ItemStack.matches coi là khác dù không mất gì. */
	private JsonElement dang(ItemStack mon) { return ItemStack.CODEC.encodeStart(w.registryAccess().createSerializationContext(JsonOps.INSTANCE), mon).getOrThrow(); }

	private boolean coDung(ServerPlayer p, ItemStack goc) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty() && dang(p.getInventory().getItem(i)).equals(dang(goc))) return true;
		return false;
	}

	private ItemStack doc(JsonElement x) { return ItemStack.CODEC.parse(w.registryAccess().createSerializationContext(JsonOps.INSTANCE), x).result().orElse(ItemStack.EMPTY); }

	private void gom(Map<JsonElement, Integer> m, ItemStack mon) {
		if (!mon.isEmpty()) m.merge(dang(mon.copyWithCount(1)), mon.getCount(), Integer::sum);
	}

	private void gom(Map<JsonElement, Integer> m, Container c) {
		for (int i = 0; i < c.getContainerSize(); i++) gom(m, c.getItem(i));
	}

	private static int no(ServerPlayer p, String ma) {
		return SoTG.so("qua").get(p.getStringUUID()) instanceof JsonArray no ? Thu2A.tongNo(no, Qua2.soNo(p.getUUID()), ma) : 0;
	}

	private static int ngoc(ServerPlayer p) { return CcGiaThuMuaTheoCung.dem(p, Items.EMERALD); }

	/** Sổ trên đĩa đúng bằng sổ đang có trong bộ nhớ (ghi trên luồng đĩa nên phải đợi). */
	private boolean soXuongDia(String ma) {
		Path f = tepSo("cc_" + ma);
		try {
			return Files.exists(f) && Files.readString(f).equals(SoTG.so("cc_" + ma).toString());
		} catch (java.io.IOException e) {
			return false; // luồng đĩa đang thay tệp: nhịp sau đọc lại
		}
	}

	private Path tepSo(String ten) { return s.getWorldPath(LevelResource.ROOT).resolve("quantri/dq2/" + ten + ".json"); }

	private JsonObject soTrenDia(String ten) throws java.io.IOException { return JsonParser.parseString(Files.readString(tepSo(ten))).getAsJsonObject(); }

	/** Sổ của cơ chế thành đúng thứ mà lần mở server sau sẽ đọc được từ tệp (số trong sổ khi ấy là chữ chưa định kiểu, khác lúc đang chơi). Gọi sau khi soXuongDia đúng. */
	private void docLaiSo(String ma) throws java.io.IOException { Thu2A.thayRuot(SoTG.so("cc_" + ma), soTrenDia("cc_" + ma)); }

	/** Ghi sổ xuống đĩa ngay, đợi xong rồi chơi tiếp trên bản đọc lại từ tệp. Đọc lại trong đúng tick thấy hai bên khớp nhau, để không đè mất thứ cơ chế vừa ghi thêm. */
	private void quaDia(Dong d, String ma) {
		d.lam(() -> {
			Method m = SoTG.class.getDeclaredMethod("xaNgay", String.class);
			m.setAccessible(true);
			SoTG.ghi("cc_" + ma);
			m.invoke(null, "cc_" + ma);
		});
		d.doi("so " + ma + " xuong dia roi doc lai", 200, () -> {
			if (!soXuongDia(ma)) return false;
			try {
				docLaiSo(ma);
				return true;
			} catch (java.io.IOException e) {
				return false; // luồng đĩa đang thay tệp
			}
		});
	}

	private String khoaTam(BlockPos x) { return w.dimension().identifier() + "|" + x.getX() + "|" + x.getY() + "|" + x.getZ(); }

	/**
	 * Việc của lần mở server sau khi sập, chỉ cho các ô này: trí nhớ về chúng mất, còn dòng trong tệp trên đĩa, rồi chạy đúng hàm trả ô của KhoiTam.
	 * Dòng của ô khác (cọc của dòng 12 đang đếm giờ) để riêng ra, xong thì đặt lại.
	 */
	private void moLaiSauSap(List<BlockPos> cho) throws Exception {
		JsonObject dia = soTrenDia("khoitam"), khac = SoTG.so("khoitam").deepCopy(), chi = new JsonObject();
		Map<?, ?> dang = (Map<?, ?>) truong(KhoiTam.class, "DANG").get(null);
		for (BlockPos x : cho) {
			String k = khoaTam(x);
			if (dia.has(k)) chi.add(k, dia.get(k));
			khac.remove(k);
			dang.remove(k);
		}
		Thu2A.thayRuot(SoTG.so("khoitam"), chi);
		try {
			Method m = KhoiTam.class.getDeclaredMethod("traSoCu", MinecraftServer.class);
			m.setAccessible(true);
			m.invoke(null, s);
		} finally {
			khac.entrySet().forEach(e -> SoTG.so("khoitam").add(e.getKey(), e.getValue()));
			SoTG.ghi("khoitam");
		}
	}

	// ---------- Sàn ----------
	private void dat(BlockPos cho, BlockState khoi) {
		cu.putIfAbsent(cho.immutable(), w.getBlockState(cho));
		if (w.getBlockState(cho) != khoi) w.setBlock(cho, khoi, CO);
	}

	private void dat(BlockPos cho, Block khoi) { dat(cho, khoi.defaultBlockState()); }

	private BlockState nen(BlockPos cho) {
		int x = Math.abs(cho.getX() - san.getX()), y = cho.getY() - san.getY(), z = Math.abs(cho.getZ() - san.getZ());
		if (y == 0 && x <= NUA && z <= NUA) return Blocks.SEA_LANTERN.defaultBlockState();
		return y >= 1 && y <= 4 && Math.max(x, z) == NUA ? Blocks.BARRIER.defaultBlockState() : Blocks.AIR.defaultBlockState();
	}

	/** Vá sàn và tường; het thì gỡ cả khối bày thêm (của bài hay của cơ chế) và mọi thực thể trên sàn, chừa người và khối tạm (cọc của dòng 12). */
	private void vaSan(boolean het) {
		if (!daDung) return;
		for (int y = 0; y <= 9; y++) for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) {
			BlockPos cho = o(x, y, z);
			BlockState k = nen(cho);
			if (w.getBlockState(cho) != k && (het || !k.isAir()) && !KhoiTam.la(w, cho)) {
				cu.putIfAbsent(cho, k); // chưa ghi trong cu nghĩa là lúc dựng sàn ô này vốn đã đúng như k
				w.setBlock(cho, k, CO);
			}
		}
		for (Entity e : trenSan(Entity.class)) if (e instanceof ItemEntity || het && !(e instanceof Player)) e.discard();
	}

	/** Bốn hộp nửa cạnh dưới 16 khối phủ kín sàn; thực thể nằm vắt ranh giới chỉ tính một lần. */
	private <T extends Entity> List<T> trenSan(Class<T> loai) {
		Set<T> ra = new java.util.LinkedHashSet<>();
		for (int x : new int[] {-10, 10}) for (int z : new int[] {-10, 10}) ra.addAll(w.getEntitiesOfClass(loai, new AABB(o(x, 6, z)).inflate(11, 10, 11)));
		return List.copyOf(ra);
	}

	private void no(int x, int y, int z, float suc) {
		w.explode(null, san.getX() + x + 0.5, san.getY() + y + 0.5, san.getZ() + z + 0.5, suc, Level.ExplosionInteraction.BLOCK);
	}

	private Mob quai(net.minecraft.world.entity.EntityType<? extends Mob> loai, int x, int z, boolean dungYen) {
		Mob m = loai.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(san.getX() + x + 0.5, san.getY() + 1, san.getZ() + z + 0.5, 0, 0);
		m.setNoAi(dungYen);
		quaiBai.add(m.getUUID());
		w.addFreshEntity(m);
		return m;
	}

	/** Một nhát thật tính cho p (đòn đi qua ATTACK_DAMAGE gốc của người đánh). */
	private void danh(ServerPlayer p, Entity e) {
		p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2000);
		b.lenh("damage " + e.getUUID() + " 100000 minecraft:player_attack by " + p.getScoreboardName());
		p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
	}

	// ---------- Mở và dọn cả bài ----------
	@SuppressWarnings("unchecked")
	void soan() {
		b.don(this::donHet); // trước goiNguoi: dọn hồ sơ và túi khi người giả còn đó
		b.goiNguoi(TEN_A);
		b.goiNguoi(TEN_B);
		b.lam(() -> {
			dau = System.nanoTime();
			for (String t : List.of(TEN_A, TEN_B)) maNguoi.put(t, b.nguoi(t).getUUID());
			for (KhungCoChe k : KhungCoChe.tatCa()) soCu.put("cc_" + k.ma, SoTG.so("cc_" + k.ma).deepCopy());
			congTacCu = Map.copyOf((Map<String, Boolean>) truong(CongTac.class, "so").get(null)); // từ đây donHet mới có gì để trả
			for (KhungCoChe k : KhungCoChe.tatCa()) CongTac.dat("cc." + k.ma, false);
			CongTac.dat("nd", false);
			CongTac.dat("cc", true);
		});
		b.lam(() -> { for (KhungCoChe k : KhungCoChe.tatCa()) xoaSo(k.ma); }); // nhịp sau khi tắt, để cơ chế không đọc sổ vừa trống
		b.lam(() -> {
			if (w.getDifficulty() == Difficulty.PEACEFUL) {
				doiKho = true;
				b.lenh("difficulty normal");
			}
			for (int y = 0; y <= 9; y++) for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) if (w.getBlockState(o(x, y, z)) != nen(o(x, y, z))) dat(o(x, y, z), nen(o(x, y, z)));
			daDung = true;
			dua(a(), 0, 0);
			dua(b2(), 3, 0);
			ghi("san o {}, {} co che dang mo", san.toShortString(), KhungCoChe.tatCa().size());
		});
		b.doi("san duoc nap", 400, () -> w.isPositionEntityTicking(o(-NUA, 1, -NUA)) && w.isPositionEntityTicking(o(NUA, 1, NUA)));
		dong12();
		dong2();
		dong3();
		dong4();
		dong5();
		dong6();
		dong7();
		dong9();
		dong10();
		dong8();
		dong11();
		dong13();
		dong14();
		dong1();
		dong12Cuoi();
		b.lam(() -> {
			long giay = (System.nanoTime() - dau) / 1_000_000_000L;
			b.kiem("ca bai chay duoi 10 phut", giay < 600, giay + " giay");
		});
	}

	/** Chạy cả khi bài đứt giữa chừng. Bài đứt trước khi đổi gì (không gọi được người giả) thì không động vào sổ hay công tắc. */
	private void donHet() {
		if (congTacCu == null) return;
		dong.forEach(Dong::donDong);
		thuDon(() -> b.lenh("tick rate 20"));
		for (String t : List.of(TEN_A, TEN_B)) thuDon(() -> {
			UUID id = maNguoi.get(t);
			TreoMay.ep(id, null);
			SoTG.so("qua").remove(id.toString());
			SoTG.so("boss_goi").remove(id.toString());
			SoTG.ghi("qua");
			SoTG.ghi("boss_goi");
			KhoiTam.go(id);
			Nhip2.sau(20, () -> donNguoi(t, id));
			if (b.nguoi(t) != null) datLai(b.nguoi(t));
			else ghi("{} khong con trong server luc don, tui va ho so trong tep nguoi choi cua no chua xoa duoc", t);
		});
		thuDon(() -> vaSan(true));
		thuDon(() -> cu.forEach((x, k) -> w.setBlock(x, k, CO)));
		cu.clear();
		soCu.forEach((ma, o) -> thuDon(() -> {
			Thu2A.thayRuot(SoTG.so(ma), o);
			SoTG.ghi(ma);
		}));
		if (doiKho) thuDon(() -> b.lenh("difficulty peaceful"));
		thuDon(() -> {
			truong(CongTac.class, "so").set(null, congTacCu); // cả khoá chưa ai đặt cũng về chỗ chưa đặt
			CongTac.dat("cc", congTacCu.getOrDefault("cc", false)); // đặt một khoá để cả bảng được ghi xuống đĩa
		});
	}

	/** Người giả đã thoát hẳn: bỏ dòng tóm tắt và bản sao hồ sơ ghi ra ở mỗi lần họ thoát. */
	private void donNguoi(String ten, UUID id) {
		if (b.nguoi(ten) != null) s.getPlayerList().remove(b.nguoi(ten)); // sau hồi sinh có thể không còn là người giả của Carpet
		try {
			((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id);
			for (String t : List.of("ban-sao/", "ban-sao/giu/")) Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/" + t + id + ".json")); // CHO-PHEP: tệp của người giả, chỉ trên máy thử
		} catch (ReflectiveOperationException | java.io.IOException e) {
			Khoi2.LOG.error("[Thu] co-che-1: khong xoa duoc ho so cua {}", ten, e);
		}
	}

	// ---------- Dòng 1 ----------
	private long msTruoc;

	/** Mili giây phần nhịp của dq2 trong tick này. Việc trong móc sự kiện (đánh, phá khối...) không nằm trong đồng hồ ấy. */
	private double ms() throws ReflectiveOperationException {
		Object d = ((Map<?, ?>) truong(DemMs.class, "HE").get(null)).get("dq2");
		long nay = d == null ? 0 : truong(DemMs.Do.class, "cong").getLong(d), them = Thu2A.them(msTruoc, nay);
		msTruoc = nay;
		return them / 1e6;
	}

	private static Set<String> thuocTinh(ServerPlayer p) {
		Set<String> ra = new TreeSet<>();
		BuiltInRegistries.ATTRIBUTE.listElements().forEach(h -> {
			var i = p.getAttribute(h);
			if (i != null) i.getModifiers().forEach(m -> ra.add(h.getRegisteredName() + " " + m.id()));
		});
		return ra;
	}

	private void capDo(ServerPlayer p) {
		p.getInventory().clearContent();
		for (String m : List.of("iron_sword", "emerald", "iron_ingot", "gold_ingot", "copper_ingot", "coal", "bread", "cobblestone", "diamond", "wheat", "torch", "bone", "white_banner"))
			p.getInventory().add(mon(m, new ItemStack(CcGiaThuMuaTheoCung.mon("minecraft:" + m)).getMaxStackSize()));
		for (String v : SoHoi.VAT) if (NguyenLieu.co(p, v) < 200) NguyenLieu.cong(p, v, 500);
	}

	private void vedo(ServerPlayer p) { // nút dịch chuyển, mở rương hay hất ngã: đưa về sàn
		if (p.containerMenu != p.inventoryMenu) p.closeContainer();
		if (p.level() != w || Math.abs(p.getBlockX() - san.getX()) > NUA || Math.abs(p.getBlockZ() - san.getZ()) > NUA || p.getY() < san.getY() || p.getY() > san.getY() + 12) dua(p, 0, 0);
	}

	private void dong1() {
		Dong d = new Dong("6A-1");
		List<KhungCoChe> ds = KhungCoChe.tatCa();
		Map<String, Object> hong = new TreeMap<>();
		Map<String, Double> nang = new HashMap<>();
		Set<String> trang = new TreeSet<>(), daBam = new HashSet<>(), quaNut = new TreeSet<>(), conNut = new TreeSet<>();
		List<Set<String>> thuocTinhCu = new ArrayList<>();
		int[] i = {0, 0, 0, 0}; // cơ chế thứ mấy, tick trong lượt, tổng số nút đã bấm, tick chờ người giả vào lại
		double[] cong = new double[1];
		d.don.add(() -> {
			b.lenh("tick rate 20");
			for (KhungCoChe k : ds) if (Bat.co("cc." + k.ma)) CongTac.dat("cc." + k.ma, false);
			for (KhungCoChe k : ds) xoaSo(k.ma);
		});
		d.lam(() -> {
			thuocTinhCu.add(thuocTinh(a()));
			b.lenh("tick rate 40"); // chỉ rút giờ chờ: mỗi cơ chế vẫn đủ 60 tick
			ms();
			ghi("bat tung co che mot minh, {} co che, moi co che 60 tick", ds.size());
		});
		d.doi("bat tung co che mot minh", ds.size() * 62 + 1200, () -> {
			ServerPlayer p = a();
			if (p == null) {
				if (i[3]++ % 40 == 0) b.lenh("player " + TEN_A + " spawn"); // không tính vào 60 tick của cơ chế
				return false;
			}
			KhungCoChe k = ds.get(i[0]);
			try {
				if (i[1] == 0) {
					if (i[0] % 5 == 0) ghi("toi co che thu {}: {}", i[0] + 1, k.ma);
					p.setGameMode(GameType.SURVIVAL); // người giả vừa vào lại thì đang ở chế độ sáng tạo
					che(p);
					capDo(p);
					dua(p, 0, 0);
					daBam.clear();
					cong[0] = 0;
					CongTac.dat("cc." + k.ma, true);
				} else if (i[1] < 58) {
					k.moTrang(p);
					if (!nut(p, k.ma).isEmpty()) trang.add(k.ma);
					if (nut(p, k.ma).size() > 32) quaNut.add(k.ma + "=" + nut(p, k.ma).size());
					String n = Thu2A.nutKe(nut(p, k.ma), daBam);
					if (n != null) {
						daBam.add(n);
						i[2]++;
						bamThang(p, k.ma, n);
						vedo(p);
					}
					if (i[1] == 57 && Thu2A.nutKe(nut(p, k.ma), daBam) != null) conNut.add(k.ma);
				}
				cong[0] += ms();
				if (++i[1] < 60) return false;
				if (!k.bat() || soLoi(k) > 0) hong.put(k.ma, soLoi(k));
				nang.put(k.ma, cong[0] / 60);
			} catch (ReflectiveOperationException | RuntimeException e) {
				hong.put(k.ma, e.getCause() != null ? e.getCause() : e);
				Khoi2.LOG.error("[Thu] co-che-1: loi khi thu {}", k.ma, e);
			}
			CongTac.dat("cc." + k.ma, false);
			i[1] = 0;
			return ++i[0] >= ds.size();
		});
		d.lam(() -> {
			b.lenh("tick rate 20");
			d.kiem("bat rieng tung co che 60 tick: khong dem loi, khong tu ngat", hong.isEmpty(), hong + ", " + ds.size() + " co che");
			d.kiem("ve va bam nut cua cac trang", !trang.isEmpty() && quaNut.isEmpty(), trang.size() + " trang, " + i[2] + " luot bam, trang qua 32 nut " + quaNut);
			if (!conNut.isEmpty()) ghi("het 60 tick ma trang con nut chua bam (thuong la nut mang ma moi sau moi lan bam): {}", conNut);
			ghi("nang nhat khi bat rieng (ms moi tick): {}", nang.entrySet().stream().sorted((x, y) -> Double.compare(y.getValue(), x.getValue())).limit(5)
				.map(e -> e.getKey() + "=" + String.format(Locale.ROOT, "%.3f", e.getValue())).toList());
			boQua("6A-1 (nut goi boss, goi quai)", "bai de nd tat khi bam nut nen boss va loai 2.0 khong ra; tung co che goi boss, goi quai co dong rieng o bai co-che-2 va co-che-3");
			hong.clear();
			vaSan(true);
			for (KhungCoChe k : ds) xoaSo(k.ma);
		});
		tatCaCungLuc(d, ds, hong);
		d.nghi(120); // cơ chế gỡ phần của mình ở nhịp thưa, chậm nhất 100 tick
		d.lam(() -> {
			ServerPlayer p = a();
			p.getInventory().clearContent();
			p.removeAllEffects();
		});
		d.nghi(3);
		d.lam(() -> {
			ServerPlayer p = a();
			Set<String> thua = Thu2A.thua(thuocTinhCu.getFirst(), thuocTinh(p));
			long moDuoc = ds.stream().filter(k -> dq2nen.So2.moTrang(p, "cc." + k.ma)).count();
			List<Entity> dau = trenSan(Entity.class).stream().filter(e -> e.entityTags().stream().anyMatch(t -> t.startsWith("dq2."))).toList();
			// quái đã ra hay đã bị đánh dấu thì ở lại như quái thường, chỉ báo để người đọc xét; vật, xe, khách của cơ chế thì phải đi hết
			List<String> quai = dau.stream().filter(e -> e instanceof Enemy).map(e -> (quaiBai.contains(e.getUUID()) ? "cua bai " : "cua co che ") + the(e)).toList();
			List<String> vat = dau.stream().filter(e -> !(e instanceof Enemy)).map(LuotThu2A::the).toList();
			d.kiem("tat het: khong trang nao mo duoc", moDuoc == 0, moDuoc);
			d.kiem("tat het: nguoi khong con chi so nao cua co che", thua.isEmpty(), thua);
			d.kiem("tat het: tren san khong con vat, xe hay khach cua co che", vat.isEmpty(), vat);
			if (!quai.isEmpty()) ghi("6A-1: tat het roi con {} quai mang dau cua co che: {}", quai.size(), quai);
			d.kiem("khong he nao hong", Khoi2.HONG.isEmpty(), Khoi2.HONG);
		});
		d.het();
	}

	private static String the(Entity e) { return e.getType().toShortString() + " " + e.entityTags().stream().filter(t -> t.startsWith("dq2.") && !t.startsWith("dq2.suat.")).sorted().toList(); }

	/** 1.200 tick với mọi cơ chế cùng bật: hai người đi, đánh, chết, hồi sinh; mỗi 10 tick vẽ một trang. */
	private void tatCaCungLuc(Dong d, List<KhungCoChe> ds, Map<String, Object> hong) {
		int[] t = {0}, dem = new int[5]; // hạ quái, đánh trúng, bị đánh, chết, hồi sinh
		double[] so = new double[5]; // tổng, cao nhất, mspt cả server lúc đầu, tick của số cao nhất, số tick quá 4 ms
		Nhip2.HaQuai ha = (p, e, n) -> dem[0]++;
		Nhip2.Don trung = (p, e, n, st) -> dem[1]++, bi = (p, e, n, st) -> dem[2]++;
		Nhip2.Nguoi chet = p -> dem[3]++, song = p -> dem[4]++;
		d.don.add(() -> {
			Nhip2.HA_QUAI.remove(ha);
			Nhip2.DANH_TRUNG.remove(trung);
			Nhip2.BI_DANH.remove(bi);
			Nhip2.CHET.remove(chet);
			Nhip2.HOI_SINH.remove(song);
			for (String n : List.of(TEN_A, TEN_B)) b.lenh("player " + n + " stop");
		});
		coMat(d);
		d.lam(() -> {
			Nhip2.HA_QUAI.add(ha);
			Nhip2.DANH_TRUNG.add(trung);
			Nhip2.BI_DANH.add(bi);
			Nhip2.CHET.add(chet);
			Nhip2.HOI_SINH.add(song);
			for (KhungCoChe k : ds) CongTac.dat("cc." + k.ma, true);
			for (ServerPlayer p : List.of(a(), b2())) {
				capDo(p);
				p.removeAllEffects(); // không che nữa: phải mất máu thật
				p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
				dua(p, p == a() ? -4 : 4, 0);
			}
			cuDong(TEN_A);
			cuDong(TEN_B);
			so[2] = msServer();
			ms();
			ghi("bat het {} co che, 1200 tick", ds.size());
		});
		d.doi("bat het 1200 tick", 1300, () -> {
			try {
				double m = ms();
				if (t[0] > 0) {
					so[0] += m;
					if (m > so[1]) {
						so[1] = m;
						so[3] = t[0];
					}
					if (m > 4) so[4]++;
				}
				nhipTatCa(ds, t[0], dem);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			return ++t[0] > 1200;
		});
		d.lam(() -> {
			for (KhungCoChe k : ds) if (!k.bat() || soLoi(k) > 0) hong.put(k.ma, soLoi(k));
			d.kiem("bat het 1200 tick: khong co che nao dem loi hay tu ngat", hong.isEmpty(), hong);
			d.kiem("dq2 duoi 4 ms moi tick", so[0] > 0 && so[0] / 1200 < 4, String.format(Locale.ROOT, "tb %.3f ms, cao nhat %.3f ms o tick %.0f, %.0f tick qua 4 ms; ca server %.1f roi %.1f ms", so[0] / 1200, so[1], so[3], so[4], so[2], msServer()));
			d.kiem("hai nguoi co danh, bi danh, ha quai, chet, hoi sinh", dem[0] > 0 && dem[1] > 0 && dem[2] > 0 && dem[3] > 0 && dem[4] > 0,
				"ha " + dem[0] + ", trung " + dem[1] + ", bi danh " + dem[2] + ", chet " + dem[3] + ", hoi sinh " + dem[4]);
			for (KhungCoChe k : ds) CongTac.dat("cc." + k.ma, false);
			for (String n : List.of(TEN_A, TEN_B)) b.lenh("player " + n + " stop");
		});
		coMat(d);
		d.lam(() -> {
			datLai(a());
			datLai(b2());
			dua(a(), 0, 0);
			dua(b2(), 3, 0);
		});
	}

	/**
	 * Chết đúng đường ServerPlayer.die. Không dùng lệnh kill: người giả của Carpet ghi đè kill thành ngắt kết nối nên không ai chết cả.
	 * Rơi khỏi thế giới là nguồn mà Hardcore Revival để cho chết hẳn; nguồn khác thì người chỉ gục.
	 */
	private void chetThat(ServerPlayer p) {
		p.setLastDeathLocation(java.util.Optional.empty());
		b.lenh("damage " + p.getScoreboardName() + " 100000 minecraft:out_of_world");
		ghi("6A-1: {} chiu don roi khoi the gioi, game {} ghi cho chet, guc {}", p.getScoreboardName(), p.getLastDeathLocation().isPresent() ? "co" : "KHONG", Guc.dangGuc(p));
	}

	private void cuDong(String ten) {
		b.lenh("player " + ten + " move forward");
		b.lenh("player " + ten + " attack interval 12");
	}

	private void nhipTatCa(List<KhungCoChe> ds, int t, int[] dem) {
		if (t % 300 == 0) ghi("bat het: tick {}", t);
		if (t % 100 == 0 && trenSan(Mob.class).size() < 10) for (int x : new int[] {-6, 6}) quai(EntityTypes.HUSK, x, 6, false);
		boolean dangGiet = t >= 400 && t <= 600 && dem[3] == 0;
		if (dangGiet && t % 40 == 0 && a() != null) chetThat(a());
		if (t >= 700 && t % 20 == 0 && dem[4] == 0 && b2() != null) hoiSinh(b2()); // người giả chết là thoát luôn, nên phải tự đưa một người qua đường hồi sinh
		for (String n : List.of(TEN_A, TEN_B)) {
			ServerPlayer p = b.nguoi(n);
			if (p == null) {
				if (t % 40 == 20) b.lenh("player " + n + " spawn");
				continue;
			}
			if (t % 10 == 0 && !ds.isEmpty()) ds.get((t / 10 + (n.equals(TEN_A) ? 0 : 60)) % ds.size()).moTrang(p);
			if (t % 20 != 0) continue;
			if (!p.isAlive()) p = hoiSinh(p);
			if (p.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) { // vừa vào lại sau khi chết: đang ở chế độ sáng tạo, tay không, đứng yên
				p.setGameMode(GameType.SURVIVAL);
				capDo(p);
				cuDong(n);
			}
			if (Guc.dangGuc(p) && t % 80 == 0 && !dangGiet) Guc.ep(p, false);
			vedo(p);
			if (p.getHealth() < 8 && !dangGiet) p.setHealth(p.getMaxHealth());
			ServerPlayer q = p;
			trenSan(Mob.class).stream().filter(Mob::isAlive).min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(q))).ifPresent(m -> {
				nhin(q, m.getEyePosition());
				if (t % 200 == 100) danh(q, m);
			});
			p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
		}
	}

	/** Cùng đường PlayerList.respawn của người chết thật; người giả không có màn hình chết để bấm. */
	private ServerPlayer hoiSinh(ServerPlayer p) {
		ServerPlayer m = s.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
		m.connection.player = m;
		dua(m, 0, 4);
		cuDong(m.getScoreboardName());
		return m;
	}

	// ---------- Dòng 2 ----------
	private List<ItemStack> hangQuy() {
		ItemStack sach = EnchantmentHelper.createBook(new EnchantmentInstance(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 4));
		ItemStack cup = new ItemStack(Items.DIAMOND_PICKAXE), hop = new ItemStack(Items.SHULKER_BOX), que = new ItemStack(Items.STICK, 3);
		cup.setDamageValue(500);
		que.set(DataComponents.CUSTOM_NAME, Component.literal("Que thử"));
		hop.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5), que)));
		return List.of(sach, cup, hop, vuKhi());
	}

	private ItemStack vuKhi() {
		ItemStack v = Noi.mon.tao("cay_hiep_si_12", 12, w.registryAccess());
		if (v.isEmpty()) throw new IllegalStateException("khong dung duoc vu khi 2.0");
		return v;
	}

	private void dong2() {
		String cho = "cho_nguoi_choi_ky_gui", don = "don_dat_hang_giua_ban", mua = "gia_thu_mua_theo_cung", khach = "thuong_nhan_lang_thang_co";
		Dong d = new Dong("6A-2", cho, don, mua, khach);
		List<ItemStack> goc = new ArrayList<>();
		d.lam(() -> {
			b2().getInventory().add(new ItemStack(Items.EMERALD, 64));
			for (ItemStack m : hangQuy()) {
				cam(a(), m);
				goc.add(m.copy());
				bam(a(), cho, "treo");
			}
			int treo = CcGiaThuMuaTheoCung.muc(cc(cho), "treo").size();
			d.kiem("treo bon mon quy, tay trong", treo == 4 && a().getInventory().isEmpty(), treo + " mon trong so");
			for (String id : List.copyOf(CcGiaThuMuaTheoCung.muc(cc(cho), "treo").keySet())) bam(b2(), cho, "mua:" + id);
			List<String> lech = goc.stream().filter(m -> !coDung(b2(), m)).map(Mon2::ten).toList();
			d.kiem("sach phep, cup mon, hop co do, vu khi 2.0 nhan ve y nguyen", lech.isEmpty(), "lech " + lech);
			d.kiem("tong ngoc sau bon lan mua", ngoc(a()) == 0 && ngoc(b2()) == 48 && duCho(cho) == 16, "B " + ngoc(b2()) + ", trong so " + duCho(cho));
			// túi đầy: không mua được, không mất gì; chủ gỡ về được
			cam(a(), new ItemStack(Items.APPLE, 7));
			bam(a(), cho, "treo");
			dayTui(b2(), 0);
			String id = CcGiaThuMuaTheoCung.muc(cc(cho), "treo").keySet().iterator().next();
			bam(b2(), cho, "mua:" + id);
			d.kiem("tui day thi khong mua duoc, ngoc va mon con nguyen", CcGiaThuMuaTheoCung.muc(cc(cho), "treo").has(id) && ngoc(b2()) == 48, ngoc(b2()));
			bam(a(), cho, "go:" + id);
			d.kiem("go ve du mon", CcGiaThuMuaTheoCung.dem(a(), Items.APPLE) == 7 && CcGiaThuMuaTheoCung.muc(cc(cho), "treo").isEmpty(), CcGiaThuMuaTheoCung.dem(a(), Items.APPLE));
			a().getInventory().clearContent();
			cam(a(), new ItemStack(Items.APPLE, 7));
			bam(a(), cho, "treo");
			boDat(b2(), 40);
		});
		roi(d, TEN_A);
		d.doi("so cho xuong dia khi nguoi ban thoat", 200, () -> soXuongDia(cho));
		d.lam(() -> {
			docLaiSo(cho); // từ đây mua, rút trên đúng sổ mà lần mở server sau đọc được
			bam(b2(), cho, "mua:" + CcGiaThuMuaTheoCung.muc(cc(cho), "treo").keySet().iterator().next());
			d.kiem("mua khi nguoi ban vang", CcGiaThuMuaTheoCung.dem(b2(), Items.APPLE) == 7 && ngoc(b2()) == 44 && duCho(cho) == 20, "B " + ngoc(b2()) + ", trong so " + duCho(cho));
		});
		vao(d, TEN_A);
		d.lam(() -> {
			bam(a(), cho, "rut");
			d.kiem("nguoi ban vao lai rut du tien, tong ngoc van 64", ngoc(a()) == 20 && ngoc(a()) + ngoc(b2()) + duCho(cho) == 64, "A " + ngoc(a()) + ", B " + ngoc(b2()));
			// đơn đặt hàng: giao từng phần
			cam(a(), new ItemStack(Items.COBBLESTONE));
			bam(a(), don, "dat");
			b2().getInventory().add(new ItemStack(Items.COBBLESTONE, 10));
			bam(b2(), don, "giao:" + donDau(don));
			d.kiem("giao 10/16: nguoi dat co 10, nguoi giao duoc 2 ngoc", CcGiaThuMuaTheoCung.dem(a(), Items.COBBLESTONE) == 11 && ngoc(b2()) == 46, "da " + CcGiaThuMuaTheoCung.dem(a(), Items.COBBLESTONE) + ", B " + ngoc(b2()));
			dayTui(a(), 0);
			b2().getInventory().add(new ItemStack(Items.COBBLESTONE, 6));
			bam(b2(), don, "giao:" + donDau(don));
			d.kiem("giao not khi tui nguoi dat day: thanh no, don dong", no(a(), "minecraft:cobblestone") == 6 && CcGiaThuMuaTheoCung.muc(cc(don), "don").isEmpty() && ngoc(b2()) == 48, "no " + no(a(), "minecraft:cobblestone"));
			boDat(a(), 40);
		});
		d.doi("tra no khi da co cho", 210, () -> Qua2.soNo(a().getUUID()) == 0);
		d.lam(() -> {
			d.kiem("tong da cuoi truoc sau bang nhau", CcGiaThuMuaTheoCung.dem(a(), Items.COBBLESTONE) == 17 && CcGiaThuMuaTheoCung.dem(b2(), Items.COBBLESTONE) == 0, CcGiaThuMuaTheoCung.dem(a(), Items.COBBLESTONE));
			cam(a(), a().getInventory().getItem(a().getInventory().findSlotMatchingItem(new ItemStack(Items.COBBLESTONE))).copyAndClear());
			bam(a(), don, "dat");
			b2().getInventory().add(new ItemStack(Items.COBBLESTONE, 5));
			bam(b2(), don, "giao:" + donDau(don));
			bam(a(), don, "huy:" + donDau(don));
			d.kiem("huy giua chung: tra phan thuong con lai, tong ngoc van 64", ngoc(a()) == 15 && ngoc(b2()) == 49 && CcGiaThuMuaTheoCung.muc(cc(don), "don").isEmpty(), "A " + ngoc(a()) + ", B " + ngoc(b2()));
			// quầy thu mua
			b2().getInventory().clearContent();
			b2().getInventory().add(new ItemStack(Items.WHEAT, 64));
			b2().getInventory().add(new ItemStack(Items.WHEAT, 64));
			b2().getInventory().add(new ItemStack(Items.WHEAT, 64));
			List<Integer> gia = new ArrayList<>();
			for (int i = 0, truoc = 0; i < 3; i++) {
				bam(b2(), mua, "b:0");
				gia.add(ngoc(b2()) - truoc);
				truoc = ngoc(b2());
			}
			d.kiem("quay thu mua: ban ba lo lua mi, gia tut dan", gia.equals(List.of(4, 4, 3)) && CcGiaThuMuaTheoCung.dem(b2(), Items.WHEAT) == 0, gia);
			// thương nhân: lượt chắc chắn. Lần đổi hàng đầu tiên xong mốc «Tới làng» của datapack huongdan, quà 5 ngọc rơi thẳng vào túi giữa lúc đếm: cho xong mốc ấy trước
			b.lenh("advancement grant " + TEN_B + " only dqhd:lang");
			b2().getInventory().clearContent();
			b2().getInventory().add(new ItemStack(Items.EMERALD, 64));
			cc(khach).soTheGioi().addProperty("truot", cc(khach).nguyen("chac", 5) - 1);
			for (Nhip2.NgayMoi f : List.copyOf(Nhip2.NGAY_MOI)) f.chay(s, 1);
			Entity e = khachBan(khach);
			var hang = CcThuongNhanLangThangCo.banDuoc(Json2.ds(cc(khach).o.getAsJsonObject("so"), "hang"), 0);
			boolean dung = e instanceof net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader t && t.getOffers().size() == hang.size();
			d.kiem("sang chac chan thi thuong nhan toi, bay dung hang", dung, e == null ? "khong toi, truot " + cc(khach).soTheGioi().get("truot") : e.blockPosition().toShortString());
			if (e == null) return;
			ItemStack ban = mon(Json2.chu(hang.getFirst(), "mon", "").replace("minecraft:", ""), Json2.nguyen(hang.getFirst(), "sl", 1));
			b2().interactOn(e, InteractionHand.MAIN_HAND, Vec3.ZERO);
			if (b2().containerMenu instanceof MerchantMenu m) {
				m.setSelectionHint(0);
				m.tryMoveItems(0);
				m.quickMoveStack(b2(), 2);
				int conO = m.getSlot(0).getItem().getCount();
				b2().closeContainer();
				int duoc = CcGiaThuMuaTheoCung.dem(b2(), ban.getItem()), tra = 64 - ngoc(b2());
				d.kiem("mua mot lan o thuong nhan: tra dung gia, nhan dung mon", duoc > 0 && duoc % ban.getCount() == 0 && tra == duoc / ban.getCount() * Json2.nguyen(hang.getFirst(), "gia", 1), "nhan " + duoc + ", tra " + tra + ", o tra con " + conO);
			} else d.kiem("mo duoc quay cua thuong nhan", false, b2().containerMenu.getClass().getSimpleName());
			bat(false, khach);
		});
		d.doi("tat khoa thi thuong nhan di", 150, () -> khachBan(khach) == null);
		d.lam(() -> boQua("6A-2 (tat mo server that)", "bai khong tat duoc server; da doc lai so cho tu tep tren dia roi mua va rut tien tren so ay"));
		d.het();
	}

	private int duCho(String cho) { return CcGiaThuMuaTheoCung.muc(cc(cho), "du").entrySet().stream().mapToInt(e -> e.getValue().getAsInt()).sum(); }

	private static String donDau(String don) { return CcGiaThuMuaTheoCung.muc(cc(don), "don").keySet().iterator().next(); }

	private Entity khachBan(String ma) {
		String id = Json2.chu(cc(ma).soTheGioi(), "ai", "");
		return id.isEmpty() ? null : w.getEntity(UUID.fromString(id));
	}

	// ---------- Dòng 3 ----------
	private void dong3() {
		String thu = "hop_thu_va_gui_do";
		Dong d = new Dong("6A-3", thu);
		List<ItemStack> goc = new ArrayList<>();
		d.lam(() -> {
			b2().setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(w.dimension(), o(3, 1, 0), 0, 0), true), false);
			ItemStack khac = vuKhi();
			CustomData.update(DataComponents.CUSTOM_DATA, khac, t -> {
				var dau = t.getCompoundOrEmpty("dq2");
				dau.putInt("khac", 7);
				t.put("dq2", dau);
			});
			for (ItemStack m : List.of(vuKhi(), khac, hangQuy().get(2))) {
				cam(a(), m);
				goc.add(m.copy());
				if (!LenhChoi.chay(a(), "guithu " + TEN_B + " Tặng bạn")) throw new IllegalStateException("khong co lenh guithu");
			}
			d.kiem("gui mon 2.0, mon khac, hop co do: tay trong, ba thu trong so", a().getInventory().isEmpty() && hop(thu) == 3, hop(thu) + " thu");
			ItemStack rieng = vuKhi();
			CustomData.update(DataComponents.CUSTOM_DATA, rieng, t -> {
				var dau = t.getCompoundOrEmpty("dq2");
				dau.putString("chu", a().getStringUUID());
				t.put("dq2", dau);
			});
			cam(a(), rieng);
			LenhChoi.chay(a(), "guithu " + TEN_B);
			d.kiem("mon gan chu thi khong gui duoc, van o tay", hop(thu) == 3 && !a().getMainHandItem().isEmpty(), hop(thu) + " thu");
		});
		roi(d, TEN_A);
		d.doi("so thu xuong dia khi nguoi gui thoat", 200, () -> soXuongDia(thu));
		d.lam(() -> {
			docLaiSo(thu); // món nhận ra dưới đây đi qua chữ trên đĩa, như khi server mở lại giữa lúc gửi và nhận
			d.kiem("doc lai so tu dia: van du ba thu", hop(thu) == 3, hop(thu) + " thu");
			dayTui(b2(), 0);
			bam(b2(), thu, "nhan");
			d.kiem("tui day: thu giu nguyen", hop(thu) == 3, hop(thu) + " thu");
			boDat(b2(), 1);
			bam(b2(), thu, "nhan");
			d.kiem("trong mot o: nhan dung mot thu", hop(thu) == 2 && coDung(b2(), goc.getFirst()), hop(thu) + " thu con lai");
			boDat(b2(), 40);
			bam(b2(), thu, "nhan");
			List<String> lech = goc.stream().filter(m -> !coDung(b2(), m)).map(Mon2::ten).toList();
			int tong = 0;
			for (int i = 0; i < 36; i++) if (!b2().getInventory().getItem(i).isEmpty()) tong += b2().getInventory().getItem(i).getCount();
			d.kiem("dung ba mon o ben nhan, y nguyen", hop(thu) == 0 && lech.isEmpty() && tong == 3, tong + " mon, lech " + lech);
			boQua("6A-3 (giet tien trinh trong 30 giay)", "bai khong giet duoc server. So thu ghi dia moi 30 giay va moi khi co nguoi thoat hay luu the gioi; tui do ghi theo luot luu");
		});
		d.het();
	}

	private int hop(String ma) { return SoThu.hop(cc(ma), b2().getStringUUID()).size(); }

	// ---------- Dòng 4 ----------
	private void dong4() {
		String ma = "tuyen_goong_cho_hang_giua";
		Dong d = new Dong("6A-4", ma);
		BlockPos r1 = o(-15, 1, 0), r2 = o(-14, 1, 0), thung = o(-10, 1, 0), la = o(-6, 1, 0), xa = san.offset(1500, 0, 1500);
		Map<JsonElement, Integer> dau = new HashMap<>();
		d.lam(() -> {
			var ruong = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
			dat(r1, ruong.setValue(ChestBlock.TYPE, ChestType.LEFT));
			dat(r2, ruong.setValue(ChestBlock.TYPE, ChestType.RIGHT));
			dat(thung, Blocks.BARREL);
			Container c = CcTuyenGoongChoHangGiua.kho(w, r1), t = CcTuyenGoongChoHangGiua.kho(w, thung);
			d.kiem("ruong doi tinh la mot kho 54 o", c.getContainerSize() == 54, c.getContainerSize());
			for (int i = 0; i < 8; i++) c.setItem(i * 5, new ItemStack(Items.COBBLESTONE, 64));
			c.setItem(50, hangQuy().getFirst());
			c.setItem(53, vuKhi());
			for (int i = 0; i < 25; i++) t.setItem(i, new ItemStack(Items.DIRT, 64));
			tongGoong(ma, r1, thung, dau);
			dua(a(), -14, 2);
			nhin(a(), Vec3.atCenterOf(r2));
			bam(a(), ma, "a");
			dua(a(), -10, 2);
			nhin(a(), Vec3.atCenterOf(thung));
			bam(a(), ma, "b");
			JsonObject t1 = tuyen(ma);
			d.kiem("dat duoc hai tram bang cach nhin", t1.has("a") && t1.has("b") && t1.get("b").getAsLong() == thung.asLong(), t1);
			// rương còn bảng đồ của game: từ chối
			dat(la, ruong);
			((RandomizableContainerBlockEntity) w.getBlockEntity(la)).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
			d.kiem("ruong kho bau chua mo bi tu choi", tuChoi(ma, la), tuyen(ma).get("a"));
			if (!FabricLoader.getInstance().isModLoaded("lootr")) boQua("6A-4 (ruong Lootr)", "may khong co mod Lootr");
			else {
				Block lootr = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("lootr", "chest")).orElseThrow(() -> new IllegalStateException("co mod Lootr ma khong co khoi lootr:chest"));
				dat(la, Blocks.AIR);
				dat(la, lootr);
				((RandomizableContainerBlockEntity) w.getBlockEntity(la)).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
				d.kiem("ruong Lootr bi tu choi", w.getBlockState(la).is(lootr) && tuChoi(ma, la), w.getBlockState(la));
			}
			dat(la, Blocks.AIR);
			dat(la, ruong);
			b.lenh("data merge block " + la.getX() + " " + la.getY() + " " + la.getZ() + " {lock:{items:\"minecraft:trial_key\"}}");
			if (((BaseContainerBlockEntity) w.getBlockEntity(la)).canOpen(a())) boQua("6A-4 (ruong khoa)", "khong khoa duoc ruong bang lenh data");
			else d.kiem("ruong khoa bi tu choi", tuChoi(ma, la), tuyen(ma).get("a"));
			// vùng nhận không nạp
			tuyen(ma).addProperty("b", xa.asLong());
			dua(a(), -14, 2);
			bam(a(), ma, "gui");
			d.kiem("goong lay het 10 chong khoi ruong doi", c.isEmpty() && hangGoong(ma) == 10 && dau.equals(tongGoong(ma, r1, thung, new HashMap<>())), hangGoong(ma) + " chong");
			long lau = tuyen(ma).get("den").getAsLong() - w.getGameTime();
			d.kiem("duong xa thi di lau", lau >= cc(ma).nguyen("it_nhat", 200), lau + " tick cho " + Math.round(Math.sqrt(r1.distSqr(xa))) + " khoi");
			tuyen(ma).addProperty("den", w.getGameTime() + 20); // chuyến thật dài cả chục phút: dời giờ tới trong sổ
		});
		d.nghi(130);
		d.lam(() -> d.kiem("qua gio toi ma tram nhan khong nap: hang van tren goong", !w.isLoaded(xa) && hangGoong(ma) == 10, hangGoong(ma) + " chong, qua gio " + (w.getGameTime() - tuyen(ma).get("den").getAsLong()) + " tick"));
		quaDia(d, ma); // từ đây goòng dỡ hàng trên đúng sổ mà lần mở server sau đọc được
		d.lam(() -> {
			d.kiem("doc lai so tu dia: goong van du 10 chong, tong mon khong doi", hangGoong(ma) == 10 && dau.equals(tongGoong(ma, r1, thung, new HashMap<>())), hangGoong(ma) + " chong");
			tuyen(ma).addProperty("b", thung.asLong());
		});
		d.doi("do vao thung con hai o trong", 60, () -> hangGoong(ma) == 8);
		d.lam(() -> {
			d.kiem("thung day: phan du cho tren goong, tong mon khong doi", dau.equals(tongGoong(ma, r1, thung, new HashMap<>())), hangGoong(ma) + " chong con lai");
			dua(a(), -10, 2);
			bam(a(), ma, "do");
			d.kiem("do phan con lai vao tui, tong mon khong doi", hangGoong(ma) == 0 && dau.equals(tongGoong(ma, r1, thung, new HashMap<>())), a().getInventory().getNonEquipmentItems().stream().filter(x -> !x.isEmpty()).count() + " chong trong tui");
			boQua("6A-4 (giet tien trinh trong 30 giay)", "bai khong giet duoc server; da do hang tren so doc lai tu dia. So goong ghi dia moi 30 giay, ruong ghi theo luot luu chunk nen luot giet that phai chay tay");
		});
		d.het();
	}

	private JsonObject tuyen(String ma) { return cc(ma).soTheGioi().getAsJsonObject("tuyen").getAsJsonObject(a().getStringUUID()); }

	private int hangGoong(String ma) { return tuyen(ma).has("hang") ? tuyen(ma).getAsJsonArray("hang").size() : 0; }

	/** Nhìn vào rương này rồi đặt làm trạm gửi; true khi trạm cũ còn nguyên. */
	private boolean tuChoi(String ma, BlockPos ruong) throws ReflectiveOperationException {
		long truoc = tuyen(ma).get("a").getAsLong();
		dua(a(), -6, 2);
		nhin(a(), Vec3.atCenterOf(ruong));
		bam(a(), ma, "a");
		return tuyen(ma).get("a").getAsLong() == truoc;
	}

	private Map<JsonElement, Integer> tongGoong(String ma, BlockPos gui, BlockPos nhan, Map<JsonElement, Integer> m) {
		for (BlockPos x : List.of(gui, nhan)) gom(m, CcTuyenGoongChoHangGiua.kho(w, x));
		gom(m, a().getInventory());
		if (cc(ma).soTheGioi().has("tuyen") && cc(ma).soTheGioi().getAsJsonObject("tuyen").has(a().getStringUUID()) && tuyen(ma).has("hang")) for (JsonElement x : tuyen(ma).getAsJsonArray("hang")) gom(m, doc(x));
		return m;
	}

	// ---------- Dòng 5 ----------
	private void dong5() {
		String ma = "cong_va_cau_sap_dong_mo";
		Dong d = new Dong("6A-5", ma);
		BlockPos g1 = o(-1, 1, -10), g2 = o(1, 3, -10), nutBam = o(-2, 2, -9);
		List<BlockPos> cong = khoang(g1, g2), cau = khoang(o(-2, 4, -4), o(2, 4, -4));
		String[] id = new String[2];
		d.lam(() -> {
			for (int y = 1; y <= 3; y++) for (int x : new int[] {-2, 2}) dat(o(x, y, -10), Blocks.STONE);
			dua(a(), 0, -7);
			nhin(a(), Vec3.atLowerCornerOf(g1).add(0.5, -0.05, 0.5));
			bam(a(), ma, "goc:0");
			nhin(a(), Vec3.atLowerCornerOf(g2).add(1.1, 0.5, 0.5));
			bam(a(), ma, "goc:1");
			long[] g = cc(ma).nho(a(), "goc", () -> new long[2]);
			d.kiem("lay dung hai goc bang cach nhin", g[0] == g1.asLong() && g[1] == g2.asLong(), BlockPos.of(g[0]).toShortString() + " va " + BlockPos.of(g[1]).toShortString());
			bam(a(), ma, "lap");
			id[0] = cacCong(ma).keySet().iterator().next();
			dat(nutBam, Blocks.STONE_BUTTON.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
			nhin(a(), Vec3.atLowerCornerOf(nutBam).add(0.5, 0.5, 0.05));
			bam(a(), ma, "gan:" + id[0]);
			d.kiem("gan duoc nut", cacCong(ma).getAsJsonObject(id[0]).getAsJsonArray("bam").size() == 1, cacCong(ma).getAsJsonObject(id[0]).get("bam"));
			bamKhoi(a(), nutBam, Direction.SOUTH);
		});
		d.nghi(25);
		d.lam(() -> {
			long day = cong.stream().filter(x -> w.getBlockState(x).is(Blocks.REINFORCED_DEEPSLATE)).count();
			long soSo = cong.stream().filter(x -> SoTG.so("khoitam").has(w.dimension().identifier() + "|" + x.getX() + "|" + x.getY() + "|" + x.getZ())).count();
			d.kiem("bam nut: dong du 9 o, khong sot khoi trung bay", day == 9 && hinh() == 0, day + " o, " + hinh() + " khoi trung bay");
			d.kiem("so khoi tam giu du 9 o de tra khi server tat", soSo == 9, soSo);
			long day2 = cong.stream().filter(x -> PistonBaseBlock.isPushable(w.getBlockState(x), w, x, Direction.EAST, true, Direction.EAST)).count();
			d.kiem("pit tong khong day duoc o nao", day2 == 0, day2);
			dua(b2(), 0, -8);
			b2().gameMode.destroyBlock(g1);
			long con = cong.stream().filter(x -> w.getBlockState(x).is(Blocks.REINFORCED_DEEPSLATE)).count();
			int roi = w.getEntitiesOfClass(ItemEntity.class, new AABB(g1).inflate(6)).size();
			d.kiem("dao mot o: o ay trong lai, 8 o con dung, khong roi do", w.getBlockState(g1).isAir() && con == 8 && roi == 0, con + " o, roi " + roi);
			dua(b2(), 3, 0);
		});
		d.nghi(25);
		d.lam(() -> bamKhoi(a(), nutBam, Direction.SOUTH));
		d.nghi(25);
		d.lam(() -> {
			long con = cong.stream().filter(x -> !w.getBlockState(x).isAir()).count();
			d.kiem("lan bam sau mo ca cong du da thung mot o", con == 0 && hinh() == 0, con + " o con lai");
		});
		d.nghi(25);
		d.lam(() -> bamKhoi(a(), nutBam, Direction.SOUTH));
		d.nghi(25);
		d.lam(() -> {
			dua(a(), 0, 0);
			no(0, 2, -8, 3);
			long con = cong.stream().filter(x -> w.getBlockState(x).is(Blocks.REINFORCED_DEEPSLATE)).count();
			d.kiem("no sat cong: 9 o con nguyen", con == 9, con);
			vaSan(false);
		});
		d.nghi(20);
		d.lam(() -> bam(a(), ma, "doi:" + id[0]));
		d.nghi(25);
		d.lam(() -> {
			long con = cong.stream().filter(x -> !w.getBlockState(x).isAir()).count();
			d.kiem("mo bang nut trong so: moi o ve khoi cu", con == 0, con);
			long[] g = cc(ma).nho(a(), "goc", () -> new long[2]);
			g[0] = cau.getFirst().asLong();
			g[1] = cau.getLast().asLong();
			bam(a(), ma, "lap");
			id[1] = cacCong(ma).keySet().stream().filter(x -> !x.equals(id[0])).findFirst().orElseThrow();
			bam(a(), ma, "doi:" + id[1]);
		});
		d.nghi(25);
		d.lam(() -> {
			long co = cau.stream().filter(x -> KhoiTam.la(w, x)).count();
			d.kiem("cau 5x1 dong du 5 o", co == 5 && hinh() == 0, co);
			bat(false, ma);
		});
		d.doi("tat khoa thi cau tu mo", 120, () -> cau.stream().noneMatch(x -> KhoiTam.la(w, x)));
		d.lam(() -> {
			d.kiem("tat khoa: moi o cua cau ve khoi cu", cau.stream().allMatch(x -> w.getBlockState(x).isAir()), "");
			bat(true, ma);
		});
		d.nghi(20); // hai lần bấm một cổng cách nhau ít nhất 40 tick
		quaDia(d, ma);
		d.lam(() -> bam(a(), ma, "doi:" + id[1]));
		d.nghi(25);
		d.lam(() -> d.kiem("bat lai khoa: cau dong lai du 5 o", cau.stream().allMatch(x -> KhoiTam.la(w, x)), cau.stream().filter(x -> KhoiTam.la(w, x)).count()));
		d.doi("dong cua 5 o nam tren dia", 60, () -> {
			try {
				return soTrenDia("khoitam").keySet().containsAll(cau.stream().map(this::khoaTam).toList());
			} catch (java.io.IOException | com.google.gson.JsonParseException e) {
				return false; // luồng đĩa đang thay tệp
			}
		});
		d.lam(() -> {
			moLaiSauSap(cau);
			long con = cau.stream().filter(x -> !w.getBlockState(x).isAir()).count();
			d.kiem("server sap luc cau dong: lan mo sau tra du 5 o theo so tren dia", con == 0, con + " o con khoi");
			boQua("6A-5 (tat server that)", "bai khong tat duoc server; duong tra o sau khi sap da chay o tren, con duong tat em (SERVER_STOPPING) thi phai lam tay");
		});
		d.het();
	}

	private static List<BlockPos> khoang(BlockPos a, BlockPos b) { return BlockPos.betweenClosedStream(a, b).map(BlockPos::immutable).toList(); }

	private static JsonObject cacCong(String ma) { return cc(ma).soTheGioi().getAsJsonObject("cong"); }

	private int hinh() { return trenSan(Display.BlockDisplay.class).size(); }

	// ---------- Dòng 6 ----------
	private void dong6() {
		String ma = "ruong_can_chia_vung";
		Dong d = new Dong("6A-6", ma);
		BlockPos[] r = new BlockPos[2]; // nửa trái của rương khoá, của rương mở trước khi bật
		d.lam(() -> {
			bat(false, ma);
			var chunk = w.getChunk(o(4, 1, 4));
			int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
			// Lootr có thể đổi rương đôi thành hai rương đơn, nên chọn chỗ mà rương đơn cũng thuộc loại bị khoá
			for (int i = 0; i < 2; i++) for (int x = 2 + 6 * i; x < 6 + 6 * i && r[i] == null; x++) for (int z = 2; z < 14 && r[i] == null; z++) {
				BlockPos t = new BlockPos(x0 + x, san.getY() + 1, z0 + z);
				if (w.getBlockState(t).isAir() && w.getBlockState(t.east()).isAir() // cọc của dòng 12 còn đứng ở góc sàn
					&& CcRuongCanChiaVung.lon(false, t.asLong(), 3) && CcRuongCanChiaVung.lon(false, t.east().asLong(), 3)) r[i] = t;
			}
			if (r[0] == null || r[1] == null) throw new IllegalStateException("khong co cho dat ruong");
			var kieu = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.BURIED_TREASURE).value();
			var dauCu = new HashMap<>(chunk.getAllStarts());
			var nhacCu = new HashMap<>(chunk.getAllReferences());
			d.don.add(() -> {
				chunk.setAllStarts(dauCu);
				chunk.setAllReferences(nhacCu);
			});
			// một công trình giả phủ đúng bốn ô rương, để hỏi "có nằm trong công trình không" đúng đường thật
			chunk.setStartForStructure(kieu, new StructureStart(kieu, chunk.getPos(), 1, new PiecesContainer(java.util.stream.Stream.of(r[0], r[0].east(), r[1], r[1].east())
				.<net.minecraft.world.level.levelgen.structure.StructurePiece>map(BuriedTreasurePieces.BuriedTreasurePiece::new).toList())));
			chunk.addReferenceForStructure(kieu, chunk.getPos().pack());
			datRuong(r[1]);
			dua(a(), r[1].getX() - san.getX(), r[1].getZ() - san.getZ() + 2);
		});
		d.nghi(20); // Lootr đổi rương ở nhịp sau
		for (int i = 0; i < 2; i++) { // Lootr đổi thành hai rương đơn thì mỗi nửa phải mở riêng
			int nua = i;
			d.lam(() -> bamKhoi(a(), r[1].east(nua), Direction.SOUTH));
			d.nghi(5);
			d.lam(() -> a().closeContainer());
		}
		d.lam(() -> {
			a().closeContainer();
			bat(true, ma);
			datRuong(r[0]);
			dua(a(), r[0].getX() - san.getX(), r[0].getZ() - san.getZ() + 2);
			dua(b2(), r[0].getX() - san.getX() + 1, r[0].getZ() - san.getZ() + 2);
		});
		d.nghi(20);
		d.lam(() -> {
			BlockState khoi = w.getBlockState(r[0]);
			ghi("6A-6: ruong dang la {}", khoi);
			d.kiem("cong trinh gia phu dung o ruong", CcPhongBayVaCoQuan.CongTrinhDang.noi(w, r[0]) != null, "");
			d.kiem("ruong moi trong cong trinh thi khoa", Noi.chanNo(w, r[0]), "");
			d.kiem("ruong da mo truoc khi bat thi khong khoa", !Noi.chanNo(w, r[1]) && !Noi.chanNo(w, r[1].east()), w.getBlockState(r[1]));
			InteractionResult kq = bamKhoi(a(), r[0], Direction.SOUTH);
			d.kiem("khong chia thi khong mo duoc", kq == InteractionResult.FAIL, kq);
			a().gameMode.destroyBlock(r[0]);
			d.kiem("khong chia thi khong dao duoc", w.getBlockState(r[0]).is(khoi.getBlock()), w.getBlockState(r[0]));
			cam(b2(), new ItemStack(Items.HOPPER));
			kq = bamKhoi(b2(), r[0].below(), Direction.SOUTH);
			d.kiem("khong dat duoc pheu duoi ruong khoa", kq == InteractionResult.FAIL && b2().getMainHandItem().is(Items.HOPPER), kq);
			ghi("6A-6: ma chi chan luc DAT pheu; pheu co san duoi ruong tu truoc thi ma khong chan hut");
			noCanh(r[0]);
			d.kiem("no sat ben: hai nua ruong khoa con nguyen", w.getBlockState(r[0]).is(khoi.getBlock()) && w.getBlockState(r[0].east()).is(khoi.getBlock()), w.getBlockState(r[0]));
			vaSan(false);
			String khoa = cc(ma).khoa(CcRuongCanChiaVung.vungTai(w.dimension().identifier().toString(), w.getBiome(r[0]).unwrapKey().map(x -> x.identifier().toString()).orElse(""), r[0].getY()));
			HoSo.ghiSo(a(), khoa, 2);
			kq = bamKhoi(a(), r[0], Direction.SOUTH);
			d.kiem("co chia thi mo, ton dung mot chia", kq != InteractionResult.FAIL && HoSo.docSo(a(), khoa) == 1 && !Noi.chanNo(w, r[0]), kq + ", con " + HoSo.docSo(a(), khoa) + " chia");
			a().closeContainer();
			bamKhoi(a(), r[0], Direction.SOUTH);
			d.kiem("mo lan hai khong ton them chia", HoSo.docSo(a(), khoa) == 1, HoSo.docSo(a(), khoa));
			a().closeContainer();
			noCanh(r[0]);
			boolean vo = !w.getBlockState(r[0]).is(khoi.getBlock());
			if (khoi.is(Blocks.CHEST)) d.kiem("mo khoa roi thi no pha nhu thuong", vo, w.getBlockState(r[0]));
			else ghi("6A-6: mo khoa roi, no {} ruong; do ben no do mod chu cua khoi {} quyet dinh", vo ? "pha duoc" : "khong pha", khoi.getBlock());
			vaSan(false);
		});
		d.het();
	}

	private void datRuong(BlockPos trai) {
		var ruong = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
		dat(trai, ruong.setValue(ChestBlock.TYPE, ChestType.LEFT));
		dat(trai.east(), ruong.setValue(ChestBlock.TYPE, ChestType.RIGHT));
		for (BlockPos x : List.of(trai, trai.east())) ((RandomizableContainerBlockEntity) w.getBlockEntity(x)).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
	}

	private void noCanh(BlockPos ruong) { no(ruong.getX() - san.getX(), 1, ruong.getZ() - san.getZ() - 1, 2.5f); }

	// ---------- Dòng 7 ----------
	private void dong7() {
		String ma = "so_kho_bau_ca_nhan";
		Dong d = new Dong("6A-7", ma);
		d.lam(() -> {
			for (int n : new int[] {64, 64, 32}) a().getInventory().add(new ItemStack(Items.EMERALD, n));
			ItemStack ten = new ItemStack(Items.EMERALD, 5);
			ten.set(DataComponents.CUSTOM_NAME, Component.literal("Ngọc riêng"));
			a().getInventory().add(ten.copy()); // add rút cạn chính chồng được đưa vào
			bam(a(), ma, "gui:emerald");
			d.kiem("cat 160 ngoc, chua ngoc dat ten", soNgoc(ma, a()) == 160 && ngoc(a()) == 0 && coDung(a(), ten), soNgoc(ma, a()));
			dayTui(a(), 1);
			a().setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.EMERALD, 10));
		});
		d.nghi(12);
		d.lam(() -> {
			bam(a(), ma, "rut:emerald");
			d.kiem("rut khi con mot o va tay phu giu 10 ngoc: tong van 170", ngocCa(a()) + soNgoc(ma, a()) == 170, "nguoi " + ngocCa(a()) + ", so " + soNgoc(ma, a()));
		});
		d.nghi(12);
		d.lam(() -> {
			bam(a(), ma, "rut:emerald");
			d.kiem("rut khi tui gan day: tong van 170", ngocCa(a()) + soNgoc(ma, a()) == 170, "nguoi " + ngocCa(a()) + ", so " + soNgoc(ma, a()));
			bam(a(), ma, "cho:" + b2().getUUID());
		});
		d.nghi(12);
		d.lam(() -> {
			long truoc = soNgoc(ma, a());
			bam(a(), ma, "c:emerald:64");
			long den = soNgoc(ma, b2());
			d.kiem("dua cho nguoi kia toi da 64: tong van 170", den > 0 && den == Math.min(64, truoc) && ngocCa(a()) + soNgoc(ma, a()) + den == 170, "A con " + soNgoc(ma, a()) + ", B co " + den);
			d.kiem("co bien nhan", GhiSo.mang(cc(ma), "bien_nhan").size() == 1, GhiSo.mang(cc(ma), "bien_nhan"));
		});
		d.het();
	}

	private static long soNgoc(String ma, ServerPlayer p) { return HoSo.docSo(p, cc(ma).khoa("sl.emerald")); }

	/** Ngọc trơn trên người, gồm cả tay phụ. */
	private static int ngocCa(ServerPlayer p) { return ngoc(p) + (ItemStack.isSameItemSameComponents(p.getOffhandItem(), new ItemStack(Items.EMERALD)) ? p.getOffhandItem().getCount() : 0); }

	// ---------- Dòng 8 ----------
	private void dong8() {
		String ma = "phong_kho_niem_phong";
		Dong d = new Dong("6A-8", ma);
		BlockPos k1 = o(0, 1, 8), k2 = o(8, 1, 8);
		phaNiem(d, ma, k1);
		d.lam(() -> dua(b2(), 0, 2, 8)); // người thứ hai đứng ngay trên rương
		d.nghi(75);
		d.lam(() -> {
			int roi = doRoi(k1);
			d.kiem("do trao ra, nguoi thu hai dung giua ma khong nhat duoc", roi > 0 && b2().getInventory().isEmpty(), roi + " chong tren san, B co " + b2().getInventory().getNonEquipmentItems().stream().filter(x -> !x.isEmpty()).count());
			dua(b2(), 10, 0);
			dua(a(), 0, 2, 8);
		});
		d.doi("nguoi pha niem nhat duoc", 60, () -> {
			doTheo(a(), k1);
			return !a().getInventory().isEmpty();
		});
		d.lam(() -> {
			d.kiem("nguoi pha niem nhat duoc do", !a().getInventory().isEmpty(), a().getInventory().getNonEquipmentItems().stream().filter(x -> !x.isEmpty()).map(x -> x.getCount() + " " + Mon2.ten(x)).toList());
			d.kiem("ruong goc con nguyen do", w.getBlockEntity(k1) instanceof RandomizableContainerBlockEntity r && r.getLootTable() != null, w.getBlockState(k1));
			bat(false, ma);
		});
		d.nghi(21);
		d.lam(() -> {
			d.kiem("tat khoa: trong mot giay cua sap, do tha ra bien mat", doRoi(k1) == 0, doRoi(k1));
			vaSan(true);
			a().getInventory().clearContent();
			bat(true, ma);
		});
		phaNiem(d, ma, k2);
		d.nghi(45);
		d.lam(() -> {
			int roi = doRoi(k2);
			if (!Guc.ep(a(), true)) {
				boQua("6A-8 (guc giua luot)", "khong lam nguoi gia guc duoc (thieu Hardcore Revival)");
				dua(a(), -15, -15); // đi xa thay cho gục
			}
			d.kiem("truoc khi guc co do tren san", roi > 0, roi + " chong");
		});
		d.nghi(25);
		d.lam(() -> {
			d.kiem("guc giua luot: cua sap, khong con do tren san", doRoi(k2) == 0, "guc " + Guc.dangGuc(a()) + ", con " + doRoi(k2));
			Guc.ep(a(), false);
		});
		d.don.add(() -> { if (a() != null) Guc.ep(a(), false); });
		d.het();
	}

	private void phaNiem(Dong d, String ma, BlockPos ruong) {
		int x = ruong.getX() - san.getX(), z = ruong.getZ() - san.getZ();
		d.lam(() -> {
			dat(ruong, Blocks.CHEST);
			((RandomizableContainerBlockEntity) w.getBlockEntity(ruong)).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
			dua(a(), x, z + 2);
			dua(b2(), 10, 0);
		});
		d.nghi(20);
		d.lam(() -> {
			a().setShiftKeyDown(true);
			InteractionResult kq = bamKhoi(a(), ruong, Direction.SOUTH);
			d.kiem("cui bam lan dau chi hoi lai", kq == InteractionResult.SUCCESS && !cc(ma).soTheGioi().toString().contains("/" + ruong.asLong()), kq);
		});
		d.nghi(14);
		d.lam(() -> {
			a().setShiftKeyDown(true);
			InteractionResult kq = bamKhoi(a(), ruong, Direction.SOUTH);
			a().setShiftKeyDown(false);
			d.kiem("bam lan hai pha niem", kq == InteractionResult.SUCCESS && cc(ma).soTheGioi().toString().contains("/" + ruong.asLong()), kq);
			dua(a(), x, z + 7); // còn trong tầm 12 khối của kho nhưng không vô tình nhặt mất đồ vừa trào ra
		});
	}

	private int doRoi(BlockPos tam) { return w.getEntitiesOfClass(ItemEntity.class, new AABB(tam).inflate(14)).size(); }

	/** Đồ văng mỗi món một nơi: đứng lên chính món gần nhất. */
	private void doTheo(ServerPlayer p, BlockPos tam) {
		w.getEntitiesOfClass(ItemEntity.class, new AABB(tam).inflate(14)).stream().findFirst().ifPresent(e -> p.teleportTo(w, e.getX(), e.getY(), e.getZ(), Set.of(), p.getYRot(), p.getXRot(), false));
	}

	// ---------- Dòng 9 ----------
	private void dong9() {
		String xuong = "xuong_gia_cong_theo_gio", day = "day_che_tao_lien_hoan", tram = "tram_sua_do";
		Dong d = new Dong("6A-9", xuong, day, tram);
		BlockPos ban = o(-10, 2, -10), da = o(-5, 1, -10);
		ItemStack dongTen = new ItemStack(Items.COPPER_INGOT, 9), satTen = new ItemStack(Items.IRON_INGOT, 3);
		dongTen.set(DataComponents.CUSTOM_NAME, Component.literal("Đồng kỷ niệm"));
		satTen.set(DataComponents.CUSTOM_NAME, Component.literal("Sắt kỷ niệm"));
		d.lam(() -> {
			for (int i = 0; i < 2; i++) {
				a().getInventory().add(new ItemStack(Items.COPPER_INGOT, 32));
				a().getInventory().add(new ItemStack(Items.COAL, 16));
			}
			a().getInventory().add(dongTen.copy());
			bam(a(), xuong, "me:dong");
			bam(a(), xuong, "me:dong");
			d.kiem("nhom hai lo, mon dat ten khong bi tru", CcXuongGiaCongTheoGio.doc(cc(xuong), a(), "xong1") > 0 && CcGiaThuMuaTheoCung.dem(a(), Items.COPPER_INGOT) == 0 && coDung(a(), dongTen), "con " + CcGiaThuMuaTheoCung.dem(a(), Items.COPPER_INGOT) + " dong tron");
			long som = System.currentTimeMillis() / 1000 + 2; // mẻ thật 20 phút: dời giờ xong về 2 giây nữa rồi thoát
			for (int i = 0; i < 2; i++) CcXuongGiaCongTheoGio.ghi(cc(xuong), a(), "xong" + i, som);
		});
		roi(d, TEN_A);
		d.nghi(60);
		vao(d, TEN_A);
		d.lam(() -> {
			long truoc = NguyenLieu.co(a(), "dong_an");
			bam(a(), xuong, "lay:0");
			bam(a(), xuong, "lay:1");
			long sau = NguyenLieu.co(a(), "dong_an");
			cc(xuong).moTrang(a());
			d.kiem("vao lai lay du hai me, moi me mot lan", sau - truoc == 6 && !bamThang(a(), xuong, "lay:0"), "+" + (sau - truoc) + " dong an");
			ghi("6A-9: me that dai 20 phut gio that, bai doi gio xong trong ho so nen khong thu viec cho du 20 phut");
			// dây chế tạo: bánh kem trả lại ba cái xô
			a().getInventory().clearContent();
			for (int y : new int[] {1, 3}) dat(o(-10, y, -10), Blocks.BARREL);
			dat(ban, Blocks.CRAFTER);
			Container mau = (Container) w.getBlockEntity(ban);
			var cong = List.of(Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT);
			for (int i = 0; i < 9; i++) mau.setItem(i, new ItemStack(cong.get(i)));
			dua(a(), -10, -7);
			nhin(a(), Vec3.atCenterOf(ban));
			bam(a(), day, "nhan");
			mau.clearContent();
			Container tren = CcTuyenGoongChoHangGiua.kho(w, ban.above()), duoi = CcTuyenGoongChoHangGiua.kho(w, ban.below());
			for (int i = 0; i < 3; i++) tren.setItem(i, new ItemStack(Items.MILK_BUCKET));
			tren.setItem(3, new ItemStack(Items.SUGAR, 2));
			tren.setItem(4, new ItemStack(Items.EGG));
			tren.setItem(5, new ItemStack(Items.WHEAT, 3));
			ItemStack trungTen = new ItemStack(Items.EGG);
			trungTen.set(DataComponents.CUSTOM_NAME, Component.literal("Trứng kỷ niệm"));
			tren.setItem(6, trungTen);
			for (int i = 0; i < 27; i++) duoi.setItem(i, new ItemStack(Items.DIRT, 64));
			String khoa = cacBan(day).keySet().stream().findFirst().orElseThrow(() -> new IllegalStateException("ban tu che khong nhan cong thuc"));
			bam(a(), day, "them:" + khoa);
		});
		d.doi("thung duoi day thi bao ly do", 220, () -> !lyDo(day).isEmpty());
		d.lam(() -> {
			Container tren = CcTuyenGoongChoHangGiua.kho(w, ban.above()), duoi = CcTuyenGoongChoHangGiua.kho(w, ban.below());
			d.kiem("thung duoi day: khong mat nguyen lieu nao", lyDo(day).contains("đầy") && dem(tren, Items.MILK_BUCKET) == 3 && dem(tren, Items.WHEAT) == 3, lyDo(day));
			for (int i = 0; i < 5; i++) duoi.setItem(i, ItemStack.EMPTY);
		});
		d.doi("lam xong mot me", 220, () -> dem(CcTuyenGoongChoHangGiua.kho(w, ban.below()), Items.CAKE) > 0);
		d.doi("me sau thieu nguyen lieu", 220, () -> lyDo(day).contains("thiếu"));
		d.lam(() -> {
			Container tren = CcTuyenGoongChoHangGiua.kho(w, ban.above()), duoi = CcTuyenGoongChoHangGiua.kho(w, ban.below());
			d.kiem("mot banh, tra du ba xo, khong lay trung dat ten", dem(duoi, Items.CAKE) == 1 && dem(duoi, Items.BUCKET) == 3 && dem(tren, Items.MILK_BUCKET) == 0 && dem(tren, Items.EGG) == 1,
				dem(duoi, Items.CAKE) + " banh, " + dem(duoi, Items.BUCKET) + " xo, " + dem(tren, Items.EGG) + " trung");
			// trạm sửa đồ
			dat(da, Blocks.GRINDSTONE.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
			dua(a(), -5, -8);
			ItemStack cup = new ItemStack(Items.IRON_PICKAXE);
			cup.setDamageValue(100);
			cam(a(), cup);
			a().getInventory().add(satTen.copy());
			a().getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
			a().setShiftKeyDown(true);
			InteractionResult kq = bamKhoi(a(), da, Direction.SOUTH);
			a().setShiftKeyDown(false);
			bam(a(), tram, "vl");
			d.kiem("gui cup mon bang hai sat, sat dat ten con nguyen", kq == InteractionResult.SUCCESS && a().getMainHandItem().isEmpty() && CcGiaThuMuaTheoCung.dem(a(), Items.IRON_INGOT) == 0 && coDung(a(), satTen), kq);
			a().awardStat(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME), 600); // nửa phút chơi
			bam(a(), tram, "lay:0");
			ItemStack ve = a().getInventory().getNonEquipmentItems().stream().filter(x -> x.is(Items.IRON_PICKAXE)).findFirst().orElse(ItemStack.EMPTY);
			d.kiem("lay som: sua duoc phan da lam, tra lai vat lieu thua", ve.getDamageValue() <= 60 && ve.getDamageValue() > 40 && CcGiaThuMuaTheoCung.dem(a(), Items.IRON_INGOT) == 1, "con mon " + ve.getDamageValue() + ", tra " + CcGiaThuMuaTheoCung.dem(a(), Items.IRON_INGOT) + " sat");
			cam(a(), new ItemStack(Items.STONE, 4));
			a().setShiftKeyDown(true);
			dat(da.south(), Blocks.AIR); // ghi ô để dọn
			bamKhoi(a(), da, Direction.SOUTH);
			a().setShiftKeyDown(false);
			d.kiem("cam khoi thi van dat duoc canh da mai", w.getBlockState(da.south()).is(Blocks.STONE) && a().getMainHandItem().getCount() == 3, w.getBlockState(da.south()));
		});
		d.het();
	}

	private static JsonObject cacBan(String ma) {
		JsonObject o = cc(ma).soTheGioi();
		return o.has("ban") ? o.getAsJsonObject("ban") : new JsonObject();
	}

	private static String lyDo(String ma) { return cacBan(ma).entrySet().iterator().next().getValue().getAsJsonObject().get("ket").getAsString(); }

	private static int dem(Container c, net.minecraft.world.item.Item m) {
		int n = 0;
		for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(m)) n += c.getItem(i).getCount();
		return n;
	}

	// ---------- Dòng 10 ----------
	private void dong10() {
		String sanh = "sanh_hoi_nang_cap", hoi = "huy_hoi";
		Dong d = new Dong("6A-10", sanh, hoi);
		String[] id = new String[1];
		d.lam(() -> {
			NguyenLieu.cong(a(), "tro_canh", 200);
			// sảnh riêng, trước khi vào hội
			for (int i = 0; i < 6; i++) bam(a(), sanh, "gop:lo:tro_canh");
			cam(a(), new ItemStack(Items.RAW_IRON, 64));
			dayTui(a(), 0);
			cc(sanh).tranGio(a(), "lo", 100, cc(sanh).nguyen("tran_lo", 128)); // còn 28 lượt nung, nên tay vẫn giữ quặng và túi vẫn đầy
			bam(a(), sanh, "dung:lo");
			d.kiem("nung khi tui day: 28 thoi thanh no, 36 quang con tren tay", no(a(), "minecraft:iron_ingot") == 28 && a().getMainHandItem().getCount() == 36, "no " + no(a(), "minecraft:iron_ingot") + ", tay " + a().getMainHandItem().getCount());
			boDat(a(), 1);
		});
		d.doi("tra no thoi sat", 210, () -> Qua2.soNo(a().getUUID()) == 0);
		d.lam(() -> {
			d.kiem("don mot o la nhan du 28 thoi", CcGiaThuMuaTheoCung.dem(a(), Items.IRON_INGOT) == 28, CcGiaThuMuaTheoCung.dem(a(), Items.IRON_INGOT));
			a().getInventory().clearContent();
			LenhChoi.chay(a(), "huyhoi ThuNghiem");
			id[0] = SoHoi.hoiCua(cc(hoi).soTheGioi(), a().getStringUUID());
			d.kiem("lap hoi bang lenh", !id[0].isEmpty() && hoiThu(hoi, id[0]).get("ten").getAsString().equals("ThuNghiem"), id[0]);
			bam(a(), hoi, "moi:" + b2().getStringUUID());
			bam(b2(), hoi, "nhan");
			d.kiem("moi va nhan loi: hoi co hai nguoi", hoiThu(hoi, id[0]).getAsJsonObject("tv").size() == 2, hoiThu(hoi, id[0]).get("tv"));
			for (int i = 0; i < 8; i++) bam(a(), hoi, "mau:" + i);
			d.kiem("doi mau hoi", hoiThu(hoi, id[0]).get("mau").getAsInt() == 7, hoiThu(hoi, id[0]).get("mau"));
			long truoc = NguyenLieu.co(a(), "tro_canh");
			bam(a(), hoi, "gui:tro_canh");
			long giua = NguyenLieu.co(a(), "tro_canh"), kho = hoiThu(hoi, id[0]).getAsJsonObject("kho").get("tro_canh").getAsLong();
			bam(a(), hoi, "rut:tro_canh");
			d.kiem("gui va rut kho hoi: khong mat, khong them", kho == truoc - giua && kho > 0 && NguyenLieu.co(a(), "tro_canh") == truoc, truoc + " roi " + giua + " roi " + NguyenLieu.co(a(), "tro_canh"));
			var hoa = new BannerPatternLayers.Builder().add(w.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).getOrThrow(BannerPatterns.CROSS), net.minecraft.world.item.DyeColor.RED).build();
			ItemStack co = mon("white_banner", 1);
			co.set(DataComponents.BANNER_PATTERNS, hoa);
			cam(a(), co);
			bam(a(), hoi, "co");
			cam(a(), mon("white_banner", 1));
			bam(a(), hoi, "in");
			d.kiem("in co hoi len co tron", hoa.equals(a().getMainHandItem().get(DataComponents.BANNER_PATTERNS)), a().getMainHandItem().get(DataComponents.BANNER_PATTERNS));
			bam(a(), hoi, "ra:" + b2().getStringUUID());
			boolean con = hoiThu(hoi, id[0]).getAsJsonObject("tv").has(b2().getStringUUID());
			bam(a(), hoi, "ra:" + b2().getStringUUID());
			d.kiem("moi ra phai bam hai lan", con && !hoiThu(hoi, id[0]).getAsJsonObject("tv").has(b2().getStringUUID()), hoiThu(hoi, id[0]).get("tv"));
		});
		roi(d, TEN_A);
		d.doi("so hoi xuong dia", 200, () -> soXuongDia(hoi));
		d.lam(() -> docLaiSo(hoi)); // từ đây in cờ, gửi kho, rời hội trên đúng sổ mà lần mở server sau đọc được
		vao(d, TEN_A);
		d.lam(() -> {
			cam(a(), mon("white_banner", 1));
			bam(a(), hoi, "in");
			d.kiem("thoat roi vao lai: co hoi con, in lai duoc", !a().getMainHandItem().getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty(), a().getMainHandItem().get(DataComponents.BANNER_PATTERNS));
			long truoc = NguyenLieu.co(a(), "tro_canh");
			bam(a(), hoi, "gui:tro_canh");
			bam(a(), hoi, "roi");
			bam(a(), hoi, "roi");
			d.kiem("nguoi cuoi roi hoi: hoi tan, do kho ve lai", !SoHoi.ds(cc(hoi).soTheGioi()).has(id[0]) && NguyenLieu.co(a(), "tro_canh") == truoc, truoc + " va " + NguyenLieu.co(a(), "tro_canh"));
			boQua("6A-10 (tat mo server that)", "bai khong tat duoc server; da doc lai so hoi tu tep tren dia roi in co, gui kho, roi hoi tren so ay");
		});
		d.het();
	}

	private static JsonObject hoiThu(String ma, String id) { return SoHoi.ds(cc(ma).soTheGioi()).getAsJsonObject(id); }

	// ---------- Dòng 11 ----------
	private void dong11() {
		String nha = "khoi_phuc_nha_sau_ton_hai", ct = "cong_truong_gop_khoi_theo";
		Dong d = new Dong("6A-11", nha, ct);
		BlockPos giua = o(-10, 1, 10);
		Map<BlockPos, BlockState> mau = new LinkedHashMap<>();
		Map<String, Integer> can = new TreeMap<>();
		int[] vong = {0};
		d.lam(() -> {
			dungNha(giua);
			for (BlockPos x : khoang(giua.offset(-5, -1, -5), giua.offset(5, 5, 5))) if (KhoiNha.vatLieu(w.getBlockState(x)) != null) mau.put(x, w.getBlockState(x));
			dua(a(), -10, 10);
			dua(b2(), 10, 0);
			bam(a(), nha, "chup");
			int co = nhaCua(nha).getAsJsonArray("ds").size();
			d.kiem("khai nha du moi khoi", co == mau.size(), co + " trong so, " + mau.size() + " tren san");
			dua(a(), -10, 1);
			no(-10, 1, 10, 3);
		});
		d.nghi(10); // khối mất chỗ bám còn rụng thêm ở nhịp sau
		d.lam(() -> {
			trenSan(ItemEntity.class).forEach(Entity::discard);
			long doNo = mau.entrySet().stream().filter(e -> khuyet(e.getKey(), e.getValue())).count();
			// tia nổ ngẫu nhiên có thể chừa lại vài khối: gỡ nốt để lần nào cũng phải dựng lại đủ cửa, giường, hoa, đuốc, thang
			mau.forEach((x, k) -> { if (!khuyet(x, k) && !k.is(Blocks.OAK_PLANKS) && !k.is(Blocks.SEA_LANTERN) && !k.is(Blocks.GRASS_BLOCK)) w.setBlock(x, Blocks.AIR.defaultBlockState(), CO); });
			mau.forEach((x, k) -> { if (khuyet(x, k) && KhoiNha.gia(k) > 0) can.merge(KhoiNha.vatLieu(k), KhoiNha.gia(k), Integer::sum); });
			long loai = mau.entrySet().stream().filter(e -> khuyet(e.getKey(), e.getValue())).map(e -> e.getValue().getBlock()).distinct().count();
			d.kiem("no lam khuyet nha", doNo > 0 && !can.isEmpty(), "no mat " + doNo + " khoi, can " + can + ", " + loai + " loai khoi");
			can.forEach((id, n) -> {
				for (int con = n; con > 0;) {
					ItemStack m = KhoiNha.mon(id);
					m.setCount(Math.min(con, m.getMaxStackSize()));
					con -= m.getCount();
					a().getInventory().add(m);
				}
			});
			dua(a(), -10, 3);
			bam(a(), nha, "nap");
			d.kiem("nap dung so nha can, tui het sach", a().getInventory().isEmpty(), KhoiNha.muc(nhaCua(nha), "kho"));
		});
		d.doi("dung lai tung dot", 1500, () -> {
			if (mau.entrySet().stream().noneMatch(e -> khuyet(e.getKey(), e.getValue()))) return true;
			if (vong[0]++ % 105 != 0) return false;
			try {
				bam(a(), nha, "dung");
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			return false;
		});
		d.nghi(10); // khối gắn tường mà sai thứ tự thì rụng ở nhịp sau
		d.lam(() -> {
			List<String> sai = mau.entrySet().stream().filter(e -> !w.getBlockState(e.getKey()).is(e.getValue().getBlock())).map(e -> e.getValue() + "").limit(5).toList();
			int du = KhoiNha.muc(nhaCua(nha), "kho").entrySet().stream().mapToInt(e -> e.getValue().getAsInt()).sum();
			d.kiem("cua, giuong, hoa, duoc tuong, thang dung lai du", sai.isEmpty(), (vong[0] / 105 + 1) + " lan bam, sai " + sai);
			d.kiem("khong khoi nao rung thanh do", trenSan(ItemEntity.class).isEmpty(), trenSan(ItemEntity.class).stream().map(e -> Mon2.ten(e.getItem())).toList());
			d.kiem("vat lieu tru dung bang so khoi dung", du == 0, "kho con " + du);
			vaSan(true);
			// công trường: mẫu ở (10, 0), chỗ xây ở (-4, 0)
			for (int i = 0; i < 4; i++) dat(o(9 + i, 1, 2), Blocks.OAK_PLANKS);
			dat(o(9, 2, 2), Blocks.OAK_STAIRS);
			dua(b2(), 0, -15);
			dua(a(), 10, 0);
			bam(a(), ct, "chup");
			dua(a(), -4, 0);
			bam(a(), ct, "dang");
			dua(b2(), -4, -2);
			b2().getInventory().add(new ItemStack(Items.OAK_PLANKS, 9));
			b2().getInventory().add(new ItemStack(Items.OAK_STAIRS, 2));
			bam(b2(), ct, "nap:" + a().getStringUUID());
			d.kiem("nguoi khac nap dung phan thieu", CcGiaThuMuaTheoCung.dem(b2(), Items.OAK_PLANKS) == 5 && CcGiaThuMuaTheoCung.dem(b2(), Items.OAK_STAIRS) == 1, "con " + CcGiaThuMuaTheoCung.dem(b2(), Items.OAK_PLANKS) + " van");
			bam(a(), ct, "lay:" + a().getStringUUID());
			d.kiem("chu lay ra dung so da nap", CcGiaThuMuaTheoCung.dem(a(), Items.OAK_PLANKS) == 4 && CcGiaThuMuaTheoCung.dem(a(), Items.OAK_STAIRS) == 1, CcGiaThuMuaTheoCung.dem(a(), Items.OAK_PLANKS) + " van");
			for (int i = 0; i < 4; i++) dat(o(-5 + i, 1, 2), Blocks.OAK_PLANKS);
			dat(o(-5, 2, 2), Blocks.OAK_STAIRS);
		});
		d.doi("xay du thi cong truong dong", 220, () -> KhoiNha.muc(cc(ct).soTheGioi(), "ct").isEmpty());
		d.lam(() -> ghi("6A-11: moi_lan dang la {} khoi moi luot (so doc luc mo server nen bai khong ha xuong duoc)", cc(nha).nguyen("moi_lan", 64)));
		d.het();
	}

	private boolean khuyet(BlockPos x, BlockState k) { return !w.getBlockState(x).is(k.getBlock()); }

	private JsonObject nhaCua(String ma) { return KhoiNha.muc(cc(ma).soTheGioi(), "nha").getAsJsonObject(a().getStringUUID()); }

	/** Nhà nhỏ quanh giữa: tường, cửa, giường, hoa hướng dương, đuốc tường, thang; mọi thứ nằm trong tầm nổ. */
	private void dungNha(BlockPos g) {
		for (int x = -3; x <= 3; x++) for (int y = 0; y < 3; y++) dat(g.offset(x, y, -3), Blocks.OAK_PLANKS);
		var cua = Blocks.OAK_DOOR.defaultBlockState();
		dat(g.offset(2, 0, 2), cua.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
		dat(g.offset(2, 1, 2), cua.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		var giuong = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("red_bed")).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
		dat(g.offset(-2, 0, 1), giuong.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
		dat(g.offset(-1, 0, 1), giuong.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
		dat(g.offset(-2, -1, -1), Blocks.GRASS_BLOCK);
		dat(g.offset(-2, 0, -1), Blocks.SUNFLOWER.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
		dat(g.offset(-2, 1, -1), Blocks.SUNFLOWER.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		dat(g.offset(0, 1, -2), Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		for (int y = 0; y < 2; y++) dat(g.offset(1, y, -2), Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
	}

	// ---------- Dòng 12 ----------
	private static final int COC_X = 15, COC_Z = 15;
	private int cocLuc = -1, cocTan = -1;
	private final List<BlockPos> coc = new ArrayList<>();

	private void dong12() {
		String ma = "tiep_suc_nguoi_vang";
		Dong d = new Dong("6A-12", ma);
		d.lam(() -> {
			NguyenLieu.cong(a(), "tro_canh", 12);
			bam(a(), ma, "gui:cs");
			d.kiem("gui goi cong su: tru 12 Tro Canh", NguyenLieu.co(a(), "tro_canh") == 0 && CcTiepSucNguoiVang.So.goi(cc(ma)).size() == 1, NguyenLieu.co(a(), "tro_canh"));
			dua(b2(), COC_X, COC_Z);
			boolean chan = !nut(b2(), ma).contains("nhan:1");
			cc(ma).moTrang(b2());
			d.kiem("chu goi con choi thi nguoi khac chua dung duoc", chan && !nut(b2(), ma).contains("nhan:1"), nut(b2(), ma));
			// bốn hướng: cọc ngắn hạn, dựng bằng đúng hàm của cơ chế
			List<String> sai = new ArrayList<>();
			for (Direction h : Direction.Plane.HORIZONTAL) {
				b2().setYRot(h.toYRot());
				int so = CcTiepSucNguoiVang.Coc.dung(b2(), 20);
				if (so != 3 || !viTriCoc(b2(), h).stream().allMatch(x -> w.getBlockState(x).is(Blocks.COBBLESTONE_WALL)) || b2().isInWall()) sai.add(h + ":" + so);
				KhoiTam.go(b2().getUUID());
			}
			d.kiem("ba coc hien dung cho o ca bon huong, nguoi dung khong ket", sai.isEmpty(), sai);
			Mob vat = quai(EntityTypes.HUSK, COC_X, COC_Z - 2, true);
			b2().setYRot(Direction.NORTH.toYRot());
			CcTiepSucNguoiVang.Coc.dung(b2(), 20);
			d.kiem("cho co con vat dung thi khong dung coc de len no", !vat.isInWall() && w.getBlockState(vat.blockPosition()).isAir(), w.getBlockState(vat.blockPosition()));
			KhoiTam.go(b2().getUUID());
			vat.discard();
		});
		roi(d, TEN_A);
		quaDia(d, ma);
		d.lam(() -> {
			b2().setYRot(Direction.WEST.toYRot());
			bam(b2(), ma, "nhan:1");
			coc.addAll(viTriCoc(b2(), Direction.WEST));
			cocLuc = Nhip2.tick();
			d.kiem("dung goi khi chu vang: ba coc dung, co mau giap", coc.stream().allMatch(x -> KhoiTam.la(w, x)) && b2().hasEffect(MobEffects.ABSORPTION) && !b2().isInWall(), coc.size() + " o");
			d.kiem("chu goi duoc ghi phan chia", CcTiepSucNguoiVang.So.cho(cc(ma)).entrySet().stream().mapToInt(e -> e.getValue().getAsInt()).sum() == 3, CcTiepSucNguoiVang.So.cho(cc(ma)));
			Nhip2.lap(1, 4000, i -> {
				if (coc.stream().anyMatch(x -> KhoiTam.la(w, x))) return true;
				cocTan = Nhip2.tick();
				return false;
			});
		});
		vao(d, TEN_A);
		quaDia(d, ma);
		d.lam(() -> {
			bam(a(), ma, "chia");
			d.kiem("chu goi vao lai nhan phan chia", NguyenLieu.co(a(), "tro_canh") == 3, NguyenLieu.co(a(), "tro_canh"));
		});
		d.het();
	}

	private void dong12Cuoi() {
		Dong d = new Dong("6A-12");
		d.doi("coc tan sau 180 giay", 4200, () -> cocLuc < 0 || cocTan >= 0);
		d.lam(() -> {
			if (cocLuc < 0) return; // phần đầu đã báo hỏng
			d.kiem("coc mat sau 180 giay, o ve nhu cu", Math.abs(cocTan - cocLuc - 3600) <= 30 && coc.stream().allMatch(x -> w.getBlockState(x).isAir()), (cocTan - cocLuc) + " tick");
			boQua("6A-12 (tat mo server)", "bai khong tat duoc server; goi va phan chia da qua so doc lai tu dia, coc la khoi tam nen di chung duong tra o da thu o dong 5");
		});
		d.het();
	}

	private static List<BlockPos> viTriCoc(ServerPlayer p, Direction h) {
		List<BlockPos> ra = new ArrayList<>();
		for (int[] x : CcTiepSucNguoiVang.Coc.o(h.getStepX(), h.getStepZ())) ra.add(p.blockPosition().offset(x[0], 0, x[1]));
		return ra;
	}

	// ---------- Dòng 13 ----------
	private void dong13() {
		String ma = "vet_tich_sau_tran";
		Dong d = new Dong("6A-13", ma);
		d.don.add(() -> {
			CongTac.dat("nd.boss", false);
			CongTac.dat("nd", false);
			// dòng hỏng giữa chừng: gỡ đài trước khi xoá sổ, kẻo đài tự tan sau rồi trả nước, đá vào chỗ đã dọn
			boVet(ma);
		});
		// rừng: tán lá trên đầu, boss thật
		d.lam(() -> {
			for (BlockPos x : khoang(o(-5, 6, -5), o(5, 6, 5))) dat(x, Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
			dua(a(), 12, 12);
			dua(b2(), 13, 12);
		});
		haBossThat(d, ma, "duoi tan la", o(0, 1, 0));
		donVet(d, ma, "rung", false);
		// biển và núi: phát lại đúng tin hạ boss ở chỗ dựng sẵn
		d.lam(() -> {
			vaSan(true);
			for (BlockPos x : khoang(o(-9, 1, -9), o(9, 5, 9))) dat(x, Math.max(Math.abs(x.getX() - san.getX()), Math.abs(x.getZ() - san.getZ())) == 9 ? Blocks.GLASS : Blocks.WATER);
			dua(a(), 12, 0);
			dua(b2(), 13, 0);
			phatHa(ma, Vec3.atBottomCenterOf(o(0, 2, 0)));
			d.kiem("duoi bien: dai dung ngay cho boss nga", vet(ma) != null && vet(ma).get("y").getAsInt() == san.getY() + 2, vet(ma));
		});
		donVet(d, ma, "bien", true);
		haBossThat(d, ma, "duoi bien", o(0, 2, 0));
		doiDai(d, ma, "duoi bien");
		d.lam(() -> {
			vaSan(true);
			datLai(a()); // mỗi giờ chơi chỉ nhận quà hai vết tích
			for (int y = 1; y <= 4; y++) for (BlockPos x : khoang(o(y - 10, y, y - 10), o(10 - y, y, 10 - y))) dat(x, Blocks.STONE);
			dua(a(), 12, 0);
			dua(b2(), 13, 0);
			phatHa(ma, Vec3.atBottomCenterOf(o(0, 9, 0)));
			d.kiem("tren nui, boss nga giua troi: dai moc o mat dat ngay duoi", vet(ma) != null && vet(ma).get("y").getAsInt() == san.getY() + 5, vet(ma));
		});
		donVet(d, ma, "nui", false);
		haBossThat(d, ma, "tren nui", o(0, 5, 0));
		doiDai(d, ma, "tren nui");
		d.het();
	}

	/** Một trận boss thật trên địa hình đang dựng: gọi ở cho, đánh tới chết, rồi xem đài có mọc đúng nơi nó ngã không. Vết tích để lại cho bước sau. */
	private void haBossThat(Dong d, String ma, String noi, BlockPos cho) {
		Vec3[] nga = new Vec3[1];
		int[] kq = {0, 0};
		d.lam(() -> {
			CongTac.dat("nd", true);
			CongTac.dat("nd.boss", true);
			boolean ra = Noi.boss.goi(BOSS, w, Vec3.atBottomCenterOf(cho), 0.05, 1, null, (ha, cong) -> kq[0] = ha ? 1 : 2);
			if (!ra) throw new IllegalStateException("khong goi duoc boss " + BOSS + " " + noi);
		});
		d.doi("ha boss that " + noi, 1800, () -> {
			for (Mob m : trenSan(Mob.class)) if (m.entityTags().contains("dqboss." + BOSS)) {
				if (kq[0] == 0) nga[0] = m.position();
				if (kq[1]++ % 11 == 0) danh(a(), m);
			}
			return kq[0] != 0;
		});
		d.lam(() -> {
			CongTac.dat("nd.boss", false);
			CongTac.dat("nd", false);
			JsonObject v = vet(ma);
			d.kiem(noi + ": ha duoc boss that va co mot vet tich", kq[0] == 1 && v != null, v);
			if (v == null || nga[0] == null) throw new IllegalStateException("khong co cho boss nga hay vet tich " + noi);
			d.kiem(noi + ": dai dung cho boss nga, khong phai cho nguoi danh", Math.hypot(v.get("x").getAsInt() + 0.5 - nga[0].x, v.get("z").getAsInt() + 0.5 - nga[0].z) <= 2,
				v.get("x") + " " + v.get("z") + ", boss " + BlockPos.containing(nga[0]).toShortString() + ", nguoi " + a().blockPosition().toShortString());
			BlockPos duoi = choVet(v).below();
			d.kiem(noi + ": chan dai cham dat hoac nam trong nuoc, khong lo lung", !w.getBlockState(duoi).canBeReplaced() || !w.getFluidState(duoi).isEmpty(), "y " + v.get("y") + ", duoi la " + w.getBlockState(duoi));
		});
	}

	/** Đài của trận boss thật ở biển, ở núi: chỉ cần thấy nó mọc. Không gọi trước donVet: chờ lâu thì cả hai người đều đã thả một đợt tàn dư, phép đếm ở đó sẽ sai. */
	private void doiDai(Dong d, String ma, String noi) {
		d.doi(noi + ": dai moc len", 130, () -> KhoiTam.la(w, choVet(vet(ma))));
		d.lam(() -> {
			d.kiem(noi + ": dai moc len dung cho", w.getBlockState(choVet(vet(ma))).is(Blocks.CHISELED_STONE_BRICKS), choVet(vet(ma)).toShortString());
			boVet(ma);
		});
	}

	private static BlockPos choVet(JsonObject v) { return new BlockPos(v.get("x").getAsInt(), v.get("y").getAsInt(), v.get("z").getAsInt()); }

	/** Bỏ vết tích còn lại của trận boss thật: gỡ đài trước rồi mới xoá dòng, như khi nó tan. */
	private void boVet(String ma) {
		if (!(cc(ma).soTheGioi().get("ds") instanceof JsonArray ds)) return;
		for (JsonElement v : ds) KhoiTam.go(new UUID(0x6363313039L, v.getAsJsonObject().get("id").getAsInt()));
		while (!ds.isEmpty()) ds.remove(0);
	}

	private static JsonObject vet(String ma) {
		return cc(ma).soTheGioi().get("ds") instanceof JsonArray ds && !ds.isEmpty() ? ds.get(ds.size() - 1).getAsJsonObject() : null;
	}

	/** Phát tin hạ boss cho mọi móc của dq2, kèm nơi ngã; không qua SuKien.bossHa để khỏi báo ra ngoài và ghi sổ của hệ cũ. */
	private void phatHa(String ma, Vec3 cho) throws ReflectiveOperationException {
		Field f = truong(SuKien.class, "noiHa");
		f.set(null, new SuKien.NoiHa(w, cho));
		try {
			for (Nhip2.BossHa h : List.copyOf(Nhip2.BOSS_HA)) h.chay(s, BOSS, Set.of(a().getUUID()), Set.of(), false);
		} finally {
			f.set(null, null);
		}
	}

	private List<Mob> tanDu(JsonObject v) {
		String the = "dq2.vt." + v.get("id").getAsInt();
		return trenSan(Mob.class).stream().filter(m -> m.isAlive() && m.entityTags().contains(the)).toList();
	}

	/** Chờ đài được đặt lại vài lượt, xem tàn dư ra, rồi dọn tới hết. */
	private void donVet(Dong d, String ma, String noi, boolean nuoc) {
		JsonObject[] v = new JsonObject[1];
		long[] tro = new long[1];
		int[] t = {0};
		d.lam(() -> {
			v[0] = vet(ma);
			if (v[0] == null) throw new IllegalStateException("khong co vet tich o " + noi);
			d.kiem(noi + ": vet tich moi con du so quai", v[0].get("con").getAsInt() == cc(ma).nguyen("so_quai", 8), v[0].get("con"));
			v[0].addProperty("con", 3); // mỗi người chỉ gọi 3 con mỗi 30 giây: rút còn một đợt cho kịp giờ
			tro[0] = NguyenLieu.co(a(), "tro_canh");
		});
		d.nghi(200);
		d.lam(() -> {
			BlockPos g = choVet(v[0]);
			d.kiem(noi + ": dai con dung sau nhieu luot dat lai", w.getBlockState(g).is(Blocks.CHISELED_STONE_BRICKS) && w.getBlockState(g.above()).is(Blocks.CHISELED_STONE_BRICKS) && w.getBlockState(g.above(2)).is(Blocks.SOUL_LANTERN), w.getBlockState(g) + ", " + w.getBlockState(g.above(2)));
			long den = trenSan(ItemEntity.class).stream().filter(e -> e.getItem().is(Items.SOUL_LANTERN)).count();
			d.kiem(noi + ": khong roi den hon", den == 0, den);
			List<Mob> ds = tanDu(v[0]);
			d.kiem(noi + ": tan du ra du mot dot", ds.size() == 3 && ds.stream().allMatch(m -> m.getType() == (nuoc ? EntityTypes.DROWNED : EntityTypes.HUSK)), ds.stream().map(m -> m.getType().toShortString()).toList());
			if (nuoc || ds.isEmpty()) return;
			Mob z = ds.getFirst().convertTo(EntityTypes.ZOMBIE, ConversionParams.single(ds.getFirst(), false, false), x -> {});
			d.kiem(noi + ": husk hoa zombie van la tan du", z != null && tanDu(v[0]).size() == ds.size() && tanDu(v[0]).contains(z), z == null ? "khong doi duoc" : z.entityTags());
		});
		d.doi(noi + ": don het tan du", 600, () -> {
			if (t[0]++ % 11 == 0) for (Mob m : tanDu(v[0])) danh(a(), m);
			return vet(ma) == null;
		});
		d.lam(() -> {
			BlockPos g = choVet(v[0]);
			d.kiem(noi + ": don xong thi dai mat, khong sot tan du", !KhoiTam.la(w, g) && !w.getBlockState(g).is(Blocks.CHISELED_STONE_BRICKS) && tanDu(v[0]).isEmpty(), w.getBlockState(g));
			d.kiem(noi + ": nguoi don nhan Tro Canh", NguyenLieu.co(a(), "tro_canh") >= tro[0] + cc(ma).nguyen("tro", 6), "+" + (NguyenLieu.co(a(), "tro_canh") - tro[0]));
		});
	}

	// ---------- Dòng 14 ----------
	private void dong14() {
		String ma = "tuong_chien_cong";
		Dong d = new Dong("6A-14", ma);
		d.lam(() -> {
			cam(a(), new ItemStack(Items.DIAMOND_SWORD));
			HoSo.ghiSo(a(), "raid2.tang", 1);
		});
		d.doi("dat moc thi chup dang", 150, () -> {
			JsonObject c = cc(ma).soTheGioi().getAsJsonObject("chup");
			return c != null && c.has(a().getStringUUID()) && c.getAsJsonObject(a().getStringUUID()).has("raid");
		});
		d.lam(() -> bam(a(), ma, "dung:raid"));
		d.nghi(3);
		d.lam(() -> {
			d.kiem("dung dung mot tuong, cam dung mon", tuong().size() == 1 && tuong().getFirst().getMainHandItem().is(Items.DIAMOND_SWORD), tuong().size());
			danh(b2(), tuong().getFirst());
			d.kiem("danh khong vo, khong roi do", tuong().size() == 1 && tuong().getFirst().isAlive() && trenSan(ItemEntity.class).isEmpty(), tuong().size());
			dua(a(), -8, 0);
		});
		d.nghi(105); // giữa hai lần dựng cách nhau 5 giây
		d.lam(() -> bam(a(), ma, "dung:raid"));
		d.nghi(3);
		quaDia(d, ma);
		d.lam(() -> {
			d.kiem("dung lai o cho khac: van chi mot tuong", tuong().size() == 1 && tuong().getFirst().blockPosition().getX() < san.getX() - 5, tuong().stream().map(e -> e.blockPosition().toShortString()).toList());
			JsonObject g = cc(ma).soTheGioi().getAsJsonObject("tuong").getAsJsonObject(a().getStringUUID()), that = g.deepCopy();
			g.addProperty("o", san.offset(3000, 0, 3000).asLong()); // như tượng đứng ở vùng chưa nạp
			g.addProperty("id", UUID.randomUUID().toString());
			bam(a(), ma, "do");
			d.kiem("cho cu chua nap thi khong do, so con nguyen", g.has("id") && tuong().size() == 1, g);
			that.entrySet().forEach(e -> g.add(e.getKey(), e.getValue()));
			bam(a(), ma, "do");
			d.kiem("do xong khong sot tuong, khong roi do", !g.has("id") && tuong().isEmpty() && trenSan(ItemEntity.class).isEmpty(), tuong().size());
			boQua("6A-14 (tat mo server that)", "bai khong tat duoc server; da do tuong bang so doc lai tu dia, con viec tuong luu theo chunk thi phai xem tay");
		});
		d.het();
	}

	private List<Mannequin> tuong() { return trenSan(Mannequin.class).stream().filter(e -> !e.isRemoved() && e.entityTags().contains("dq2.tuong")).toList(); }
}
