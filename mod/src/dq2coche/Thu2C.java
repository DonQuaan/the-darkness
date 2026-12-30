package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.Vung;
import dq2nen.loi.HoiChieu;
import dq2nen.loi.Json2;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.ManHinh;
import dqchung.TreoMay;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Bài tự kiểm trong game /dq20-thu-co-che-3: các dòng 28 tới 40 của bảng 6A (thế giới, công trình, việc chung, nhà cửa). Chỉ chạy trên máy thử.
 * Mỗi cơ chế một mục riêng: mục hỏng thì bỏ phần còn lại của mục ấy, các mục sau vẫn chạy. Trạng thái nằm trong một lượt chạy; biến tĩnh chỉ phục vụ phép đo tick.
 */
public final class Thu2C implements Goi2 {
	/** Lượt đang chạy, chỉ để nhận số đo tick; nhả khi bài xong. */
	private static LuotThu2C dang;
	/** Lúc tick đang chạy bắt đầu, nano giây. */
	private static long dauTick;

	@Override
	public void dangKy() {
		BaiThu2.dang("co-che-3", b -> {
			LuotThu2C luot = new LuotThu2C(b);
			dang = luot;
			b.don(() -> dang = null);
			luot.soan();
		});
		if (!BaiThu2.MAY_THU) return;
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> dang = null);
		// Sổ tickTimes của game chốt trước END_SERVER_TICK nên không thấy việc của Nhip2: đo từ đầu tick tới sau mọi việc cuối tick, chỉ ghi khi bài đang chạy
		Identifier cuoi = Identifier.fromNamespaceAndPath("thapdem", "thu_cc3_cuoi_tick");
		ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, cuoi);
		ServerTickEvents.END_SERVER_TICK.register(cuoi, s -> {
			if (dang != null) dang.ghiTick(System.nanoTime() - dauTick);
		});
	}
}

final class LuotThu2C {
	private static final String A = "ThuCc3A", B = "ThuCc3B";
	/** Nửa cạnh sân thử; sân lơ lửng nên không đụng đất của ai. */
	private static final int R = 24, CAO = 200;
	/** Bộ chạy máy thử coi log im quá 30 giây là bài đã xong, nên khi đợi lâu phải in một dòng sớm hơn nhiều. */
	private static final long IM_LANG = 8000;

	private final BaiThu2.Bai b;
	private final ServerLevel w;
	private final long dau = Util.getMillis();
	/** Mở đầu mọi khoá công trình bịa. Mỗi lượt một khoá riêng: số quái đã dọn nằm trong bộ nhớ của cơ chế tới khi tắt server, lượt chạy lại mà trùng khoá là sai. */
	private final String dot = "thu3c" + Long.toString(dau, 36) + "_";
	/** Thời gian trọn tick của 100 tick gần nhất, gồm cả việc chạy ở END_SERVER_TICK. */
	private final long[] tickNs = new long[100];
	private int soTick;
	/** Khối cũ của sân, và của đồ dựng riêng trong một mục. */
	private final Map<BlockPos, BlockState> sanCu = new LinkedHashMap<>(), tam = new LinkedHashMap<>();
	private final Map<String, Boolean> khoaCu = new LinkedHashMap<>();
	private final Map<String, JsonObject> soCu = new LinkedHashMap<>();
	private final List<BaiThu2.Viec> chinhLai = new ArrayList<>();
	private final Set<UUID> nguoiGia = new HashSet<>();
	private final Set<String> bo = new HashSet<>();
	/** Chỗ thử nằm ngoài sân (hầm, bệ ở xa), dọn thực thể chung với sân. */
	private final List<AABB> hopThem = new ArrayList<>();
	private BlockPos san;
	private String muc = "", so = "";
	private long lechGio, lucNoi;

	LuotThu2C(BaiThu2.Bai b) {
		this.b = b;
		w = b.s.overworld();
	}

	// ---------- Khung của bài ----------
	private void kiem(String m, String y, boolean dung, Object thay) {
		lucNoi = Util.getMillis();
		b.kiem(m + ": " + y, dung, thay);
	}

	private void noi(String loai, String s, String chu) {
		lucNoi = Util.getMillis();
		Khoi2.LOG.info("[Thu] {} {}: {}", loai, s, chu);
	}

	/** Bước của mục đang soạn: mục đã hỏng thì bỏ qua, ném lỗi thì chỉ mất mục này. */
	private void lam(BaiThu2.Viec v) {
		String m = muc;
		b.lam(() -> {
			if (!bo.contains(m)) chay(m, v);
		});
	}

	/** Bước dọn, chạy cả khi mục đã hỏng. */
	private void luon(BaiThu2.Viec v) {
		String m = muc;
		b.lam(() -> chay(m, v));
	}

	private void chay(String m, BaiThu2.Viec v) {
		try {
			v.chay();
		} catch (Exception | LinkageError e) {
			bo.add(m);
			kiem(m, "nem loi, bo phan con lai cua muc", false, e);
			Khoi2.LOG.error("[2.0] bai thu co-che-3, muc {}", m, e);
		}
	}

	/** Đợi tới khi đúng; quá hạn thì mục này hỏng nhưng cả bài vẫn đi tiếp. */
	private void cho(String y, int han, BooleanSupplier dung) {
		cho(y, han, true, dung);
	}

	/** batBuoc false: quá hạn thì chỉ thôi đợi, bước sau tự xét kết quả. */
	private void cho(String y, int han, boolean batBuoc, BooleanSupplier dung) {
		cho(y, han, batBuoc, dung, () -> "");
	}

	/** thay: tình trạng lúc quá hạn, in cùng dòng HONG để đọc log là biết vướng ở đâu. */
	private void cho(String y, int han, boolean batBuoc, BooleanSupplier dung, Supplier<String> thay) {
		String m = muc;
		int[] n = {0};
		b.doi(m + " " + y, han + 50, () -> {
			if (bo.contains(m)) return true;
			boolean[] ra = {false};
			chay(m, () -> ra[0] = dung.getAsBoolean());
			if (ra[0]) return true;
			++n[0];
			if (Util.getMillis() - lucNoi > IM_LANG) noi("dang doi", m, y + " (" + n[0] + "/" + han + " tick)");
			if (n[0] < han) return false;
			if (batBuoc) {
				String[] them = {""};
				chay(m, () -> them[0] = thay.get());
				kiem(m, "qua " + han + " tick ma chua thay: " + y, false, n[0] + (them[0].isEmpty() ? "" : ", " + them[0]));
				bo.add(m);
			}
			return true;
		});
	}

	/** Như cho, nhưng xin game chạy nhanh hết sức trong lúc đợi (lệnh tick sprint); game không cho thì đợi như thường. */
	private void choNhanh(String y, int han, BooleanSupplier dung) {
		choNhanh(y, han, true, dung);
	}

	private void choNhanh(String y, int han, boolean batBuoc, BooleanSupplier dung) {
		lam(() -> b.lenh("tick sprint " + han + "t"));
		cho(y, han, batBuoc, dung);
		luon(() -> b.lenh("tick sprint stop"));
	}

	private void nghi(int tick) {
		if (tick >= 40) {
			nghiNhanh(tick);
			return;
		}
		int[] n = {0};
		cho("nghi", tick + 5, () -> ++n[0] >= tick);
	}

	private void nghiNhanh(int tick) {
		int[] n = {0};
		choNhanh("nghi", tick + 5, () -> ++n[0] >= tick);
	}

	private void boQua(String ly) {
		String s = so;
		b.lam(() -> noi("BO QUA", s, ly));
	}

	private void ghiChu(String chu) {
		String s = so;
		b.lam(() -> noi("GHI CHU", s, chu));
	}

	private static KhungCoChe coChe(String ma) {
		return KhungCoChe.tatCa().stream().filter(k -> k.ma.equals(ma)).findFirst().orElseThrow(() -> new IllegalStateException("khong co co che " + ma));
	}

	private void bat(String khoa, boolean co) {
		khoaCu.putIfAbsent(khoa, Bat.co(khoa));
		CongTac.dat(khoa, co);
	}

	/** Mở một mục: hai người giả có mặt, sạch hồ sơ, sạch túi, giữa trưa, rồi bật đúng các công tắc của mục. */
	private void mo(String dong, String... khoa) {
		so = dong;
		muc = dong + " " + khoa[0].substring(khoa[0].indexOf('.') + 1);
		goiLai(A);
		goiLai(B);
		lam(() -> {
			gio(6000);
			sach(nguoi(A), 0, 0);
			sach(nguoi(B), 3, 0);
			for (String k : khoa) {
				if (k.startsWith("cc.")) trongSo("cc_" + coChe(k.substring(3)).ma);
				bat(k, true);
			}
		});
	}

	/** Khép mục: không cơ chế nào tự ngắt, trả công tắc, số chỉnh, khối, thực thể. */
	private void dong(String... khoa) {
		String m = muc;
		luon(() -> {
			b.lenh("tick sprint stop");
			for (String k : khoa) {
				CongTac.dat(k, true);
				if (k.startsWith("cc.")) kiem(m, "khong tu ngat vi loi: " + k, coChe(k.substring(3)).bat(), coChe(k.substring(3)).bat());
				CongTac.dat(k, false);
			}
			donMuc();
		});
	}

	/** Trả mọi thứ của một mục, việc làm sau trả trước; một việc lỗi không làm mất việc kế. */
	private void donMuc() {
		for (int i = chinhLai.size() - 1; i >= 0; i--) {
			try {
				chinhLai.get(i).chay();
			} catch (Exception | LinkageError e) {
				kiem("don", "mot viec tra lai bi loi", false, e);
				Khoi2.LOG.error("[2.0] bai thu co-che-3 tra lai loi", e);
			}
		}
		chinhLai.clear();
		traKhoi(tam);
		if (san != null) thucThe().forEach(Entity::discard);
		hopThem.clear();
	}

	/** Sửa một số của cơ chế trong lúc thử; chỉ có tác dụng với số được đọc lại mỗi lần dùng. */
	private void chinh(String ma, String ten, double v) {
		JsonObject o = coChe(ma).o.getAsJsonObject("so");
		var cu = o.get(ten);
		chinhLai.add(() -> {
			if (cu == null) o.remove(ten);
			else o.add(ten, cu);
		});
		o.addProperty(ten, v);
	}

	/** Cất sổ thế giới của một hệ rồi cho nó bắt đầu trống; trả nguyên ở phần dọn. */
	private void trongSo(String ma) {
		JsonObject o = SoTG.so(ma);
		if (soCu.putIfAbsent(ma, o.deepCopy()) == null) List.copyOf(o.keySet()).forEach(o::remove);
	}

	private static JsonObject soCua(String ma) {
		return SoTG.so("cc_" + ma);
	}

	private void goiLai(String ten) {
		luon(() -> {
			ServerPlayer p = b.nguoi(ten);
			if (p != null && !p.isAlive()) b.lenh("player " + ten + " kill");
		});
		int[] n = {0};
		cho(ten + " co mat", 500, () -> {
			ServerPlayer p = b.nguoi(ten);
			if (p == null && n[0]++ % 40 == 0) b.lenh("player " + ten + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			if (p == null || !p.isAlive() || p.tickCount < 70) return false; // người mới vào được miễn đòn vài giây
			if (Guc.dangGuc(p)) { // người thật hồi sinh thì mod gục gỡ cờ; người giả thoát rồi vào lại nên cờ còn trong hồ sơ, mọi nút sẽ bị từ chối
				Guc.ep(p, false);
				p.setHealth(p.getMaxHealth());
			}
			return true;
		});
	}

	/**
	 * Cho người giả chết thật, có phát sự kiện chết. Lệnh kill không làm được: lớp người giả của Carpet thay kill() bằng việc ngắt kết nối.
	 * out_of_world giết được cả người đang gục lẫn người chưa gục.
	 */
	private void chetThat(String ten) {
		ServerPlayer p = nguoi(ten);
		p.damageCooldownTime = 0;
		b.lenh("damage " + p.getStringUUID() + " 1000 minecraft:out_of_world");
	}

	private ServerPlayer nguoi(String ten) {
		ServerPlayer p = b.nguoi(ten);
		if (p == null) throw new IllegalStateException(ten + " khong co mat");
		return p;
	}

	private void sach(ServerPlayer p, int dx, int dz) throws ReflectiveOperationException {
		nguoiGia.add(p.getUUID());
		TreoMay.ep(p.getUUID(), false);
		if (Guc.dangGuc(p)) Guc.ep(p, false);
		if (p.containerMenu != p.inventoryMenu) p.closeContainer();
		p.stopRiding();
		p.setGameMode(GameType.SURVIVAL);
		p.setNoGravity(false);
		p.stopUsingItem();
		p.setShiftKeyDown(false);
		p.removeAllEffects();
		p.clearFire();
		p.getInventory().clearContent();
		p.setExperienceLevels(0);
		p.getFoodData().setFoodLevel(20);
		p.setAbsorptionAmount(0);
		p.setHealth(p.getMaxHealth());
		xoaHoSo(p);
		yenTran(p);
		hetHoi(p);
		if (san != null) dung(p, dx, dz);
	}

	// ---------- Đọc và chỉnh trạng thái trong lòng cơ chế ----------
	private static Field truong(Class<?> lop, String ten) throws ReflectiveOperationException {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static Object tinh(Class<?> lop, String ten) throws ReflectiveOperationException {
		return truong(lop, ten).get(null);
	}

	private static void xoaHoSo(ServerPlayer p) throws ReflectiveOperationException {
		((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
	}

	/** Như đã nghỉ đánh từ lâu, khỏi phải chờ 30 giây thật ở mỗi mục. */
	private static void yenTran(ServerPlayer p) throws ReflectiveOperationException {
		((Map<?, ?>) tinh(Nhip2.class, "DANH_LUC")).remove(p.getUUID());
	}

	/** Bỏ mọi hồi chiêu của một người giả; hồi của người khác giữ nguyên. */
	private static void hetHoi(ServerPlayer p) throws ReflectiveOperationException {
		var hoi = (Map<?, ?>) truong(HoiChieu.class, "toi").get(tinh(KhungCoChe.class, "HOI"));
		hoi.keySet().removeIf(k -> k.toString().endsWith(p.getUUID().toString()));
	}

	/**
	 * Đối tượng cơ chế đang chạy thật. Khung không giữ nó, nhưng các móc đã gắn có giữ: lần theo trường của từng móc cho tới khi gặp.
	 * Chỉ dùng để đẩy đồng hồ của cơ chế tới sát giờ, vì cach_tick được đọc một lần lúc mở server.
	 */
	private static <T> T tim(Class<T> lop) throws ReflectiveOperationException {
		Set<Object> da = Collections.newSetFromMap(new IdentityHashMap<>());
		List<Object> ds = new ArrayList<>();
		for (String t : List.of("NHIP", "NGUOI")) ds.addAll((Collection<?>) tinh(Nhip2.class, t));
		for (int i = 0; i < ds.size() && i < 20000; i++) {
			Object x = ds.get(i);
			if (lop.isInstance(x)) return lop.cast(x);
			for (Field f : x.getClass().getDeclaredFields()) {
				if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
				f.setAccessible(true);
				Object y = f.get(x);
				if (y != null && y.getClass().getName().startsWith("dq2") && da.add(y)) ds.add(y);
			}
		}
		throw new IllegalStateException("khong thay " + lop.getSimpleName() + " trong cac moc");
	}

	/** Đứng ở ô (dx, dz) của sân, mặt nhìn về phía nam. */
	private void dung(ServerPlayer p, double dx, double dz) {
		dungCao(p, dx, 1, dz);
	}

	private void dungCao(ServerPlayer p, double dx, double dy, double dz) {
		p.teleportTo(w, san.getX() + 0.5 + dx, san.getY() + dy, san.getZ() + 0.5 + dz, Set.of(), 0, 0, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.fallDistance = 0;
	}

	/** Dựng một bệ đá nhỏ ngoài sân rồi đưa người tới đó, để thử chuyện đi xa. */
	private void raBe(ServerPlayer p, int dx, int dz) {
		w.getChunk(o(dx, 0, dz));
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) dat(tam, o(dx + x, 0, dz + z), Blocks.STONE.defaultBlockState());
		dung(p, dx, dz);
	}

	private void khang(ServerPlayer p) {
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4)); // miễn hết sát thương thường
	}

	/**
	 * Cho đứng ngoài xem, giữ lơ lửng. PlayerAbilityLib (nằm trong arcananovum, nycto) trả lại cờ bay cũ mỗi lần đổi kiểu chơi, nên người đang sinh tồn mà
	 * sang xem thì server vẫn ghi là không bay. Người thật thì máy họ tự bật lại; người giả do server cho đi nên rơi xuyên đất xuống đáy thế giới rồi chết.
	 */
	private void anDi(String ten) {
		ServerPlayer p = nguoi(ten);
		p.setGameMode(GameType.SPECTATOR);
		p.setDeltaMovement(Vec3.ZERO);
		p.setNoGravity(true);
	}

	private void gio(long trongNgay) {
		long nay = w.getOverworldClockTime();
		themGio(Math.floorDiv(nay, 24000L) * 24000 + trongNgay - nay);
	}

	private void themGio(long them) {
		if (them == 0) return;
		b.lenh("time add " + them);
		lechGio += them;
	}

	private void lenhCua(String ten, String l) {
		b.lenh("execute as " + ten + " at " + ten + " run " + l);
	}

	private void trang(String ten, String ma) {
		lenhCua(ten, "so cc." + ma);
	}

	/** Bấm một nút của trang đang mở, đúng đường của người chơi: nút không có trên trang thì game từ chối. */
	private void bam(String ten, String ma, String nut) {
		try { // màn hình chỉ nhận 5 lần bấm mỗi giây thật; bài bấm dồn trong một tick nên phải đếm lại từ đầu, không thì lần thứ sáu bị bỏ mà không báo
			((Map<?, ?>) tinh(ManHinh.class, "NHIP")).remove(nguoi(ten).getUUID());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		lenhCua(ten, "dq bam so2.cc." + ma + " " + nut);
	}

	/** Mở lại trang rồi bấm. */
	private void moBam(String ten, String ma, String nut) {
		trang(ten, ma);
		bam(ten, ma, nut);
	}

	// ---------- Sân, khối, quái ----------
	private BlockPos o(int dx, int dy, int dz) {
		return san.offset(dx, dy, dz);
	}

	private void dat(Map<BlockPos, BlockState> so, BlockPos cho, BlockState s) {
		so.putIfAbsent(cho.immutable(), w.getBlockState(cho));
		w.setBlock(cho, s, 18);
	}

	private void dat(int dx, int dy, int dz, BlockState s) {
		dat(tam, o(dx, dy, dz), s);
	}

	private void traKhoi(Map<BlockPos, BlockState> so) {
		var ds = new ArrayList<>(so.entrySet());
		for (int i = ds.size() - 1; i >= 0; i--) w.setBlock(ds.get(i).getKey(), ds.get(i).getValue(), 18);
		so.clear();
	}

	private AABB hop() {
		return new AABB(san.getX() - R - 2, san.getY() - 8, san.getZ() - R - 2, san.getX() + R + 3, san.getY() + 30, san.getZ() + R + 3);
	}

	private List<Entity> thucThe() {
		List<Entity> ra = new ArrayList<>(w.getEntitiesOfClass(Entity.class, hop(), e -> !(e instanceof Player)));
		for (AABB h : hopThem) ra.addAll(w.getEntitiesOfClass(Entity.class, h, e -> !(e instanceof Player)));
		return ra;
	}

	private List<Mob> mang(String the) {
		return w.getEntitiesOfClass(Mob.class, hop(), m -> m.isAlive() && m.entityTags().contains(the));
	}

	private <T extends Mob> T quai(EntityType<T> loai, double dx, double dz, boolean coNao, double mau) {
		return quai(loai, new Vec3(san.getX() + 0.5 + dx, san.getY() + 1, san.getZ() + 0.5 + dz), coNao, mau);
	}

	/** Một con trơn: không hạng, không tên, không cháy nắng. */
	private <T extends Mob> T quai(EntityType<T> loai, Vec3 cho, boolean coNao, double mau) {
		T m = loai.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(cho.x, cho.y, cho.z, 180, 0);
		m.setNoAi(!coNao);
		m.setBaby(false);
		if (!w.addFreshEntity(m)) throw new IllegalStateException("khong tha duoc " + loai);
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.") || t.startsWith("dq2.")) m.removeTag(t);
		m.setCustomName(null);
		m.setCanPickUpLoot(false);
		if (m instanceof net.minecraft.world.entity.monster.Enemy) m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau);
		m.setHealth(m.getMaxHealth());
		return m;
	}

	/** Một đòn tay có chủ, đi qua đúng đường nhận đòn của game. */
	private void danh(String ten, Entity m, double st) {
		if (m instanceof LivingEntity l) l.damageCooldownTime = 0;
		b.lenh("damage " + m.getStringUUID() + " " + st + " minecraft:player_attack by " + ten);
	}

	private void ket(String ten, LivingEntity m) {
		m.setHealth(0.1F);
		danh(ten, m, 50);
	}

	/** Người này hạ liền so con quái thường ở ô (dx, dz). */
	private void haLoat(String ten, int soCon, double dx, double dz) {
		for (int i = 0; i < soCon; i++) ket(ten, quai(EntityTypes.HUSK, dx, dz, false, 20));
	}

	/** Quái đánh người; con số còn bị độ khó nhân, nên bài chỉ so với máu mất thật. */
	private void biDanh(Mob ke, ServerPlayer p, double st) {
		var a = ke.getAttribute(Attributes.ATTACK_DAMAGE);
		if (a != null) a.setBaseValue(st);
		p.damageCooldownTime = 0;
		b.lenh("damage " + p.getStringUUID() + " " + st + " minecraft:mob_attack by " + ke.getStringUUID());
	}

	/** Máu quái mất vì một đòn tay, tính từ lúc đầy máu. */
	private float matMau(String ten, LivingEntity m, double st) {
		m.setHealth(m.getMaxHealth());
		float truoc = m.getHealth();
		danh(ten, m, st);
		return truoc - m.getHealth();
	}

	/** Máu người mất vì một đòn quái, tính từ lúc đầy máu. */
	private float matMauNguoi(Mob ke, ServerPlayer p, double st) {
		p.setHealth(p.getMaxHealth());
		float truoc = p.getHealth();
		biDanh(ke, p, st);
		return truoc - p.getHealth();
	}

	private static boolean gan(double x, double y, double lech) {
		return Math.abs(x - y) <= lech;
	}

	private static String tron(double v) {
		return String.format(java.util.Locale.ROOT, "%.3f", v);
	}

	private static long nl(ServerPlayer p, String ma) {
		return NguyenLieu.co(p, ma);
	}

	private static long hs(ServerPlayer p, String ma, String duoi) {
		return HoSo.docSo(p, Mon2.khoa("cc." + ma + "." + duoi));
	}

	private static void ghi(ServerPlayer p, String ma, String duoi, long v) {
		HoSo.ghiSo(p, Mon2.khoa("cc." + ma + "." + duoi), v);
	}

	private static String chu(ServerPlayer p, String ma, String duoi) {
		return HoSo.docChu(p, Mon2.khoa("cc." + ma + "." + duoi));
	}

	private static void ghiChu(ServerPlayer p, String ma, String duoi, String v) {
		HoSo.ghiChu(p, Mon2.khoa("cc." + ma + "." + duoi), v);
	}

	/** Đã nhận mấy suất trong giờ chơi này của một trần. */
	private static long daNhan(ServerPlayer p, String ma, String ten) {
		return hs(p, ma, "tg." + ten) % 1_000_000;
	}

	private static Item mon(String ma) {
		Item m = BuiltInRegistries.ITEM.getValue(Identifier.parse(ma));
		if (m == Items.AIR) throw new IllegalStateException("khong co mon " + ma);
		return m;
	}

	private static int dem(ServerPlayer p, Item m) {
		return p.getInventory().countItem(m);
	}

	private static void cam(ServerPlayer p, ItemStack s) {
		p.setItemInHand(InteractionHand.MAIN_HAND, s);
	}

	private static void dayTui(ServerPlayer p) {
		for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
	}

	private static BlockState khoi(String ma) {
		Block k = BuiltInRegistries.BLOCK.getValue(Identifier.parse(ma));
		if (k == Blocks.AIR) throw new IllegalStateException("khong co khoi " + ma);
		return k.defaultBlockState();
	}

	/** Bấm chuột phải vào khối bằng món đang cầm. */
	private InteractionResult bamKhoi(String ten, BlockPos cho, boolean ngoi) {
		ServerPlayer p = nguoi(ten);
		p.setShiftKeyDown(ngoi);
		InteractionResult r = p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(cho), Direction.UP, cho, false));
		p.setShiftKeyDown(false);
		return r;
	}

	private InteractionResult dungMon(ServerPlayer p, boolean ngoi) {
		p.setShiftKeyDown(ngoi);
		InteractionResult r = p.gameMode.useItem(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND);
		p.setShiftKeyDown(false);
		return r;
	}

	private ItemStack cuoc(boolean luaCham) {
		ItemStack s = new ItemStack(Items.NETHERITE_PICKAXE);
		if (luaCham) s.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
		return s;
	}

	/** Đặt rồi đập liền soLan khối ở cùng một chỗ, đúng đường đào của người chơi. */
	private void dap(String ten, BlockPos cho, BlockState k, int soLan) {
		ServerPlayer p = nguoi(ten);
		for (int i = 0; i < soLan; i++) {
			dat(tam, cho, k);
			for (int lan = 0; !p.gameMode.destroyBlock(cho); lan++) {
				if (lan >= 5 || !dutVanMay(cho)) throw new IllegalStateException("khong dap duoc " + k + ", o do dang la " + w.getBlockState(cho) + ", tay cam " + p.getMainHandItem());
				dat(tam, cho, k);
			}
		}
	}

	/**
	 * Mod LittleJoys: mỗi lần đập quặng có chừng 1 % mở một lượt «gold rush», trong mấy giây khối ấy đập không vỡ mà cứ nhả đồ.
	 * Khối chưa vỡ thì không phải một lần đào, nên khép lượt ấy rồi đập lại cho đủ số khối. false khi khối không vỡ vì lẽ khác.
	 */
	private boolean dutVanMay(BlockPos cho) {
		try {
			var ds = (com.google.common.collect.Table<?, ?, ?>) tinh(Class.forName("net.blay09.mods.littlejoys.handler.GoldRushHandler"), "activeGoldRushes");
			if (ds.remove(w.dimension(), cho) == null) return false;
		} catch (ReflectiveOperationException e) {
			return false; // máy không cài mod ấy
		}
		noi("GHI CHU", "dap quang", "LittleJoys mo gold rush o " + w.getBlockState(cho).getBlock() + ", bai khep lai roi dap tiep");
		return true;
	}

	/** Đổi quần xã một ô vuông quanh giua (nửa cạnh r) cho hết mục, trả lại đúng quần xã cũ của từng khối khi dọn. */
	private void quanXa(BlockPos giua, int r, String ma) {
		BlockPos tu = new BlockPos(giua.getX() - r, giua.getY() - 6, giua.getZ() - r), den = giua.offset(r, 6, r);
		Map<Long, Holder<Biome>> cu = new HashMap<>();
		Map<Long, ChunkAccess> chunk = new LinkedHashMap<>();
		for (int x = tu.getX() >> 4; x <= den.getX() >> 4; x++) for (int z = tu.getZ() >> 4; z <= den.getZ() >> 4; z++) chunk.put(new ChunkPos(x, z).pack(), w.getChunk(x, z));
		for (BlockPos q : BlockPos.betweenClosed(tu, den)) cu.put(q.asLong(), w.getBiome(q));
		chinhLai.add(() -> {
			chunk.values().forEach(c -> {
				c.fillBiomes((x, y, z) -> {
					Holder<Biome> truoc = cu.get(BlockPos.asLong(x, y, z));
					return truoc != null ? truoc : c.getBiome(x, y, z);
				});
				c.markUnsaved();
			});
			w.getChunkSource().chunkMap.resendBiomesForChunks(new ArrayList<>(chunk.values()));
		});
		// chia dải theo trục x: một lệnh fillbiome chỉ được đổi 32768 khối
		for (int x = tu.getX(); x <= den.getX(); x += 32) b.lenh("fillbiome " + x + " " + tu.getY() + " " + tu.getZ() + " " + Math.min(x + 31, den.getX()) + " " + den.getY() + " " + den.getZ() + " " + ma);
	}

	/** Đổi thời tiết cho mục này; dọn thì trả về như trước. */
	private void troi(String loai) {
		String cu = w.isThundering() ? "thunder" : w.isRaining() ? "rain" : "clear";
		chinhLai.add(() -> b.lenh("weather " + cu));
		b.lenh("weather " + loai + " 100000");
	}

	/** Phát tin hạ boss cho các hệ 2.0 mà không gọi boss thật: nơi hạ lấy theo người vừa đánh. */
	private void tinHaBoss(String ma, ServerPlayer... ai) {
		Set<UUID> u = new HashSet<>();
		for (ServerPlayer p : ai) u.add(p.getUUID());
		for (Nhip2.BossHa f : Nhip2.BOSS_HA) f.chay(b.s, ma, u, Set.of(), false);
	}

	private static String maBoss() {
		return Kho2.mot("boss", "phe_tich_phu_huyet") != null ? "phe_tich_phu_huyet"
			: Kho2.tatCa("boss").entrySet().stream().filter(e -> !Json2.co(e.getValue(), "nhap", false)).map(Map.Entry::getKey).findFirst().orElseThrow();
	}

	/** Con quái thường mang thẻ boss; gắn sau khi vào thế giới, để sổ trận không coi là boss sót. */
	private Mob bossGia(double dx, double dz, String ma) {
		Mob m = quai(EntityTypes.HUSK, dx, dz, false, 1000);
		m.addTag("dqboss");
		m.addTag("dqboss." + ma);
		return m;
	}

	/** Mã một công trình thật thuộc kiểu này. */
	private static String congTrinh(String kieu) {
		return Kho2.tatCa("congtrinh").entrySet().stream().filter(e -> !Json2.co(e.getValue(), "nhap", false) && Json2.chu(e.getValue(), "kieu", "").equals(kieu)).map(Map.Entry::getKey).sorted().findFirst()
			.orElseThrow(() -> new IllegalStateException("khong co cong trinh kieu " + kieu));
	}

	private BoundingBox hopCongTrinh(int x1, int x2) {
		return new BoundingBox(san.getX() + x1, san.getY() - 1, san.getZ() - 12, san.getX() + x2, san.getY() + 10, san.getZ() + 12);
	}

	/** Báo người này vừa bước vào một công trình 2.0; đúng tin mà hệ công trình phát ở Miền Thắp Đêm. */
	private void vao(String ten, String ma, BoundingBox hop, String khoa) {
		for (Noi.OCongTrinh f : Noi.VAO_CONG_TRINH) f.chay(nguoi(ten), ma, hop, 0, khoa);
	}

	private void ra(String ten, String ma, BoundingBox hop, String khoa) {
		for (Noi.OCongTrinh f : Noi.RA_CONG_TRINH) f.chay(nguoi(ten), ma, hop, 0, khoa);
	}

	/** Ghi vào chunk một công trình của game phủ giữa sân (hộp 21 x 15 x 21), để cơ chế tìm công trình thấy nó như thật. Trả khoá của công trình. */
	private String congTrinhGia(Predicate<String> hop) {
		Structure loai = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Identifier.parse("minecraft:desert_pyramid"))).value();
		DesertPyramidPiece manh = new DesertPyramidPiece(w.getRandom(), san.getX() - 10, san.getZ() - 10);
		manh.move(0, san.getY() - manh.getBoundingBox().minY(), 0);
		BoundingBox h = manh.getBoundingBox();
		ChunkPos giua = ChunkPos.containing(san);
		for (int i = 0; i < 81; i++) {
			ChunkPos goc = new ChunkPos(ChunkPos.getX(giua.pack()) + i % 9 - 4, ChunkPos.getZ(giua.pack()) + i / 9 - 4);
			String khoa = w.dimension().identifier() + "@" + goc.pack();
			var c = w.getChunkSource().getChunkNow(ChunkPos.getX(goc.pack()), ChunkPos.getZ(goc.pack()));
			if (c == null || c.getStartForStructure(loai) != null || !hop.test(khoa)) continue;
			var dauCu = new HashMap<>(c.getAllStarts());
			chinhLai.add(() -> c.setAllStarts(dauCu));
			c.setStartForStructure(loai, new StructureStart(loai, goc, 0, new PiecesContainer(List.of(manh))));
			for (int x = h.minX() >> 4; x <= h.maxX() >> 4; x++) for (int z = h.minZ() >> 4; z <= h.maxZ() >> 4; z++) {
				var d = w.getChunk(x, z);
				Map<Structure, LongSet> cu = new HashMap<>();
				d.getAllReferences().forEach((k, v) -> cu.put(k, new LongOpenHashSet(v)));
				chinhLai.add(() -> d.setAllReferences(cu));
				d.addReferenceForStructure(loai, goc.pack());
			}
			return khoa;
		}
		throw new IllegalStateException("khong tim duoc chunk hop khoa");
	}

	// ---------- Soạn bài ----------
	void soan() {
		lucNoi = Util.getMillis();
		b.don(this::donHet);
		muc = "san";
		so = "san";
		lam(() -> {
			for (String k : List.of("cc", "so2", "nd")) bat(k, true); // khoá cha phải bật rồi mới đọc được trạng thái thật của khoá con
			for (KhungCoChe k : KhungCoChe.tatCa()) if (Bat.co("cc." + k.ma)) bat("cc." + k.ma, false);
			for (String k : List.of("nd.boss", "nd.quai", "nd.vukhi", "nd.congcu", "nd.congtrinh")) bat(k, false);
			if (!w.getGameRules().get(GameRules.SPAWN_MOBS)) {
				b.lenh("gamerule spawn_mobs true");
				b.don(() -> b.lenh("gamerule spawn_mobs false"));
			}
			kiem("san", "the gioi khong o do kho yen binh", w.getDifficulty() != Difficulty.PEACEFUL, w.getDifficulty());
		});
		b.goiNguoi(A);
		b.goiNguoi(B);
		timSan();
		dong28();
		dong29();
		dong30();
		dong31();
		dong32();
		dong33();
		dong34();
		dong35();
		dong36();
		dong37();
		dong38();
		dong39();
		dong40();
		muc = "cuoi";
		lam(() -> {
			kiem("cuoi", "khong he nao hong luc mo", Khoi2.HONG.isEmpty(), Khoi2.HONG);
			long giay = (Util.getMillis() - dau) / 1000;
			kiem("cuoi", "ca bai duoi 10 phut", giay < 600, giay + " giay");
		});
	}

	/** Tìm chỗ xa nhà người chơi rồi dựng sân đá có tường chắn vô hình. */
	private void timSan() {
		BlockPos sinh = w.getRespawnData().pos();
		int[][] thu = {{900, 900}, {-900, 900}, {900, -900}, {-900, -900}}; // xa sân của hai phần kia
		int[] i = {0};
		lam(() -> {
			for (String t : List.of(A, B)) anDi(t);
			san = new BlockPos(sinh.getX() + thu[0][0], CAO, sinh.getZ() + thu[0][1]);
			dung(nguoi(A), 0, 0);
		});
		cho("bai trong xa nha", 2400, () -> {
			if (!w.isPositionEntityTicking(o(-R, 0, -R)) || !w.isPositionEntityTicking(o(R, 0, R))) return false;
			String nha = BossApi.ganNha(w, san, 48);
			if (nha == null) return true;
			noi("GHI CHU", "san", "cho " + san.toShortString() + " khong dung duoc: " + nha);
			if (++i[0] >= thu.length) throw new IllegalStateException("khong tim duoc bai trong: " + nha);
			san = new BlockPos(sinh.getX() + thu[i[0]][0], CAO, sinh.getZ() + thu[i[0]][1]);
			dung(nguoi(A), 0, 0);
			return false;
		});
		int[] x = {-R};
		cho("dung san", 200, () -> {
			for (int z = -R; z <= R; z++) {
				dat(sanCu, o(x[0], 0, z), Blocks.STONE.defaultBlockState());
				if (Math.abs(x[0]) == R || Math.abs(z) == R) for (int y = 1; y <= 5; y++) dat(sanCu, o(x[0], y, z), Blocks.BARRIER.defaultBlockState());
			}
			return ++x[0] > R;
		});
		// hai người đứng xem suốt lúc đợi sân: ai mất tích ở đây là có thứ giết được người đang xem. Gọi lại để một người vắng không kéo đổ mọi mục sau
		lam(() -> kiem("san", "hai nguoi gia con nguyen sau luc doi san", b.nguoi(A) != null && b.nguoi(B) != null, "A " + (b.nguoi(A) != null) + ", B " + (b.nguoi(B) != null)));
		goiLai(A);
		goiLai(B);
		lam(() -> {
			sach(nguoi(A), 0, 0);
			sach(nguoi(B), 3, 0);
			kiem("san", "da dung san", w.getBlockState(o(0, 0, 0)).is(Blocks.STONE), san.toShortString() + ", " + sanCu.size() + " khoi, vung " + Vung.cua(w, o(0, 1, 0)));
		});
		luon(() -> {
			if (!bo.contains("san")) return;
			san = null;
			throw new IllegalStateException("khong co san thi khong thu duoc muc nao");
		});
	}

	/** Phần dọn cuối: chạy cả khi bài đứt giữa chừng. Mỗi việc tự chịu lỗi của mình để việc sau vẫn chạy. */
	private void donHet() {
		List<BaiThu2.Viec> ds = new ArrayList<>();
		ds.add(() -> b.lenh("tick sprint stop"));
		ds.add(this::donMuc);
		ds.add(() -> {
			for (UUID u : nguoiGia) if (b.s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) {
				sach(p, 0, 0);
				p.setGameMode(GameType.SPECTATOR); // sân sắp mất, đừng để rơi chết trước khi thoát
				xoaHoSo(p);
			}
		});
		ds.add(() -> soCu.forEach((ma, cu) -> {
			JsonObject o = SoTG.so(ma);
			List.copyOf(o.keySet()).forEach(o::remove);
			cu.entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
			SoTG.ghi(ma);
		}));
		ds.add(() -> {
			for (String ma : List.of("qua", "boss_goi")) for (UUID u : nguoiGia) if (SoTG.so(ma).remove(u.toString()) != null) SoTG.ghi(ma);
			JsonObject viec = SoTG.so("ctviec");
			if (viec.keySet().removeIf(k -> k.startsWith("thu3c"))) SoTG.ghi("ctviec");
		});
		ds.add(() -> traKhoi(sanCu));
		ds.add(() -> b.lenh("time add " + -lechGio));
		ds.add(() -> {
			List<String> khoa = new ArrayList<>(khoaCu.keySet());
			for (int i = khoa.size() - 1; i >= 0; i--) CongTac.dat(khoa.get(i), khoaCu.get(khoa.get(i))); // khoá con trước, khoá cha sau
		});
		ds.add(() -> Nhip2.sau(40, this::donTep));
		for (BaiThu2.Viec v : ds) {
			try {
				v.chay();
			} catch (Exception | LinkageError e) {
				b.kiem("don: mot viec don bi loi", false, e);
				Khoi2.LOG.error("[2.0] bai thu co-che-3 don loi", e);
			}
		}
	}

	/** Người giả đã thoát hẳn: bỏ dòng tóm tắt và bản sao hồ sơ của họ. */
	private void donTep() {
		Path goc = b.s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
		for (UUID u : nguoiGia) {
			TreoMay.ep(u, null);
			try {
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(u);
				for (String t : List.of("ban-sao/", "xuat/")) Files.deleteIfExists(goc.resolve(t + u + ".json")); // CHO-PHEP: tệp của người giả, chỉ trên máy thử
			} catch (ReflectiveOperationException | java.io.IOException e) {
				Khoi2.LOG.error("[2.0] bai thu co-che-3 khong xoa duoc ho so nguoi gia {}", u, e);
			}
		}
	}

	// ---------- Dòng 28: chúa vùng ----------
	private static final String CHUA = "chua_vung_song_ngoai_san", THE_CHUA = "dq2.chuavung";

	/** Đợi một chúa vùng tự ra rồi đưa vào sân; ba lượt không ra được (quanh sân toàn nước, chỗ có người ở) thì dựng đúng con ấy ngay trong sân. */
	private void coChua(Mob[] x, boolean[] khoRa) {
		lam(() -> b.lenh("tick sprint 2000t"));
		cho("chua vung ra dong", 1900, false, () -> khoRa[0] || soCua(CHUA).has("id"));
		luon(() -> b.lenh("tick sprint stop"));
		lam(() -> {
			JsonObject s = soCua(CHUA);
			if (!s.has("id")) {
				if (!khoRa[0]) noi("BO QUA", "6A-28", "chua vung tu ra dong: quanh san khong co cho dat kho hop le sau ba luot, bai tu dung con chua va so cua no");
				khoRa[0] = true;
				Mob m = quai(EntityTypes.HUSK, 8, 8, true, 150);
				m.addTag(THE_CHUA);
				m.setPersistenceRequired();
				s.addProperty("id", m.getStringUUID());
				s.addProperty("vung", Vung.cua(w, m.blockPosition()));
				s.addProperty("cuoi", m.blockPosition().asLong());
			}
			x[0] = (Mob) w.getEntity(UUID.fromString(s.get("id").getAsString()));
			if (x[0] == null) throw new IllegalStateException("so ghi co chua vung ma khong thay no");
			String cho = x[0].blockPosition().toShortString();
			x[0].teleportTo(san.getX() + 8.5, san.getY() + 1, san.getZ() + 8.5);
			s.addProperty("tam", o(8, 1, 8).asLong());
			s.addProperty("cuoi", o(8, 1, 8).asLong());
			s.addProperty("kho", 10);
			kiem("6A-28 " + CHUA, "chua vung hien ra, 150 mau, khong ket", x[0].getMaxHealth() == 150 && x[0].isAlive() && !x[0].isInWall(), x[0].getName().getString() + " o " + cho + ", mau " + x[0].getMaxHealth());
		});
	}

	private void dong28() {
		mo("6A-28", "cc." + CHUA);
		String m = muc;
		Mob[] x = new Mob[2];
		boolean[] khoRa = {false};
		long[] tro = new long[1];
		lam(() -> {
			khang(nguoi(A));
			anDi(B);
			chinhLai.add(() -> { // bài đứt giữa chừng thì con chúa ở ngoài sân cũng phải đi theo
				JsonObject s = soCua(CHUA);
				if (s.has("id") && w.getEntity(UUID.fromString(s.get("id").getAsString())) instanceof Mob c) c.discard();
				s.remove("id");
			});
			chinh(CHUA, "ti_le", 1);
			chinh(CHUA, "nghi_tick", 0);
		});
		coChua(x, khoRa);
		lam(() -> {
			var soi = quai(EntityTypes.WOLF, 6, 8, false, 20);
			soi.tame(nguoi(A));
			x[0].setHealth(0.1F);
			x[0].damageCooldownTime = 0;
			b.lenh("damage " + x[0].getStringUUID() + " 50 minecraft:mob_attack by " + soi.getStringUUID());
		});
		nghi(4);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "soi cua minh ket lieu: van co thuong (kho 10: 40 Tro Canh, 2 Dong An)", !x[0].isAlive() && nl(p, "tro_canh") == 40 && nl(p, "dong_an") == 2, "tro " + nl(p, "tro_canh") + ", dong an " + nl(p, "dong_an"));
		});
		coChua(x, khoRa);
		lam(() -> {
			tro[0] = nl(nguoi(A), "tro_canh");
			danh(A, x[0], 1);
			x[0].setHealth(0.1F);
			x[0].damageCooldownTime = 0;
			b.lenh("damage " + x[0].getStringUUID() + " 50 minecraft:on_fire");
		});
		nghi(4);
		lam(() -> kiem(m, "danh roi de lua ket lieu: van co thuong", !x[0].isAlive() && nl(nguoi(A), "tro_canh") - tro[0] == 40, "them " + (nl(nguoi(A), "tro_canh") - tro[0]) + " Tro Canh"));
		coChua(x, khoRa);
		lam(() -> chinh(CHUA, "ti_le", 0)); // sổ mà quên con này sau khi đổi dạng thì cũng đừng gọi thêm con khác ngoài đồng
		lam(() -> { // bể sâu bốn ô, thành cao hơn đầu nó để không trèo ra được
			for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 1; y <= 5; y++)
				dat(-10 + dx, y, -10 + dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? Blocks.STONE.defaultBlockState() : y <= 4 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
			x[0].teleportTo(san.getX() - 9.5, san.getY() + 1, san.getZ() - 9.5);
			if (x[0] instanceof Zombie z) z.setInWaterTime(590); // như đã ngập gần nửa phút, để khỏi chờ
			x[0].setHealth(75);
		});
		choNhanh("ngap nuoc thi doi dang", 900, () -> mang(THE_CHUA).stream().anyMatch(e -> e.getType() != EntityTypes.HUSK));
		lam(() -> {
			x[1] = mang(THE_CHUA).stream().filter(e -> e.getType() != EntityTypes.HUSK).findFirst().orElseThrow();
			x[1].teleportTo(san.getX() + 8.5, san.getY() + 1, san.getZ() + 8.5);
			kiem(m, "vao nuoc: doi dang, van mang the chua vung, khong ket", x[1].entityTags().contains(THE_CHUA) && !x[1].isInWall(), x[1].getType() + ", mau toi da " + x[1].getMaxHealth());
			kiem(m, "doi dang xong van du suc chua vung (150 mau, to 1,5 lan)", x[1].getMaxHealth() >= 150 && x[1].getScale() == 1.5F, "mau toi da " + x[1].getMaxHealth() + ", co " + x[1].getScale());
			kiem(m, "doi dang giu phan mau con lai (dang 75 tren 150)", Math.abs(x[1].getHealth() - 75) < 5, "mau " + x[1].getHealth() + " tren " + x[1].getMaxHealth());
		});
		nghiNhanh(300); // quá năm nhịp 40 tick mà sổ dùng để quyết định quên con chúa
		lam(() -> {
			JsonObject s = soCua(CHUA);
			String id = s.has("id") ? s.get("id").getAsString() : "(khong con)";
			kiem(m, "doi dang xong van con trong so", id.equals(x[1].getStringUUID()), "so ghi " + id + ", con chua that " + x[1].getStringUUID());
			if (!id.equals(x[1].getStringUUID())) noi("GHI CHU", "6A-28", "game tao thuc the moi voi ma khac khi doi dang; so chua theo kip con moi");
			ghi(nguoi(A), CHUA, "tg.ha", 0);
			tro[0] = nl(nguoi(A), "tro_canh");
			ket(A, x[1]);
		});
		nghi(4);
		lam(() -> kiem(m, "ha chua vung da doi dang: van co thuong", !x[1].isAlive() && nl(nguoi(A), "tro_canh") > tro[0], "them " + (nl(nguoi(A), "tro_canh") - tro[0]) + " Tro Canh"));
		lam(() -> {
			Mob c = quai(EntityTypes.HUSK, 5, 5, false, 150);
			c.addTag(THE_CHUA);
			JsonObject s = soCua(CHUA);
			s.addProperty("id", c.getStringUUID());
			s.addProperty("tam", c.blockPosition().asLong());
			s.addProperty("cuoi", c.blockPosition().asLong());
			x[0] = c;
			CongTac.dat("cc." + CHUA, false);
		});
		cho("tat khoa thi chua vung duoc don", 230, () -> x[0].isRemoved() && !soCua(CHUA).has("id"));
		lam(() -> kiem(m, "tat khoa: con chua dang song duoc don, so sach", mang(THE_CHUA).isEmpty(), mang(THE_CHUA).size() + " con"));
		dong("cc." + CHUA);
	}

	// ---------- Dòng 29: khe nứt, thiên tai, thời tiết, lạnh nóng ----------
	private void dong29() {
		kheNut();
		thienTai();
		thoiTiet();
		lanhNong();
	}

	/** Đẩy đồng hồ của khe tới giờ mở; khe rơi sát hay ngoài tường thì đóng lại rồi mở khe khác. */
	private void moKhe(CcKheNutBongToi[] c) {
		cho("khe mo trong san", 1200, () -> {
			BlockPos k = CcKheNutBongToi.dangMo;
			try {
				if (k == null) {
					truong(CcKheNutBongToi.class, "doi").setInt(c[0], 36000);
					return false;
				}
				if (Math.abs(k.getX() - san.getX()) <= 19 && Math.abs(k.getZ() - san.getZ()) <= 19) return true;
				var dongKhe = CcKheNutBongToi.class.getDeclaredMethod("dong", ServerLevel.class);
				dongKhe.setAccessible(true);
				dongKhe.invoke(c[0], w);
				return false;
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private void kheNut() {
		mo("6A-29", "cc.khe_nut_bong_toi");
		String m = muc, ma = "khe_nut_bong_toi", the = "dq2.cc.khenut";
		CcKheNutBongToi[] c = new CcKheNutBongToi[1];
		int[] luc = new int[1], x = new int[1];
		ghiChu("cach_tick chi doc mot lan luc mo server: bai day dong ho cua co che toi sat gio thay cho viec sua so");
		lam(() -> {
			khang(nguoi(A));
			anDi(B);
			c[0] = tim(CcKheNutBongToi.class);
		});
		moKhe(c);
		lam(() -> {
			List<Mob> q = mang(the);
			kiem(m, "khe mo: 4 quai dau dot, khong con nao ket", q.size() == TroKheNut.soQuai(1, 4) && q.stream().noneMatch(Entity::isInWall), q.size() + " con, khe o " + CcKheNutBongToi.dangMo.toShortString());
			x[0] = CcKheNutBongToi.dangMo.getX() - san.getX();
			raBe(nguoi(A), x[0] + 50, 0);
		});
		nghiNhanh(200);
		lam(() -> {
			kiem(m, "lui ra 50 khoi: khe van con", CcKheNutBongToi.dangMo != null, CcKheNutBongToi.dangMo);
			raBe(nguoi(A), x[0] + 85, 0);
			luc[0] = Nhip2.tick();
		});
		choNhanh("di qua 64 khoi thi khe khep", 1500, () -> CcKheNutBongToi.dangMo == null);
		lam(() -> {
			int lau = Nhip2.tick() - luc[0];
			kiem(m, "vang nguoi 60 giay thi khe khep", lau >= 1170 && lau <= 1260, lau + " tick");
			dung(nguoi(A), 0, 0);
		});
		nghi(40);
		lam(() -> kiem(m, "quay lai: khong con quai khe nut nao sot", mang(the).isEmpty(), mang(the).size() + " con"));
		moKhe(c);
		lam(() -> {
			luc[0] = Nhip2.tick();
			x[0] = mang(the).size();
			CongTac.dat("cc." + ma, false);
		});
		cho("tat khoa giua chung thi don het", 160, () -> mang(the).isEmpty() && CcKheNutBongToi.dangMo == null);
		lam(() -> {
			int lau = Nhip2.tick() - luc[0];
			kiem(m, "tat khoa giua chung: trong 5 giay het quai", lau <= 105, x[0] + " con con 0 sau " + lau + " tick");
			CongTac.dat("cc." + ma, true);
		});
		moKhe(c);
		cho("diet het quai thi khe dong", 200, () -> {
			for (Mob q : mang(the)) ket(A, q);
			return CcKheNutBongToi.dangMo == null;
		});
		lam(() -> kiem(m, "diet het quai: khe dong, co Dong An", hs(nguoi(A), ma, "dong") == 1 && nl(nguoi(A), "dong_an") >= 1 && daNhan(nguoi(A), ma, "dong_an") == 3,
			"dong an " + nl(nguoi(A), "dong_an") + ", suat " + daNhan(nguoi(A), ma, "dong_an")));
		dong("cc." + ma);
	}

	private static Object docTai(CcThienTaiTheoVung c) {
		try {
			return truong(CcThienTaiTheoVung.class, "tai").get(c);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void suaTai(CcThienTaiTheoVung c, String ten, Object v) throws ReflectiveOperationException {
		Object t = docTai(c);
		truong(t.getClass(), ten).set(t, v);
	}

	private void thienTai() {
		mo("6A-29", "cc.thien_tai_theo_vung");
		String m = muc, ma = "thien_tai_theo_vung", the = "dq2.cc.taiuong";
		CcThienTaiTheoVung[] c = new CcThienTaiTheoVung[1];
		int[] luc = new int[2];
		lam(() -> {
			khang(nguoi(A));
			anDi(B);
			c[0] = tim(CcThienTaiTheoVung.class);
			truong(CcThienTaiTheoVung.class, "doi").setInt(c[0], 48000);
		});
		cho("thien tai bat dau bao", 60, () -> docTai(c[0]) != null);
		lam(() -> {
			suaTai(c[0], "kieu", "dia_chan");
			luc[0] = Nhip2.tick();
		});
		choNhanh("quai tai uong ra", 720, () -> !mang(the).isEmpty());
		lam(() -> {
			int lau = Nhip2.tick() - luc[0];
			List<Mob> q = mang(the);
			kiem(m, "bao truoc du 30 giay roi quai moi ra, khong con nao ket", lau >= 570 && q.size() <= 6 && q.stream().noneMatch(Entity::isInWall), lau + " tick, " + q.size() + " con");
			nguoi(A).removeEffect(MobEffects.SLOWNESS);
		});
		choNhanh("dia chan: khong giu Shift thi bi cham", 260, () -> nguoi(A).hasEffect(MobEffects.SLOWNESS));
		lam(() -> {
			kiem(m, "dia chan: khong giu Shift thi bi cham", true, nguoi(A).getEffect(MobEffects.SLOWNESS));
			nguoi(A).removeEffect(MobEffects.SLOWNESS);
			nguoi(A).setShiftKeyDown(true);
		});
		boolean[] cham = {false};
		int[] n = {0};
		choNhanh("ngoi suot mot chu ky rung", 170, () -> {
			nguoi(A).setShiftKeyDown(true);
			cham[0] |= nguoi(A).hasEffect(MobEffects.SLOWNESS);
			return ++n[0] >= 150;
		});
		lam(() -> {
			kiem(m, "dia chan: giu Shift thi tru duoc", !cham[0], "bi cham: " + cham[0]);
			nguoi(A).setShiftKeyDown(false);
		});
		choNhanh("ha 3 quai tai uong", 900, () -> {
			for (Mob q : mang(the)) if (hs(nguoi(A), ma, "ha") < 3) ket(A, q);
			return hs(nguoi(A), ma, "ha") >= 3;
		});
		lam(() -> {
			kiem(m, "ha 3 con: mot suat Than Hon", daNhan(nguoi(A), ma, "than_hon") == 1 && nl(nguoi(A), "than_hon") >= 1, nl(nguoi(A), "than_hon") + ", suat " + daNhan(nguoi(A), ma, "than_hon"));
			suaTai(c[0], "kieu", "mua_tro");
			nguoi(A).removeEffect(MobEffects.WEAKNESS);
		});
		choNhanh("mua tro: dau tran thi yeu di", 260, () -> nguoi(A).hasEffect(MobEffects.WEAKNESS));
		lam(() -> {
			kiem(m, "mua tro: dau tran thi yeu di", true, nguoi(A).getEffect(MobEffects.WEAKNESS));
			nguoi(A).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
			nguoi(A).removeEffect(MobEffects.WEAKNESS);
		});
		nghiNhanh(150);
		lam(() -> {
			kiem(m, "mua tro: doi mu thi khong sao", !nguoi(A).hasEffect(MobEffects.WEAKNESS), nguoi(A).hasEffect(MobEffects.WEAKNESS));
			luc[0] = Nhip2.tick();
			luc[1] = mang(the).size();
			CongTac.dat("cc." + ma, false);
		});
		cho("tat khoa giua chung thi don het", 160, () -> mang(the).isEmpty() && docTai(c[0]) == null);
		lam(() -> kiem(m, "tat khoa giua chung: trong 5 giay het quai", Nhip2.tick() - luc[0] <= 105, luc[1] + " con con 0 sau " + (Nhip2.tick() - luc[0]) + " tick"));
		dong("cc." + ma);
	}

	/** Như choNhanh, quá hạn thì in cả chỗ đứng của A, trời, quần xã và quái lạ quanh đó. */
	private void choTroi(String y, int han, BooleanSupplier dung) {
		lam(() -> b.lenh("tick sprint " + han + "t"));
		cho(y, han, true, dung, () -> {
			ServerPlayer p = nguoi(A);
			BlockPos q = p.blockPosition();
			return "A lech " + q.subtract(san).toShortString() + ", mau " + p.getHealth() + ", guc " + Guc.dangGuc(p) + ", thay troi " + w.canSeeSky(q) + ", mua " + w.isRaining() + ", giong " + w.isThundering()
				+ ", quan xa " + w.getBiome(q).unwrapKey().map(k -> k.identifier().toString()).orElse("?") + ", vung " + Vung.cua(w, q) + ", quai " + w.getEntitiesOfClass(Mob.class, hop(), Entity::isAlive).stream().map(e -> e.getName().getString()).toList();
		});
		luon(() -> b.lenh("tick sprint stop"));
	}

	private void thoiTiet() {
		mo("6A-29", "cc.thoi_tiet_co_luat");
		String m = muc, ma = "thoi_tiet_co_luat";
		Mob[] x = new Mob[2];
		float[] goc = new float[3];
		int[] n = {0};
		lam(() -> {
			anDi(B);
			quanXa(o(0, 1, 0), 12, "minecraft:plains");
			// trời giông thì quái mọc được giữa trưa, ngay ở góc sân: chúng kéo tới hất A ra khỏi ô quần xã 12 khối thì luật tắt đúng, mà bài đợi mãi không thấy
			if (w.getGameRules().get(GameRules.SPAWN_MOBS)) {
				chinhLai.add(() -> b.lenh("gamerule spawn_mobs true"));
				b.lenh("gamerule spawn_mobs false");
			}
			troi("thunder");
			x[0] = quai(EntityTypes.HUSK, 0, 3, false, 1000);
			x[1] = quai(EntityTypes.HUSK, 0, 14, false, 1000);
			goc[0] = matMau(A, x[0], 10);
			goc[1] = matMauNguoi(x[0], nguoi(A), 5);
			goc[2] = matMau(A, x[1], 10);
			nguoi(A).setHealth(20);
		});
		choTroi("bao set co hieu luc", 1500, () -> n[0]++ % 20 == 0 && matMau(A, x[0], 10) > goc[0] * 1.05);
		lam(() -> {
			float d = matMau(A, x[0], 10), nhan = matMauNguoi(x[0], nguoi(A), 5);
			nguoi(A).setHealth(20);
			kiem(m, "bao set: don cua minh va don trung minh deu x 1,15", gan(d / goc[0], 1.15, 0.02) && gan(nhan / goc[1], 1.15, 0.02), tron(d / goc[0]) + " va " + tron(nhan / goc[1]) + ", bat dau sau " + n[0] + " tick");
			kiem(m, "mac ao da thi do dien", CcThoiTietCoLuat.he("bao_set", false, 3, true, 1.15, 0.7, 8) == 1 && CcThoiTietCoLuat.he("bao_set", false, 3, false, 1.15, 0.7, 8) == 1.15, "1 va 1.15");
			quanXa(o(0, 1, 0), 12, "minecraft:swamp");
			troi("rain");
			nguoi(A).removeEffect(MobEffects.HUNGER);
		});
		choTroi("suong doc co hieu luc", 1500, () -> nguoi(A).hasEffect(MobEffects.HUNGER));
		lam(() -> {
			float d = matMau(A, x[1], 10), g = matMau(A, x[0], 10);
			kiem(m, "suong doc: xa qua 8 khoi con 0,7, dung gan thi nhu thuong", gan(d / goc[2], 0.7, 0.02) && gan(g / goc[0], 1, 0.02), tron(d / goc[2]) + " va " + tron(g / goc[0]));
			ket(A, quai(EntityTypes.HUSK, 0, 2, false, 20));
			kiem(m, "ha quai giua thoi tiet xau: them mot suat Tro Canh", daNhan(nguoi(A), ma, "tro") == 1, "suat " + daNhan(nguoi(A), ma, "tro") + ", tro " + nl(nguoi(A), "tro_canh"));
			quanXa(o(0, 1, 0), 12, "minecraft:snowy_plains");
		});
		choTroi("tuyet day co hieu luc", 900, () -> nguoi(A).hasEffect(MobEffects.SLOWNESS));
		lam(() -> {
			kiem(m, "tuyet day: di chan tran thi cham", true, nguoi(A).getEffect(MobEffects.SLOWNESS));
			nguoi(A).setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
			nguoi(A).removeEffect(MobEffects.SLOWNESS);
		});
		nghi(50);
		lam(() -> kiem(m, "tuyet day: mang giay da thi khong cham", !nguoi(A).hasEffect(MobEffects.SLOWNESS), nguoi(A).hasEffect(MobEffects.SLOWNESS)));
		dong("cc." + ma);
	}

	private void lanhNong() {
		mo("6A-29", "cc.lanh_nong_theo_biome");
		String m = muc, ma = "lanh_nong_theo_biome";
		lam(() -> {
			anDi(B);
			quanXa(o(0, 1, 0), 12, "minecraft:desert");
		});
		choNhanh("sa mac giua trua thi say nang", 400, () -> nguoi(A).hasEffect(MobEffects.WEAKNESS));
		lam(() -> {
			kiem(m, "sa mac giua trua, dau tran: yeu di", true, nguoi(A).getEffect(MobEffects.WEAKNESS) + ", vung " + Vung.cua(w, nguoi(A).blockPosition()));
			nguoi(A).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
			nguoi(A).removeEffect(MobEffects.WEAKNESS);
		});
		nghiNhanh(300);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "doi mu da thi chiu duoc", !p.hasEffect(MobEffects.WEAKNESS), p.hasEffect(MobEffects.WEAKNESS));
			haLoat(A, 6, 0, 2);
			kiem(m, "ha 6 quai: cham nhat con thu 6 co 3 Hat Vang", dem(p, Items.GOLD_NUGGET) >= 3, dem(p, Items.GOLD_NUGGET) + " hat, truot " + hs(p, ma, "truot"));
			quanXa(o(0, 1, 0), 12, "minecraft:snowy_plains");
		});
		choNhanh("nui bang thi lanh cong", 400, () -> nguoi(A).hasEffect(MobEffects.SLOWNESS));
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "nui bang, moi mot mon da: bi cham", true, p.getEffect(MobEffects.SLOWNESS) + ", vung " + Vung.cua(w, p.blockPosition()));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
			p.removeEffect(MobEffects.SLOWNESS);
			ghi(p, ma, "truot", 0);
			haLoat(A, 6, 0, 2);
			kiem(m, "du hai mon da: ha 6 quai co Bang Xanh", dem(p, Items.BLUE_ICE) >= 1, dem(p, Items.BLUE_ICE));
		});
		nghiNhanh(300);
		lam(() -> kiem(m, "du hai mon da thi khong cham nua", !nguoi(A).hasEffect(MobEffects.SLOWNESS), nguoi(A).hasEffect(MobEffects.SLOWNESS)));
		dong("cc." + ma);
	}

	// ---------- Dòng 30: đền linh, mạch quặng, mạch đất, trăng lạ ----------
	private void dong30() {
		denLinh();
		machSong();
		machDat();
		trangLa();
	}

	private void denLinh() {
		mo("6A-30", "cc.den_linh_khoi_phuc");
		String m = muc, ma = "den_linh_khoi_phuc", the = "dq2.canhden";
		lam(() -> {
			anDi(B);
			khang(nguoi(A));
			quanXa(o(0, 1, 0), 24, "minecraft:plains");
			dat(6, 1, 6, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
			cam(nguoi(A), new ItemStack(Items.BREAD, 10));
			bamKhoi(A, o(6, 1, 6), true);
			kiem(m, "gop 10 banh mi: den nho 10, tui het banh", denTai(6).equals("[10,0,0]") && dem(nguoi(A), Items.BREAD) == 0, denTai(6));
			dat(6, 1, 6, Blocks.AIR.defaultBlockState());
			dat(-6, 1, 6, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
			cam(nguoi(A), new ItemStack(Items.BREAD, 10));
			bamKhoi(A, o(-6, 1, 6), true);
			kiem(m, "pha den roi gop vao da cham moi: tien do di theo, chi lay du 16", denTai(-6).equals("[16,0,0]") && denTai(6).equals("khong co") && dem(nguoi(A), Items.BREAD) == 4, denTai(-6) + ", con " + dem(nguoi(A), Items.BREAD) + " banh");
			nguoi(A).getInventory().clearContent();
			cam(nguoi(A), new ItemStack(Items.GOLD_INGOT, 8));
			bamKhoi(A, o(-6, 1, 6), true);
			cam(nguoi(A), new ItemStack(Items.AMETHYST_SHARD, 6));
			bamKhoi(A, o(-6, 1, 6), true);
			kiem(m, "du 16 banh, 8 vang, 6 thach anh: den sang", denTai(-6).equals("[16,8,6]") && nguoi(A).getInventory().isEmpty(), denTai(-6));
			for (int i = 0; i < 16; i++) quai(EntityTypes.HUSK, i % 8 - 4, i / 8 * 2 - 8, false, 20);
		});
		cho("phuc cua den toi", 130, () -> nguoi(A).hasEffect(MobEffects.SPEED) && mang("dq2.canhden.xet").size() == 16);
		lam(() -> {
			List<Mob> linh = mang(the);
			kiem(m, "quanh den duoc phuc theo vung, moi quai rut mot lan", !linh.isEmpty() && linh.stream().allMatch(q -> q.getMaxHealth() == 30), "vung " + Vung.cua(w, o(-6, 2, 6)) + ", " + linh.size() + "/16 con thanh linh canh 30 mau");
			linh.forEach(q -> ket(A, q));
			kiem(m, "ha linh canh: moi con 2 Tro Canh", nl(nguoi(A), "tro_canh") == Math.min(40, 2 * linh.size()) && hs(nguoi(A), ma, "linh") == linh.size(), nl(nguoi(A), "tro_canh"));
		});
		boQua("mo lai server de xem tien do den con: bai chay trong server nen khong tu mo lai duoc; so den nam trong tep so the gioi, xem tay sau mot lan khoi dong lai");
		dong("cc." + ma);
	}

	private String denTai(int dx) {
		JsonObject ds = soCua("den_linh_khoi_phuc").getAsJsonObject("den");
		BlockPos o = o(dx, 1, 6);
		var a = ds == null ? null : ds.get("minecraft:overworld|" + o.getX() + "|" + o.getY() + "|" + o.getZ());
		return a == null ? "khong co" : a.toString();
	}

	private void machSong() {
		mo("6A-30", "cc.mach_quang_song");
		String m = muc, ma = "mach_quang_song";
		BlockPos[] ham = new BlockPos[1];
		int[] n = new int[2];
		lam(() -> { // hầm 3 x 3 x 11 trong khối đá, ở y dưới 48, chỗ không có hòm hay lồng nào của thế giới
			anDi(B);
			for (int y : new int[] {24, 8, -8, -24, -40}) {
				BlockPos g = new BlockPos(san.getX(), y, san.getZ());
				if (ham[0] == null && BlockPos.betweenClosedStream(g.offset(-6, -3, -8), g.offset(6, 5, 8)).allMatch(q -> w.getBlockEntity(q) == null)) ham[0] = g;
			}
			if (ham[0] == null) throw new IllegalStateException("khong co cho dung ham");
			BlockPos g = ham[0];
			for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -3, -8), g.offset(6, 5, 8))) {
				boolean trong = Math.abs(q.getX() - g.getX()) <= 1 && Math.abs(q.getZ() - g.getZ()) <= 5 && q.getY() >= g.getY() && q.getY() <= g.getY() + 2;
				dat(tam, q, trong ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState());
			}
			hopThem.add(new AABB(g).inflate(12));
			ServerPlayer p = nguoi(A);
			p.teleportTo(w, g.getX() + 0.5, g.getY(), g.getZ() + 0.5, Set.of(), 0, 0, true);
			khang(p);
			cam(p, cuoc(false));
		});
		cho("dao toi khi lo mach", 60, () -> {
			for (int i = 0; i < 10 && n[0] < 301 && hs(nguoi(A), ma, "so") == 0; i++, n[0]++) dap(A, ham[0].offset(2, 1, 0), Blocks.STONE.defaultBlockState(), 1);
			return n[0] >= 301 || hs(nguoi(A), ma, "so") > 0;
		});
		lam(() -> kiem(m, "mach lo ra cham nhat o khoi thu 300", hs(nguoi(A), ma, "so") == 1 && n[0] <= 300, "khoi thu " + n[0]));
		lam(() -> {
			n[1] = trongHam(ham[0]).size();
			dap(A, ham[0].offset(2, 1, 0), Blocks.STONE.defaultBlockState(), 8);
			kiem(m, "8 nhat cuoc: goi mot dot, chua co con nao ngay luc bao", trongHam(ham[0]).size() == n[1], trongHam(ham[0]).size());
		});
		cho("quai chui ra", 60, () -> trongHam(ham[0]).size() > n[1]);
		nghi(5);
		lam(() -> {
			List<Mob> q = trongHam(ham[0]);
			kiem(m, "quai ra trong ham, thong voi nguoi dao, khong ket vach", q.size() <= 3 && q.stream().noneMatch(Entity::isInWall) && q.stream().allMatch(e -> Math.abs(e.getX() - ham[0].getX() - 0.5) < 3 && Math.abs(e.getZ() - ham[0].getZ() - 0.5) < 7),
				q.size() + " con: " + q.stream().map(e -> e.getType() + " " + e.blockPosition().toShortString()).toList());
			kiem(m, "quang them co tran", daNhan(nguoi(A), ma, "quang") <= 24, "quang them " + daNhan(nguoi(A), ma, "quang") + " trong 8 nhat");
			dung(nguoi(A), 0, 0);
		});
		dong("cc." + ma);
	}

	/** Chỉ đếm trong lớp vỏ đá của hầm: hang thật ở sát ngoài vỏ có quái tự nhiên. */
	private List<Mob> trongHam(BlockPos g) {
		return w.getEntitiesOfClass(Mob.class, new AABB(g).inflate(4, 3, 7), LivingEntity::isAlive);
	}

	private void machDat() {
		mo("6A-30", "cc.mach_dat_can_va_hoi");
		String m = muc, ma = "mach_dat_can_va_hoi";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			cam(p, cuoc(true));
			dap(A, o(3, 1, 3), Blocks.DIAMOND_ORE.defaultBlockState(), 3);
			kiem(m, "Lua Cham thi khong tinh", mucDat() == 100, mucDat() + " %");
			cam(p, cuoc(false));
			dap(A, o(3, 1, 3), Blocks.DIAMOND_ORE.defaultBlockState(), 8); // đếm ngay trong tick này: đồ rơi chưa kịp vào túi
			kiem(m, "8 quang kim cuong: mach con 52 %, co it nhat mot vien them", gan(mucDat(), 52, 0.01) && dem(p, Items.DIAMOND) >= 1, mucDat() + " %, them " + dem(p, Items.DIAMOND));
			int truoc = dem(p, Items.DIAMOND);
			dap(A, o(3, 1, 3), Blocks.DIAMOND_ORE.defaultBlockState(), 9);
			kiem(m, "dao don tiep thi mach can", mucDat() == 0, mucDat() + " %, them " + (dem(p, Items.DIAMOND) - truoc));
			truoc = dem(p, Items.DIAMOND);
			dap(A, o(3, 1, 3), Blocks.DIAMOND_ORE.defaultBlockState(), 20);
			kiem(m, "mach can thi khong duoc them gi", dem(p, Items.DIAMOND) == truoc, "them " + (dem(p, Items.DIAMOND) - truoc) + " sau 20 quang");
			JsonArray a = vungDat();
			a.set(1, new JsonPrimitive(a.get(1).getAsLong() - 24000)); // như đã để yên một ngày
			dap(A, o(3, 1, 3), Blocks.DIAMOND_ORE.defaultBlockState(), 1);
			kiem(m, "de yen mot ngay: hoi 50 %, dao mot quang con 44", gan(mucDat(), 44, 0.1), mucDat() + " %");
		});
		dong("cc." + ma);
	}

	private JsonArray vungDat() {
		JsonObject v = soCua("mach_dat_can_va_hoi").getAsJsonObject("vung");
		return v == null ? null : v.getAsJsonArray(CcMachDatCanVaHoi.o("minecraft:overworld", o(3, 1, 3).getX(), o(3, 1, 3).getZ(), 64));
	}

	private double mucDat() {
		JsonArray a = vungDat();
		return a == null ? 100 : a.get(0).getAsDouble();
	}

	/** Dời tới đêm của ngày thứ dich trong chu kỳ tám ngày. */
	private void demTrang(int dich) {
		long ngay = Math.floorDiv(w.getOverworldClockTime(), 24000L);
		themGio(CcLichTrangLa.conLai(ngay, 8, dich) * 24000L);
		gio(14000);
	}

	private void trangLa() {
		mo("6A-30", "cc.lich_trang_la");
		String m = muc, ma = "lich_trang_la";
		boolean[] mau = new boolean[1];
		float[] goc = new float[1];
		Mob[] x = new Mob[2];
		lam(() -> {
			anDi(B);
			khang(nguoi(A));
			dat(4, 1, 0, Blocks.ANVIL.defaultBlockState());
			x[0] = quai(EntityTypes.HUSK, 0, 3, false, 1000);
			x[1] = quai(EntityTypes.HUSK, 2, 3, false, 20); // trăng chỉ chạm quái từ 100 máu trở xuống
			goc[0] = matMau(A, x[0], 10);
			demTrang(3);
		});
		nghi(45);
		lam(() -> {
			var hoiMau = CcLichTrangLa.class.getDeclaredMethod("trangMau");
			hoiMau.setAccessible(true);
			mau[0] = (Boolean) hoiMau.invoke(null);
			if (mau[0]) {
				noi("BO QUA", "6A-30", "trang bac: dem nay dung trang mau cua mod khac, trang mau lan at");
				return;
			}
			ServerPlayer p = nguoi(A);
			float d = matMau(A, x[0], 10);
			ItemStack guom = new ItemStack(Items.IRON_SWORD);
			guom.setDamageValue(200);
			cam(p, guom);
			bamKhoi(A, o(4, 1, 0), true);
			kiem(m, "trang bac: xac song chiu x 1,2, de han lai mot phan tu do ben", gan(d / goc[0], 1.2, 0.02) && p.getMainHandItem().getDamageValue() == CcLichTrangLa.suaXong(200, guom.getMaxDamage(), 0.25),
				tron(d / goc[0]) + ", do me 200 con " + p.getMainHandItem().getDamageValue());
			kiem(m, "trang bac: quai lo bong", x[1].hasEffect(MobEffects.GLOWING), x[1].getActiveEffects().size() + " hieu ung");
		});
		lam(() -> demTrang(7));
		nghi(45);
		lam(() -> {
			var hoiMau = CcLichTrangLa.class.getDeclaredMethod("trangMau");
			hoiMau.setAccessible(true);
			if ((Boolean) hoiMau.invoke(null)) {
				noi("BO QUA", "6A-30", "trang xanh: dem nay dung trang mau cua mod khac, trang mau lan at");
				return;
			}
			ServerPlayer p = nguoi(A);
			p.getInventory().clearContent();
			cam(p, new ItemStack(Items.RAW_IRON, 10));
			bamKhoi(A, o(4, 1, 0), true);
			kiem(m, "trang xanh: 8 quang tho thanh 16 thoi, con 2", dem(p, Items.IRON_INGOT) == 16 && dem(p, Items.RAW_IRON) == 2, dem(p, Items.IRON_INGOT) + " thoi, con " + dem(p, Items.RAW_IRON));
			gio(6000);
			p.getInventory().clearContent();
			cam(p, new ItemStack(Items.RAW_IRON, 10));
		});
		nghi(5);
		lam(() -> {
			bamKhoi(A, o(4, 1, 0), true);
			kiem(m, "ban ngay thi de nhu thuong", dem(nguoi(A), Items.RAW_IRON) == 10, dem(nguoi(A), Items.RAW_IRON));
		});
		dong("cc." + ma);
	}

	// ---------- Dòng 31: đặt tên đất, đại nạn ----------
	private void dong31() {
		datTen();
		daiNan();
	}

	/** Người này tự gõ lệnh, với đúng quyền của họ. */
	private void go(String ten, String l) {
		ServerPlayer p = nguoi(ten);
		b.s.getCommands().performPrefixedCommand(p.createCommandSourceStack(), l);
	}

	private void datTen() {
		mo("6A-31", "cc.dat_ten_dat_do_chien_cong");
		String m = muc, ma = "dat_ten_dat_do_chien_cong";
		lam(() -> {
			danh(A, quai(EntityTypes.HUSK, 0, 2, false, 40), 1); // nơi vừa thắng lấy theo người vừa đánh
			tinHaBoss(maBoss(), nguoi(A));
			JsonObject s = soCua(ma);
			kiem(m, "ha boss o noi chua co ten: duoc quyen dat, chi nguoi gop cong", s.getAsJsonArray("cho").size() == 1 && s.getAsJsonArray("cho").get(0).getAsJsonObject().getAsJsonArray("ai").size() == 1, s.get("cho"));
			go(B, "datten Bãi Cướp Công");
			kiem(m, "nguoi khong co quyen thi khong dat duoc", s.getAsJsonArray("ten").isEmpty() && !b.s.getPlayerList().isOp(nguoi(B).nameAndId()), s.get("ten"));
			go(A, "datten ##");
			kiem(m, "ten la thi bi tu choi, quyen con nguyen", s.getAsJsonArray("ten").isEmpty() && s.getAsJsonArray("cho").size() == 1, s.get("ten"));
			go(A, "datten Đồi Tàn Lửa");
			JsonArray ten = s.getAsJsonArray("ten");
			kiem(m, "nguoi thuong go /datten co dau: dat duoc", !b.s.getPlayerList().isOp(nguoi(A).nameAndId()) && ten.size() == 1 && ten.get(0).getAsJsonObject().get("ten").getAsString().equals("Đồi Tàn Lửa") && s.getAsJsonArray("cho").isEmpty(), ten);
			tinHaBoss(maBoss(), nguoi(A));
			kiem(m, "noi da co ten thi khong cap quyen nua", s.getAsJsonArray("cho").isEmpty(), s.get("cho"));
		});
		dong("cc." + ma);
	}

	private void daiNan() {
		mo("6A-31", "cc.dai_nan_theo_tuan");
		String m = muc, ma = "dai_nan_theo_tuan";
		float[] goc = new float[2];
		Mob[] x = new Mob[1];
		lam(() -> {
			anDi(B);
			x[0] = quai(EntityTypes.HUSK, 0, 3, false, 1000);
			goc[0] = matMau(A, x[0], 10);
			goc[1] = matMauNguoi(x[0], nguoi(A), 5);
			nguoi(A).setHealth(20);
			gio(14000);
		});
		nghi(5);
		lam(() -> {
			JsonObject s = soCua(ma);
			s.addProperty("tienDo", 98);
			haLoat(A, 2, 5, 5);
			kiem(m, "ha quai ban dem: du 100 cong thi dat muc tieu tuan", s.get("tienDo").getAsInt() == 100 && s.has("dat"), s);
		});
		for (int i = 1; i <= 7; i++) {
			int ngay = i;
			lam(() -> themGio(24000));
			cho("sang ngay thu " + ngay, 40, () -> CcDaiNanTheoTuan.so(soCua(ma), "ngay") == ngay);
		}
		lam(() -> {
			JsonObject s = soCua(ma);
			float dau = goc[0], chiu = goc[1];
			// bảy ngày trôi qua thì bậc khó theo ngày (/dokho) lên một bậc: quái đánh đau thêm 4 %, người đánh quái yếu đi 2,5 %. Nên mốc so sánh phải đo ngay lúc này, với cơ chế tắt
			CongTac.dat("cc." + ma, false);
			goc[0] = matMau(A, x[0], 10);
			goc[1] = matMauNguoi(x[0], nguoi(A), 5);
			CongTac.dat("cc." + ma, true);
			noi("GHI CHU", "6A-31", "co che tat, sau bay ngay so voi truoc: don cua nguoi x " + tron(goc[0] / dau) + ", don cua quai x " + tron(goc[1] / chiu) + " (bac kho theo ngay)");
			float nhan = matMauNguoi(x[0], nguoi(A), 5);
			nguoi(A).setHealth(20);
			kiem(m, "du bay ngay: sang tuan moi, luat Dem yen, quai danh nhe con 0,9", CcDaiNanTheoTuan.so(s, "luat") == 0 && CcDaiNanTheoTuan.so(s, "tuan") == 1 && CcDaiNanTheoTuan.so(s, "tienDo") == 0 && gan(nhan / goc[1], 0.9, 0.02), tron(nhan / goc[1]) + ", so " + s);
			s.addProperty("luat", 1);
			float d = matMau(A, x[0], 10);
			kiem(m, "luat Tay vung: danh dau hon x 1,08", gan(d / goc[0], 1.08, 0.02), tron(d / goc[0]));
			s.addProperty("luat", -1);
			d = matMau(A, x[0], 10);
			kiem(m, "khong co luat thi nhu thuong", gan(d / goc[0], 1, 0.01), tron(d / goc[0]));
		});
		dong("cc." + ma);
	}

	// ---------- Dòng 32: biển đêm, phòng cơ quan, lối tắt ----------
	private void dong32() {
		bienDem();
		phongCoQuan();
		loiTat();
	}

	private void bienDem() {
		mo("6A-32", "cc.bien_dem_co_hiem");
		String m = muc, ma = "bien_dem_co_hiem";
		Entity[] thuyen = new Entity[1];
		lam(() -> {
			anDi(B);
			khang(nguoi(A));
			// sân tối, thoáng: quái mọc kéo tới bắn vỡ thuyền, đẩy người ra khỏi vùng biển 8 khối thì đợi bao lâu cũng không gặp hiểm
			if (w.getGameRules().get(GameRules.SPAWN_MOBS)) {
				chinhLai.add(() -> b.lenh("gamerule spawn_mobs true"));
				b.lenh("gamerule spawn_mobs false");
			}
			gio(14000); // còn 9000 tick mới sáng; từ 18000 thì trời sáng trước khi hết 6000 tick đợi
			quanXa(o(0, 1, 0), 8, "minecraft:ocean");
			for (int i = 0; i < 8; i++) quanXa(o((int) (32 * Math.cos(i * Math.PI / 4)), 1, (int) (32 * Math.sin(i * Math.PI / 4))), 6, "minecraft:ocean");
			thuyen[0] = thuyen(0, 0);
			thuyen[0].setPermanentlyInvulnerable(true);
			nguoi(A).startRiding(thuyen[0], true, true);
			kiem(m, "ngoi duoc len thuyen", nguoi(A).getVehicle() == thuyen[0], nguoi(A).getVehicle());
		});
		lam(() -> b.lenh("tick sprint 6000t"));
		cho("ra khoi ban dem thi gap hiem", 6000, true, () -> coChe(ma).conHoi(nguoi(A), "hiem") > 0, () -> {
			ServerPlayer p = nguoi(A);
			return "ngoi thuyen " + (p.getVehicle() == thuyen[0]) + ", thuyen con " + thuyen[0].isAlive() + ", o " + p.blockPosition().toShortString() + " (san " + san.toShortString() + "), troi toi " + w.isDarkOutside() + ", quan xa " + w.getBiome(p.blockPosition()).getRegisteredName() + ", quai quanh san " + thucThe().stream().filter(Mob.class::isInstance).count();
		});
		luon(() -> b.lenh("tick sprint stop"));
		lam(() -> {
			kiem(m, "xa bo 32 khoi, ban dem, khong den: gap hiem", true, "con hoi " + coChe(ma).conHoi(nguoi(A), "hiem") + " tick");
			ServerPlayer p = nguoi(A);
			Vec3 c = p.position().add(2, 0, 0);
			int[] qua = {0};
			boolean con = CcBienDemCoHiem.HiemBien.maDuoc(p, w, c, 0, true, q -> qua[0]++);
			kiem(m, "co den toi gan ma duoc: no tan, duoc qua", !con && qua[0] == 1, "qua " + qua[0]);
			con = CcBienDemCoHiem.HiemBien.maDuoc(p, w, c, 0, false, q -> qua[0]++);
			kiem(m, "khong den toi gan: toi mat, khong qua", !con && qua[0] == 1 && p.hasEffect(MobEffects.DARKNESS), "qua " + qua[0]);
			p.removeAllEffects();
			khang(p);
			con = CcBienDemCoHiem.HiemBien.xoay(p, w, p.position().add(6, 0, 0), 47, q -> qua[0]++);
			kiem(m, "con ngoi thuyen toi het xoay nuoc: tinh la vuot", con && qua[0] == 2, "qua " + qua[0]);
			con = CcBienDemCoHiem.HiemBien.xoay(p, w, p.position().add(0.5, 0, 0), 10, q -> qua[0]++);
			kiem(m, "bi hut vao tam: roi khoi thuyen, khong qua", !con && p.getVehicle() == null && qua[0] == 2, p.getVehicle());
			dung(p, 0, 0);
			CcBienDemCoHiem.HiemBien.thuyQuai(p, w, Vec3.atBottomCenterOf(o(0, 2, 6)), "dq2.coche.bien_dem", UUID.randomUUID());
			List<Mob> q = mang("dq2.coche.bien_dem");
			kiem(m, "thuy quai nho: hai con, khong ket", q.size() == 2 && q.stream().noneMatch(Entity::isInWall), q.size());
			ket(A, q.getFirst());
			kiem(m, "ha thuy quai: tinh mot lan vuot, 6 Tro Canh", hs(p, ma, "vuot") == 1 && nl(p, "tro_canh") == 6, "vuot " + hs(p, ma, "vuot") + ", tro " + nl(p, "tro_canh"));
		});
		ghiChu("san khong co bien that nen bai doi quan xa quanh san; muc 2 va 3 (xa bo 64, 112 khoi) chi thu qua ham cua xoay nuoc va thuy quai");
		dong("cc." + ma);
	}

	private Entity thuyen(double dx, double dz) {
		var t = EntityTypes.OAK_BOAT.create(w, EntitySpawnReason.COMMAND);
		t.snapTo(san.getX() + 0.5 + dx, san.getY() + 1, san.getZ() + 0.5 + dz, 0, 0);
		if (!w.addFreshEntity(t)) throw new IllegalStateException("khong tha duoc thuyen");
		return t;
	}

	private CcPhongBayVaCoQuan.PhongCoQuan phong() {
		return coChe("phong_bay_va_co_quan").nho(nguoi(A), "phong", () -> new CcPhongBayVaCoQuan.PhongCoQuan[1])[0];
	}

	private void dungPhong(int kieu) {
		lam(() -> {
			String k = congTrinhGia(x -> CcPhongBayVaCoQuan.PhongCoQuan.kieu(x) == kieu);
			var c = CcPhongBayVaCoQuan.CongTrinhDang.noi(w, nguoi(A).blockPosition());
			if (c == null || !c.khoa().equals(k)) throw new IllegalStateException("khong thay cong trinh vua ghi: " + c);
			moBam(A, "phong_bay_va_co_quan", "dung");
			if (phong() == null) throw new IllegalStateException("khong dung duoc co quan kieu " + kieu);
		});
	}

	/** Trả công trình giả của lượt trước để lượt sau chỉ thấy một cái. */
	private void goCongTrinh() {
		for (int i = chinhLai.size() - 1; i >= 0; i--) {
			try {
				chinhLai.get(i).chay();
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}
		chinhLai.clear();
	}

	private boolean sachPhong(List<BlockPos> o) {
		return o.stream().allMatch(x -> w.getBlockState(x).isAir());
	}

	private void phongCoQuan() {
		mo("6A-32", "cc.phong_bay_va_co_quan");
		String m = muc, ma = "phong_bay_va_co_quan";
		List<BlockPos> cho = new ArrayList<>();
		lam(() -> anDi(B));
		dungPhong(1);
		lam(() -> {
			var ph = phong();
			cho.addAll(ph.o);
			int can = CcPhongBayVaCoQuan.PhongCoQuan.canNang(ph.khoa);
			ServerPlayer p = nguoi(A);
			cam(p, new ItemStack(Items.STICK, can - 1));
			bamKhoi(A, ph.o.getFirst(), false);
			boolean chua = phong() != null && nl(p, "tro_canh") == 0;
			cam(p, new ItemStack(Items.STICK, can));
			bamKhoi(A, ph.o.getFirst(), false);
			kiem(m, "ban can: thieu mot mon thi chua mo, dung so thi mo, qua 8 Tro Canh va 3 ngoc", chua && phong() == null && nl(p, "tro_canh") == 8 && dem(p, Items.EMERALD) == 3, "can " + can + " mon, tro " + nl(p, "tro_canh") + ", ngoc " + dem(p, Items.EMERALD));
			kiem(m, "ban can: do tam don sach", sachPhong(cho), cho);
			trang(A, ma);
			bam(A, ma, "dung");
			kiem(m, "moi cong trinh chi mot lan", phong() == null, "khong dung lai");
			goCongTrinh();
			cho.clear();
		});
		dungPhong(0);
		lam(() -> {
			var ph = phong();
			cho.addAll(ph.o);
			int[] thuTu = (int[]) truong(ph.getClass(), "thuTu").get(ph);
			nguoi(A).getInventory().clearContent();
			bamKhoi(A, ph.o.get(thuTu[0]), false);
			bamKhoi(A, ph.o.get(thuTu[2]), false);
			int sai = truong(ph.getClass(), "buoc").getInt(ph);
			for (int i : thuTu) bamKhoi(A, ph.o.get(i), false);
			kiem(m, "den theo thu tu: bam sai thi ve dau, dung ca bon thi mo", sai == 0 && phong() == null && nl(nguoi(A), "tro_canh") == 16, "sau khi sai: " + sai + ", tro " + nl(nguoi(A), "tro_canh"));
			kiem(m, "den: do tam don sach", sachPhong(cho), cho.size() + " o");
			goCongTrinh();
			cho.clear();
			dung(nguoi(A), -8, -8);
		});
		dungPhong(2);
		lam(() -> {
			cho.addAll(phong().o);
			dung(nguoi(A), 8, 8);
			for (BlockPos x : cho) {
				var ten = EntityTypes.ARROW.create(w, EntitySpawnReason.COMMAND);
				ten.setOwner(nguoi(A));
				ten.setNoGravity(true);
				ten.setPos(x.getX() + 0.5, x.getY() + 1.2, x.getZ() + 0.5);
				w.addFreshEntity(ten);
			}
		});
		cho("ba bia deu trung", 40, () -> phong() == null);
		lam(() -> {
			kiem(m, "bia rom: dung xa, trung ca ba thi mo", nl(nguoi(A), "tro_canh") == 24 && sachPhong(cho), "tro " + nl(nguoi(A), "tro_canh"));
			goCongTrinh();
			cho.clear();
			soCua(ma).keySet().removeIf(k -> k.endsWith(nguoi(A).getStringUUID()));
			dung(nguoi(A), 0, 0);
		});
		dungPhong(0);
		lam(() -> {
			cho.addAll(phong().o);
			kiem(m, "co quan dang dung", !cho.isEmpty() && cho.stream().noneMatch(x -> w.getBlockState(x).isAir()), cho.size() + " khoi tam");
			b.lenh("player " + A + " kill");
		});
		cho("nguoi choi thoat", 60, () -> b.nguoi(A) == null);
		nghi(5);
		lam(() -> kiem(m, "thoat giua chung: do dung trong phong don sach", sachPhong(cho), cho));
		ghiChu("cong trinh la mot hop cua game ghi vao chunk quanh san, khong phai ham mo that; phan tim cho trong ham hep phai xem bang mat");
		dong("cc." + ma);
	}

	private void loiTat() {
		mo("6A-32", "cc.ham_nhieu_tang_co_loi_tat");
		String m = muc, ma = "ham_nhieu_tang_co_loi_tat";
		String[] khoa = new String[1];
		int[][] di = {{-9, -9}, {-1, -9}, {7, -9}, {-9, -1}, {-1, -1}, {7, 7}};
		lam(() -> {
			anDi(B);
			for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) dat(x, 5, z, Blocks.STONE.defaultBlockState());
			dung(nguoi(A), -9, -9);
			khoa[0] = congTrinhGia(k -> true);
			yenTran(nguoi(A));
		});
		nghi(25);
		for (int i = 1; i < di.length; i++) {
			int[] x = di[i];
			lam(() -> dung(nguoi(A), x[0], x[1]));
			nghi(25);
		}
		lam(() -> {
			JsonObject c = chot(khoa[0]);
			kiem(m, "di du 6 nhanh thi mo chot, nho cua ham", c != null && BlockPos.of(c.get("cho").getAsLong()).equals(o(7, 1, 7)) && BlockPos.of(c.get("cua").getAsLong()).equals(o(-9, 1, -9)), c);
			dung(nguoi(A), 20, 20);
			moBam(A, ma, "di:0");
			kiem(m, "dung xa cua ham thi khong di tat duoc", nguoi(A).blockPosition().equals(o(20, 1, 20)), nguoi(A).blockPosition().toShortString());
			dung(nguoi(A), -9, -9);
			dat(7, 1, 7, Blocks.STONE.defaultBlockState());
			moBam(A, ma, "di:0");
			kiem(m, "chot bi lap thi khong dua vao trong khoi", nguoi(A).blockPosition().equals(o(-9, 1, -9)), nguoi(A).blockPosition().toShortString());
			dat(7, 1, 7, Blocks.AIR.defaultBlockState());
			moBam(A, ma, "di:0");
			kiem(m, "o cua ham: di tat toi cho dung duoc", nguoi(A).blockPosition().equals(o(7, 1, 7)) && !nguoi(A).isInWall(), nguoi(A).blockPosition().toShortString());
			ServerPlayer p = nguoi(A);
			chetThat(A);
			CcHamNhieuTangCoLoiTat.ChotHam.Chet nga = coChe(ma).nho(p, "chet", () -> new CcHamNhieuTangCoLoiTat.ChotHam.Chet("", 0)); // người giả thoát ở nhịp sau, lúc này trí nhớ tạm còn
			kiem(m, "chet trong ham: nho dung ham vua nga", nga.khoa().equals(khoa[0]), nga);
		});
		cho("chet trong ham", 100, () -> b.nguoi(A) == null || !b.nguoi(A).isAlive());
		goiLai(A);
		lam(() -> {
			kiem(m, "chet roi dang nhap lai: chot con trong so", chot(khoa[0]) != null, chot(khoa[0]));
			dung(nguoi(A), -9, -9);
			yenTran(nguoi(A));
			moBam(A, ma, "di:0");
			kiem(m, "dang nhap lai giua ham: van di tat duoc", nguoi(A).blockPosition().equals(o(7, 1, 7)), nguoi(A).blockPosition().toShortString());
			kiem(m, "luat di tat sau khi chet: trong 12000 tick thi tu dau cung duoc", CcHamNhieuTangCoLoiTat.ChotHam.duoc(true, 500, 12, 100, 12000, 600, 200) && !CcHamNhieuTangCoLoiTat.ChotHam.duoc(true, 500, 12, 12001, 12000, 600, 200)
				&& !CcHamNhieuTangCoLoiTat.ChotHam.duoc(true, 500, 12, 100, 12000, 100, 200), "100 tick duoc, 12001 khong, dang danh khong");
		});
		boQua("bam di tat ngay sau khi hoi sinh: nguoi gia cua Carpet thoat han khi chet, tri nho tam mat theo; can nguoi choi that");
		dong("cc." + ma);
	}

	private JsonObject chot(String khoa) {
		JsonObject c = soCua("ham_nhieu_tang_co_loi_tat").getAsJsonObject(nguoi(A).getStringUUID());
		return c == null || !c.has(khoa) ? null : c.getAsJsonObject(khoa);
	}

	// ---------- Dòng 33: lời nguyền, trạm biên, tái chiếm, mảnh bản đồ ----------
	private void dong33() {
		loiNguyen();
		tramBien();
		taiChiem();
		manhBanDo();
	}

	/** Khoá công trình bịa mang đúng lời nguyền này. */
	private String khoaNguyen(int luat) {
		for (int i = 0; ; i++) if (CcCongTrinhMangLoiNguyen.luat(dot + i, 0) == luat) return dot + i;
	}

	private void loiNguyen() {
		mo("6A-33", "cc.cong_trinh_mang_loi_nguyen");
		String m = muc, ma = "cong_trinh_mang_loi_nguyen", ct = congTrinh("san_boss");
		Mob[] x = new Mob[1];
		lam(() -> {
			anDi(B);
			vao(A, ct, hopCongTrinh(-12, 12), khoaNguyen(0));
		});
		cho("bong toi de len mat", 60, () -> nguoi(A).hasEffect(MobEffects.DARKNESS));
		lam(() -> {
			kiem(m, "loi nguyen bong toi", true, nguoi(A).getEffect(MobEffects.DARKNESS));
			vao(A, ct, hopCongTrinh(-12, 12), khoaNguyen(1));
			x[0] = quai(EntityTypes.HUSK, 0, 4, false, 100);
			x[0].setHealth(50);
		});
		nghi(105);
		lam(() -> {
			kiem(m, "loi nguyen hoi mau: quai ben trong tu hoi 1 mau moi giay", x[0].getHealth() >= 54 && x[0].getHealth() <= 56, "50 len " + x[0].getHealth() + " sau 105 tick");
			vao(A, ct, hopCongTrinh(-12, 12), khoaNguyen(2));
		});
		nghi(5);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			cam(p, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
			InteractionResult r = dungMon(p, false);
			kiem(m, "loi nguyen cam binh thuoc: khong uong duoc, binh con nguyen", r == InteractionResult.FAIL && !p.isUsingItem() && p.getMainHandItem().is(Items.POTION), r);
			haLoat(A, 11, 0, 3);
			kiem(m, "11 quai: chua go", !soCua(ma).has(khoaNguyen(2)) && nl(p, "tro_canh") == 0, soCua(ma));
			haLoat(A, 1, 0, 3);
			int thuong = CcCongTrinhMangLoiNguyen.thuong(Json2.nguyen(Kho2.mot("congtrinh", ct), "hang_ruong", 0));
			kiem(m, "quai thu 12: go duoc, thuong theo hang ruong cong mot bac", soCua(ma).has(khoaNguyen(2)) && nl(p, "tro_canh") == thuong, nl(p, "tro_canh") + "/" + thuong + " Tro Canh, " + ct);
			r = dungMon(p, false);
			kiem(m, "go roi thi uong thuoc duoc", r != InteractionResult.FAIL, r);
			p.stopUsingItem();
			vao(A, ct, hopCongTrinh(-12, 12), khoaNguyen(0));
		});
		nghi(5);
		lam(() -> {
			long truoc = nl(nguoi(A), "tro_canh");
			ket(A, bossGia(0, 3, maBoss()));
			kiem(m, "ha chu tuong thi go ngay", soCua(ma).has(khoaNguyen(0)) && nl(nguoi(A), "tro_canh") > truoc, "them " + (nl(nguoi(A), "tro_canh") - truoc) + " Tro Canh");
			kiem(m, "con yen ba ngay roi doi sang loi nguyen khac", CcCongTrinhMangLoiNguyen.conYen(0, 71999, 72000) && !CcCongTrinhMangLoiNguyen.conYen(0, 72000, 72000) && CcCongTrinhMangLoiNguyen.luat(khoaNguyen(0), 1) == 1, "luat 0 thanh " + CcCongTrinhMangLoiNguyen.luat(khoaNguyen(0), 1));
		});
		dong("cc." + ma);
	}

	private void tramBien() {
		mo("6A-33", "cc.tram_bien");
		String m = muc, ma = "tram_bien", ct = congTrinh("san_boss"), k1 = dot + "tram1", k2 = dot + "tram2";
		lam(() -> {
			anDi(B);
			trongSo("cc_cong_trinh_mang_loi_nguyen");
			dat(-6, 1, 0, Blocks.STONE_SLAB.defaultBlockState());
			dung(nguoi(A), -6, 3);
			vao(A, ct, hopCongTrinh(-12, -1), k1);
		});
		nghi(5);
		lam(() -> {
			haLoat(A, 12, -6, 6);
			dungCao(nguoi(A), -6, 1.6, 0);
		});
		nghi(15);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			moBam(A, ma, "nhan");
			JsonObject t = soCua(ma).getAsJsonObject("tram").getAsJsonObject(k1);
			kiem(m, "dung tren phien da ma nhan tram: cho dung la o phia tren phien", t != null && t.get("y").getAsInt() == san.getY() + 2, t + ", chan o y " + tron(p.getY() - san.getY()));
			cam(p, new ItemStack(Items.DIAMOND, 5));
			moBam(A, ma, "cat");
			int trongTui = dem(p, Items.DIAMOND);
			moBam(A, ma, "lay:0");
			kiem(m, "kho rieng: cat vao, lay ra du", trongTui == 0 && dem(p, Items.DIAMOND) == 5, "cat xong con " + trongTui + ", lay ra " + dem(p, Items.DIAMOND));
			var cu = p.getRespawnConfig();
			chinhLai.add(() -> {
				if (b.nguoi(A) != null) b.nguoi(A).setRespawnPosition(cu, false);
			});
			moBam(A, ma, "nghi");
			Vec3 ve = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING).position();
			kiem(m, "nghi o tram nen phien da: hoi sinh dung cho do", ve.distanceTo(Vec3.atBottomCenterOf(o(-6, 2, 0))) <= 1.5, ve);
			dung(p, 6, 0);
			vao(A, ct, hopCongTrinh(1, 12), k2);
		});
		nghi(5);
		lam(() -> {
			moBam(A, ma, "nhan");
			kiem(m, "chua don thi khong nhan duoc", !soCua(ma).getAsJsonObject("tram").has(k2), soCua(ma).getAsJsonObject("tram").keySet());
			haLoat(A, 12, 6, 4);
			moBam(A, ma, "nhan");
			kiem(m, "don xong thi nhan duoc tram thu hai", soCua(ma).getAsJsonObject("tram").has(k2), soCua(ma).getAsJsonObject("tram").keySet());
			moBam(A, ma, "di:" + k1);
			boolean yen = nguoi(A).getX() > san.getX();
			yenTran(nguoi(A));
			moBam(A, ma, "di:" + k1);
			kiem(m, "vua danh xong thi chua di duoc, yen roi thi toi dung tram kia", yen && nguoi(A).blockPosition().getX() == san.getX() - 6 && !nguoi(A).isInWall(), nguoi(A).position());
		});
		dong("cc." + ma);
	}

	private void taiChiem() {
		mo("6A-33", "cc.cong_trinh_tai_chiem");
		String m = muc, ma = "cong_trinh_tai_chiem", ct = congTrinh("san_boss"), kh = dot + "chiem", the = "dq2.cc118";
		int[] n = new int[1];
		BaiThu2.Viec boLau = () -> {
			JsonObject x = soCua(ma).has(kh) ? soCua(ma).getAsJsonObject(kh) : new JsonObject();
			if (!x.has("ten")) {
				x.addProperty("ten", "Chỗ thử");
				x.addProperty("x", san.getX());
				x.addProperty("z", san.getZ());
				x.addProperty("cap", 1);
			}
			x.addProperty("t", w.getGameTime() - 72000);
			soCua(ma).add(kh, x);
			dung(nguoi(A), 0, 0);
			khang(nguoi(A));
			vao(A, ct, hopCongTrinh(-12, 12), kh);
		};
		ghiChu("moc bo lau lui san ba ngay trong so, thay cho viec doi 72000 tick; moc do dung gio cua the gioi ma time add khong day duoc");
		lam(() -> {
			anDi(B);
			boLau.chay();
		});
		cho("quai chiem lai", 40, () -> !mang(the).isEmpty());
		lam(() -> {
			List<Mob> q = mang(the);
			kiem(m, "bo lau roi quay lai: dot cap 2 nhieu nhat 8 con, it nhat 5, khong con nao ket", q.size() >= 5 && q.size() <= CcCongTrinhTaiChiem.soQuai(2) && q.stream().noneMatch(Entity::isInWall), q.size() + " con");
			raBe(nguoi(A), 90, 0);
		});
		cho("di xa thi dot tan", 100, () -> mang(the).isEmpty());
		lam(() -> {
			kiem(m, "di xa: dot tan het, moc bo lau giu nguyen", mang(the).isEmpty() && soCua(ma).getAsJsonObject(kh).get("cap").getAsInt() == 1, soCua(ma).get(kh));
			dung(nguoi(A), 0, 0);
			khang(nguoi(A));
			vao(A, ct, hopCongTrinh(-12, 12), kh);
		});
		cho("vao lai thi dot dung lai", 40, () -> !mang(the).isEmpty());
		lam(() -> n[0] = mang(the).size());
		cho("dep het dot", 300, () -> {
			for (Mob q : mang(the)) ket(A, q);
			return soCua(ma).getAsJsonObject(kh).get("cap").getAsInt() == 2;
		});
		lam(() -> kiem(m, "dep het " + n[0] + " con: len cap, nhan Than Hon theo cap", nl(nguoi(A), "than_hon") == CcCongTrinhTaiChiem.thuong(2) && w.getGameTime() - soCua(ma).getAsJsonObject(kh).get("t").getAsLong() < 200, nl(nguoi(A), "than_hon") + " Than Hon, so " + soCua(ma).get(kh)));
		lam(boLau);
		cho("dot cap 3", 40, () -> !mang(the).isEmpty());
		lam(() -> {
			n[0] = mang(the).size();
			CongTac.dat("cc." + ma, false);
		});
		cho("tat khoa giua chung thi don het", 220, () -> mang(the).isEmpty());
		lam(() -> kiem(m, "tat khoa giua chung: quai cua dot duoc don", mang(the).isEmpty(), n[0] + " con con " + mang(the).size()));
		boQua("tat server giua dot: bai chay trong server nen khong tu tat duoc; phan don dung chung ham voi luc tat khoa");
		dong("cc." + ma);
	}

	private void manhBanDo() {
		mo("6A-33", "cc.manh_ban_do_co");
		String m = muc, ma = "manh_ban_do_co", ct = congTrinh("san_boss");
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			ghi(p, ma, "xui0", 39);
			ghi(p, ma, "xui1", 31);
			ghi(p, ma, "xui2", 2);
			ket(A, quai(EntityTypes.HUSK, 0, 2, false, 20));
			cam(p, cuoc(false));
			dap(A, o(3, 1, 3), Blocks.COAL_ORE.defaultBlockState(), 1);
			vao(A, ct, hopCongTrinh(-12, 12), dot + "manh");
		});
		nghi(5);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "ba nguon ba manh, cham nhat o quai thu 40, quang thu 32, cong trinh thu 3", hs(p, ma, "manh0") == 1 && hs(p, ma, "manh1") == 1 && hs(p, ma, "manh2") == 1, hs(p, ma, "manh0") + " " + hs(p, ma, "manh1") + " " + hs(p, ma, "manh2"));
			if (b.s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse("thapdem:mien"))) == null) {
				noi("BO QUA", "6A-33", "ghep manh ban do: server nay chua co Mien Thap Dem nen khong co noi de chi");
				return;
			}
			var cu = Noi.noi;
			chinhLai.add(() -> Noi.noi = cu);
			Noi.noi = (wn, gan, can) -> null;
			moBam(A, ma, "ghep");
			kiem(m, "tim khong ra cho: ba manh con nguyen", hs(p, ma, "manh0") + hs(p, ma, "manh1") + hs(p, ma, "manh2") == 3 && dem(p, Items.COMPASS) == 0, "3 manh");
			hetHoi(p);
			BlockPos dich = new BlockPos(1234, 70, -777);
			Noi.noi = (wn, gan, can) -> dich;
			moBam(A, ma, "ghep");
			ItemStack la = p.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(Items.COMPASS)).findFirst().orElse(ItemStack.EMPTY);
			var moc = la.get(DataComponents.LODESTONE_TRACKER);
			kiem(m, "ghep: la ban chi dung toa do cong trinh hiem, manh ve khong", moc != null && moc.target().isPresent() && moc.target().get().pos().equals(dich) && moc.target().get().dimension().identifier().toString().equals("thapdem:mien")
				&& hs(p, ma, "manh0") + hs(p, ma, "manh1") + hs(p, ma, "manh2") == 0, (moc == null ? "khong co la ban" : moc.target()) + ", dich ten " + chu(p, ma, "ten"));
		});
		ghiChu("noi dau tra loi cho cong trinh hiem duoc thay bang mot toa do biet truoc de so sanh; di toi noi that ma nhin thi xem tay");
		dong("cc." + ma);
	}

	// ---------- Dòng 34: hợp đồng, sổ công trình, la bàn, cảnh đẹp, quán rượu ----------
	private void dong34() {
		hopDong();
		soCongTrinh();
		laBan();
		canhDep();
		quanRuou();
	}

	private void hopDong() {
		mo("6A-34", "cc.hop_dong_tham_hiem");
		String m = muc, ma = "hop_dong_tham_hiem";
		String[] don = new String[1];
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			dat(3, 1, 0, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
			var cu = Noi.noi;
			chinhLai.add(() -> Noi.noi = cu);
			Noi.noi = (wn, gan, can) -> new BlockPos(600, 70, 800);
			InteractionResult r = bamKhoi(A, o(3, 1, 0), true);
			CongTac.dat("nd.congtrinh", true); // chỉ trong đúng lúc bấm, để hệ công trình không kịp chạy nhịp nào
			bam(A, ma, "nhan");
			CongTac.dat("nd.congtrinh", false);
			don[0] = chu(p, ma, "don");
			kiem(m, "cui bam bang thi mo trang, nhan duoc don", r == InteractionResult.SUCCESS && Kho2.mot("congtrinh", don[0]) != null, don[0] + ", " + chu(p, ma, "noi"));
			dayTui(p);
			vao(A, don[0], hopCongTrinh(-12, 12), dot + "don");
		});
		nghi(5);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "tui day: chua lay tin vat, don con nguyen", dem(p, Items.PAPER) == 0 && chu(p, ma, "don").equals(don[0]), dem(p, Items.PAPER) + " tin vat");
			p.getInventory().clearContent();
			vao(A, don[0], hopCongTrinh(-12, 12), dot + "don");
		});
		nghi(5);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "vao dung cong trinh: lay duoc mot tin vat", dem(p, Items.PAPER) == 1, dem(p, Items.PAPER) + " tin vat");
			ItemStack vat = p.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(Items.PAPER)).findFirst().orElse(ItemStack.EMPTY).copy();
			p.getInventory().clearContent();
			cam(p, vat);
			bamKhoi(A, o(3, 1, 0), true);
			int thuong = LuatHopDong.thuong(0, 2, 300, 10);
			kiem(m, "nop dung bang: nhan Dong An, don xong", dem(p, Items.PAPER) == 0 && nl(p, "dong_an") == thuong && chu(p, ma, "don").isEmpty() && hs(p, ma, "xong") == 1, nl(p, "dong_an") + " Dong An");
			kiem(m, "noi cang xa thuong cang nhieu, co tran", LuatHopDong.thuong(299, 2, 300, 10) == 2 && LuatHopDong.thuong(1500, 2, 300, 10) == 7 && LuatHopDong.thuong(99999, 2, 300, 10) == 10, "2, 7, 10");
		});
		dong("cc." + ma);
	}

	private void soCongTrinh() {
		mo("6A-34", "cc.so_cong_trinh_da_pha");
		String m = muc, ma = "so_cong_trinh_da_pha", boss = congTrinh("san_boss"), oQuai = congTrinh("o_quai"), khac = congTrinh("di_tich");
		lam(() -> {
			anDi(B);
			vao(A, boss, hopCongTrinh(-12, 12), dot + "so1");
		});
		nghi(5);
		lam(() -> {
			dung(nguoi(A), 0, 22);
			tinHaBoss(maBoss(), nguoi(A));
			kiem(m, "san boss: gop cong ha boss, dung ngoai mep 10 khoi van ghi", hs(nguoi(A), ma, "d." + boss) == 1, boss);
			dung(nguoi(A), 0, 0);
			vao(A, oQuai, hopCongTrinh(-12, 12), dot + "so2");
		});
		nghi(5);
		lam(() -> {
			haLoat(A, 3, 0, 3);
			long ba = hs(nguoi(A), ma, "d." + oQuai);
			haLoat(A, 1, 0, 3);
			kiem(m, "noi co o quai: ha con thu 4 ben trong thi ghi", ba == 0 && hs(nguoi(A), ma, "d." + oQuai) == 1, "3 con: " + ba + ", 4 con: " + hs(nguoi(A), ma, "d." + oQuai));
			vao(A, khac, hopCongTrinh(-12, 12), dot + "so3");
		});
		nghiNhanh(300);
		lam(() -> kiem(m, "noi khac: 15 giay thi chua ghi", hs(nguoi(A), ma, "d." + khac) == 0, hs(nguoi(A), ma, "d." + khac)));
		nghiNhanh(340);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "noi khac: o lai du 30 giay thi ghi", hs(p, ma, "d." + khac) == 1, hs(p, ma, "d." + khac));
			String v = Json2.chu(Kho2.mot("congtrinh", khac), "vung", "");
			CcCanhDepGhiVaoSo.cuaVung(Kho2.tatCa("congtrinh"), v).stream().limit(5).forEach(x -> ghi(p, ma, "d." + x, 1));
			CongThucVung.Che c = CongThucVung.BANG.get(v)[0];
			p.getInventory().clearContent();
			cam(p, new ItemStack(mon("minecraft:" + c.vao()), c.soVao()));
			moBam(A, ma, "che:" + v + ":0");
			kiem(m, "du bo cua vung: che duoc vat lieu, tru dung so", dem(p, mon("minecraft:" + c.ra())) == 8 && dem(p, mon("minecraft:" + c.vao())) == 0, v + ": " + dem(p, mon("minecraft:" + c.ra())) + " " + c.ra());
		});
		dong("cc." + ma);
	}

	private void laBan() {
		mo("6A-34", "cc.la_ban_linh_cam");
		String m = muc, ma = "la_ban_linh_cam";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			cam(p, new ItemStack(Items.COMPASS));
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.AMETHYST_SHARD, 4));
			InteractionResult r = dungMon(p, true);
			ItemStack la = p.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(Items.COMPASS)).findFirst().orElse(ItemStack.EMPTY).copy();
			kiem(m, "cui che: mot la ban linh cam, het 4 thach anh", r == InteractionResult.SUCCESS && la.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr("cc122", false) && p.getOffhandItem().isEmpty(), la.getHoverName().getString());
			p.getInventory().clearContent();
			cam(p, la);
			dat(8, 1, 0, Blocks.CHEST.defaultBlockState());
			((RandomizableContainerBlockEntity) w.getBlockEntity(o(8, 1, 0))).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
		});
		nghi(25);
		lam(() -> {
			int luc = coChe(ma).nho(nguoi(A), "nhip", () -> new int[1])[0];
			kiem(m, "cach ruong 8 khoi: la ban go nhip", luc > 0 && Nhip2.tick() - luc < 60, "go cach day " + (Nhip2.tick() - luc) + " tick, nhip hien " + LuatLaBan.khoang(8, 16, 10, 50) + " tick");
			kiem(m, "cang gan nhip cang don", LuatLaBan.khoang(1, 16, 10, 50) < LuatLaBan.khoang(8, 16, 10, 50) && LuatLaBan.khoang(8, 16, 10, 50) < LuatLaBan.khoang(16, 16, 10, 50), LuatLaBan.khoang(1, 16, 10, 50) + " < " + LuatLaBan.khoang(8, 16, 10, 50) + " < " + LuatLaBan.khoang(16, 16, 10, 50));
			dung(nguoi(A), 6, 0);
			bamKhoi(A, o(8, 1, 0), false);
		});
		nghi(4);
		lam(() -> {
			kiem(m, "mo ruong khi cam la ban: mot Dong An", nl(nguoi(A), "dong_an") == 1 && nguoi(A).containerMenu != nguoi(A).inventoryMenu, nl(nguoi(A), "dong_an"));
			nguoi(A).closeContainer();
			bamKhoi(A, o(8, 1, 0), false);
		});
		nghi(4);
		lam(() -> {
			kiem(m, "mo lai ruong cu: khong duoc them", nl(nguoi(A), "dong_an") == 1, nl(nguoi(A), "dong_an"));
			nguoi(A).closeContainer();
		});
		dong("cc." + ma);
	}

	private void canhDep() {
		mo("6A-34", "cc.canh_dep_ghi_vao_so");
		String m = muc, ma = "canh_dep_ghi_vao_so", ct = congTrinh("di_tich");
		String v = Json2.chu(Kho2.mot("congtrinh", ct), "vung", "");
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			var bang = w.getScoreboard();
			if (bang.getPlayerTeam("cc195_" + v) == null) chinhLai.add(() -> {
				var doi = bang.getPlayerTeam("cc195_" + v);
				if (doi != null) bang.removePlayerTeam(doi);
			});
			HoSo.ghiSo(p, Mon2.khoa("diachi." + ct), 1);
			List<String> ds = CcCanhDepGhiVaoSo.cuaVung(Kho2.tatCa("congtrinh"), v);
			ds.stream().filter(x -> !x.equals(ct)).limit(CcCanhDepGhiVaoSo.canBo(ds.size(), 5) - 1).forEach(x -> ghi(p, ma, "ve." + x, 1));
			vao(A, ct, hopCongTrinh(-12, 12), dot + "canh");
		});
		nghiNhanh(200);
		lam(() -> kiem(m, "moi dung 10 giay thi chua ghi", hs(nguoi(A), ma, "ve." + ct) == 0, hs(nguoi(A), ma, "ve." + ct)));
		nghiNhanh(260);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "dung yen du 20 giay: ghi canh, 8 Tro Canh, du bo cua vung", hs(p, ma, "ve." + ct) == 1 && nl(p, "tro_canh") == 8 && hs(p, ma, "bo." + v) == 1, ct + ", tro " + nl(p, "tro_canh") + ", bo " + v + " " + hs(p, ma, "bo." + v));
			moBam(A, ma, "khung:" + v);
			var doi = w.getScoreboard().getPlayersTeam(A);
			kiem(m, "deo khung: vao doi mang khung cua vung", doi != null && doi.getName().equals("cc195_" + v), doi == null ? "khong co doi" : doi.getName());
			CongTac.dat("cc." + ma, false);
		});
		cho("tat khoa thi go khung", 220, () -> w.getScoreboard().getPlayersTeam(A) == null);
		lam(() -> kiem(m, "tat khoa: khung duoc go, ho so con", w.getScoreboard().getPlayersTeam(A) == null && hs(nguoi(A), ma, "bo." + v) == 1, "khong con doi"));
		dong("cc." + ma);
	}

	private void quanRuou() {
		mo("6A-34", "cc.quan_ruou_co_khach_ke_tin");
		String m = muc, ma = "quan_ruou_co_khach_ke_tin", chua = "cc." + CHUA;
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			trongSo("cc_" + CHUA);
			dat(3, 1, 3, Blocks.BARREL.defaultBlockState());
			dat(3, 2, 3, Blocks.LANTERN.defaultBlockState());
			dat(4, 1, 3, Blocks.OAK_STAIRS.defaultBlockState());
			bamKhoi(A, o(3, 2, 3), false);
			kiem(m, "thieu ghe thi khach chua ngoi", chu(p, ma, "cu").isEmpty(), "chua co tin");
			dat(2, 1, 3, Blocks.OAK_STAIRS.defaultBlockState());
			JsonObject s = soCua(CHUA);
			s.addProperty("id", UUID.randomUUID().toString());
			s.addProperty("vung", "sa_mac");
			s.addProperty("kho", 3);
			s.addProperty("cuoi", o(0, 1, 0).asLong());
			bat(chua, true); // chỉ trong tick này, để có đúng một mẩu tin biết trước
			long t = System.nanoTime();
			InteractionResult r = bamKhoi(A, o(3, 2, 3), false);
			double ms = (System.nanoTime() - t) / 1e6;
			CongTac.dat(chua, false);
			List.copyOf(s.keySet()).forEach(s::remove);
			String tin = chu(p, ma, "cu");
			kiem(m, "du ghe: khach ke dung chuyen dang co", r == InteractionResult.SUCCESS && tin.contains(san.getX() + ", " + san.getZ()), tin);
			kiem(m, "bam mot cai khong lam khung server", ms < 50, tron(ms) + " ms");
			bamKhoi(A, o(3, 2, 3), false);
			kiem(m, "bam nua thi chua co khach moi", hs(p, ma, "lan") == 1 && coChe(ma).conHoi(p, "khach") > 0, "con " + coChe(ma).conHoi(p, "khach") + " tick");
			hetHoi(p);
			CongTac.dat("nd.congtrinh", true); // lượt này hỏi thật nơi có công trình lạ
			t = System.nanoTime();
			bamKhoi(A, o(3, 2, 3), false);
			ms = (System.nanoTime() - t) / 1e6;
			kiem(m, "hoi tin ve cong trinh la cung khong khung server", ms < 50, tron(ms) + " ms, tin moi nhat: " + chu(p, ma, "cu").split("\n")[0]);
			bamKhoi(A, o(3, 2, 3), false); // bấm dồn lúc khách còn đang nghĩ
			bamKhoi(A, o(3, 2, 3), false);
		});
		boolean[] co = new boolean[1];
		int[] dem = new int[2]; // số tick đã đợi tới lúc có tin, số tick xem thêm sau đó
		long[] lauNhat = new long[1];
		cho("tin cong trinh toi", 300, false, () -> { // nơi trả lời được phép tìm ở nền rồi báo sau
			lauNhat[0] = Math.max(lauNhat[0], tickNs[Math.floorMod(soTick - 1, tickNs.length)]);
			if (!co[0]) dem[0]++;
			co[0] = chu(nguoi(A), ma, "cu").contains("công trình bạn chưa tìm ra");
			return co[0] && ++dem[1] > 2; // tick có câu trả lời chỉ được ghi sau khi nó chạy xong, nên xem thêm hai tick
		});
		lam(() -> {
			CongTac.dat("nd.congtrinh", false);
			kiem(m, "khach ke duoc mot cong trinh chua tim ra", co[0], chu(nguoi(A), ma, "cu").split("\n")[0] + ", doi " + dem[0] + " tick"); // không có tin thì các phép đo mili giây là đo một lần hỏi rỗng
			kiem(m, "suot luc hoi va cho: khong tick nao khung server", co[0] && lauNhat[0] > 0 && lauNhat[0] < 50_000_000L, "tick lau nhat " + tron(lauNhat[0] / 1e6) + " ms");
			kiem(m, "bam don luc khach dang nghi: van chi mot mau tin", hs(nguoi(A), ma, "lan") == 2, hs(nguoi(A), ma, "lan") + " mau ca muc");
		});
		nghi(20);
		lam(() -> {
			long lau = 0;
			for (long x : tickNs) lau = Math.max(lau, x);
			noi("GHI CHU", "6A-34", "tick lau nhat trong 100 tick vua qua: " + tron(lau / 1e6) + " ms");
		});
		dong("cc." + ma);
	}

	void ghiTick(long ns) {
		tickNs[soTick++ % tickNs.length] = ns;
	}

	// ---------- Dòng 35: khế ước, uy tín, chuỗi nhiệm vụ, chia phần ----------
	private void dong35() {
		kheUoc();
		uyTin();
		chuoiViec();
		chiaPhan();
	}

	private void kheUoc() {
		mo("6A-35", "cc.bang_khe_uoc");
		String m = muc, ma = "bang_khe_uoc";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			ghiChu(p, ma, "v0", "quang");
			ghiChu(p, ma, "v1", "diet");
			ghiChu(p, ma, "v2", "xa");
			p.setExperienceLevels(5);
			moBam(A, ma, "nhan:0");
			long can = hs(p, ma, "c0");
			kiem(m, "nhan khe uoc dao quang: coc 3 cap", p.experienceLevel == 2 && can > 0, "cap 5 con " + p.experienceLevel + ", phai dao " + can);
			cam(p, cuoc(true));
			dap(A, o(3, 1, 3), Blocks.IRON_ORE.defaultBlockState(), 10);
			kiem(m, "Lua Cham dat roi dap: khong tinh", hs(p, ma, "d0") == 0, hs(p, ma, "d0"));
			cam(p, cuoc(false));
			dap(A, o(3, 1, 3), Blocks.IRON_ORE.defaultBlockState(), (int) can);
			kiem(m, "cuoc thuong: tinh du", hs(p, ma, "d0") == can, hs(p, ma, "d0") + "/" + can);
			moBam(A, ma, "linh:0");
			kiem(m, "linh: tra lai 3 cap va 4 Dong An", p.experienceLevel == 5 && nl(p, "dong_an") >= 4 && hs(p, ma, "c0") == 0, "cap " + p.experienceLevel + ", dong an " + nl(p, "dong_an"));
			long an = nl(p, "dong_an");
			moBam(A, ma, "nhan:1");
			moBam(A, ma, "bo:1");
			kiem(m, "bo giua chung: mat coc, khong duoc gi", p.experienceLevel == 2 && nl(p, "dong_an") == an && hs(p, ma, "c1") == 0, "cap " + p.experienceLevel);
			p.setExperienceLevels(2);
			moBam(A, ma, "nhan:2");
			kiem(m, "thieu cap thi khong nhan duoc", hs(p, ma, "c2") == 0 && p.experienceLevel == 2, "cap " + p.experienceLevel);
		});
		dong("cc." + ma);
	}

	private void uyTin() {
		mo("6A-35", "cc.uy_tin_voi_phe");
		String m = muc, ma = "uy_tin_voi_phe";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			cam(p, cuoc(false));
			dap(A, o(3, 1, 3), Blocks.IRON_ORE.defaultBlockState(), 2);
			long truoc = hs(p, ma, "d.ren");
			moBam(A, ma, "ghi");
			dap(A, o(3, 1, 3), Blocks.IRON_ORE.defaultBlockState(), 3);
			cam(p, cuoc(true));
			dap(A, o(3, 1, 3), Blocks.IRON_ORE.defaultBlockState(), 5);
			kiem(m, "ghi danh roi viec moi tinh, Lua Cham khong tinh", truoc == 0 && hs(p, ma, "d.ren") == 3, truoc + " roi " + hs(p, ma, "d.ren"));
			p.getInventory().clearContent();
			cam(p, new ItemStack(Items.BOOK, 4));
			moBam(A, ma, "sach");
			kiem(m, "nop 4 sach: hoc gia them 10 diem", hs(p, ma, "d.hoc") == 10 && dem(p, Items.BOOK) == 0, hs(p, ma, "d.hoc"));
			ghi(p, ma, "d.san", 39);
			haLoat(A, 1, 0, 2);
			kiem(m, "ha mot quai: tho san len 40 diem", hs(p, ma, "d.san") == 40, hs(p, ma, "d.san"));
			p.getInventory().clearContent();
			cam(p, new ItemStack(Items.EMERALD, 3));
			moBam(A, ma, "mua:san:0");
			kiem(m, "bac 1: 3 ngoc lay 24 mui ten", dem(p, Items.ARROW) == 24 && dem(p, Items.EMERALD) == 0, dem(p, Items.ARROW) + " mui ten");
			ghi(p, ma, "d.ren", 120);
			p.getInventory().add(new ItemStack(Items.EMERALD, 3));
			moBam(A, ma, "mua:san:0");
			boolean chan = dem(p, Items.EMERALD) == 3;
			p.getInventory().add(new ItemStack(Items.EMERALD));
			moBam(A, ma, "mua:san:0");
			kiem(m, "phe khac hon mot bac: gia len 4 ngoc", chan && dem(p, Items.ARROW) == 48 && dem(p, Items.EMERALD) == 0, "3 ngoc bi tu choi: " + chan + ", co " + dem(p, Items.ARROW) + " mui ten");
		});
		dong("cc." + ma);
	}

	private void chuoiViec() {
		mo("6A-35", "cc.chuoi_nhiem_vu_nhieu_hoi");
		String m = muc, ma = "chuoi_nhiem_vu_nhieu_hoi";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			moBam(A, ma, "batdau");
			String dauTien = chu(p, ma, "hoi");
			moBam(A, ma, "re:lua");
			boolean chan = chu(p, ma, "hoi").equals(dauTien);
			ghi(p, ma, "dem", 10);
			moBam(A, ma, "re:lua");
			kiem(m, "du 10 quai moi re nhanh duoc", dauTien.equals("mo") && chan && chu(p, ma, "hoi").equals("lua") && hs(p, ma, "dem") == 0, dauTien + " sang " + chu(p, ma, "hoi"));
			ghiChu(p, ma, "hoi", "bang2");
			ghi(p, ma, "dem", 13);
			quanXa(o(0, 1, 0), 12, "minecraft:desert");
			haLoat(A, 1, 0, 2);
			long lac = hs(p, ma, "dem");
			quanXa(o(0, 1, 0), 12, "minecraft:swamp");
			haLoat(A, 2, 0, 2);
			kiem(m, "sai vung khong tinh, du 15 con trong rung dam thi tron nhanh", lac == 13 && hs(p, ma, "xong.bang2") == 1 && chu(p, ma, "hoi").isEmpty(), "ngoai vung " + lac + ", xong " + hs(p, ma, "xong.bang2") + ", vung " + Vung.cua(w, o(0, 1, 2)));
			dayTui(p);
			moBam(A, ma, "vat:bang2");
			boolean giu = hs(p, ma, "vat.bang2") == 0;
			p.getInventory().clearContent();
			moBam(A, ma, "vat:bang2");
			moBam(A, ma, "vat:bang2");
			kiem(m, "thanh vat: tui day thi con giu, nhan roi thi chi mot", giu && dem(p, Items.ENCHANTED_GOLDEN_APPLE) == 1 && hs(p, ma, "vat.bang2") == 1, dem(p, Items.ENCHANTED_GOLDEN_APPLE));
			p.getInventory().clearContent();
			p.getInventory().add(new ItemStack(Items.BOOK, 8));
			p.getInventory().add(new ItemStack(Items.AMETHYST_SHARD, 16));
			moBam(A, ma, "ren:bang2");
			moBam(A, ma, "ren:bang2");
			kiem(m, "cong thuc hoc duoc: lam lai duoc", nl(p, "trang_su") == 2 && dem(p, Items.BOOK) == 0 && dem(p, Items.AMETHYST_SHARD) == 0, nl(p, "trang_su") + " trang su");
		});
		dong("cc." + ma);
	}

	private JsonObject viecCuaA() {
		return soCua("nhiem_vu_chia_phan_bat").getAsJsonObject(nguoi(A).getStringUUID());
	}

	private void oDen(ServerPlayer p, int i) {
		JsonObject v = viecCuaA();
		int[] d = LuatChiaPhan.diem(v.get("x").getAsInt(), v.get("z").getAsInt(), v.get("huong").getAsInt(), 15, i);
		dung(p, d[0] - san.getX(), d[1] - san.getZ());
	}

	private void chiaPhan() {
		mo("6A-35", "cc.nhiem_vu_chia_phan_bat");
		String m = muc, ma = "nhiem_vu_chia_phan_bat";
		int[] n = new int[2];
		lam(() -> {
			chinh(ma, "cach", 15); // hai ngọn trong lòng sân thử
			moBam(A, ma, "nhan");
			moBam(B, ma, "vao:" + nguoi(A).getStringUUID());
			kiem(m, "mot nguoi nhan, mot nguoi vao lam cung", viecCuaA() != null && viecCuaA().has("ban"), viecCuaA());
			oDen(nguoi(A), 0);
			oDen(nguoi(B), 1);
		});
		nghiNhanh(105);
		lam(() -> {
			n[0] = viecCuaA().get("a").getAsInt();
			n[1] = viecCuaA().get("b").getAsInt();
			kiem(m, "hai nguoi hai ngon: moi ngon 3 nhip mot giay", n[0] >= 12 && n[0] <= 18 && n[1] >= 12 && n[1] <= 18, n[0] + " va " + n[1] + " sau 105 tick");
			oDen(nguoi(B), 0);
		});
		nghiNhanh(65);
		lam(() -> {
			int a = viecCuaA().get("a").getAsInt() - n[0];
			kiem(m, "dung chung mot ngon: nguoi kia khong thap ho duoc", a >= 6 && a <= 12 && viecCuaA().get("b").getAsInt() == n[1], "ngon chung them " + a + ", ngon kia van " + n[1]);
			ServerLevel nether = b.s.getLevel(Level.NETHER);
			anDi(B);
			nguoi(B).teleportTo(nether, 0.5, 200, 0.5, Set.of(), 0, 0, true);
			oDen(nguoi(A), 1);
			n[1] = viecCuaA().get("b").getAsInt();
		});
		nghiNhanh(105);
		lam(() -> {
			int them = viecCuaA().get("b").getAsInt() - n[1];
			kiem(m, "ban sang chieu khac: nguoi o lai thap duoc ca hai, mot nhip mot giay", them >= 4 && them <= 6, "ngon thu hai them " + them);
			viecCuaA().addProperty("a", 60);
			viecCuaA().addProperty("b", 58);
		});
		cho("thap not hai nhip cuoi", 80, () -> !soCua(ma).has(nguoi(A).getStringUUID()));
		nghi(5);
		lam(() -> {
			ServerPlayer p = nguoi(A), q = nguoi(B);
			kiem(m, "xong viec: ca hai deu duoc 3 Dong An va 20 Tro Canh", nl(p, "dong_an") == 3 && nl(p, "tro_canh") == 20 && nl(q, "dong_an") == 3 && nl(q, "tro_canh") == 20, nl(p, "dong_an") + "/" + nl(p, "tro_canh") + " va " + nl(q, "dong_an") + "/" + nl(q, "tro_canh"));
		});
		ghiChu("hai ngon den cach 48 khoi duoc rut con 15 de nam trong san; thoi gian 60 nhip giu nguyen, hai nhip cuoi moi chay that");
		dong("cc." + ma);
	}

	// ---------- Dòng 36: xe hàng, lệnh truy nã ----------
	private void dong36() {
		xeHang();
		truyNa();
	}

	@SuppressWarnings("unchecked")
	private static Map<UUID, CcHoTongXeHangCuaPhe.XeHang.Chuyen> chuyen() {
		try {
			return (Map<UUID, CcHoTongXeHangCuaPhe.XeHang.Chuyen>) truong(CcHoTongXeHangCuaPhe.class, "di").get(tim(CcHoTongXeHangCuaPhe.class));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void xeHang() {
		mo("6A-36", "cc.ho_tong_xe_hang_cua_phe");
		String m = muc, ma = "ho_tong_xe_hang_cua_phe", the = "dq2.coche.xehang";
		CcHoTongXeHangCuaPhe.XeHang.Chuyen[] c = new CcHoTongXeHangCuaPhe.XeHang.Chuyen[1];
		int[] n = new int[2];
		List<Map<UUID, CcHoTongXeHangCuaPhe.XeHang.Chuyen>> di = new ArrayList<>(); // tìm một lần rồi giữ, khỏi dò lại mỗi tick
		lam(() -> {
			anDi(B);
			khang(nguoi(A));
			dung(nguoi(A), -8, 0);
			moBam(A, ma, "di:0");
			di.add(chuyen());
			c[0] = di.getFirst().get(nguoi(A).getUUID());
			if (c[0] == null) throw new IllegalStateException("xe khong khoi hanh");
			c[0].dx = san.getX() + 8; // đích thật cách 40 khối là ra khỏi sân: kéo về mép bên kia
			c[0].dz = san.getZ();
			c[0].dai = 16;
			n[0] = Nhip2.tick();
			ServerPlayer p = nguoi(A);
			List<InteractionResult> r = new ArrayList<>();
			for (Item x : List.of(Items.CHEST, Items.SADDLE, Items.GOLDEN_CARROT, Items.LEAD)) {
				cam(p, new ItemStack(x));
				r.add(UseEntityCallback.EVENT.invoker().interact(p, w, InteractionHand.MAIN_HAND, c[0].xe, new net.minecraft.world.phys.EntityHitResult(c[0].xe)));
			}
			kiem(m, "xe len duong; ruong, yen, thuc an deu bi chan, day dat thi khong", r.subList(0, 3).stream().allMatch(x -> x == InteractionResult.FAIL) && r.get(3) != InteractionResult.FAIL, r);
			p.getInventory().clearContent();
		});
		Set<UUID> cuop = new HashSet<>();
		choNhanh("ho tong toi noi", 1500, () -> {
			for (Mob q : mang("dq2.tran.xehang")) {
				if (cuop.add(q.getUUID()) && q.isInWall()) n[1]++;
				ket(A, q);
			}
			ServerPlayer p = nguoi(A);
			if (hs(p, ma, "u0") == 1) return true;
			if (c[0].xe.isAlive() && p.distanceTo(c[0].xe) > 5) p.teleportTo(w, c[0].xe.getX() - 2, san.getY() + 1, c[0].xe.getZ(), Set.of(), 0, 0, true);
			return false;
		});
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "chuyen tron: phuc kich du hai dot, cuop khong ket", c[0].phuc == 2 && cuop.size() >= 2 && n[1] == 0, c[0].phuc + " dot, " + cuop.size() + " ten cuop, " + n[1] + " con ket, di het " + (Nhip2.tick() - n[0]) + " tick");
			kiem(m, "toi noi: 6 Tro Canh, 16 mui ten, 4 thit bo", nl(p, "tro_canh") == 6 && dem(p, Items.ARROW) == 16 && dem(p, Items.COOKED_BEEF) == 4, nl(p, "tro_canh") + ", " + dem(p, Items.ARROW) + ", " + dem(p, Items.COOKED_BEEF));
			kiem(m, "xe di ve, khong con con la nao", mang(the).isEmpty() && di.getFirst().isEmpty(), mang(the).size());
			hetHoi(p);
			dung(p, 0, 0);
			moBam(A, ma, "di:1");
			kiem(m, "chuyen thu hai len duong", di.getFirst().containsKey(p.getUUID()), mang(the).size() + " xe");
			raBe(p, 500, 0);
		});
		choNhanh("di xa 500 khoi thi bo chuyen", 1500, () -> di.getFirst().isEmpty());
		lam(() -> dung(nguoi(A), 0, 0));
		nghi(210); // hai lượt quét 100 tick: lượt đầu có thể rơi vào lúc thực thể của chunk chưa nạp xong
		lam(() -> {
			kiem(m, "di xa 500 khoi roi quay lai: khong con con la mo coi", mang(the).isEmpty(), mang(the).size() + " con");
			hetHoi(nguoi(A));
			moBam(A, ma, "di:2");
			n[0] = mang(the).size();
			CongTac.dat("cc." + ma, false);
		});
		cho("tat khoa giua chuyen thi don xe", 220, true, () -> mang(the).isEmpty() && di.getFirst().isEmpty(), () -> "luc tat khoa co " + n[0] + " xe, nay con " + mang(the).size() + " o " + mang(the).stream().map(x -> x.blockPosition().toShortString()).toList() + ", " + di.getFirst().size() + " chuyen trong so");
		lam(() -> kiem(m, "tat khoa giua chuyen: xe duoc don", n[0] == 1 && mang(the).isEmpty(), n[0] + " con con " + mang(the).size()));
		ghiChu("dich cua chuyen duoc keo ve cach 16 khoi de nam trong san; duong rung nui that thi xem bang mat");
		dong("cc." + ma);
	}

	@SuppressWarnings("unchecked")
	private static Map<UUID, CcLenhTruyNaGiuaBanBe.Ke> keVuaHa() {
		try {
			return (Map<UUID, CcLenhTruyNaGiuaBanBe.Ke>) truong(CcLenhTruyNaGiuaBanBe.class, "vua").get(tim(CcLenhTruyNaGiuaBanBe.class));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static CcLenhTruyNaGiuaBanBe.Ke ke(Mob x, ServerLevel w) {
		return new CcLenhTruyNaGiuaBanBe.Ke(x.getUUID(), w, x.getName().getString(), false, x.getBlockX(), x.getBlockZ());
	}

	private void truyNa() {
		mo("6A-36", "cc.lenh_truy_na_giua_ban_be");
		String m = muc, ma = "lenh_truy_na_giua_ban_be";
		Mob[] x = new Mob[1];
		CcLenhTruyNaGiuaBanBe.Ke[] nho = new CcLenhTruyNaGiuaBanBe.Ke[1];
		UUID[] a = new UUID[1];
		int[] n = {0};
		boolean[] guc = new boolean[1];
		lam(() -> {
			dung(nguoi(B), -20, -20);
			a[0] = nguoi(A).getUUID();
			NguyenLieu.cong(nguoi(A), "tro_canh", 100);
			x[0] = quai(EntityTypes.HUSK, 0, 3, false, 40);
			biDanh(x[0], nguoi(A), 500);
			nho[0] = keVuaHa().get(a[0]);
		});
		cho("bi quai ha", 200, () -> { // máy có mod gục: gục trước, để cơ chế kịp nhớ con quái, rồi mới chết hẳn
			ServerPlayer p = b.nguoi(A);
			if (p == null || !p.isAlive()) return true; // nhớ rồi cũng phải đợi người giả thoát hẳn, không thì goiLai gặp người sắp biến mất
			guc[0] |= Guc.dangGuc(p);
			if (nho[0] == null && ++n[0] % 45 == 0) {
				chetThat(A);
				nho[0] = keVuaHa().get(a[0]); // đọc ngay: người giả thoát ở nhịp sau, cơ chế quên theo
			}
			return false;
		});
		lam(() -> {
			kiem(m, "bi quai ha: nho dung con quai, giu no lai", nho[0] != null && nho[0].id().equals(x[0].getUUID()) && x[0].isPersistenceRequired(), (nho[0] == null ? "khong nho" : nho[0].ten() + ", " + x[0].entityTags()) + ", co guc truoc: " + guc[0]);
			x[0].removeTag(CcLenhTruyNaGiuaBanBe.CHO); // người giả thoát hẳn khi chết nên cơ chế quên lệnh; giữ con quái cho phần sau
			if (nho[0] == null) nho[0] = ke(x[0], w);
		});
		ghiChu("nguoi gia thoat han khi chet nen bai dat lai tri nho ke vua ha ho; nguoi choi that thi hoi sinh la con");
		goiLai(A);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			dung(p, 0, -4);
			NguyenLieu.cong(p, "tro_canh", 100 - nl(p, "tro_canh"));
			keVuaHa().put(p.getUUID(), nho[0]);
			String id = x[0].getStringUUID();
			moBam(A, ma, "treo:0");
			boolean treo = soCua(ma).getAsJsonObject("lenh").has(id);
			kiem(m, "treo 16: tru dung 16, quai mang ten", treo && nl(p, "tro_canh") == 84 && x[0].hasCustomName(), nl(p, "tro_canh") + ", " + x[0].getName().getString());
			moBam(A, ma, "rut:" + id);
			kiem(m, "rut lai: hoan du 100", treo && nl(p, "tro_canh") == 100 && !soCua(ma).getAsJsonObject("lenh").has(id), nl(p, "tro_canh"));
			keVuaHa().put(p.getUUID(), nho[0]);
			moBam(A, ma, "treo:0");
			ket(B, x[0]);
		});
		nghi(3);
		lam(() -> {
			kiem(m, "ban san ho: ban nhan 16, lenh xong", nl(nguoi(B), "tro_canh") == 16 && nl(nguoi(A), "tro_canh") == 84 && soCua(ma).getAsJsonObject("lenh").isEmpty() && hs(nguoi(B), ma, "san") == 1, nl(nguoi(B), "tro_canh") + " va " + nl(nguoi(A), "tro_canh"));
			Mob y = quai(EntityTypes.HUSK, 0, 3, false, 40);
			keVuaHa().put(nguoi(A).getUUID(), ke(y, w));
			moBam(A, ma, "treo:0");
			ket(A, y);
		});
		nghi(3);
		lam(() -> {
			kiem(m, "tu ha ke minh treo: duoc hoan du", nl(nguoi(A), "tro_canh") == 84, nl(nguoi(A), "tro_canh"));
			keVuaHa().put(nguoi(A).getUUID(), ke(x[0], w));
			moBam(A, ma, "treo:0");
			kiem(m, "quai da chet thi khong treo duoc, khong mat gi", nl(nguoi(A), "tro_canh") == 84 && soCua(ma).getAsJsonObject("lenh").isEmpty(), nl(nguoi(A), "tro_canh"));
			Mob z = quai(EntityTypes.HUSK, 0, 3, false, 40);
			keVuaHa().put(nguoi(A).getUUID(), ke(z, w));
			moBam(A, ma, "treo:0");
			x[0] = z.convertTo(EntityTypes.ZOMBIE, ConversionParams.single(z, true, false), y -> {}); // đúng đường game đi khi husk ngập nước
			kiem(m, "ke bi treo doi dang: lenh theo con moi", soCua(ma).getAsJsonObject("lenh").has(x[0].getStringUUID()) && !soCua(ma).getAsJsonObject("lenh").has(z.getStringUUID()), soCua(ma).getAsJsonObject("lenh"));
			ket(B, x[0]);
		});
		nghi(3);
		lam(() -> {
			kiem(m, "ha ke da doi dang: van nhan tien treo", nl(nguoi(B), "tro_canh") == 32 && soCua(ma).getAsJsonObject("lenh").isEmpty(), nl(nguoi(B), "tro_canh"));
		});
		dong("cc." + ma);
	}

	// ---------- Dòng 37: sự cố máy, lõi máy ----------
	private void dong37() {
		suCoMay();
		loiMay();
		boQua("chin mau may that, moi may 10 phut va so mspt cua chung: qua 90 phut, khong vua bai duoi 10 phut; bai thu tren mot hop may ghi thang vao so may");
	}

	/** Ghi vào sổ máy (chỉ trong bộ nhớ) một hộp 9 x 3 x 9 giữa sân, coi như máy đã đặt xong. Dọn thì bỏ. */
	private void mayGia() throws ReflectiveOperationException {
		Class<?> so = Class.forName("dqmay.So"), loai = Class.forName("dqmay.So$May");
		var tao = loai.getDeclaredConstructor();
		tao.setAccessible(true);
		Object x = tao.newInstance();
		truong(loai, "id").set(x, "thu3c");
		truong(loai, "ten").set(x, "cat");
		truong(loai, "chieu").set(x, "minecraft:overworld");
		truong(loai, "trangThai").set(x, "xong");
		int[] v = {san.getX() - 4, san.getY() + 1, san.getZ() - 4, 9, 3, 9};
		String[] ten = {"x", "y", "z", "dx", "dy", "dz"};
		for (int i = 0; i < 6; i++) truong(loai, ten[i]).setInt(x, v[i]);
		@SuppressWarnings("unchecked") Map<String, Object> ds = (Map<String, Object>) tinh(so, "may");
		chinhLai.add(() -> ds.remove("thu3c"));
		ds.put("thu3c", x);
	}

	private String khoaMay() {
		return "minecraft:overworld|" + (san.getX() - 4) + "," + (san.getY() + 1) + "," + (san.getZ() - 4);
	}

	private JsonObject suCo() {
		JsonObject ds = soCua("su_co_may_can_nguoi_sua").getAsJsonObject("may");
		return ds == null || !ds.has(khoaMay()) ? null : ds.getAsJsonObject(khoaMay());
	}

	private boolean loaiSuCo(String loai) {
		return suCo() != null && suCo().get("loai").getAsString().equals(loai);
	}

	private void suCoMay() {
		mo("6A-37", "cc.su_co_may_can_nguoi_sua");
		String m = muc, ma = "su_co_may_can_nguoi_sua", the = "dq2.giu.chuot";
		int[] n = {0};
		lam(() -> {
			anDi(B);
			khang(nguoi(A));
			mayGia();
			chinh(ma, "lau", 60);
		});
		cho("may ket", 120, () -> loaiSuCo("ket"));
		lam(() -> {
			chinh(ma, "lau", 12000);
			BlockPos q = new BlockPos(suCo().get("x").getAsInt(), suCo().get("y").getAsInt(), suCo().get("z").getAsInt());
			kiem(m, "du gio choi canh may thi ket, cho boc khoi bam toi duoc", !w.getBlockState(q).isAir() && w.getBlockState(q.above()).isAir() && q.closerThan(nguoi(A).blockPosition(), 6), q.toShortString());
			bamKhoi(A, q, false);
			bamKhoi(A, q, false);
			kiem(m, "bam don dap chi tinh mot lan", suCo().get("bam").getAsInt() == 1, suCo().get("bam"));
		});
		for (int i = 0; i < 2; i++) {
			nghi(12);
			lam(() -> bamKhoi(A, new BlockPos(suCo().get("x").getAsInt(), suCo().get("y").getAsInt(), suCo().get("z").getAsInt()), false));
		}
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "sua ba lan thi het, co qua", loaiSuCo("") && hs(p, ma, "sua") == 1 && (dem(p, Items.EMERALD) == 2 || dem(p, Items.DIAMOND) == 1), dem(p, Items.EMERALD) + " ngoc luc bao, " + dem(p, Items.DIAMOND) + " kim cuong");
			chinh(ma, "lau", 60);
		});
		cho("chuot quai vao may", 160, () -> loaiSuCo("chuot") && !mang(the).isEmpty());
		lam(() -> {
			chinh(ma, "lau", 12000);
			List<Mob> q = mang(the);
			n[0] = q.size();
			kiem(m, "lan sau la ba con chuot quai, khong ket", q.size() == 3 && q.stream().noneMatch(Entity::isInWall), q.size());
		});
		cho("diet het chuot", 200, () -> {
			for (Mob q : mang(the)) ket(A, q);
			return loaiSuCo("");
		});
		nghi(25);
		lam(() -> {
			kiem(m, "diet het: su co xong, khong con chuot sot", mang(the).isEmpty() && hs(nguoi(A), ma, "sua") == 2, n[0] + " con con " + mang(the).size() + ", da sua " + hs(nguoi(A), ma, "sua") + " lan");
			long tong = 0;
			for (long t : tickNs) tong += t;
			noi("GHI CHU", "6A-37", "mspt trung binh luc dung canh may: " + tron(tong / 1e6 / Math.clamp(soTick, 1, tickNs.length)));
		});
		dong("cc." + ma);
	}

	private List<ItemEntity> doRoi(Item mon) {
		return w.getEntitiesOfClass(ItemEntity.class, hop(), e -> e.isAlive() && e.getItem().is(mon));
	}

	private void loiMay() {
		mo("6A-37", "cc.nang_cap_may_bang_loi");
		String m = muc, ma = "nang_cap_may_bang_loi";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			mayGia();
			cam(p, new ItemStack(Items.REDSTONE_BLOCK, 3));
			moBam(A, ma, "lap:nhe_tai");
			boolean chan = dem(p, Items.REDSTONE_BLOCK) == 3;
			cam(p, new ItemStack(Items.REDSTONE_BLOCK, 4));
			moBam(A, ma, "lap:nhe_tai");
			kiem(m, "lap loi nhe tai: thieu thi khong mat gi, du thi tru 4 khoi", chan && dem(p, Items.REDSTONE_BLOCK) == 0 && soCua(ma).getAsJsonObject("loi").has(khoaMay()), soCua(ma).get("loi"));
			double[][] cho = {{3, 3}, {3.9, 3}, {3, 3.9}, {3.9, 3.9}};
			for (double[] c : cho) {
				ItemEntity e = new ItemEntity(w, san.getX() + 0.5 + c[0], san.getY() + 1, san.getZ() + 0.5 + c[1], new ItemStack(Items.COBBLESTONE, 10));
				e.setDeltaMovement(Vec3.ZERO);
				e.setNoPickUpDelay();
				w.addFreshEntity(e);
			}
		});
		cho("loi gom do roi", 130, () -> doRoi(Items.COBBLESTONE).size() == 1);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int tong = doRoi(Items.COBBLESTONE).stream().mapToInt(e -> e.getItem().getCount()).sum();
			kiem(m, "nhe tai: 4 cum con 1, khong mat mon nao", tong == 40, tong + " vien, da gom " + soCua(ma).getAsJsonObject("loi").getAsJsonObject(khoaMay()).get("gom"));
			moBam(A, ma, "thao");
			kiem(m, "thao loi: lay lai du 4 khoi", dem(p, Items.REDSTONE_BLOCK) == 4 && !soCua(ma).getAsJsonObject("loi").has(khoaMay()), dem(p, Items.REDSTONE_BLOCK));
			p.getInventory().clearContent();
			cam(p, new ItemStack(Items.REDSTONE_BLOCK, 4));
			chinh(ma, "nhip_phu", 100);
			moBam(A, ma, "lap:da_dang");
		});
		cho("loi da dang cho phu pham", 230, () -> hs(nguoi(A), ma, "lan") >= 1);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			List<ItemStack> tui = p.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).toList();
			kiem(m, "da dang: moi nhip dung mot phu pham", tui.stream().mapToInt(ItemStack::getCount).sum() == hs(p, ma, "lan"), tui);
			p.getInventory().clearContent();
			var ds = (Map<?, ?>) tinh(Class.forName("dqmay.So"), "may");
			ds.remove("thu3c");
			trang(A, ma);
			kiem(m, "may bi go: mo trang la duoc tra vat lieu", dem(p, Items.REDSTONE_BLOCK) == 4 && soCua(ma).getAsJsonObject("loi").isEmpty(), dem(p, Items.REDSTONE_BLOCK));
		});
		dong("cc." + ma);
	}

	// ---------- Dòng 38: công thức rèn, thử thách, điểm ấn ký ----------
	private void dong38() {
		congThucRen();
		thuThach();
		anKy();
	}

	private void congThucRen() {
		mo("6A-38", "cc.cong_thuc_ren_phai_tim_moi");
		String m = muc, ma = "cong_thuc_ren_phai_tim_moi";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			quanXa(o(0, 1, 0), 12, "minecraft:plains");
			chinh(ma, "ti_le", 0); // chỉ còn phần chắc chắn, để biết trước rương nào có
			String cong = LuatCongThuc.theoVung(Vung.cua(w, o(3, 1, 0))).ma();
			int thay = 0;
			for (int i = 0; i < 4; i++) {
				BlockPos q = o(3, 1, 2 * i - 3);
				dat(3, 1, 2 * i - 3, Blocks.CHEST.defaultBlockState());
				((RandomizableContainerBlockEntity) w.getBlockEntity(q)).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
				bamKhoi(A, q, false);
				p.closeContainer();
				if (i == 0) {
					bamKhoi(A, q, false);
					p.closeContainer();
					kiem(m, "luc lai ruong cu khong tinh them", hs(p, ma, "truot") == 1, "truot " + hs(p, ma, "truot"));
				}
				if (thay == 0 && hs(p, ma, cong) == 1) thay = i + 1;
			}
			kiem(m, "lau nhat ruong thu tu la co cong thuc cua vung", thay == 4, cong + " o ruong thu " + thay);
			moBam(A, ma, "day:" + cong);
			kiem(m, "truyen cho ca hoi", soCua(ma).getAsJsonObject("day").has(cong), soCua(ma).get("day"));
			LuatCongThuc.CongThuc c = LuatCongThuc.tim(cong);
			p.getInventory().clearContent();
			Map<String, Integer> can = LuatCongThuc.doc(c.can());
			can.forEach((id, so) -> p.getInventory().add(new ItemStack(mon("minecraft:" + id), so)));
			Item ra = mon("minecraft:" + c.mon());
			moBam(A, ma, "ren:" + cong);
			boolean xaBan = dem(p, ra) == 0;
			dat(-2, 1, 0, Blocks.SMITHING_TABLE.defaultBlockState());
			moBam(A, ma, "ren:" + cong);
			ItemStack xong = p.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(ra)).findFirst().orElse(ItemStack.EMPTY);
			kiem(m, "ren canh ban ren: ra mon co phu phep, het nguyen lieu", xaBan && xong.isEnchanted() && can.keySet().stream().allMatch(id -> dem(p, mon("minecraft:" + id)) == 0), "xa ban ren bi tu choi: " + xaBan + ", ra " + xong + " " + xong.getEnchantments().size() + " phep");
			// người chưa ai truyền cho, ở vùng khác: thử rương Lootr
			if (!BuiltInRegistries.BLOCK.containsKey(Identifier.parse("lootr:chest"))) noi("BO QUA", "6A-38", "ruong Lootr: may nay khong cai Lootr");
		});
		lam(() -> {
			if (!BuiltInRegistries.BLOCK.containsKey(Identifier.parse("lootr:chest"))) return;
			quanXa(o(0, 1, 0), 12, "minecraft:desert");
			soCua(ma).remove("day");
			ServerPlayer q = nguoi(B);
			ghi(q, ma, "truot", 3);
			dat(6, 1, 0, khoi("lootr:chest"));
			((RandomizableContainerBlockEntity) w.getBlockEntity(o(6, 1, 0))).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON); // rương thiếu bảng đồ thì Lootr ghi một dòng ERROR
			String cong = LuatCongThuc.theoVung(Vung.cua(w, o(6, 1, 0))).ma();
			bamKhoi(B, o(6, 1, 0), false);
			q.closeContainer();
			kiem(m, "ruong Lootr cung giau cong thuc", hs(q, ma, cong) == 1, cong + ", so ruong: " + chu(q, ma, "ruong"));
		});
		dong("cc." + ma);
	}

	private boolean dangThuThach() {
		return coChe("thu_thach_tu_dat_luat").nho(nguoi(A), "luot", () -> new LuatThuThach.Luot[1])[0] != null;
	}

	private void thuThach() {
		mo("6A-38", "cc.thu_thach_tu_dat_luat");
		String m = muc, ma = "thu_thach_tu_dat_luat";
		float[] mau = new float[1];
		String boss = maBoss();
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
			moBam(A, ma, "bat");
			boolean chan = !dangThuThach();
			p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			moBam(A, ma, "bat");
			kiem(m, "mac giap thi khong bat duoc, coi ra thi duoc", chan && dangThuThach(), "mac giap bi tu choi: " + chan);
		});
		nghi(2); // "vào trận" là đòn sau tick bật, đòn cùng tick thì chưa tính
		lam(() -> {
			ServerPlayer p = nguoi(A);
			biDanh(quai(EntityTypes.HUSK, 0, 3, false, 40), p, 6);
		});
		nghi(3);
		lam(() -> {
			mau[0] = nguoi(A).getHealth();
			b.lenh("effect give " + A + " minecraft:instant_health 1 1 true");
			b.lenh("effect give " + A + " minecraft:absorption 60 1 true");
		});
		nghi(3);
		lam(() -> kiem(m, "vao tran roi thi khong hoi mau, khong them tim vang", mau[0] < 20 && nguoi(A).getHealth() <= mau[0] && nguoi(A).getAbsorptionAmount() == 0 && dangThuThach(), mau[0] + " con " + nguoi(A).getHealth() + ", tim vang " + nguoi(A).getAbsorptionAmount()));
		nghiNhanh(620);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			tinHaBoss(boss, p);
			kiem(m, "ha boss dung luat: mot an trang tri", dem(p, Items.PAPER) == 1 && chu(p, ma, "ds").equals(boss) && !dangThuThach(), dem(p, Items.PAPER) + " an, " + chu(p, ma, "ds"));
			ghiChu(p, ma, "ds", "");
			moBam(A, ma, "bat");
			tinHaBoss(boss, p);
			kiem(m, "vua bat da ha: khong duoc an", dem(p, Items.PAPER) == 1 && chu(p, ma, "ds").isEmpty(), dem(p, Items.PAPER) + " an");
			danh(A, bossGia(0, 4, boss), 1);
			yenTran(p);
			moBam(A, ma, "bat");
			boolean chan = !dangThuThach();
			chinh(ma, "nghi_boss", 10);
			kiem(m, "vua danh boss xong thi chua bat duoc", chan, chan);
		});
		nghi(15);
		lam(() -> {
			moBam(A, ma, "bat");
			kiem(m, "nghi du roi thi bat duoc", dangThuThach(), dangThuThach());
			CongTac.dat("cc." + ma, false);
		});
		nghi(45);
		lam(() -> kiem(m, "tat khoa giua luot: luot duoc bo", !dangThuThach(), dangThuThach()));
		ghiChu("tin ha boss do bai phat, thoi gian cho 5 phut sau khi danh boss rut con 10 tick; mot tran boss that thi xem tay");
		dong("cc." + ma);
	}

	private void anKy() {
		mo("6A-38", "cc.diem_an_ky_thien_phu");
		String m = muc, ma = "diem_an_ky_thien_phu";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			Mob x = quai(EntityTypes.HUSK, 0, 3, false, 1000);
			float d = matMau(A, x, 10), n = matMauNguoi(x, p, 5);
			moBam(A, ma, "dat:0");
			kiem(m, "chua co diem thi khong dat duoc", hs(p, ma, "n.sac") == 0, hs(p, ma, "n.sac"));
			ghi(p, ma, "ha", 899);
			haLoat(A, 1, 4, 4);
			tinHaBoss(maBoss(), p);
			kiem(m, "ha quai thu 900 va mot boss: du tam moc", hs(p, ma, "ha") == 900 && hs(p, ma, "boss") == 1, hs(p, ma, "ha") + " quai, " + hs(p, ma, "boss") + " boss");
			for (int i = 0; i < 4; i++) moBam(A, ma, "dat:0");
			moBam(A, ma, "dat:0");
			for (int i = 0; i < 4; i++) moBam(A, ma, "dat:1");
			moBam(A, ma, "dat:2");
			kiem(m, "moi noi tai toi da 4 bac, het 8 diem thi thoi", hs(p, ma, "n.sac") == 4 && hs(p, ma, "n.day") == 4 && hs(p, ma, "n.hoi") == 0, hs(p, ma, "n.sac") + ", " + hs(p, ma, "n.day") + ", " + hs(p, ma, "n.hoi"));
			float d2 = matMau(A, x, 10), n2 = matMauNguoi(x, p, 5);
			p.setHealth(20);
			kiem(m, "Nhat Sac 4: danh x 1,08; Da Day 4: chiu x 0,92", gan(d2 / d, 1.08, 0.015) && gan(n2 / n, 0.92, 0.015), tron(d2 / d) + " va " + tron(n2 / n));
			moBam(A, ma, "tay");
			boolean chan = hs(p, ma, "n.sac") == 4;
			yenTran(p);
			moBam(A, ma, "tay");
			kiem(m, "dang danh thi khong tay duoc, yen roi thi tay het", chan && hs(p, ma, "n.sac") == 0 && hs(p, ma, "n.day") == 0, "dang danh bi tu choi: " + chan);
			moBam(A, ma, "dat:2");
			moBam(A, ma, "dat:2");
			p.setHealth(10);
			haLoat(A, 1, 4, 4);
			kiem(m, "Hoi Suc 2: ha quai hoi 2 mau", gan(p.getHealth(), 12, 0.01), "10 len " + p.getHealth());
		});
		dong("cc." + ma);
	}

	// ---------- Dòng 39: bể cá, chuồng, vườn dược, trà, kệ, yến ----------
	private void dong39() {
		beCa();
		chuong();
		vuonDuoc();
		phaTra();
		keSuuTap();
		yenMung();
	}

	/** Ngồi nhìn vào kính, đổ xô cá đang cầm. */
	private void thaCa(ServerPlayer p, String ca) {
		cam(p, BeCaCanh.xoCa(ca));
		p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(o(3, 1, 0)));
		dungMon(p, true);
	}

	private JsonArray caCuaA() {
		return soCua("be_ca_trung_va_nhan_giong").getAsJsonObject(nguoi(A).getStringUUID()).getAsJsonArray("ca");
	}

	private void beCa() {
		mo("6A-39", "cc.be_ca_trung_va_nhan_giong");
		String m = muc, ma = "be_ca_trung_va_nhan_giong";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			dat(3, 1, 0, Blocks.GLASS.defaultBlockState());
			for (int[] x : new int[][] {{5, 0}, {4, 1}, {4, -1}}) dat(x[0], 1, x[1], Blocks.STONE.defaultBlockState());
			dat(4, 1, 0, Blocks.WATER.defaultBlockState());
			int xo = 0;
			for (int i = 0; i < 8; i++) {
				thaCa(p, i + "," + (15 - i) + "," + i);
				if (p.getMainHandItem().is(Items.WATER_BUCKET)) xo++;
			}
			kiem(m, "tha tam con, moi lan tra lai mot xo nuoc", caCuaA().size() == 8 && xo == 8, caCuaA().size() + " con, " + xo + " xo nuoc");
			thaCa(p, "1,1,1");
			kiem(m, "con thu chin bi tu choi, xo ca con nguyen", caCuaA().size() == 8 && p.getMainHandItem().is(Items.TROPICAL_FISH_BUCKET), caCuaA().size() + " con, tay cam " + p.getMainHandItem());
			p.getInventory().clearContent();
			String truoc = caCuaA().get(2).getAsString();
			moBam(A, ma, "vot:2");
			kiem(m, "khong co xo nuoc thi khong vot duoc", caCuaA().size() == 8, caCuaA().size());
			cam(p, new ItemStack(Items.WATER_BUCKET));
			moBam(A, ma, "vot:2");
			ItemStack vot = p.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(Items.TROPICAL_FISH_BUCKET)).findFirst().orElse(ItemStack.EMPTY);
			kiem(m, "vot ra: mau dung nhu luc tha", caCuaA().size() == 7 && ItemStack.isSameItemSameComponents(vot, BeCaCanh.xoCa(truoc)), LuatBeCa.moTa(truoc) + ", xo " + vot.getCount());
			p.getInventory().clearContent();
			while (caCuaA().size() > 2) caCuaA().remove(2);
			moBam(A, ma, "de");
			kiem(m, "thieu co bien thi ca khong de", caCuaA().size() == 2, caCuaA().size());
			cam(p, new ItemStack(Items.SEAGRASS, 6));
			for (int i = 0; i < 5; i++) moBam(A, ma, "de");
			kiem(m, "de bon lan moi gio, lan nam bi tu choi, chi ton bon co bien", caCuaA().size() == 6 && dem(p, Items.SEAGRASS) == 2, caCuaA().size() + " con, con " + dem(p, Items.SEAGRASS) + " co bien");
			kiem(m, "trong bon lan phai co kieu mau moi va Tro Canh", daNhan(p, ma, "moi") >= 1 && nl(p, "tro_canh") == 3 * daNhan(p, ma, "moi"), daNhan(p, ma, "moi") + " kieu moi, " + nl(p, "tro_canh") + " Tro Canh");
		});
		dong("cc." + ma);
	}

	private void chuong() {
		mo("6A-39", "cc.chuong_vat_nuoi_cho_san");
		String m = muc, ma = "chuong_vat_nuoi_cho_san";
		List<Mob> thu = new ArrayList<>();
		lam(() -> {
			ServerPlayer p = nguoi(A);
			chinh(ma, "nghi_phut", 0);
			thu.add(quai(EntityTypes.SHEEP, 3, 3, false, 8));
			thu.add(quai(EntityTypes.CHICKEN, 4, 3, false, 4));
			var meo = quai(EntityTypes.CAT, 3, 4, false, 10);
			meo.tame(p);
			thu.add(meo);
			thu.add(quai(EntityTypes.GOAT, 4, 4, false, 10));
			var meoBan = quai(EntityTypes.CAT, 2, 4, false, 10);
			meoBan.tame(nguoi(B));
			thu.add(meoBan);
			thu.forEach(x -> x.setHealth(x.getMaxHealth()));
			p.getInventory().add(new ItemStack(Items.WHEAT, 10));
			p.getInventory().add(new ItemStack(Items.WHEAT_SEEDS, 10));
			p.getInventory().add(new ItemStack(Items.COD, 10));
			moBam(A, ma, "cham");
			kiem(m, "chua co hang rao thi chua cham duoc", dem(p, Items.WHEAT) == 10, "con " + dem(p, Items.WHEAT) + " lua mi");
			dat(1, 1, 3, Blocks.OAK_FENCE.defaultBlockState());
		});
		for (int i = 0; i < 3; i++) {
			nghi(42);
			lam(() -> moBam(A, ma, "cham"));
		}
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int len = p.getInventory().getNonEquipmentItems().stream().filter(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("_wool")).mapToInt(ItemStack::getCount).sum();
			String thay = len + " len, " + dem(p, Items.FEATHER) + " long vu, " + dem(p, Items.STRING) + " to, " + dem(p, Items.GOAT_HORN) + " sung, " + nl(p, "tro_canh") + " Tro Canh";
			kiem(m, "cham du ba lan: bon con cua minh cho san vat, meo cua ban thi khong", len == 1 && dem(p, Items.FEATHER) == 1 && dem(p, Items.STRING) == 1 && dem(p, Items.GOAT_HORN) == 1 && nl(p, "tro_canh") == 8, thay);
			kiem(m, "khong con nao phai chet, thuc an tru dung", thu.stream().allMatch(LivingEntity::isAlive) && dem(p, Items.WHEAT) == 4 && dem(p, Items.WHEAT_SEEDS) == 7 && dem(p, Items.COD) == 7, dem(p, Items.WHEAT) + ", " + dem(p, Items.WHEAT_SEEDS) + ", " + dem(p, Items.COD));
			chinh(ma, "nghi_phut", 5);
		});
		nghi(42);
		lam(() -> {
			moBam(A, ma, "cham");
			kiem(m, "chua du 5 phut thi khong cham lai duoc", dem(nguoi(A), Items.WHEAT) == 4, "con " + dem(nguoi(A), Items.WHEAT) + " lua mi");
		});
		dong("cc." + ma);
	}

	private void vuonDuoc() {
		mo("6A-39", "cc.vuon_duoc_lai_giong");
		String m = muc, ma = "vuon_duoc_lai_giong";
		CropBlock den = (CropBlock) Blocks.BEETROOTS, rot = (CropBlock) Blocks.CARROTS;
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			dat(3, 0, 3, Blocks.FARMLAND.defaultBlockState());
			dat(4, 0, 3, Blocks.FARMLAND.defaultBlockState());
			dat(4, 1, 3, rot.getStateForAge(0));
			dap(A, o(3, 1, 3), den.getStateForAge(den.getMaxAge()), 3);
			kiem(m, "cay ben canh chua chin thi khong lai", hs(p, ma, "xui") == 0 && hs(p, ma, "doi") == 0, "truot " + hs(p, ma, "xui"));
			dat(4, 1, 3, rot.getStateForAge(rot.getMaxAge()));
			int gat = 0;
			while (gat < 7 && hs(p, ma, "doi") == 0) {
				dap(A, o(3, 1, 3), den.getStateForAge(den.getMaxAge()), 1);
				gat++;
			}
			kiem(m, "gat canh cay khac loai da chin: cham nhat lan thu 6 ra giong", hs(p, ma, "doi") == 1 && gat <= 6 && hs(p, ma, "kh0") == 4, "lan gat thu " + gat + ", khang " + hs(p, ma, "kh0") + " %");
			for (int i = 0; i < 4; i++) {
				ghi(p, ma, "xui", 5);
				dap(A, o(3, 1, 3), den.getStateForAge(den.getMaxAge()), 1);
			}
			kiem(m, "moi gio toi da 4 giong moi", hs(p, ma, "doi") == 4 && hs(p, ma, "kh0") == 16, hs(p, ma, "doi") + " doi, khang " + hs(p, ma, "kh0") + " %");
			int[] kh = CcVuonDuocLaiGiong.lai(new int[] {40, 20, 0}, 1, 4, 40, 60);
			kiem(m, "ba giong cong lai khong qua 60 %", kh[0] + kh[1] + kh[2] == 60 && kh[1] == 24, kh[0] + ", " + kh[1] + ", " + kh[2]);
		});
		dong("cc." + ma);
	}

	private void phaTra() {
		mo("6A-39", "cc.pha_tra_chong_an_ky");
		String m = muc, ma = "pha_tra_chong_an_ky", vuon = "cc.vuon_duoc_lai_giong";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			BlockPos am = o(3, 2, 0);
			dat(3, 2, 0, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
			cam(p, new ItemStack(Items.CARROT, 4));
			bamKhoi(A, am, false);
			boolean nguoiLanh = dem(p, Items.CARROT) == 4;
			dat(3, 1, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
			Mob x = quai(EntityTypes.STRAY, 0, 3, false, 100);
			double khongTra = napBuot(x, p);
			bamKhoi(A, am, false);
			kiem(m, "vac tren lua trai dang chay moi pha duoc, ton 4 ca rot", nguoiLanh && dem(p, Items.CARROT) == 0 && hs(p, ma, "con") == 25 && hs(p, ma, "loai") == 2, "lua chua chay bi tu choi: " + nguoiLanh + ", con " + hs(p, ma, "con") + " don");
			cam(p, new ItemStack(Items.CARROT, 4));
			bamKhoi(A, am, false);
			kiem(m, "tra con tac dung thi khong pha them, khong mat ca rot", dem(p, Items.CARROT) == 4 && hs(p, ma, "con") == 25, dem(p, Items.CARROT));
			double coTra = napBuot(x, p);
			kiem(m, "uong dung tra: vach Buot day cham con mot nua, moi don hao mot luot", gan(coTra / khongTra, 0.5, 0.02) && hs(p, ma, "con") == 24, tron(khongTra) + " con " + tron(coTra) + ", con " + hs(p, ma, "con") + " don");
			bat(vuon, true);
			ghi(p, "vuon_duoc_lai_giong", "kh1", 20);
			double khangThem = napBuot(x, p);
			CongTac.dat(vuon, false);
			kiem(m, "giong lai khang 20 %: con ba phan muoi", gan(khangThem / khongTra, 0.3, 0.02), tron(khangThem));
			vach(p)[1] = 99;
			vach(p)[3] = Nhip2.tick();
			p.removeAllEffects();
			biDanh(x, p, 4);
			kiem(m, "vach Buot day thi cham va ve khong", p.hasEffect(MobEffects.SLOWNESS) && vach(p)[1] == 0, p.getActiveEffects());
			p.setHealth(20);
		});
		dong("cc." + ma);
	}

	private double[] vach(ServerPlayer p) {
		return coChe("pha_tra_chong_an_ky").nho(p, "vach", () -> new double[4]);
	}

	/** Vạch Buốt thêm bao nhiêu sau một đòn của con này, tính từ vạch trống. */
	private double napBuot(Mob x, ServerPlayer p) {
		coChe("pha_tra_chong_an_ky").quen(p, "vach");
		matMauNguoi(x, p, 4);
		p.setHealth(20);
		return vach(p)[1];
	}

	private void keSuuTap() {
		mo("6A-39", "cc.phong_suu_tap");
		String m = muc, ma = "phong_suu_tap";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			dat(2, 1, 0, Blocks.OAK_SHELF.defaultBlockState());
			var o = ((ShelfBlockEntity) w.getBlockEntity(o(2, 1, 0))).getItems();
			o.set(0, new ItemStack(Items.NAUTILUS_SHELL));
			o.set(1, new ItemStack(Items.HEART_OF_THE_SEA));
			o.set(2, new ItemStack(Items.NAUTILUS_SHELL));
			moBam(A, ma, "xet");
			kiem(m, "hai mon khac nhau thi chua du bo", nl(p, "tro_canh") == 0, nl(p, "tro_canh"));
			o.set(2, new ItemStack(Items.TRIDENT));
			hetHoi(p);
			moBam(A, ma, "xet");
			kiem(m, "ke du 3 mon cua bien: 30 Tro Canh, 5 diem phong", nl(p, "tro_canh") == 30 && hs(p, ma, "diem") == 5, nl(p, "tro_canh") + " Tro Canh, " + hs(p, ma, "diem") + " diem");
			hetHoi(p);
			moBam(A, ma, "xet");
			kiem(m, "xet lai: khong nhan lan hai, do tren ke con nguyen", nl(p, "tro_canh") == 30 && o.stream().noneMatch(ItemStack::isEmpty), nl(p, "tro_canh"));
		});
		dong("cc." + ma);
	}

	private void yenMung() {
		mo("6A-39", "cc.yen_mung_chien_thang");
		String m = muc, ma = "yen_mung_chien_thang", boss = maBoss();
		int[] phuoc = new int[1];
		lam(() -> {
			ServerPlayer p = nguoi(A);
			dat(2, 1, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
			dung(p, 0, 2);
			dung(nguoi(B), 4, 3);
			tinHaBoss(boss, p, nguoi(B));
			String v = chu(p, ma, "cho");
			moBam(A, ma, "bay");
			kiem(m, "ha boss thi hen yen theo vung cua boss; thieu dac san thi chua bay duoc", !v.isEmpty() && v.equals(chu(p, ma, "cho")) && !p.hasEffect(MobEffects.LUCK), "yen " + v);
			for (int lan = 1; lan <= 3; lan++) {
				if (lan > 1) tinHaBoss(boss, p, nguoi(B));
				Map<String, Integer> can = BanYen.can(coChe(ma), v);
				can.forEach((id, so) -> p.getInventory().add(new ItemStack(mon("minecraft:" + id), so)));
				for (String t : List.of(A, B)) nguoi(t).removeAllEffects();
				hetHoi(p);
				moBam(A, ma, "bay");
				boolean het = can.keySet().stream().allMatch(id -> dem(p, mon("minecraft:" + id)) == 0);
				for (String t : List.of(A, B)) if (nguoi(t).hasEffect(MobEffects.LUCK) && nguoi(t).hasEffect(MobEffects.REGENERATION)) phuoc[0]++;
				if (lan == 1) kiem(m, "bay yen: het dung dac san, ca hai nguoi o gan duoc phuoc", het && phuoc[0] == 2 && hs(nguoi(B), ma, "da." + v) == 1, can + ", " + phuoc[0] + " nguoi");
			}
			kiem(m, "yen thu ba trong gio: chi ghi ky niem", phuoc[0] == 4 && soCua(ma).getAsJsonArray("ky_niem").size() == 3, phuoc[0] + " luot phuoc, " + soCua(ma).getAsJsonArray("ky_niem").size() + " ky niem");
			kiem(m, "yen da bay thi khong con hen", chu(p, ma, "cho").isEmpty() && chu(nguoi(B), ma, "cho").isEmpty(), "khong con");
		});
		dong("cc." + ma);
	}

	// ---------- Dòng 40: ngã rẽ, lửa trại, suối, thư phòng, tấu nhạc, bia ----------
	private void dong40() {
		ngaRe();
		luaTrai();
		suoi();
		thuPhong();
		tauNhac();
		bia();
	}

	private void ngaRe() {
		mo("6A-40", "cc.nga_re_loi_the");
		String m = muc, ma = "nga_re_loi_the";
		lam(() -> nguoi(A).setExperienceLevels(15));
		cho("du cap 15 thi mo", 130, () -> hs(nguoi(A), ma, "mo") == 1);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			moBam(A, ma, "the:0");
			moBam(A, ma, "the:1");
			kiem(m, "da the roi thi khong the them", hs(p, ma, "the") == 1, "loi the " + hs(p, ma, "the"));
			ghi(p, ma, "dem", 9);
			dung(nguoi(B), 20, 20);
			haLoat(A, 1, 0, 2);
			long mot = hs(p, ma, "dem");
			dung(nguoi(B), 3, 0);
			haLoat(A, 1, 0, 2);
			kiem(m, "Bao ho: co ban trong 12 khoi moi tinh, du 10 thi 12 Tro Canh", mot == 9 && hs(p, ma, "dem") == 10 && nl(p, "tro_canh") == 12, mot + " roi " + hs(p, ma, "dem") + ", tro " + nl(p, "tro_canh"));
			moBam(A, ma, "chuoc_that");
			boolean chan = hs(p, ma, "the") == 1;
			moBam(A, ma, "chuoc");
			moBam(A, ma, "chuoc_that");
			kiem(m, "chuoc phai hoi lai mot lan, ton 8 cap, dem lai tu dau", chan && hs(p, ma, "the") == 0 && hs(p, ma, "dem") == 0 && p.experienceLevel == 7, "cap 15 con " + p.experienceLevel);
			moBam(A, ma, "the:0");
			ghi(p, ma, "dem", 9);
			haLoat(A, 1, 0, 2);
			kiem(m, "lam lai buoc cu: khong tra thuong lan hai", hs(p, ma, "dem") == 10 && nl(p, "tro_canh") == 12, nl(p, "tro_canh"));
			moBam(A, ma, "chuoc");
			moBam(A, ma, "chuoc_that");
			kiem(m, "con 7 cap thi khong chuoc duoc", hs(p, ma, "the") == 1 && p.experienceLevel == 7, "cap " + p.experienceLevel);
		});
		dong("cc." + ma);
	}

	private void luaTrai() {
		mo("6A-40", "cc.dem_lua_trai");
		String m = muc, ma = "dem_lua_trai";
		lam(() -> {
			dat(2, 1, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
			dung(nguoi(A), 0, 0);
			dung(nguoi(B), 3, 2);
			haLoat(A, 8, 0, 6);
			kiem(m, "ha 8 quai: chuyen di du dai", hs(nguoi(A), ma, "ha") == 8, hs(nguoi(A), ma, "ha"));
			yenTran(nguoi(A));
		});
		cho("ngoi ben lua 10 giay", 280, () -> {
			for (String t : List.of(A, B)) nguoi(t).setShiftKeyDown(true);
			return nguoi(A).hasEffect(MobEffects.ABSORPTION);
		});
		lam(() -> {
			ServerPlayer p = nguoi(A), q = nguoi(B);
			var h = p.getEffect(MobEffects.ABSORPTION);
			kiem(m, "co mot ban ngoi cung: phuoc 12 phut, chuyen di dem lai", h.getDuration() >= 14300 && h.getDuration() <= 14400 && hs(p, ma, "ha") == 0 && !q.hasEffect(MobEffects.ABSORPTION), h.getDuration() + " tick, ban chua di chuyen nao nen chua co phuoc");
			for (ServerPlayer x : List.of(p, q)) x.setShiftKeyDown(false);
			cam(p, new ItemStack(Items.BREAD, 10));
			moBam(A, ma, "chia");
			kiem(m, "chia 10 banh cho hai nguoi: moi nguoi 5", dem(p, Items.BREAD) == 5 && dem(q, Items.BREAD) == 5, dem(p, Items.BREAD) + " va " + dem(q, Items.BREAD));
			dayTui(q);
			cam(p, new ItemStack(Items.BREAD, 10));
			moBam(A, ma, "chia");
			kiem(m, "tui ban day: khong mat mon nao", dem(p, Items.BREAD) == 10 && dem(q, Items.BREAD) == 0, dem(p, Items.BREAD) + " va " + dem(q, Items.BREAD));
		});
		dong("cc." + ma);
	}

	private void suoi() {
		mo("6A-40", "cc.suoi_nuoc_duong_thuong", "cc.vet_thuong_sau");
		String m = muc, ma = "suoi_nuoc_duong_thuong", vet = Mon2.khoa("cc.vet_thuong_sau.sau");
		int[] luc = new int[1];
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			dat(6, -1, 6, Blocks.MAGMA_BLOCK.defaultBlockState());
			for (int i = -1; i <= 1; i++) for (int[] x : new int[][] {{i, -2}, {i, 2}, {-2, i}, {2, i}}) dat(6 + x[0], 1, 6 + x[1], Blocks.STONE.defaultBlockState());
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) dat(6 + x, 1, 6 + z, Blocks.WATER.defaultBlockState());
			dung(p, 6, 6);
			p.addEffect(new MobEffectInstance(MobEffects.POISON, 1200, 1));
			p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 0));
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 1200, 3));
			HoSo.ghiThuc(p, vet, 6);
			luc[0] = Nhip2.tick();
		});
		cho("ngam du 8 giay", 260, () -> !nguoi(A).hasEffect(MobEffects.WEAKNESS));
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int lau = Nhip2.tick() - luc[0];
			kiem(m, "ngam 8 giay: go doc II va yeu di", !p.hasEffect(MobEffects.POISON) && lau >= 140 && lau <= 220, lau + " tick");
			kiem(m, "mu cap IV thi suoi khong go duoc", p.hasEffect(MobEffects.BLINDNESS), p.getEffect(MobEffects.BLINDNESS));
			kiem(m, "vet thuong sau lien trong nuoc am", HoSo.docThuc(p, vet) == 0, "6 con " + HoSo.docThuc(p, vet));
			dat(6, -1, 6, Blocks.STONE.defaultBlockState());
			p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 0));
		});
		nghi(220);
		lam(() -> kiem(m, "be khong co nguon nhiet thi khong go", nguoi(A).hasEffect(MobEffects.WEAKNESS), nguoi(A).hasEffect(MobEffects.WEAKNESS)));
		dong("cc." + ma, "cc.vet_thuong_sau");
	}

	private void thuPhong() {
		mo("6A-40", "cc.thu_phong_chep_chien_tich");
		String m = muc, ma = "thu_phong_chep_chien_tich", boss = maBoss();
		lam(() -> {
			ServerPlayer p = nguoi(A);
			anDi(B);
			HoSo.ghiSo(p, Mon2.khoa("boss2." + boss), 1);
			ghi(p, ma, "so", 4);
			p.getInventory().add(new ItemStack(Items.PAPER, 2));
			p.getInventory().add(new ItemStack(Items.INK_SAC, 2));
			moBam(A, ma, "chep:" + boss);
			boolean chan = hs(p, ma, "chep." + boss) == 0 && dem(p, Items.PAPER) == 2;
			dat(2, 1, 0, Blocks.LECTERN.defaultBlockState());
			moBam(A, ma, "chep:" + boss);
			kiem(m, "canh buc moi chep duoc: ton 1 giay 1 muc, cuon thu nam co 10 Tro Canh", chan && hs(p, ma, "chep." + boss) == 1 && dem(p, Items.PAPER) == 1 && dem(p, Items.INK_SAC) == 1 && nl(p, "tro_canh") == 10, "xa buc bi tu choi: " + chan + ", tro " + nl(p, "tro_canh"));
			moBam(A, ma, "doc:" + boss);
			kiem(m, "doc sach truoc tran", chu(p, ma, "doc").equals(boss), chu(p, ma, "doc"));
			kiem(m, "sach co loi goi y", !LuatSach.goiY(Kho2.mot("boss", boss)).isEmpty(), LuatSach.goiY(Kho2.mot("boss", boss)));
		});
		nghi(45);
		lam(() -> {
			kiem(m, "chua gap boss thi chua nhac", coChe(ma).conHoi(nguoi(A), "goi_y") == 0, coChe(ma).conHoi(nguoi(A), "goi_y"));
			bossGia(0, 8, boss);
		});
		cho("lai gan boss thi sach nhac", 60, () -> coChe(ma).conHoi(nguoi(A), "goi_y") > 0);
		lam(() -> {
			kiem(m, "lai gan dung boss: loi goi y hien trong khung chat", coChe(ma).nho(nguoi(A), "lan", () -> new int[1])[0] == 1, "cau thu " + coChe(ma).nho(nguoi(A), "lan", () -> new int[1])[0]);
			tinHaBoss(boss, nguoi(A));
			kiem(m, "ha xong boss thi thoi nhac", chu(nguoi(A), ma, "doc").isEmpty(), chu(nguoi(A), ma, "doc"));
		});
		dong("cc." + ma);
	}

	private void tauNhac() {
		mo("6A-40", "cc.tau_nhac_hoi_si_khi");
		String m = muc, ma = "tau_nhac_hoi_si_khi";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			dat(2, 1, 2, Blocks.NOTE_BLOCK.defaultBlockState());
			var cu = p.getRespawnConfig();
			chinhLai.add(() -> {
				if (b.nguoi(A) != null) b.nguoi(A).setRespawnPosition(cu, false);
			});
			p.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(Level.OVERWORLD, o(0, 1, 0), 0, 0), true), false);
			for (int i = 0; i < 6; i++) bamKhoi(A, o(2, 1, 2), false);
			kiem(m, "bam don sau not mot luc thi chi tinh mot", hs(p, ma, "khi") == 0, hs(p, ma, "khi"));
		});
		for (int i = 0; i < 5; i++) {
			nghi(5);
			lam(() -> bamKhoi(A, o(2, 1, 2), false));
		}
		lam(() -> {
			kiem(m, "du sau not gan nha: ca hai nguoi len si khi 120 giay", hs(nguoi(A), ma, "khi") == 2400 && hs(nguoi(B), ma, "khi") == 2400, hs(nguoi(A), ma, "khi") + " va " + hs(nguoi(B), ma, "khi"));
			nguoi(A).addEffect(new MobEffectInstance(MobEffects.DARKNESS, 600, 0));
		});
		nghi(25);
		lam(() -> {
			kiem(m, "chua vao tran thi si khi giu nguyen, chua go toi mat", hs(nguoi(A), ma, "khi") == 2400 && nguoi(A).hasEffect(MobEffects.DARKNESS), hs(nguoi(A), ma, "khi"));
			biDanh(quai(EntityTypes.HUSK, 0, 3, false, 40), nguoi(A), 2);
		});
		nghi(25);
		lam(() -> {
			kiem(m, "vao tran: toi mat duoc go, si khi hao dan", !nguoi(A).hasEffect(MobEffects.DARKNESS) && hs(nguoi(A), ma, "khi") < 2400 && hs(nguoi(A), ma, "khi") >= 2360, hs(nguoi(A), ma, "khi") + " tick");
			kiem(m, "ban chua danh thi si khi con nguyen", hs(nguoi(B), ma, "khi") == 2400, hs(nguoi(B), ma, "khi"));
			nguoi(A).addEffect(new MobEffectInstance(MobEffects.NAUSEA, 600, 0));
			nguoi(A).addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 600, 0));
		});
		nghi(15);
		lam(() -> kiem(m, "dang danh thi mu va chong mat cung khong bam duoc", !nguoi(A).hasEffect(MobEffects.NAUSEA) && !nguoi(A).hasEffect(MobEffects.BLINDNESS), nguoi(A).getActiveEffects()));
		dong("cc." + ma);
	}

	private int giayBia(String boss) {
		JsonObject ds = soCua("chien_tich_hoi_tren_bia").getAsJsonObject("boss");
		return ds == null || !ds.has(boss) ? 0 : ds.getAsJsonObject(boss).get("giay").getAsInt();
	}

	private void bia() {
		mo("6A-40", "cc.chien_tich_hoi_tren_bia");
		String m = muc, ma = "chien_tich_hoi_tren_bia", boss = maBoss();
		Mob[] x = new Mob[1];
		int[] luc = new int[2];
		lam(() -> x[0] = bossGia(0, 4, boss));
		nghi(35); // đứng đó mà chưa ai đánh thì đồng hồ chưa chạy
		lam(() -> {
			danh(A, x[0], 1);
			luc[0] = Nhip2.tick();
		});
		nghi(60);
		lam(() -> {
			ket(A, x[0]);
			tinHaBoss(boss, nguoi(A));
			luc[1] = (Nhip2.tick() - luc[0]) / 20;
			kiem(m, "gio boss bam tu don dau, lan dau chi ghi bang", Math.abs(giayBia(boss) - luc[1]) <= 1 && giayBia(boss) >= 2 && nl(nguoi(A), "tro_canh") == 0, giayBia(boss) + " giay, do duoc " + luc[1]);
			x[0] = bossGia(0, 4, boss);
			danh(A, x[0], 1);
		});
		nghi(25);
		lam(() -> {
			ket(A, x[0]);
			tinHaBoss(boss, nguoi(A));
			kiem(m, "nhanh hon thi pha ky luc, thuong 4 Tro Canh", giayBia(boss) == 1 && nl(nguoi(A), "tro_canh") == 4, giayBia(boss) + " giay, " + nl(nguoi(A), "tro_canh") + " Tro Canh");
			x[0] = bossGia(0, 4, boss);
			x[0].setHealth(x[0].getMaxHealth() / 2);
			danh(A, x[0], 1);
			ket(A, x[0]);
			tinHaBoss(boss, nguoi(A));
			kiem(m, "vao danh luc boss da mat nua mau thi khong tinh gio", nl(nguoi(A), "tro_canh") == 4, nl(nguoi(A), "tro_canh"));
			x[0] = quai(EntityTypes.HUSK, 0, 4, false, 40);
			nguoi(A).setHealth(20);
			nguoi(B).setHealth(5);
			dung(nguoi(B), 3, 0);
			biDanh(x[0], nguoi(A), 1);
			biDanh(x[0], nguoi(A), 1);
		});
		nghi(25);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			p.setHealth(20);
			nguoi(B).setHealth(5);
			biDanh(x[0], p, 1);
			JsonObject cap = soCua(ma).getAsJsonObject("do");
			String khoa = p.getUUID() + ">" + nguoi(B).getUUID();
			int so = cap == null ? 0 : Json2.nguyen(cap, khoa, 0);
			kiem(m, "do don cho ban yeu mau hon: moi giay tinh toi da mot don", so == 2, "3 don, tinh " + so);
			dat(2, 1, 0, Blocks.CHISELED_TUFF.defaultBlockState());
			p.getInventory().clearContent();
			p.setShiftKeyDown(true);
		});
		int[] n = {0};
		cho("cui nguoi", 10, () -> {
			nguoi(A).setShiftKeyDown(true);
			return ++n[0] >= 4;
		});
		lam(() -> {
			InteractionResult r = bamKhoi(A, o(2, 1, 0), true);
			kiem(m, "cui bam tay khong vao da tuff cham khac: mo bang", r == InteractionResult.SUCCESS, r);
		});
		dong("cc." + ma);
	}
}
