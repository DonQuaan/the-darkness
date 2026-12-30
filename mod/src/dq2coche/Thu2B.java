package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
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
import dq2nen.loi.Json2;
import dq2nen.loi.TranGio;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.blay09.mods.hardcorerevival.HardcoreRevivalManager;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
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
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Bài tự kiểm trong game /dq20-thu-co-che-2: các dòng 15 tới 27 của bảng 6A (chiến đấu, boss, vũ khí, quái). Chỉ chạy trên máy thử.
 * Mỗi cơ chế một mục riêng: mục hỏng thì bỏ phần còn lại của mục ấy, các mục sau vẫn chạy. Trạng thái nằm trong một lượt chạy, không có biến tĩnh.
 */
public final class Thu2B implements Goi2 {
	@Override
	public void dangKy() {
		BaiThu2.dang("co-che-2", b -> new LuotThu2B(b).soan());
	}
}

final class LuotThu2B {
	private static final String A = "ThuCc2A", B = "ThuCc2B";
	/** Nửa cạnh sân thử; sân lơ lửng nên không đụng đất của ai. */
	private static final int R = 24, CAO = 200;
	/** Fighting Styles gắn thẻ này cho mọi thực thể mỗi 2 giây. Bài gắn sẵn để lượt nào cũng gặp, khỏi tuỳ nhịp 2 giây ấy rơi vào đâu. */
	private static final String THE_MOD_KHAC = "svm_fs.setup";
	private static final double DU = 0.01;

	private final BaiThu2.Bai b;
	private final ServerLevel w;
	private final long dau = Util.getMillis();
	/** Khối cũ của sân, và của đồ dựng riêng trong một mục. */
	private final Map<BlockPos, BlockState> sanCu = new LinkedHashMap<>(), tam = new LinkedHashMap<>();
	private final Map<String, Boolean> khoaCu = new LinkedHashMap<>();
	private final Map<String, JsonObject> soCu = new LinkedHashMap<>();
	private final Map<String, Integer> loiCu = new LinkedHashMap<>();
	private final List<Runnable> chinhLai = new ArrayList<>();
	private final Set<UUID> nguoiGia = new HashSet<>();
	/** Thân gần nhất của từng người giả, để biết họ ra sao khi vắng mặt ngoài ý bài. */
	private final Map<String, ServerPlayer> thanCuoi = new LinkedHashMap<>();
	private final Set<String> bo = new HashSet<>();
	private BlockPos san;
	private String muc = "", so = "";
	private long lechGio;

	LuotThu2B(BaiThu2.Bai b) {
		this.b = b;
		w = b.s.overworld();
	}

	// ---------- Khung của bài ----------
	private void kiem(String m, String y, boolean dung, Object thay) {
		b.kiem(m + ": " + y, dung, thay);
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
			Khoi2.LOG.error("[2.0] bai thu co-che-2, muc {}", m, e);
		}
	}

	/** Đợi tới khi đúng; quá hạn thì mục này hỏng nhưng cả bài vẫn đi tiếp. Mỗi 400 tick in một dòng để bộ chạy biết bài còn sống. */
	private void cho(String y, int han, BooleanSupplier dung) {
		cho(y, han, dung, () -> "");
	}

	/** thay: tình trạng lúc quá hạn, in cùng dòng HONG để đọc log là biết vướng ở đâu. */
	private void cho(String y, int han, BooleanSupplier dung, Supplier<String> thay) {
		String m = muc;
		int[] n = {0};
		b.doi(m + " " + y, han + 50, () -> {
			if (bo.contains(m)) return true;
			boolean[] ra = {false};
			chay(m, () -> ra[0] = dung.getAsBoolean());
			if (ra[0]) return true;
			if (++n[0] % 400 == 0) Khoi2.LOG.info("[Thu] dang doi {}: {} ({}/{} tick)", m, y, n[0], han);
			if (n[0] < han) return false;
			String[] them = {""};
			chay(m, () -> them[0] = thay.get());
			kiem(m, "qua " + han + " tick ma chua thay: " + y, false, n[0] + (them[0].isEmpty() ? "" : ", " + them[0]));
			bo.add(m);
			return true;
		});
	}

	/** Như cho, nhưng xin game chạy nhanh hết sức trong lúc đợi (lệnh tick sprint); game không cho thì đợi như thường. */
	private void choNhanh(String y, int han, BooleanSupplier dung) {
		lam(() -> b.lenh("tick sprint " + han + "t"));
		cho(y, han, dung);
		luon(() -> b.lenh("tick sprint stop"));
	}

	private void nghi(int tick) {
		int[] n = {0};
		cho("nghi", tick + 5, () -> ++n[0] >= tick);
	}

	private void boQua(String ly) {
		String s = so;
		b.lam(() -> Khoi2.LOG.info("[Thu] BO QUA {}: {}", s, ly));
	}

	private void ghiChu(String chu) {
		String s = so;
		b.lam(() -> Khoi2.LOG.info("[Thu] GHI CHU {}: {}", s, chu));
	}

	private static KhungCoChe coChe(String ma) {
		return KhungCoChe.tatCa().stream().filter(k -> k.ma.equals(ma)).findFirst().orElseThrow(() -> new IllegalStateException("khong co co che " + ma));
	}

	/** Số lần cơ chế ném lỗi từ lúc mở server; nó chỉ tự ngắt ở lần thứ năm nên phải đếm cả bốn lần đầu. */
	private static int soLoi(String ma) throws ReflectiveOperationException {
		var f = KhungCoChe.class.getDeclaredField("loi");
		f.setAccessible(true);
		return f.getInt(coChe(ma));
	}

	private void bat(String khoa, boolean co) {
		khoaCu.putIfAbsent(khoa, Bat.co(khoa));
		CongTac.dat(khoa, co);
	}

	/** Mở một mục: hai người giả có mặt, sạch hồ sơ, sạch túi, giữa trưa, rồi bật đúng các công tắc của mục. */
	private void mo(String dong, String... khoa) {
		so = dong;
		muc = dong + " " + khoa[0].substring(khoa[0].indexOf('.') + 1);
		String s = so;
		luon(() -> thanCuoi.forEach((ten, p) -> {
			if (b.nguoi(ten) == null) Khoi2.LOG.info("[Thu] GHI CHU {}: {} da thoat tu truoc khi vao muc; lan cuoi o {}, mau {}, dang {}, bi {}", s, ten, p.blockPosition().toShortString(), p.getHealth(), p.gameMode(), p.getLastDamageSource());
		}));
		goiLai(A);
		goiLai(B);
		lam(() -> {
			gio(6000);
			sach(nguoi(A), 0, 0);
			sach(nguoi(B), 3, 0);
			for (String k : khoa) {
				if (k.startsWith("cc.")) {
					trongSo("cc_" + coChe(k.substring(3)).ma);
					loiCu.put(k, soLoi(k.substring(3)));
				}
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
				if (k.startsWith("cc.") && loiCu.containsKey(k)) { // chưa mở được mục thì đã có dòng báo riêng
					int moi = soLoi(k.substring(3)) - loiCu.get(k);
					kiem(m, "khong nem loi, khong tu ngat: " + k, moi == 0 && coChe(k.substring(3)).bat(), moi + " loi");
				}
				CongTac.dat(k, false);
			}
			donMuc();
		});
	}

	private void donMuc() {
		chinhLai.reversed().forEach(Runnable::run); // sửa một số hai lần thì phải lùi đúng thứ tự
		chinhLai.clear();
		traKhoi(tam);
		if (san != null) thucThe().forEach(Entity::discard);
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

	private void goiLai(String ten) {
		luon(() -> {
			ServerPlayer p = b.nguoi(ten);
			if (p != null && !p.isAlive()) b.lenh("player " + ten + " kill");
		});
		int[] n = {0};
		cho(ten + " co mat", 500, () -> {
			// mod ZombifiedPlayer để lại một xác sống ở chỗ người giả chết, nó sẽ đánh lẫn vào các bước sau
			if (san != null) for (Entity e : thucThe()) if (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("zombifiedplayer")) e.discard();
			ServerPlayer p = b.nguoi(ten);
			if (p == null && n[0]++ % 40 == 0) b.lenh("player " + ten + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			if (p != null) thanCuoi.put(ten, p);
			return p != null && p.isAlive() && p.tickCount >= 70; // người mới vào được miễn đòn vài giây
		});
	}

	private ServerPlayer nguoi(String ten) {
		ServerPlayer p = b.nguoi(ten);
		if (p == null) throw new IllegalStateException(ten + " khong co mat");
		return p;
	}

	/**
	 * Chết thật. Đang gục thì đi đúng đường hết giờ mà không ai cứu (kẻ hạ vẫn được tính); đang đứng thì phải là rơi khỏi thế giới, nguồn khác chỉ
	 * làm gục. Đừng dùng lệnh kill: người giả của Carpet bị kill chỉ ngắt kết nối
	 * (log "lost connection: Killed"), không qua die() nên không móc chết nào chạy, bài thành đo một lần thoát game.
	 */
	private void chetThat(String ten) {
		ServerPlayer p = nguoi(ten);
		int[] bao = {0};
		Nhip2.Nguoi nghe = x -> {
			if (x == p) bao[0]++;
		};
		Nhip2.CHET.add(nghe);
		try {
			if (Guc.dangGuc(p)) HardcoreRevivalManager.notRescuedInTime(p);
			else {
				p.damageCooldownTime = 0;
				b.lenh("damage " + p.getStringUUID() + " 1000 minecraft:out_of_world");
			}
		} finally {
			Nhip2.CHET.remove(nghe);
		}
		if (bao[0] != 1) throw new IllegalStateException(ten + " chua chet that: moc chet chay " + bao[0] + " lan");
	}

	/** Đêm trăng máu của mod ssbm (ngày 0, 13, 26...): nằm xuống giường là bị dựng dậy ngay tick sau. */
	private static boolean trangMau() throws ReflectiveOperationException {
		return FabricLoader.getInstance().isModLoaded("ssbm") && Class.forName("anchikai.ssbm.ServerSideBloodMoon").getField("bloodMoonActive").getBoolean(null);
	}

	/**
	 * Cho đứng ngoài xem, giữ lơ lửng. PlayerAbilityLib (nằm trong arcananovum, nycto) trả lại cờ bay cũ mỗi lần đổi kiểu chơi, nên người đang sinh tồn mà
	 * sang xem thì server vẫn ghi là không bay. Người thật thì máy họ tự bật lại; người giả do server cho đi nên rơi xuyên đất xuống đáy thế giới rồi chết.
	 */
	private static void dungXem(ServerPlayer p) {
		p.setGameMode(GameType.SPECTATOR);
		p.setDeltaMovement(Vec3.ZERO);
		p.setNoGravity(true);
	}

	private void sach(ServerPlayer p, int dx, int dz) throws ReflectiveOperationException {
		nguoiGia.add(p.getUUID());
		TreoMay.ep(p.getUUID(), false);
		if (Guc.dangGuc(p)) Guc.ep(p, false);
		p.setGameMode(GameType.SURVIVAL);
		p.setNoGravity(false);
		p.stopUsingItem();
		p.setShiftKeyDown(false);
		p.removeAllEffects();
		p.clearFire();
		p.getInventory().clearContent();
		p.setExperienceLevels(0);
		p.getFoodData().setFoodLevel(20);
		p.setHealth(p.getMaxHealth());
		p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0); // dungVung của mục trước
		xoaHoSo(p);
		if (san != null) dung(p, dx, dz);
	}

	private static Object tinh(String ten) throws ReflectiveOperationException {
		var f = HoSo.class.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static void xoaHoSo(ServerPlayer p) throws ReflectiveOperationException {
		((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh("LOAI"));
	}

	/** Đứng ở ô (dx, dz) của sân, mặt nhìn về phía nam. */
	private void dung(ServerPlayer p, double dx, double dz) {
		p.teleportTo(w, san.getX() + 0.5 + dx, san.getY() + 1, san.getZ() + 0.5 + dz, Set.of(), 0, 0, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.fallDistance = 0;
	}

	private void khang(ServerPlayer p) {
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12000, 4)); // miễn hết sát thương thường
	}

	/** Đứng yên một chỗ: kháng đòn (khang) chỉ chặn máu mất, mỗi nhát của quái vẫn hất người lùi chừng hai khối. sach trả lại. */
	private static void dungVung(ServerPlayer p) {
		p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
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
		lenhCua(ten, "dq bam so2.cc." + ma + " " + nut);
	}

	// ---------- Sân, khối, quái ----------
	private BlockPos o(int dx, int dy, int dz) {
		return san.offset(dx, dy, dz);
	}

	private void dat(Map<BlockPos, BlockState> so, BlockPos cho, BlockState s) {
		so.putIfAbsent(cho.immutable(), w.getBlockState(cho));
		w.setBlock(cho, s, 18);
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
		return w.getEntitiesOfClass(Entity.class, hop(), e -> !(e instanceof Player));
	}

	private List<Mob> mang(String the) {
		return w.getEntitiesOfClass(Mob.class, hop(), m -> m.isAlive() && m.entityTags().contains(the));
	}

	private int monRoi() {
		return thucThe().stream().filter(ItemEntity.class::isInstance).mapToInt(e -> ((ItemEntity) e).getItem().getCount()).sum();
	}

	private <T extends Mob> T quai(EntityType<T> loai, double dx, double dz, boolean coNao, double mau) {
		return quai(loai, dx, dz, coNao, mau, null);
	}

	/** Một con quái trơn: không hạng, không tên, không cháy nắng. */
	private <T extends Mob> T quai(EntityType<T> loai, double dx, double dz, boolean coNao, double mau, UUID id) {
		T m = loai.create(w, EntitySpawnReason.COMMAND);
		if (id != null) m.setUUID(id);
		m.snapTo(san.getX() + 0.5 + dx, san.getY() + 1, san.getZ() + 0.5 + dz, 180, 0);
		m.setNoAi(!coNao);
		m.setBaby(false);
		if (!w.addFreshEntity(m)) throw new IllegalStateException("khong tha duoc " + loai);
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.") || t.startsWith("dq2.")) m.removeTag(t);
		m.setCustomName(null);
		m.setCanPickUpLoot(false);
		if (loai != EntityTypes.PIGLIN_BRUTE) m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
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

	/** Quái đánh người; con số còn bị độ khó nhân, nên bài chỉ so với máu mất thật. */
	private void biDanh(Mob ke, ServerPlayer p, double st) {
		var a = ke.getAttribute(Attributes.ATTACK_DAMAGE);
		if (a != null) a.setBaseValue(st);
		p.damageCooldownTime = 0;
		b.lenh("damage " + p.getStringUUID() + " " + st + " minecraft:mob_attack by " + ke.getStringUUID());
	}

	private void gioKhien(ServerPlayer p) {
		p.stopUsingItem();
		if (!p.getOffhandItem().is(Items.SHIELD)) p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
		p.gameMode.useItem(p, w, p.getOffhandItem(), InteractionHand.OFF_HAND);
	}

	private static double mau(ServerPlayer p) {
		return p.getAttributeValue(Attributes.MAX_HEALTH);
	}

	private static boolean gan(double x, double y) {
		return Math.abs(x - y) <= DU;
	}

	private static long nl(ServerPlayer p, String ma) {
		return NguyenLieu.co(p, ma);
	}

	private static long hs(ServerPlayer p, String ma, String duoi) {
		return HoSo.docSo(p, Mon2.khoa("cc." + ma + "." + duoi));
	}

	/** Đã nhận mấy suất trong giờ chơi này của một trần. */
	private static long daNhan(ServerPlayer p, String ma, String ten) {
		return hs(p, ma, "tg." + ten) % 1_000_000;
	}

	private static Item mon(String ma) {
		return BuiltInRegistries.ITEM.getValue(Identifier.parse(ma));
	}

	private static int dem(ServerPlayer p, Item m) {
		return p.getInventory().countItem(m);
	}

	private static CustomData duLieu(ItemStack s) {
		return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
	}

	// ---------- Boss ----------
	/** Boss đi bộ hạng B, không cần nước: cùng một con cho mọi mục để kết quả so được với nhau. */
	private static String maBoss() {
		return Kho2.mot("boss", "phe_tich_phu_huyet") != null ? "phe_tich_phu_huyet"
			: Kho2.tatCa("boss").entrySet().stream().filter(e -> "B".equals(Json2.chu(e.getValue(), "hang", "")) && "BO".equals(Json2.chu(e.getValue(), "kieu", ""))).map(Map.Entry::getKey).findFirst().orElseThrow();
	}

	private Mob boss() {
		List<Mob> ds = mang("dqboss");
		return ds.isEmpty() ? null : ds.getFirst();
	}

	/** Đòn kết của quản trị, không ghi công cho ai: người đủ công được tính theo lúc có mặt trong sân. */
	private void haBoss(Mob m) {
		b.lenh("damage " + m.getStringUUID() + " 10000000 minecraft:generic_kill");
	}

	private boolean goiBoss(List<Boolean> ketQua) {
		return Noi.boss.goi(maBoss(), w, Vec3.atBottomCenterOf(o(0, 1, 8)), 0.2, 0.001, UUID.randomUUID(), (ha, cong) -> ketQua.add(ha));
	}

	private void choBoss(String y) {
		cho(y, 100, () -> boss() != null);
	}

	// ---------- Soạn bài ----------
	void soan() {
		b.don(this::donHet);
		muc = "san";
		so = "san";
		lam(() -> {
			for (String k : List.of("cc", "so2", "nd")) bat(k, true); // khoá cha phải bật rồi mới đọc được trạng thái thật của khoá con
			for (KhungCoChe k : KhungCoChe.tatCa()) if (Bat.co("cc." + k.ma)) bat("cc." + k.ma, false);
			for (String k : List.of("nd.boss", "nd.vukhi", "nd.congcu")) bat(k, false);
			if (!w.getGameRules().get(GameRules.SPAWN_MOBS)) {
				b.lenh("gamerule spawn_mobs true");
				b.don(() -> b.lenh("gamerule spawn_mobs false"));
			}
			kiem("san", "the gioi khong o do kho yen binh", w.getDifficulty() != Difficulty.PEACEFUL, w.getDifficulty());
		});
		b.goiNguoi(A);
		b.goiNguoi(B);
		timSan();
		dong15();
		dong16();
		dong17();
		dong18();
		dong19();
		dong20();
		dong21();
		dong22();
		dong23();
		dong24();
		dong25();
		dong26();
		dong27();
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
		int[][] thu = {{600, 600}, {-600, 600}, {600, -600}, {-600, -600}};
		int[] i = {0};
		lam(() -> {
			for (String t : List.of(A, B)) dungXem(nguoi(t));
			san = new BlockPos(sinh.getX() + thu[0][0], CAO, sinh.getZ() + thu[0][1]);
			dung(nguoi(A), 0, 0);
		});
		cho("bai trong xa nha", 2400, () -> {
			if (!w.isPositionEntityTicking(o(-R, 0, -R)) || !w.isPositionEntityTicking(o(R, 0, R))) return false;
			String nha = BossApi.ganNha(w, san, 48);
			if (nha == null) return true;
			Khoi2.LOG.info("[Thu] cho {} khong dung duoc: {}", san.toShortString(), nha);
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
				Khoi2.LOG.error("[2.0] bai thu co-che-2 don loi", e);
			}
		}
	}

	/** Người giả đã thoát hẳn: bỏ dòng tóm tắt và bản sao hồ sơ của họ. */
	private void donTep() {
		Path goc = b.s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
		for (UUID u : nguoiGia) {
			if (b.s.getPlayerList().getPlayer(u) != null) continue; // bài khác đã gọi lại đúng tên này
			TreoMay.ep(u, null);
			try {
				((Map<?, ?>) tinh("BANG")).remove(u);
				for (String t : List.of("ban-sao/" + u, "ban-sao/giu/" + u, "ban-sao/giu/" + u + ".da-nhap", "xuat/" + u)) Files.deleteIfExists(goc.resolve(t + ".json")); // CHO-PHEP: tệp của người giả, chỉ trên máy thử
			} catch (ReflectiveOperationException | java.io.IOException e) {
				Khoi2.LOG.error("[2.0] bai thu co-che-2 khong xoa duoc ho so nguoi gia {}", u, e);
			}
		}
	}

	// ---------- Dòng 15: máu tối đa về đúng số gốc ----------
	private void dong15() {
		double[] goc = new double[2];
		traoTeLuc(goc);
		vuKhiNguyen(goc);
		vetThuong(goc);
		nguNgon(goc);
	}

	private void guc(String ten, boolean nga) {
		lam(() -> {
			if (!Guc.ep(nguoi(ten), nga)) throw new IllegalStateException("mod guc khong nhan lenh cho " + ten);
		});
		nghi(14); // cơ chế xem mỗi 10 tick
	}

	private void traoTeLuc(double[] goc) {
		mo("6A-15", "cc.trao_te_luc");
		String m = muc;
		lam(() -> {
			goc[0] = mau(nguoi(A));
			goc[1] = mau(nguoi(B));
			chinh("trao_te_luc", "lau", 160);
			chinh("trao_te_luc", "hoi", 20);
		});
		guc(B, true);
		lam(() -> {
			lenhCua(A, "hienmau " + B);
			kiem(m, "guc lan dau thi chua trao duoc", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A)));
		});
		guc(B, false);
		guc(B, true);
		lam(() -> {
			lenhCua(A, "hienmau " + B);
			kiem(m, "lan guc thu hai: nguoi trao bot dung 4 mau toi da", gan(mau(nguoi(A)), goc[0] - 4), goc[0] + " -> " + mau(nguoi(A)));
		});
		guc(B, false);
		lam(() -> kiem(m, "nguoi nhan dung day them dung 4 mau toi da", gan(mau(nguoi(B)), goc[1] + 4), goc[1] + " -> " + mau(nguoi(B))));
		cho("het han, ca hai ve so goc", 220, () -> gan(mau(nguoi(A)), goc[0]) && gan(mau(nguoi(B)), goc[1]));
		lam(() -> kiem(m, "het han: ca hai ve so goc", true, mau(nguoi(A)) + " va " + mau(nguoi(B))));

		guc(B, true);
		lam(() -> {
			lenhCua(A, "hienmau " + B);
			kiem(m, "trao lan nua cho lan guc moi", gan(mau(nguoi(A)), goc[0] - 4), mau(nguoi(A)));
			chetThat(B);
		});
		cho("nguoi nhan chet han", 100, () -> b.nguoi(B) == null || !b.nguoi(B).isAlive());
		nghi(2);
		lam(() -> kiem(m, "nguoi nhan chet truoc khi dung day: tra mau ngay", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A))));
		goiLai(B);
		lam(() -> {
			kiem(m, "nguoi nhan vao lai sau khi chet: so goc", gan(mau(nguoi(B)), goc[1]), mau(nguoi(B)));
			dung(nguoi(B), 3, 0);
		});

		guc(B, true);
		guc(B, false);
		guc(B, true);
		int[] luc = new int[1];
		double[] lucVao = {0};
		Nhip2.Nguoi nghe = p -> { // đứng sau móc của cơ chế: Carpet nạp dữ liệu người giả SAU sự kiện vào, xoá mất bản sửa vừa áp, nên phải đo ngay tại đây
			if (p.getScoreboardName().equals(A)) lucVao[0] = mau(p);
		};
		lam(() -> {
			lenhCua(A, "hienmau " + B);
			luc[0] = Nhip2.tick();
			kiem(m, "trao truoc khi thoat", gan(mau(nguoi(A)), goc[0] - 4), mau(nguoi(A)));
			Nhip2.VAO.add(nghe);
			b.lenh("player " + A + " kill");
		});
		cho("nguoi trao thoat", 60, () -> b.nguoi(A) == null);
		goiLai(A);
		luon(() -> Nhip2.VAO.remove(nghe));
		lam(() -> {
			kiem(m, "nguoi trao thoat roi vao lai trong han: vua vao da bi bot lai 4", gan(lucVao[0], goc[0] - 4), lucVao[0]);
			Khoi2.LOG.info("[Thu] GHI CHU 6A-15: nguoi trao vao lai sau {} tick, mau toi da {}", Nhip2.tick() - luc[0], mau(nguoi(A)));
			CongTac.dat("cc.trao_te_luc", false);
		});
		cho("thoat, vao lai, tat khoa thi ve so goc", 260, () -> Nhip2.tick() - luc[0] > 165 && gan(mau(nguoi(A)), goc[0]));
		lam(() -> kiem(m, "thoat, vao lai, tat khoa: ve so goc", true, mau(nguoi(A))));
		guc(B, false);
		dong("cc.trao_te_luc");
	}

	/** Mục trước hỏng sớm thì chưa ai đo số gốc: đo ngay khi vào mục, lúc cơ chế chưa đụng gì tới người. */
	private void doGoc(double[] goc) {
		lam(() -> {
			if (goc[0] == 0) goc[0] = mau(nguoi(A));
		});
	}

	/** Người giả thoát hẳn rồi vào lại, túi và hồ sơ đọc lại từ đĩa. */
	private void raVao(String ten) {
		lam(() -> b.lenh("player " + ten + " kill"));
		cho(ten + " thoat", 60, () -> b.nguoi(ten) == null);
		goiLai(ten);
	}

	private void chetRoiVao(String ten) {
		lam(() -> chetThat(ten));
		cho(ten + " chet", 100, () -> b.nguoi(ten) == null || !b.nguoi(ten).isAlive());
		goiLai(ten);
	}

	private void vuKhiNguyen(double[] goc) {
		mo("6A-15", "cc.vu_khi_mang_loi_nguyen");
		doGoc(goc);
		String m = muc, ma = "vu_khi_mang_loi_nguyen";
		ItemStack[] kiem = new ItemStack[1];
		lam(() -> {
			nguoi(A).setItemInHand(InteractionHand.MAIN_HAND, kiem[0] = new ItemStack(Items.IRON_SWORD));
			trang(A, ma);
			bam(A, ma, "nguyen:mau");
		});
		nghi(14);
		lam(() -> {
			kiem(m, "cam mon Can mau: bot 6 mau toi da", gan(mau(nguoi(A)), goc[0] - 6), goc[0] + " -> " + mau(nguoi(A)));
			nguoi(A).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		nghi(30);
		lam(() -> {
			kiem(m, "cat mon di: ve so goc", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A)));
			nguoi(A).setItemInHand(InteractionHand.MAIN_HAND, kiem[0]);
		});
		nghi(14);
		lam(() -> {
			kiem(m, "cam lai: bot lai dung 6", gan(mau(nguoi(A)), goc[0] - 6), mau(nguoi(A)));
			kiem[0] = nguoi(A).getMainHandItem().copy();
		});
		raVao(A);
		nghi(14);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "thoat roi vao lai khi dang cam: van bot dung 6, khong tru chong", p.getMainHandItem().is(Items.IRON_SWORD) && gan(mau(p), goc[0] - 6), p.getMainHandItem() + ", " + mau(p));
			dung(p, -15, -15); // chết xa chỗ hiện ra để không nhặt lại kiếm
		});
		chetRoiVao(A);
		lam(() -> nguoi(A).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		nghi(30);
		lam(() -> {
			kiem(m, "chet khi dang cam roi vao lai tay khong: ve so goc", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A)));
			nguoi(A).setItemInHand(InteractionHand.MAIN_HAND, kiem[0]);
		});
		nghi(14);
		lam(() -> {
			kiem(m, "cam lai sau khi chet: bot dung 6", gan(mau(nguoi(A)), goc[0] - 6), mau(nguoi(A)));
			CongTac.dat("cc." + ma, false);
		});
		nghi(30);
		lam(() -> kiem(m, "tat khoa khi dang cam: ve so goc", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A))));
		dong("cc." + ma);
	}

	private void vetThuong(double[] goc) {
		mo("6A-15", "cc.vet_thuong_sau");
		doGoc(goc);
		String m = muc, sau = "cc.vet_thuong_sau.sau";
		double[] vet = new double[2];
		lam(() -> {
			ServerPlayer p = nguoi(A);
			Mob z = quai(EntityTypes.HUSK, 0, 2, false, 40);
			double st = switch (w.getDifficulty()) {
				case HARD -> 8;
				case EASY -> 20;
				default -> 12;
			};
			biDanh(z, p, st);
			vet[0] = HoSo.docThuc(p, sau);
			vet[1] = mau(p);
			kiem(m, "don rat nang: co vet thuong, mau toi da bot dung bang vet", vet[0] > 0 && Math.abs(goc[0] - vet[1] - vet[0]) < 0.05,
				"mat " + (goc[0] - p.getHealth()) + ", vet " + vet[0] + ", toi da " + goc[0] + " -> " + vet[1]);
			CongTac.dat("cc.vet_thuong_sau", false);
		});
		nghi(45);
		lam(() -> {
			kiem(m, "tat khoa: ve so goc", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A)));
			CongTac.dat("cc.vet_thuong_sau", true);
		});
		nghi(25);
		lam(() -> kiem(m, "bat lai: vet cu con nguyen", gan(mau(nguoi(A)), vet[1]), mau(nguoi(A))));
		raVao(A);
		nghi(25);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "thoat roi vao lai: van dung mot vet, khong cat chong", gan(HoSo.docThuc(p, sau), vet[0]) && gan(mau(p), vet[1]), "vet " + HoSo.docThuc(p, sau) + ", " + mau(p));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, 8));
			p.setShiftKeyDown(true);
			p.gameMode.useItem(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND);
			p.setShiftKeyDown(false);
			double con = HoSo.docThuc(p, sau);
			kiem(m, "bang bang giay: bot 3, ton mot to", gan(con, CcVetThuongSau.bot(vet[0], 3)) && dem(p, Items.PAPER) == 7, vet[0] + " -> " + con + ", giay " + dem(p, Items.PAPER));
		});
		chetRoiVao(A);
		nghi(25);
		lam(() -> kiem(m, "chet roi vao lai: het vet, ve so goc", HoSo.docThuc(nguoi(A), sau) == 0 && gan(mau(nguoi(A)), goc[0]), HoSo.docThuc(nguoi(A), sau) + ", " + mau(nguoi(A))));
		dong("cc.vet_thuong_sau");
	}

	private void nguNgon(double[] goc) {
		mo("6A-15", "cc.ngu_ngon_theo_giuong");
		doGoc(goc);
		String m = muc, ma = "ngu_ngon_theo_giuong";
		lam(() -> {
			var giuong = khoi("minecraft:red_bed").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
			dat(tam, o(-10, 1, -10), giuong.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
			dat(tam, o(-10, 1, -9), giuong.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
			for (int x = -13; x <= -7; x++) for (int z = -13; z <= -7; z++) dat(tam, o(x, 5, z), Blocks.STONE.defaultBlockState());
			dat(tam, o(-8, 1, -9), Blocks.GLOWSTONE.defaultBlockState());
			var cua = Blocks.OAK_DOOR.defaultBlockState();
			dat(tam, o(-12, 1, -9), cua.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
			dat(tam, o(-12, 2, -9), cua.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
			dat(tam, o(-11, 1, -8), khoi("minecraft:white_carpet"));
			dat(tam, o(-12, 1, -11), khoi("minecraft:potted_poppy"));
			dat(tam, o(-9, 1, -11), Blocks.CHEST.defaultBlockState());
			dat(tam, o(-8, 1, -11), Blocks.BOOKSHELF.defaultBlockState());
			gio(14000);
			dung(nguoi(A), -11, -10);
		});
		nghi(20);
		lam(() -> {
			if (trangMau()) gio(30000); // trăng máu chỉ lặn khi trời sáng: qua sáng hôm sau rồi mới tới đêm sau
		});
		nghi(5);
		lam(() -> gio(14000));
		nghi(20);
		boolean[] nam = new boolean[1];
		lam(() -> nam[0] = nguoi(A).startSleeping(o(-10, 1, -9)));
		nghi(14);
		lam(() -> {
			kiem(m, "dang nam ngu", nguoi(A).isSleeping(), nguoi(A).isSleeping() + ", luc nam xuong " + nam[0] + ", trang mau " + trangMau() + ", gio " + w.getOverworldClockTime());
			if (!nguoi(A).isSleeping()) {
				bo.add(m); // không ngủ được thì các phép sau không đo được gì của cơ chế
				return;
			}
			themGio(11000); // sang bình minh ngày sau
			nguoi(A).stopSleepInBed(true, true);
		});
		nghi(14);
		lam(() -> kiem(m, "ngu tron dem trong phong du sau mon: them 6 mau toi da", gan(mau(nguoi(A)), goc[0] + 6), goc[0] + " -> " + mau(nguoi(A)) + ", mon trong phong " + Long.toBinaryString(hs(nguoi(A), ma, "do"))));
		lam(() -> CongTac.dat("cc." + ma, false));
		nghi(105);
		lam(() -> {
			kiem(m, "tat khoa: ve so goc", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A)));
			CongTac.dat("cc." + ma, true);
		});
		nghi(14);
		lam(() -> {
			kiem(m, "bat lai trong han: con tim thuong", gan(mau(nguoi(A)), goc[0] + 6), mau(nguoi(A)));
		});
		raVao(A);
		nghi(14);
		lam(() -> kiem(m, "thoat roi vao lai trong han: van them dung 6, khong cong chong", gan(mau(nguoi(A)), goc[0] + 6), mau(nguoi(A))));
		chetRoiVao(A);
		nghi(14);
		lam(() -> {
			kiem(m, "chet roi vao lai trong han: van them dung 6, khong cong chong", gan(mau(nguoi(A)), goc[0] + 6), mau(nguoi(A)));
			HoSo.ghiSo(nguoi(A), "cc." + ma + ".het", 0); // như đã chơi hết 20 phút
		});
		nghi(14);
		lam(() -> kiem(m, "het gio thuong: ve so goc", gan(mau(nguoi(A)), goc[0]), mau(nguoi(A))));
		dong("cc." + ma);
	}

	private static BlockState khoi(String ma) {
		Block k = BuiltInRegistries.BLOCK.getValue(Identifier.parse(ma));
		if (k == Blocks.AIR) throw new IllegalStateException("khong co khoi " + ma);
		return k.defaultBlockState();
	}

	// ---------- Dòng 16: ký ức trận đánh ----------
	private void dong16() {
		mo("6A-16", "cc.ky_uc_tran_danh", "nd.boss");
		String m = muc, ma = "ky_uc_tran_danh", con = maBoss();
		lam(() -> {
			kiem(m, "hoi mac dinh la 30 giay", coChe(ma).nguyen("hoi", 0) == 600, coChe(ma).nguyen("hoi", 0) + " tick");
			chinh(ma, "hoi", 200);
			chinh(ma, "nga", 9);
			chinh(ma, "st", 0.001);
			trang(A, ma);
			bam(A, ma, "goi:" + con + ":1");
			kiem(m, "chua ha con nao thi khong goi duoc", boss() == null, boss());
			for (String t : List.of(A, B)) {
				ServerPlayer p = nguoi(t);
				p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
				p.getInventory().add(new ItemStack(Items.DIAMOND, 5));
			}
			dung(nguoi(B), 20, -20);
			HoSo.ghiSo(nguoi(A), Mon2.khoa("boss2." + con), 1);
			trang(A, ma);
			bam(A, ma, "goi:" + con + ":1");
		});
		choBoss("bong hien ra");
		nghi(25);
		lam(() -> {
			kiem(m, "dung la bong tap", CcKyUcTranDanh.laBongTap(boss()), boss().getName().getString() + ", mau " + boss().getHealth());
			nga(m, A, "mot minh");
			nga(m, B, "nguoi thu hai trong vong");
		});
		nghi(20);
		lam(() -> {
			kiem(m, "bong con do truoc don ket", boss() != null, boss());
			haBoss(boss());
		});
		cho("bong het mau thi tan", 40, () -> boss() == null);
		nghi(15);
		lam(() -> {
			long a = HoSo.docSo(nguoi(A), Mon2.khoa("boss2." + con)), c = HoSo.docSo(nguoi(B), Mon2.khoa("boss2." + con));
			kiem(m, "so lan ha boss khong tang, khong co nguyen lieu", a == 1 && c == 0 && nl(nguoi(A), "tro_canh") == 0 && nl(nguoi(A), "vat_chung") == 0, a + " va " + c + ", tro " + nl(nguoi(A), "tro_canh"));
			kiem(m, "khong roi do", monRoi() == 0, monRoi());
			int hoi = coChe(ma).conHoi(nguoi(A), "goi");
			trang(A, ma);
			bam(A, ma, "goi:" + con + ":1");
			kiem(m, "chua het hoi thi chua goi lai duoc", hoi > 0 && boss() == null, "con " + hoi + " tick");
		});
		cho("het hoi", 220, () -> coChe(ma).conHoi(nguoi(A), "goi") == 0);
		lam(() -> {
			dung(nguoi(A), 0, 0); // trận trước có thể đã hất người đi
			trang(A, ma);
			bam(A, ma, "goi:" + con + ":2");
		});
		choBoss("het hoi thi goi lai duoc, vao giai doan 2");
		nghi(30);
		lam(() -> {
			kiem(m, "goi lai vao giai doan 2: mau bong khong qua nua", boss().getHealth() <= boss().getMaxHealth() * 0.5 + 1, boss().getHealth() + "/" + boss().getMaxHealth());
			trang(A, ma);
			bam(A, ma, "tan");
		});
		cho("nut Cho bong tan", 60, () -> boss() == null);
		lam(() -> kiem(m, "nut cho bong tan don sach", boss() == null, mang("dqboss").size()));
		dong("cc." + ma, "nd.boss");
	}

	private void nga(String m, String ten, String ai) {
		ServerPlayer p = nguoi(ten);
		p.setHealth(1);
		biDanh(boss(), p, 1000);
		kiem(m, ai + " nga: dung day day mau, khong guc, con vat to, con do", p.isAlive() && !Guc.dangGuc(p) && p.getHealth() >= p.getMaxHealth() - 1 && p.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && dem(p, Items.DIAMOND) == 5,
			"mau " + p.getHealth() + "/" + p.getMaxHealth() + ", guc " + Guc.dangGuc(p) + ", tay phu " + p.getOffhandItem() + ", kim cuong " + dem(p, Items.DIAMOND));
	}

	// ---------- Dòng 17: liên trảm ba chúa ----------
	private void dong17() {
		mo("6A-17", "cc.lien_tram_ba_chua", "nd.boss");
		String m = muc, ma = "lien_tram_ba_chua";
		Set<String> daGap = new HashSet<>();
		lam(() -> {
			chinh(ma, "nghi", 4);
			chinh(ma, "st", 0.001);
			for (String t : List.of(A, B)) khang(nguoi(t));
			trang(A, ma);
			bam(A, ma, "vao");
		});
		for (int i = 1; i <= 3; i++) {
			int thu = i;
			if (i == 3) lam(() -> { // xây kín chỗ thả trước khi chúa thứ ba ra
				for (int x = -1; x <= 1; x++) for (int y = 1; y <= 4; y++) for (int z = 7; z <= 9; z++) dat(tam, o(x, y, z), Blocks.STONE.defaultBlockState());
			});
			cho("chua thu " + i + " ra", 300, () -> boss() != null);
			if (i == 3) {
				boolean[] ket = {false};
				cho("chua khong nam trong khoi", 300, () -> {
					ket[0] |= boss().isInWall();
					return !boss().isInWall();
				});
				lam(() -> kiem(m, "xay khoi o cho tha: chua ra khoi khoi", !boss().isInWall(), "co luc ket " + ket[0] + ", dung o " + boss().blockPosition().subtract(san).toShortString()));
			}
			nghi(50); // đủ vài lượt đếm có mặt
			lam(() -> {
				daGap.add(CcCapBossCongSinh.maBoss(boss().entityTags()));
				if (thu == 2) b.lenh("player " + B + " kill");
			});
			if (i == 2) cho("nguoi thu hai thoat ngay truoc luc chua nga", 60, () -> b.nguoi(B) == null);
			lam(() -> haBoss(boss()));
			cho("tran " + i + " khep", 60, () -> daNhan(nguoi(A), ma, "thuong") >= thu);
			lam(() -> kiem(m, "chua " + thu + ": thuong dung mot lan, mot Vat Chung", daNhan(nguoi(A), ma, "thuong") == thu && nl(nguoi(A), "vat_chung") == daGap.size(),
				"so lan thuong " + daNhan(nguoi(A), ma, "thuong") + ", vat chung " + nl(nguoi(A), "vat_chung") + ", tro " + nl(nguoi(A), "tro_canh")));
		}
		goiLai(B);
		nghi(220);
		lam(() -> {
			ServerPlayer c = nguoi(B);
			kiem(m, "nguoi thoat vao lai: tra dung phan con no, khong hai lan", daNhan(c, ma, "thuong") == 2 && nl(c, "vat_chung") == 2, "thuong " + daNhan(c, ma, "thuong") + ", vat chung " + nl(c, "vat_chung"));
			kiem(m, "khong con no trong so", !(SoTG.so("cc_" + ma).get(c.getStringUUID()) instanceof JsonArray), SoTG.so("cc_" + ma));
			kiem(m, "tron mot chuoi ba chua khac nhau", hs(nguoi(A), ma, "tron") == 1 && hs(nguoi(A), ma, "luot") == 1 && daGap.size() == 3, daGap);
		});
		dong("cc." + ma, "nd.boss");
	}

	// ---------- Dòng 18: khế, lần mò, cưỡng đoạt ----------
	private void dong18() {
		khe();
		lanMo();
		cuongDoat();
	}

	private void khe() {
		mo("6A-18", "cc.boss_nhieu_bac_khe", "nd.boss");
		String m = muc, ma = "boss_nhieu_bac_khe", con = maBoss();
		int[] linh = {0};
		lam(() -> {
			chinh(ma, "nhip", 40);
			khang(nguoi(A));
			khang(nguoi(B));
			HoSo.ghiSo(nguoi(A), Mon2.khoa("boss2." + con), 1);
			trang(A, ma);
			for (int i = 0; i < 3; i++) bam(A, ma, "khe:" + i);
			bam(A, ma, "goi:" + con);
		});
		choBoss("goi boss co ba dieu khoan");
		cho("linh canh ra", 500, () -> (linh[0] = linhKhe()) > 0);
		nghi(170);
		lam(() -> {
			linh[0] = linhKhe();
			kiem(m, "co linh canh, khong qua 4", linh[0] >= 1 && linh[0] <= 4, linh[0]);
			haBoss(boss());
		});
		cho("tran khep", 60, () -> boss() == null && nl(nguoi(A), "manh_thien_dang") > 0);
		nghi(5);
		lam(() -> {
			int to = 0;
			for (BlockPos x : BlockPos.betweenClosed(o(-R, 1, -R), o(R, 3, R))) if (w.getBlockState(x).is(Blocks.COBWEB)) to++;
			kiem(m, "thang: linh va to don sach", linhKhe() == 0 && to == 0, "linh " + linhKhe() + ", to " + to);
			kiem(m, "ba dieu khoan: 3 manh thien dang, 1 sap rang dong", nl(nguoi(A), "manh_thien_dang") == 3 && nl(nguoi(A), "sap_rang_dong") == 1, nl(nguoi(A), "manh_thien_dang") + " va " + nl(nguoi(A), "sap_rang_dong"));
		});
		nghi(25);
		lam(() -> {
			dung(nguoi(A), 0, 0); // trận trước có thể đã hất người đi
			trang(A, ma);
			bam(A, ma, "goi:" + con);
		});
		choBoss("goi lan hai");
		nghi(60);
		lam(() -> {
			CongTac.dat("cc." + ma, false);
			haBoss(boss());
		});
		nghi(20);
		lam(() -> {
			kiem(m, "tat khoa giua tran roi thang: linh van don, thuong nam trong so", linhKhe() == 0 && nl(nguoi(A), "manh_thien_dang") == 3 && SoTG.so("cc_" + ma).has(nguoi(A).getStringUUID()), SoTG.so("cc_" + ma));
			CongTac.dat("cc." + ma, true);
		});
		nghi(110);
		lam(() -> kiem(m, "bat lai thi tra dung mot lan", nl(nguoi(A), "manh_thien_dang") == 6 && nl(nguoi(A), "sap_rang_dong") == 2 && !SoTG.so("cc_" + ma).has(nguoi(A).getStringUUID()),
			nl(nguoi(A), "manh_thien_dang") + " va " + nl(nguoi(A), "sap_rang_dong") + ", so " + SoTG.so("cc_" + ma)));
		dong("cc." + ma, "nd.boss");
	}

	private int linhKhe() {
		return (int) w.getEntitiesOfClass(Mob.class, hop(), x -> x.isAlive() && x.getType() == EntityTypes.HUSK && !x.entityTags().contains("dqboss") && x.entityTags().stream().anyMatch(t -> t.startsWith("dq2.suat."))).size();
	}

	private static int thieuLe(ServerPlayer p, String vung) {
		int thieu = 0;
		for (var l : CcLanMoGoiBoss.leVat(vung)) thieu += l.so() - dem(p, mon(l.mon()));
		return thieu;
	}

	private void lanMo() {
		mo("6A-18", "cc.lan_mo_goi_boss", "nd.boss");
		String m = muc, ma = "lan_mo_goi_boss", dau = "cc." + ma + ".";
		String[] v = {""};
		int[] tong = {0};
		lam(() -> {
			ServerPlayer p = nguoi(A);
			khang(p);
			khang(nguoi(B));
			v[0] = java.util.stream.Stream.concat(java.util.stream.Stream.of("phe_tich", "sa_mac"), Vung.TAT.stream()) // ưu tiên boss trên cạn, sân thử không có nước
				.filter(x -> CcLanMoGoiBoss.chon(Kho2.tatCa("boss"), x, 0) != null).findFirst().orElseThrow();
			for (var l : CcLanMoGoiBoss.leVat(v[0])) {
				p.getInventory().add(new ItemStack(mon(l.mon()), l.so()));
				tong[0] += l.so();
			}
			HoSo.ghiSo(p, dau + "mm." + v[0], 6);
			HoSo.ghiSo(p, dau + "x." + v[0], p.getBlockX());
			HoSo.ghiSo(p, dau + "z." + v[0], p.getBlockZ());
			HoSo.ghiChu(p, dau + "c." + v[0], "minecraft:overworld");
			kiem(m, "du le vat cua vung " + v[0], thieuLe(p, v[0]) == 0, tong[0] + " mon");
			trang(A, ma);
			bam(A, ma, "goi:" + v[0]);
		});
		choBoss("dat le vat, boss ra");
		lam(() -> {
			kiem(m, "goi xong: le vat tru dung het", thieuLe(nguoi(A), v[0]) == tong[0], "thieu " + thieuLe(nguoi(A), v[0]) + "/" + tong[0]);
			CongTac.dat("nd.boss", false); // boss rút lui, cùng nhánh khép trận với boss bỏ đi vì sân vắng
		});
		cho("boss rut lui", 60, () -> boss() == null);
		nghi(120);
		lam(() -> {
			kiem(m, "boss bo di: hoan le vat dung mot lan, manh moi con nguyen", thieuLe(nguoi(A), v[0]) == 0 && hs(nguoi(A), ma, "mm." + v[0]) == 6, "thieu " + thieuLe(nguoi(A), v[0]) + ", manh moi " + hs(nguoi(A), ma, "mm." + v[0]));
			nguoi(A).getInventory().clearContent();
			JsonObject no = new JsonObject();
			no.addProperty("v", v[0]);
			SoTG.so("cc_" + ma).add(nguoi(A).getStringUUID(), no); // sổ còn mà không có trận nào: đúng cảnh vừa mở lại server
		});
		nghi(220);
		lam(() -> kiem(m, "so con le vat ma khong con tran (nhu vua mo lai server): hoan dung mot lan", thieuLe(nguoi(A), v[0]) == 0, "thieu " + thieuLe(nguoi(A), v[0])));
		lam(() -> {
			CongTac.dat("nd.boss", true);
			dung(nguoi(A), 0, 0); // trận trước có thể đã hất người khỏi điểm hẹn
			trang(A, ma);
			bam(A, ma, "goi:" + v[0]);
		});
		choBoss("goi lai");
		nghi(40);
		lam(() -> haBoss(boss()));
		cho("tran khep", 60, () -> hs(nguoi(A), ma, "lan." + v[0]) == 1);
		nghi(110);
		lam(() -> kiem(m, "thang: le vat mat, manh moi ve 0, sang boss ke", thieuLe(nguoi(A), v[0]) == tong[0] && hs(nguoi(A), ma, "mm." + v[0]) == 0 && hs(nguoi(A), ma, "lan." + v[0]) == 1,
			"thieu " + thieuLe(nguoi(A), v[0]) + ", manh moi " + hs(nguoi(A), ma, "mm." + v[0]) + ", lan " + hs(nguoi(A), ma, "lan." + v[0])));
		boQua("tat server that giua tran: bai chay trong server nen khong tu tat duoc, chi dung lai dung canh so con ma tran mat");
		dong("cc." + ma, "nd.boss");
	}

	private Mob bossGia(double dx, double dz) {
		Mob m = quai(EntityTypes.HUSK, dx, dz, false, 1000);
		m.addTag("dqboss"); // gắn sau khi vào thế giới, để sổ trận không coi là boss sót
		m.addTag("dqboss.thu_2b");
		return m;
	}

	private void cuongDoat() {
		mo("6A-18", "cc.cuong_doat_tin_vat");
		String m = muc, ma = "cuong_doat_tin_vat";
		Mob[] x = new Mob[1];
		for (int lan = 0; lan < 2; lan++) {
			boolean kip = lan == 0;
			lam(() -> {
				chinh(ma, "xa_be", 10);
				dung(nguoi(A), 0, 0);
				dung(nguoi(B), -20, -20);
				x[0] = bossGia(0, -2);
			});
			for (int i = 0; i < 12; i++) lam(() -> danh(A, x[0], 1));
			lam(() -> {
				kiem(m, "12 don don: boss choang", x[0].hasEffect(MobEffects.SLOWNESS) && !nguoi(A).hasEffect(MobEffects.GLOWING), x[0].getActiveEffects());
				danh(A, x[0], 1);
				kiem(m, "don ke tiep: giat duoc tin vat", nguoi(A).hasEffect(MobEffects.GLOWING), nguoi(A).getActiveEffects());
				if (kip) dung(nguoi(A), 0, 10); // bệ nằm thẳng phía sau lưng boss, cách 10 khối
			});
			cho(kip ? "toi be" : "bong duoi kip", 200, () -> !nguoi(A).hasEffect(MobEffects.GLOWING));
			nghi(2);
			lam(() -> {
				kiem(m, kip ? "toi be: 2 Than Hon, boss mat tin vat" : "dung yen thi bong duoi kip, khong co them gi", nl(nguoi(A), "than_hon") == 2 && x[0].entityTags().contains("dq2.damattinvat") == kip,
					"than hon " + nl(nguoi(A), "than_hon") + ", nguoi thu hai trong 40 khoi quanh be " + nl(nguoi(B), "than_hon"));
				x[0].discard();
			});
		}
		dong("cc." + ma);
	}

	// ---------- Dòng 19: cuồng nộ, thưởng theo vai, lượt chọn ----------
	private void dong19() {
		mo("6A-19", "cc.dong_ho_cuong_no_mem", "cc.thuong_theo_vai_dong_gop", "cc.luot_chon_chien_loi", "nd.boss");
		String m = muc, dh = "dong_ho_cuong_no_mem", tv = "thuong_theo_vai_dong_gop", lc = "luot_chon_chien_loi";
		List<Boolean> ket = new ArrayList<>();
		ghiChu("moc 240, 420, 600 giay chi doc mot lan luc mo server nen khong ha duoc trong game; bai cho troi nhanh toi moc 240 that");
		lam(() -> {
			khang(nguoi(A));
			khang(nguoi(B));
			kiem(m, "goi duoc boss", goiBoss(ket), ket);
		});
		choBoss("boss ra");
		nghi(75); // hết quãng miễn đòn lúc ra mắt
		for (int i = 0; i < 4; i++) {
			String ai = i < 3 ? A : B;
			lam(() -> danh(ai, boss(), 4));
			nghi(2);
		}
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int gio = p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 72000;
			HoSo.ghiSo(p, Mon2.khoa("cc." + tv + ".tg.tro"), TranGio.moi(0, gio, 38)); // giờ này đã nhận 38 trên trần 40
			haBoss(boss());
		});
		cho("tran khep", 60, () -> !ket.isEmpty());
		nghi(3);
		lam(() -> {
			long a = nl(nguoi(A), "tro_canh"), c = nl(nguoi(B), "tro_canh");
			kiem(m, "nguoi da nhan 38/40 chi duoc them 2 (cong 8 vi ha truoc 240 giay)", a == 10 && daNhan(nguoi(A), tv, "tro") == 40, a + ", tran " + daNhan(nguoi(A), tv, "tro") + "/40");
			kiem(m, "nguoi con lai: 8 vi nhanh, them 4 toi 12 theo phan gop", c >= 12 && c <= 20, c);
			kiem(m, "moi nguoi mot luot chon", luotChon(A) == 1 && luotChon(B) == 1, luotChon(A) + " va " + luotChon(B));
			ket.clear();
			goiBoss(ket);
		});
		choBoss("boss thu hai");
		nghi(40);
		lam(() -> haBoss(boss()));
		cho("tran hai khep", 60, () -> !ket.isEmpty());
		nghi(25);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			List<String> ds = CcLuotChonChienLoi.baMon(coChe(lc).chu("chung", ""), 0);
			String nut = CcLuotChonChienLoi.maNut(0, 0, ds.getFirst());
			String[] x = ds.getFirst().split("\\*");
			int truoc = luotChon(A);
			trang(A, lc);
			bam(A, lc, nut);
			int mot = dem(p, mon(x[0]));
			bam(A, lc, nut);
			int hai = dem(p, mon(x[0]));
			kiem(m, "bam hai lan cung mot nut: chi mot mon, mot luot", truoc == 2 && mot == Integer.parseInt(x[2]) && hai == mot && luotChon(A) == 1, x[0] + " " + mot + " roi " + hai + ", con " + luotChon(A) + " luot");
			String ke = CcLuotChonChienLoi.baMon(coChe(lc).chu("chung", ""), 1).getFirst();
			String[] y = ke.split("\\*");
			bam(A, lc, CcLuotChonChienLoi.maNut(1, 0, ke));
			kiem(m, "luot thu hai: mot mon khac, het luot", dem(p, mon(y[0])) == Integer.parseInt(y[2]) && luotChon(A) == 0, y[0] + " " + dem(p, mon(y[0])) + ", con " + luotChon(A));
		});
		nghi(25);

		Mob[] gia = new Mob[1];
		int[] luc = new int[2];
		lam(() -> {
			dungXem(nguoi(B));
			dung(nguoi(A), 0, 0);
			gia[0] = bossGia(0, 12);
			danh(A, gia[0], 1);
			luc[0] = Nhip2.tick();
		});
		choNhanh("moc 240 giay", 5400, () -> {
			if (Nhip2.tick() - luc[0] < 4780) {
				if (nguoi(A).hasEffect(MobEffects.SLOWNESS)) luc[1]++;
				return false;
			}
			return nguoi(A).hasEffect(MobEffects.SLOWNESS);
		});
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "sau 240 giay: vong khi lam cham nguoi dung yen, khong mat mau; truoc do khong co", luc[1] == 0 && p.getHealth() == p.getMaxHealth(), "sau " + (Nhip2.tick() - luc[0]) / 20 + " giay, mau " + p.getHealth() + ", cham som " + luc[1] + " tick");
			kiem(m, "nac theo moc 240, 420, 600 giay", CcDongHoCuongNoMem.nac(239, 240, 420, 600) == 0 && CcDongHoCuongNoMem.nac(420, 240, 420, 600) == 2 && CcDongHoCuongNoMem.nac(600, 240, 420, 600) == 3, CcDongHoCuongNoMem.cach(3, 160) + " tick moi vong o nac 3");
		});
		boQua("nac 2 va nac 3 trong tran that (7 va 10 phut): qua dai cho bai duoi 10 phut, chi kiem phan tinh nac");
		dong("cc." + dh, "cc." + tv, "cc." + lc, "nd.boss");
	}

	private int luotChon(String ten) {
		return SoTG.so("cc_luot_chon_chien_loi").get(nguoi(ten).getStringUUID()) instanceof JsonObject o ? Json2.nguyen(o, "cho", 0) : 0;
	}

	// ---------- Dòng 20: đỡ chuẩn ----------
	private void dong20() {
		mo("6A-20", "cc.do_chuan", "nd.boss");
		String m = muc, ma = "do_chuan";
		Mob[] ke = new Mob[1];
		List<Boolean> ket = new ArrayList<>();
		String[] ten = {"zombie", "quai cam riu", "xuong ban ten", "boss"};
		for (int i = 0; i < ten.length; i++) {
			int loai = i;
			lam(() -> {
				thucThe().forEach(Entity::discard);
				dung(nguoi(A), 0, 0);
				dung(nguoi(B), 15, 15);
				if (loai == 0) ke[0] = quai(EntityTypes.ZOMBIE, 0, 2, false, 200);
				else if (loai == 1) (ke[0] = quai(EntityTypes.VINDICATOR, 0, 2, false, 200)).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
				else if (loai == 2) ke[0] = quai(EntityTypes.SKELETON, 0, 6, false, 200);
				else if (!goiBoss(ket)) throw new IllegalStateException("khong goi duoc boss");
			});
			if (i == 3) {
				choBoss("boss ra");
				nghi(75);
			} else nghi(20);
			float[] truoc = new float[1];
			lam(() -> {
				ServerPlayer p = nguoi(A);
				if (loai == 3) {
					ke[0] = boss();
					ke[0].setPos(Vec3.atBottomCenterOf(o(0, 1, 2)));
					dung(p, 0, 0);
				}
				truoc[0] = ke[0].getHealth();
				p.removeAllEffects();
				p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2000, 0));
				p.setHealth(2); // còn một tim
				float vang = p.getAbsorptionAmount();
				gioKhien(p);
				if (loai == 2) {
					var ten2 = EntityTypes.ARROW.create(w, EntitySpawnReason.COMMAND);
					ten2.setPos(Vec3.atBottomCenterOf(o(0, 2, 2)));
					ten2.setNoGravity(true);
					ten2.setDeltaMovement(0, 0, -1.5); // MCEndgame nhân sát thương với vận tốc tên, tên đứng yên thì ra số hỏng
					w.addFreshEntity(ten2);
					p.damageCooldownTime = 0;
					b.lenh("damage " + p.getStringUUID() + " 30 minecraft:arrow by " + ten2.getStringUUID() + " from " + ke[0].getStringUUID());
					ten2.discard();
				} else biDanh(ke[0], p, 30);
				kiem(m, ten[loai] + " danh luc vua gio khien: mau va tim vang giu nguyen", p.isAlive() && !Guc.dangGuc(p) && p.getHealth() == 2 && p.getAbsorptionAmount() == vang && vang > 0,
					"mau " + p.getHealth() + ", tim vang " + vang + " -> " + p.getAbsorptionAmount());
				kiem(m, ten[loai] + ": ghi mot lan do chuan", hs(p, ma, "lan") == loai + 1, hs(p, ma, "lan"));
				khang(p); // đo xong thì che chắn ngay, kẻ địch thật còn đứng sát bên
			});
			nghi(3);
			lam(() -> {
				kiem(m, ten[loai] + " bi phan lai", ke[0].getHealth() < truoc[0], truoc[0] + " -> " + ke[0].getHealth());
				nguoi(A).stopUsingItem();
			});
			nghi(20);
		}
		lam(() -> kiem(m, "tran boss van chay tiep sau khi do", ket.isEmpty() && boss() != null && boss().isAlive(), ket));
		lam(() -> {
			haBoss(boss());
			dung(nguoi(A), 0, 0);
			ke[0] = quai(EntityTypes.ZOMBIE, 0, 2, false, 200);
			nguoi(A).removeAllEffects();
			gioKhien(nguoi(A));
		});
		nghi(15);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			p.setHealth(p.getMaxHealth());
			biDanh(ke[0], p, 4);
			kiem(m, "gio khien som 15 tick: khien do nhu thuong, khong tinh do chuan", hs(p, ma, "lan") == 4 && p.getHealth() == p.getMaxHealth(), "lan " + hs(p, ma, "lan") + ", mau " + p.getHealth());
		});
		boQua("dong chu The 1/3 tren thanh do: nguoi gia khong co man hinh, chi doc duoc so lan da ghi; xem bang mat o phan 6B");
		dong("cc." + ma, "nd.boss");
	}

	// ---------- Dòng 21: khí lực, đòn tụ, chuỗi, thù hận ----------
	/** Khí đang có, hỏi qua hàm công bố cho cơ chế khác. */
	private static int khi(ServerPlayer p) {
		int v = 100;
		while (v > 0 && !CcThanhKhiLuc.con(p, v)) v--;
		return v;
	}

	private void dong21() {
		mo("6A-21", "cc.thanh_khi_luc", "cc.don_tu");
		String m = muc;
		Mob[] x = new Mob[3];
		int[] k = new int[1];
		lam(() -> {
			x[0] = quai(EntityTypes.ZOMBIE, 0, 2, false, 1000);
			gioKhien(nguoi(A));
		});
		nghi(10);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int truoc = khi(p);
			biDanh(x[0], p, 4);
			kiem(m, "do mot don bang khien: tru 15 khi", truoc == 100 && Math.abs(truoc - khi(p) - 15) <= 1, truoc + " -> " + khi(p));
			p.stopUsingItem();
			truoc = khi(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			p.setOnGround(false);
			p.fallDistance = 1;
			danh(A, x[0], 5);
			kiem(m, "nhay chem: tru 20 khi", Math.abs(truoc - khi(p) - 20) <= 1, truoc + " -> " + khi(p));
			p.fallDistance = 0;
			CcThanhKhiLuc.xin(p, khi(p) - 10);
			gioKhien(p);
		});
		nghi(10);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int truoc = khi(p);
			boolean gio = p.isBlocking();
			biDanh(x[0], p, 4);
			kiem(m, "khi duoi 15 ma do: khien bi danh bat, khoa lai", gio && truoc < 15 && !p.isUsingItem() && p.getCooldowns().isOnCooldown(p.getOffhandItem()), "khi " + truoc + ", con gio " + p.isUsingItem());
			p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		});
		cho("khi hoi tren 40", 200, () -> khi(nguoi(A)) >= 40);
		lam(() -> {
			x[1] = quai(EntityTypes.HUSK, 2, 1, false, 1000);
			x[2] = quai(EntityTypes.HUSK, -2, 1, false, 1000);
			for (Mob y : x) y.setHealth(1000);
			nguoi(A).setShiftKeyDown(true);
		});
		nghi(45);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			k[0] = khi(p);
			danh(A, x[0], 5);
		});
		nghi(2);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int trung = 0;
			for (Mob y : x) if (y.getHealth() < y.getMaxHealth()) trung++;
			kiem(m, "don tu bang kiem: quet trung ca ba con", trung == 3, trung + ": " + x[0].getHealth() + ", " + x[1].getHealth() + ", " + x[2].getHealth());
			kiem(m, "don tu: tru 30 khi", Math.abs(k[0] - khi(p) - 30) <= 1, k[0] + " -> " + khi(p));
			p.setShiftKeyDown(false);
		});
		dong("cc.thanh_khi_luc", "cc.don_tu");

		mo("6A-21", "cc.chuoi_ba_don");
		String c = muc;
		int[] luc = new int[1];
		lam(() -> {
			nguoi(A).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			x[0] = quai(EntityTypes.HUSK, 0, 2, false, 1000);
		});
		nghi(3);
		for (int i = 1; i <= 3; i++) {
			int nhat = i;
			lam(() -> {
				danh(A, x[0], 5);
				luc[0] = Nhip2.tick();
			});
			nghi(2);
			lam(() -> kiem(c, "nhat " + nhat + (nhat == 3 ? ": dich yeu di" : ": chua co hieu ung"), x[0].hasEffect(MobEffects.WEAKNESS) == (nhat == 3), x[0].getActiveEffects() + ", hoi don " + nguoi(A).getCurrentItemAttackStrengthDelay()));
			if (i < 3) cho("hoi don", 80, () -> Nhip2.tick() - luc[0] >= Math.round(nguoi(A).getCurrentItemAttackStrengthDelay()) + 1);
		}
		dong("cc.chuoi_ba_don");
		thuHan();
	}

	private void thuHan() {
		mo("6A-21", "cc.bang_thu_han");
		String m = muc;
		Mob[] x = new Mob[1];
		// hai thân nhắm bằng não: piglin_brute đòi cả mối thù, hoglin chỉ đọc ô mục tiêu. Cho đứng vững: 14 nhát liền hất brute xa hơn 20 khối, ra ngoài tầm nhìn 12 khối của nó.
		// Hai người cũng phải đứng vững: brute đuổi đánh B suốt 150 tick thì đẩy B, và chính nó, ra ngoài 12 khối quanh A trước khi A kịp nhiều thù nhất
		for (boolean lon : new boolean[] {false, true}) for (String ai : List.of(B, A)) {
			String loai = lon ? "hoglin" : "piglin_brute";
			if (ai.equals(B)) lam(() -> {
				thucThe().forEach(Entity::discard);
				for (String t : List.of(A, B)) {
					khang(nguoi(t));
					dungVung(nguoi(t));
				}
				dung(nguoi(A), 0, 0);
				dung(nguoi(B), 6, 6);
				if (lon) {
					var h = quai(EntityTypes.HOGLIN, 1, 1, true, 500);
					h.setImmuneToZombification(true);
					x[0] = h;
				} else {
					var brute = quai(EntityTypes.PIGLIN_BRUTE, 1, 1, true, 500);
					brute.setImmuneToZombification(true);
					x[0] = brute;
				}
				x[0].getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
				danh(A, x[0], 5);
			});
			for (int i = 0; i < (ai.equals(B) ? 6 : 14); i++) {
				lam(() -> danh(ai, x[0], 5));
				nghi(2);
			}
			cho(loai + " doi muc tieu sang " + ai, 100, () -> x[0].getTarget() == nguoi(ai), () -> dangNham(x[0]));
			int[] n = new int[2];
			cho(loai + " dem " + ai, 110, () -> {
				if (x[0].getTarget() == nguoi(ai)) n[0]++;
				return ++n[1] >= 100;
			});
			lam(() -> kiem(m, loai + " quay sang " + ai + " va giu", n[0] >= 75, n[0] + "/" + n[1] + " tick, cach " + x[0].distanceTo(nguoi(ai)) + " khoi"));
			if (!lon && ai.equals(A)) ngoaiTam(m, x);
		}
		dong("cc.bang_thu_han");
	}

	/** Con quái đang nhắm ai, cách hai người bao xa, tầm nhìn của thân. */
	private String dangNham(Mob x) {
		var t = x.getTarget();
		return "dang nham " + (t == null ? "khong ai" : t.getName().getString()) + ", cach A " + x.distanceTo(nguoi(A)) + ", cach B " + x.distanceTo(nguoi(B)) + ", tam nhin " + x.getAttributeValue(Attributes.FOLLOW_RANGE) + " khoi, song " + x.isAlive();
	}

	private static Object moiThu(Mob x) {
		return x.getBrain().getMemory(MemoryModuleType.ANGRY_AT).orElse(null);
	}

	private String tenThu(Mob x) {
		Object thu = moiThu(x);
		return nguoi(A).getUUID().equals(thu) ? "A" : nguoi(B).getUUID().equals(thu) ? "B" : String.valueOf(thu);
	}

	/**
	 * A nhiều thù nhất nhưng đứng ngoài tầm nhìn 12 khối của brute: nó giữ yên B ở gần, không chớp mục tiêu mỗi giây. Có thêm một dân làng đứng xa: mỗi lần nó
	 * quét quanh thì tầm xét chung của game thành 16 khối, đủ cho brute thấy lại A (cách 13) nếu mối thù còn là của A.
	 */
	private void ngoaiTam(String m, Mob[] x) {
		lam(() -> {
			quai(EntityTypes.VILLAGER, -15, -15, true, 20).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			dung(nguoi(A), 18, 0);
		});
		cho("piglin_brute bo nguoi dung qua xa", 100, () -> x[0].getTarget() == nguoi(B), () -> dangNham(x[0]));
		// đợi nó tới sát B rồi mới thử: lúc ấy A cách nó 13 tới 14 khối, đúng khoảng giữa tầm thân 12 và tầm chung 16. Thử ngay thì nó còn ở chỗ cũ, cách A 17 khối
		cho("piglin_brute toi sat nguoi o gan", 100, () -> x[0].getTarget() == nguoi(B) && x[0].distanceTo(nguoi(B)) < 2.5, () -> dangNham(x[0]));
		// 14 nhát của A để lại mối thù với A; ghi lại cho chắc, vì trong lúc đợi con quái có khi đã tình cờ quên.
		// Cơ chế phải sửa trong một tick: chậm vài tick là brute đã chạy vào tầm 12 khối của A, rồi đánh A mới là đúng luật
		lam(() -> dq2quai.SoQuai.nhoDich(x[0].getBrain(), nguoi(A), false));
		nghi(2);
		lam(() -> kiem(m, "moi thu voi nguoi ngoai tam: sua xong trong hai tick", nguoi(B).getUUID().equals(moiThu(x[0])) && x[0].getTarget() == nguoi(B), "thu " + tenThu(x[0]) + ", " + dangNham(x[0])));
		nghi(21);
		lam(() -> kiem(m, "brute danh nguoi o gan: moi thu chuyen theo nguoi ay", nguoi(B).getUUID().equals(moiThu(x[0])), "thu " + tenThu(x[0]) + ", " + dangNham(x[0])));
		int[] n = new int[3];
		cho("dem nguoi o gan", 110, () -> {
			if (x[0].getTarget() == nguoi(B)) n[0]++;
			else if (x[0].getTarget() == nguoi(A)) n[2]++;
			return ++n[1] >= 100;
		});
		lam(() -> kiem(m, "nguoi nhieu thu nhat dung ngoai tam nhin: brute giu yen nguoi o gan", n[0] == n[1], n[0] + "/" + n[1] + " tick, nham A " + n[2] + " tick, cach A " + x[0].distanceTo(nguoi(A)) + ", cach B " + x[0].distanceTo(nguoi(B)) + " khoi"));
	}

	// ---------- Dòng 22: nhịp hiểm, sân đấu, ấn ----------
	private void dong22() {
		mo("6A-22", "cc.nhip_hiem");
		String m = muc, ma = "nhip_hiem";
		Mob[] x = new Mob[1];
		int[] the = {1, 3, 4};
		lam(() -> x[0] = quai(EntityTypes.ZOMBIE, 0, 2, false, 1000));
		for (int i = 0; i < the.length; i++) {
			int lan = i;
			nghi(16);
			lam(() -> gioKhien(nguoi(A)));
			cho("khien dung xong", 12, () -> nguoi(A).isBlocking());
			lam(() -> {
				ServerPlayer p = nguoi(A);
				p.setHealth(lan == 0 ? p.getMaxHealth() : 3);
				biDanh(x[0], p, 3);
				kiem(m, lan == 0 ? "do kip: mot nac" : "do kip luc mau duoi mot phan tu: hai nac, day o 4", hs(p, ma, "the") == the[lan], "nac " + hs(p, ma, "the") + ", mau " + p.getHealth());
				p.stopUsingItem();
			});
		}
		lam(() -> {
			danh(A, x[0], 5);
			kiem(m, "day thanh thi don ke tiep tieu het", hs(nguoi(A), ma, "the") == 0, hs(nguoi(A), ma, "the") + ", zombie con " + x[0].getHealth());
		});
		dong("cc." + ma);
		sanDau();
		oKham();
	}

	private InteractionResult bamKhoi(String ten, BlockPos cho) {
		ServerPlayer p = nguoi(ten);
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		p.setShiftKeyDown(true);
		InteractionResult r = p.gameMode.useItemOn(p, w, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(cho), Direction.UP, cho, false));
		p.setShiftKeyDown(false);
		return r;
	}

	private void sanDau() {
		mo("6A-22", "cc.san_dau_la_vu_khi");
		String m = muc;
		BlockPos[] cho = new BlockPos[4];
		String[] ten = {"lua trai", "den tren cot", "khoi ke nuoc", "lo nung"};
		Mob[] x = new Mob[1];
		lam(() -> {
			dat(tam, o(0, 1, -4), Blocks.LODESTONE.defaultBlockState());
			dat(tam, cho[0] = o(8, 1, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
			dat(tam, o(0, 1, 8), Blocks.OAK_FENCE.defaultBlockState());
			dat(tam, cho[1] = o(0, 2, 8), Blocks.LANTERN.defaultBlockState());
			dat(tam, o(-8, -1, 0), Blocks.GLASS.defaultBlockState());
			dat(tam, o(-8, 0, 0), Blocks.WATER.defaultBlockState());
			cho[2] = o(-7, 0, 0);
			dat(tam, cho[3] = o(8, 1, 8), Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
		});
		nghi(5);
		for (int i = 0; i < 4; i++) {
			int loai = i;
			String ai = i % 2 == 0 ? A : B; // mỗi người nghỉ 5 giây giữa hai lần, nên thay nhau bấm
			lam(() -> {
				BlockPos c = cho[loai].subtract(san);
				x[0] = quai(EntityTypes.HUSK, c.getX() + 1.5, c.getZ() + 1.5, false, 100);
				InteractionResult r = bamKhoi(ai, cho[loai]);
				boolean dung = switch (loai) {
					case 0, 3 -> x[0].isOnFire();
					case 1 -> x[0].hasEffect(MobEffects.GLOWING) && x[0].hasEffect(MobEffects.SLOWNESS);
					default -> x[0].hasEffect(MobEffects.SLOWNESS);
				};
				kiem(m, ten[loai] + " tac dong len quai dung gan", r.consumesAction() && dung, r + ", chay " + x[0].isOnFire() + ", " + x[0].getActiveEffects());
				if (loai == 3) kiem(m, "lo nung khong mo giao dien", nguoi(ai).containerMenu == nguoi(ai).inventoryMenu, nguoi(ai).containerMenu.getClass().getSimpleName());
				x[0].clearFire();
				x[0].removeAllEffects();
			});
			if (i % 2 == 1) nghi(105);
		}
		lam(() -> {
			x[0] = quai(EntityTypes.HUSK, 9.5, 1.5, false, 100);
			InteractionResult r = bamKhoi(A, cho[0]);
			kiem(m, "dung lai ngay dao cu da dung: khong chay lan nua", !x[0].isOnFire(), r + ", chay " + x[0].isOnFire());
			kiem(m, "khong khoi nao doi", w.getBlockState(cho[0]).is(Blocks.CAMPFIRE) && w.getBlockState(cho[1]).is(Blocks.LANTERN) && w.getBlockState(cho[2]).is(Blocks.STONE) && w.getBlockState(cho[3]).is(Blocks.FURNACE), w.getBlockState(cho[2]));
		});
		dong("cc.san_dau_la_vu_khi");
	}

	private void oKham() {
		mo("6A-22", "cc.o_kham_an");
		String m = muc, ma = "o_kham_an";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			int n = 0;
			while (n < 10 && anDang(p) == 0) {
				tinhNhueNga(A);
				n++;
			}
			kiem(m, "ha toi da 10 quai tinh nhue la co an", anDang(p) == 1 && hs(p, ma, "truot") == 0, "con thu " + n + ", an " + anDang(p));
			HoSo.ghiSo(p, "cc." + ma + ".truot", 9);
			tinhNhueNga(A);
			kiem(m, "da truot 9 lan thi con thu 10 chac roi", anDang(p) == 2 && hs(p, ma, "truot") == 0, "an " + anDang(p));
			String an = CcOKhamAn.AN.stream().filter(a -> hs(p, ma, "an." + a) > 0).findFirst().orElseThrow();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			trang(A, ma);
			bam(A, ma, "kham:" + an);
			kiem(m, "kham vao kiem", duLieu(p.getMainHandItem()).copyTag().getStringOr("dq2an", "").equals(an) && anDang(p) == 1, duLieu(p.getMainHandItem()));
			p.setExperienceLevels(5);
			trang(A, ma);
			bam(A, ma, "thao:" + an);
			kiem(m, "thao ra: tra an, ton 3 cap", anDang(p) == 2 && p.experienceLevel == 2 && !duLieu(p.getMainHandItem()).copyTag().contains("dq2an"), "an " + anDang(p) + ", con " + p.experienceLevel + " cap");
		});
		dong("cc." + ma);
	}

	private void tinhNhueNga(String ten) {
		Mob z = quai(EntityTypes.HUSK, 0, 2, false, 20);
		z.addTag("dqquai.hang.tinhnhue");
		ket(ten, z);
	}

	private static long anDang(ServerPlayer p) {
		return CcOKhamAn.AN.stream().mapToLong(a -> hs(p, "o_kham_an", "an." + a)).sum();
	}

	// ---------- Dòng 23: truyền nghề ----------
	private void dong23() {
		mo("6A-23", "cc.truyen_nghe_giua_mon", "nd.vukhi");
		String m = muc, ma = "truyen_nghe_giua_mon";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			ItemStack nhan = Noi.mon.tao("cay_te_tu_02", 2, p.registryAccess()), cho = Noi.mon.tao("cay_hiep_si_08_a", 8, p.registryAccess());
			kiem(m, "dung duoc hai mon", Mon2.bac(nhan) == 2 && Mon2.bac(cho) == 8, Mon2.ma(nhan) + " va " + Mon2.ma(cho));
			var sac = p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
			nhan.enchant(sac, 3);
			nhan.set(DataComponents.CUSTOM_NAME, Component.literal("Gậy Thử"));
			List<Component> dong = new ArrayList<>(List.of(Component.literal("Cường Hoá +3")));
			dong.addAll(nhan.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
			nhan.set(DataComponents.LORE, new ItemLore(dong));
			CustomData.update(DataComponents.CUSTOM_DATA, nhan, t -> {
				t.putString("dq2an", "nay");
				t.putInt("thu_cuong_hoa", 3); // dữ liệu của hệ khác trên món
			});
			CustomData.update(DataComponents.CUSTOM_DATA, cho, t -> t.putString("dq2an", "hut"));
			p.setItemInHand(InteractionHand.MAIN_HAND, nhan);
			p.setItemInHand(InteractionHand.OFF_HAND, cho);
			p.setExperienceLevels(20);
			trang(A, ma);
			bam(A, ma, "truyen");
			kiem(m, "bam lan dau: chua doi gi", Mon2.bac(p.getMainHandItem()) == 2 && Mon2.bac(p.getOffhandItem()) == 8 && p.experienceLevel == 20, Mon2.ma(p.getMainHandItem()) + ", " + p.experienceLevel + " cap");
			bam(A, ma, "truyen");
			ItemStack x = p.getMainHandItem(), y = p.getOffhandItem();
			kiem(m, "bam lan hai: te tu len bac 7, hiep si ve bac 1", Mon2.ma(x).equals("cay_te_tu_07_a") && Mon2.bac(x) == 7 && Mon2.ma(y).startsWith("cay_hiep_si_01") && Mon2.bac(y) == 1, Mon2.ma(x) + " bac " + Mon2.bac(x) + "; " + Mon2.ma(y) + " bac " + Mon2.bac(y));
			kiem(m, "ton 14 cap kinh nghiem", p.experienceLevel == 6, p.experienceLevel);
			var t = duLieu(x).copyTag();
			int phep = EnchantmentHelper.getItemEnchantmentLevel(sac, x);
			kiem(m, "phep va ten con dung", phep == 3 && x.getHoverName().getString().equals("Gậy Thử"), "sac ben " + phep + ", ten " + x.getHoverName().getString());
			kiem(m, "an cua ca hai mon nam tren mon nhan", CcTruyenNgheGiuaMon.tach(t.getStringOr("dq2an", "")).containsAll(List.of("nay", "hut")) && !duLieu(y).copyTag().contains("dq2an"), t.getStringOr("dq2an", ""));
			kiem(m, "Cuong Hoa con dung", t.getIntOr("thu_cuong_hoa", 0) == 3 && x.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().anyMatch(l -> l.getString().equals("Cường Hoá +3")), t.getIntOr("thu_cuong_hoa", 0));
			ItemStack mau = Noi.mon.tao("cay_te_tu_07_a", 7, p.registryAccess());
			kiem(m, "chi so theo bac moi", mau.get(DataComponents.ATTRIBUTE_MODIFIERS).equals(x.get(DataComponents.ATTRIBUTE_MODIFIERS)) && x.getCount() == 1 && y.getCount() == 1, x.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().size() + " dong chi so");
		});
		dong("cc." + ma, "nd.vukhi");
	}

	// ---------- Dòng 24: công cụ có phẩm ----------
	private void dong24() {
		mo("6A-24", "cc.cong_cu_co_pham", "nd.congcu");
		String m = muc;
		lam(() -> {
			if (Bat.co("g5.veinminer")) bat("g5.veinminer", false); // mod đào cả mạch làm sai số khối tự tay đào
		});
		for (String cuoc : List.of("minecraft:diamond_pickaxe", "cuoc_nghe_mach")) {
			lam(() -> {
				ServerPlayer p = nguoi(A);
				p.getInventory().clearContent();
				ItemStack s = cuoc.startsWith("minecraft:") ? new ItemStack(mon(cuoc)) : Noi.mon.tao(cuoc, 0, p.registryAccess());
				if (s.isEmpty()) throw new IllegalStateException("khong dung duoc " + cuoc);
				p.setItemInHand(InteractionHand.MAIN_HAND, s);
			});
			daoDa(200);
			lam(() -> {
				ItemStack s = nguoi(A).getMainHandItem();
				long san2 = duLieu(s).copyTag().getLongOr("dq2_san", 0);
				kiem(m, cuoc + ": dao 200 khoi, san luong ghi dung 200, len pham 2", san2 == 200 && CcCongCuCoPham.pham(san2, 200, 800) == 2, san2 + ", hao " + s.getDamageValue());
				thucThe().forEach(Entity::discard);
				nguoi(A).getInventory().clearContent();
				nguoi(A).setItemInHand(InteractionHand.MAIN_HAND, s);
			});
			daoDa(64);
			lam(() -> {
				int tui = dem(nguoi(A), Items.COBBLESTONE), dat = monRoi();
				kiem(m, cuoc + " pham 2: 64 khoi, do tu ve tui du 64", tui == 64 && dat == 0, "tui " + tui + ", duoi dat " + dat);
				thucThe().forEach(Entity::discard);
			});
		}
		boQua("thanh dao khong bi dat lai: chi thay o may nguoi choi khi giu chuot, xem bang mat o phan 6B");
		boQua("trong khu bao ve: may thu khong co khu nao dung san ma bai goi duoc; ma pha them khoi di qua mayInteract va gameMode.destroyBlock nhu nguoi tu dao");
		dong("cc.cong_cu_co_pham", "nd.congcu");
	}

	/** Dựng một khối đá trước mặt rồi đào đủ so ô, mỗi tick tám ô; đợi đồ về túi. */
	private void daoDa(int so) {
		List<BlockPos> ds = new ArrayList<>();
		lam(() -> {
			for (int y = 1; y <= 4; y++) for (int z = 2; z <= 8; z++) for (int x = -4; x <= 3; x++) if (ds.size() < so) ds.add(o(x, y, z));
			for (BlockPos x : ds) dat(tam, x, Blocks.STONE.defaultBlockState());
		});
		int[] i = {0};
		cho("dao " + so + " khoi", so, () -> {
			ServerPlayer p = nguoi(A);
			for (int n = 0; n < 8 && i[0] < ds.size(); n++) p.gameMode.destroyBlock(ds.get(i[0]++));
			return i[0] >= ds.size();
		});
		nghi(15);
		lam(() -> {
			long con = ds.stream().filter(x -> !w.getBlockState(x).isAir()).count();
			if (con > 0) throw new IllegalStateException("con " + con + " khoi chua dao duoc");
		});
	}

	// ---------- Dòng 25: đầu đàn, đội hình ----------
	private void dong25() {
		mo("6A-25", "cc.dau_dan", "cc.doi_hinh_quai");
		String m = muc;
		List<Mob> bay = new ArrayList<>();
		Mob[] dauDan = new Mob[1];
		Vec3[] cho = new Vec3[1];
		double[] xa = new double[1];
		boolean[] chan = new boolean[1];
		lam(() -> {
			khang(nguoi(A));
			dungXem(nguoi(B));
			thaBay(bay);
		});
		cho("co dau dan", 120, () -> {
			for (Mob x : bay) if (x.isAlive()) x.setTarget(nguoi(A));
			chan[0] |= bay.stream().anyMatch(x -> x.hasEffect(MobEffects.RESISTANCE));
			return !mang(CcDauDan.THE).isEmpty() && chan[0];
		});
		nghi(45);
		lam(() -> {
			List<Mob> ds = mang(CcDauDan.THE);
			dauDan[0] = ds.getFirst();
			kiem(m, "4 zombie va 1 skeleton: dung mot dau dan, dang phat sang", ds.size() == 1 && ds.getFirst().hasEffect(MobEffects.GLOWING), ds.size() + " con: " + ds.getFirst().getType());
			long nhanh = bay.stream().filter(x -> x != dauDan[0] && x.hasEffect(MobEffects.SPEED)).count();
			kiem(m, "ca bay chay nhanh hon, co dua chan truoc dua ban", nhanh == 4 && chan[0], nhanh + " con nhanh, co dua chan " + chan[0]);
			cho[0] = dauDan[0].position();
			xa[0] = trungBinh(bay, dauDan[0], cho[0]);
			ket(A, dauDan[0]);
			long nham = bay.stream().filter(x -> x.isAlive() && x.getTarget() != null).count(), yeu = bay.stream().filter(x -> x.isAlive() && x.hasEffect(MobEffects.WEAKNESS)).count();
			kiem(m, "dau dan nga: bay yeu di va bo muc tieu", !dauDan[0].isAlive() && nham == 0 && yeu == 4, nham + " con con nham, " + yeu + " con yeu");
		});
		nghi(3);
		lam(() -> {
			kiem(m, "thuong dau dan", hs(nguoi(A), "dau_dan", "so") == 1 && nl(nguoi(A), "tro_canh") >= 3, "tro " + nl(nguoi(A), "tro_canh"));
		});
		int[] chay = new int[2];
		cho("bay thao chay", 105, () -> {
			chay[1] += (int) bay.stream().filter(x -> x.isAlive() && x.getTarget() != null).count();
			return ++chay[0] >= 100;
		});
		lam(() -> {
			kiem(m, "suot 100 tick thao chay khong con nao nham lai", chay[1] == 0, chay[1] + " lan thay con nham");
			double sau = trungBinh(bay, dauDan[0], cho[0]);
			kiem(m, "bay chay xa khoi cho dau dan nga", sau > xa[0] + 2, Math.round(xa[0] * 10) / 10.0 + " -> " + Math.round(sau * 10) / 10.0 + " khoi");
			thucThe().forEach(Entity::discard);
			bay.clear();
			thaBay(bay);
			bay.forEach(x -> x.addTag("dq2raid"));
		});
		int[] n = {0};
		cho("doi hai nhip trong raid", 130, () -> {
			for (Mob x : bay) if (x.isAlive()) x.setTarget(nguoi(A));
			return ++n[0] >= 100;
		});
		lam(() -> kiem(m, "quai mang the raid: khong co dau dan, khong vao doi hinh", mang(CcDauDan.THE).isEmpty() && bay.stream().noneMatch(x -> x.hasEffect(MobEffects.RESISTANCE)), mang(CcDauDan.THE).size() + " dau dan"));
		int[] so = new int[3];
		lam(() -> { // piglin nhắm bằng não, đi đường khác hẳn zombie
			thucThe().forEach(Entity::discard);
			bay.clear();
			for (int i = 0; i < 5; i++) {
				var x = quai(EntityTypes.PIGLIN, i * 2 - 4, 6, true, 40 + i);
				x.setImmuneToZombification(true);
				bay.add(x);
			}
		});
		cho("bay piglin co dau dan", 200, () -> !mang(CcDauDan.THE).isEmpty());
		lam(() -> {
			dauDan[0] = mang(CcDauDan.THE).getFirst();
			cho[0] = dauDan[0].position();
			xa[0] = trungBinh(bay, dauDan[0], cho[0]);
			ket(A, dauDan[0]);
		});
		nghi(3);
		cho("bay piglin thao chay", 105, () -> {
			for (Mob x : bay) if (x.isAlive()) {
				if (x.getTarget() != null) so[1]++;
				if (!x.getBrain().isActive(Activity.AVOID)) so[2]++;
			}
			return ++so[0] >= 100;
		});
		lam(() -> {
			double sau = trungBinh(bay, dauDan[0], cho[0]);
			kiem(m, "bay piglin: suot 100 tick chi lo chay, khong luc nao quay lai danh", so[1] == 0 && so[2] == 0, so[1] + " lan nham lai, " + so[2] + " lan khong o trang thai chay");
			kiem(m, "bay piglin chay xa khoi cho dau dan nga", sau > xa[0] + 2, Math.round(xa[0] * 10) / 10.0 + " -> " + Math.round(sau * 10) / 10.0 + " khoi");
		});
		ghiChu("phan trong raid dung quai mang the dq2raid nhu quai cua tran, khong mo ca mot tran raid that");
		dong("cc.dau_dan", "cc.doi_hinh_quai");
	}

	private void thaBay(List<Mob> bay) {
		dung(nguoi(A), 0, 0);
		for (int i = 0; i < 4; i++) bay.add(quai(EntityTypes.ZOMBIE, i * 2 - 3, 6, true, 40 + i));
		Mob x = quai(EntityTypes.SKELETON, 0, 9, true, 30);
		x.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		bay.add(x);
		for (Mob m : bay) m.setTarget(nguoi(A));
	}

	private static double trungBinh(List<Mob> bay, Mob tru, Vec3 cho) {
		return bay.stream().filter(x -> x != tru && x.isAlive()).mapToDouble(x -> x.position().distanceTo(cho)).average().orElse(0);
	}

	// ---------- Dòng 26: tổ quái, cân bằng loài, thú lớn, kẻ thù ----------
	private void dong26() {
		toQuai();
		canBang();
		thuLon();
		keThu();
	}

	private void toQuai() {
		mo("6A-26", "cc.to_quai_lan_rong");
		String m = muc, ma = "to_quai_lan_rong";
		Mob[] to = new Mob[2];
		ghiChu("bo_lau va nguong chi doc mot lan luc mo server; bai dat thang moc ghe cu trong so the gioi thay cho viec ha so");
		lam(() -> {
			khang(nguoi(A));
			dungXem(nguoi(B));
			JsonObject s = SoTG.so("cc_" + ma);
			s.addProperty("phut", 100);
			CcToQuaiLanRong.con(s, "o").addProperty(CcToQuaiLanRong.khoaO("minecraft:overworld", nguoi(A).getBlockX(), nguoi(A).getBlockZ(), 128), 60); // bỏ 40 phút
		});
		choNhanh("moc to", 1400, () -> !mang(CcToQuaiLanRong.TO).isEmpty());
		lam(() -> {
			to[0] = mang(CcToQuaiLanRong.TO).getFirst();
			kiem(m, "bo 40 phut: mot to cap 2, 60 mau", mang(CcToQuaiLanRong.TO).size() == 1 && to[0].getHealth() == 60, to[0].getName().getString() + ", mau " + to[0].getHealth());
			dat(tam, o(20, 1, 20), Blocks.AIR.defaultBlockState()); // hang hẹp một ô: đá bốn bên và trên đầu
			for (Direction d : Direction.Plane.HORIZONTAL) for (int y = 1; y <= 2; y++) dat(tam, o(20, y, 20).relative(d), Blocks.STONE.defaultBlockState());
			dat(tam, o(20, 2, 20), Blocks.STONE.defaultBlockState());
			to[1] = CcToQuaiLanRong.sinh(w, "minecraft:silverfish", o(20, 1, 20), "thu2b.to", 1, 3);
			if (to[1] == null) return;
			to[1].setNoAi(true); // như tổ thật; để có não thì bọ bạc tự chui vào đá
			CcToQuaiLanRong.dat(to[1], "Tổ thử", 60);
		});
		nghi(80);
		lam(() -> {
			kiem(m, "to ngoai bai khong mat mau", to[0].isAlive() && to[0].getHealth() == 60 && !to[0].isInWall(), to[0].getHealth());
			kiem(m, "to trong hang hep mot o: thu nho lai, khong mat mau", to[1] != null && to[1].isAlive() && to[1].getHealth() == 60 && !to[1].isInWall(), to[1] == null ? "khong dung duoc" : to[1].getHealth() + ", co " + to[1].getAttributeValue(Attributes.SCALE));
			if (to[1] != null) to[1].discard();
			nguoi(A).teleportTo(to[0].getX(), san.getY() + 1, to[0].getZ() + (to[0].getZ() > san.getZ() ? -5 : 5));
		});
		choNhanh("to de quai", 1300, () -> !mang(CcToQuaiLanRong.CON).isEmpty());
		lam(() -> {
			List<Mob> con = mang(CcToQuaiLanRong.CON);
			kiem(m, "to de quai, khong con nao ket", con.stream().noneMatch(Entity::isInWall), con.size() + " con: " + con.getFirst().getType());
			dung(nguoi(A), 0, 0);
			ket(A, to[0]);
			ServerPlayer p = nguoi(A);
			Item vat = mon(CcToQuaiLanRong.vatLieu(Vung.cua(w, to[0].blockPosition())));
			kiem(m, "pha to cap 2: 8 Tro Canh, 4 vat lieu vung, so het to", nl(p, "tro_canh") == 8 && dem(p, vat) == 4 && CcToQuaiLanRong.con(SoTG.so("cc_" + ma), "to").isEmpty(), "tro " + nl(p, "tro_canh") + ", " + vat + " " + dem(p, vat));
			Mob moCoi = CcToQuaiLanRong.sinh(w, "minecraft:silverfish", o(5, 1, 5), CcToQuaiLanRong.TO, 1, 1);
			if (moCoi != null) moCoi.setNoAi(true);
			kiem(m, "dung duoc mot to mo coi de thu don", mang(CcToQuaiLanRong.TO).size() == 1, mang(CcToQuaiLanRong.TO).size());
		});
		cho("to khong con trong so thi duoc don", 130, () -> mang(CcToQuaiLanRong.TO).isEmpty());
		lam(() -> kiem(m, "to khong con trong so thi duoc don khi co nguoi toi gan", true, mang(CcToQuaiLanRong.TO).size()));
		boQua("Hoa Nguc va ngoai bien: bai chi co san o the gioi thuong; loai thu theo vung kiem bang ham loaiThu o muc sau");
		dong("cc." + ma);
	}

	private void canBang() {
		mo("6A-26", "cc.can_bang_loai_theo_vung");
		String m = muc, ma = "can_bang_loai_theo_vung";
		List<Mob> bay = new ArrayList<>();
		lam(() -> {
			khang(nguoi(A));
			dungXem(nguoi(B));
			JsonObject s = SoTG.so("cc_" + ma), bai = CcToQuaiLanRong.con(s, "bai");
			s.addProperty("phut", 100);
			for (int i = 0; i < 8; i++) {
				double g = i * Math.PI / 4;
				Mob x = quai(EntityTypes.HUSK, Math.cos(g) * 12, Math.sin(g) * 12, false, 20);
				x.addTag(THE_MOD_KHAC);
				bay.add(x);
				JsonObject r = new JsonObject();
				r.addProperty("diem", 12);
				r.addProperty("luc", 100);
				bai.add(CcToQuaiLanRong.khoaO("minecraft:overworld", x.getBlockX(), x.getBlockZ(), 128) + "|minecraft:husk", r);
			}
		});
		nghi(90);
		lam(() -> {
			long con = bay.stream().filter(Entity::isAlive).count(), xet = bay.stream().filter(x -> x.isAlive() && x.entityTags().contains(CcCanBangLoaiTheoVung.XET)).count();
			List<Mob> dich = mang(CcCanBangLoaiTheoVung.DICH);
			kiem(m, "bai san qua tay: mot phan bay bo di, con lai da xet", con < 8 && xet == con, con + " con lai, " + xet + " da xet" + (con == 8 ? ", the " + bay.getFirst().entityTags() : ""));
			kiem(m, "thien dich khong qua 3, khong con nao ket", dich.size() <= 3 && dich.stream().noneMatch(Entity::isInWall), dich.size() + " con " + (dich.isEmpty() ? "" : dich.getFirst().getType()));
			ServerPlayer p = nguoi(A);
			JsonObject bai = CcToQuaiLanRong.con(SoTG.so("cc_" + ma), "bai");
			List.copyOf(bai.keySet()).forEach(bai::remove);
			Mob x = quai(EntityTypes.HUSK, 0, 2, false, 20);
			String k = CcToQuaiLanRong.khoaO("minecraft:overworld", x.getBlockX(), x.getBlockZ(), 128) + "|minecraft:husk";
			ket(A, x);
			kiem(m, "tu tay ha mot con thi bai ghi mot diem", bai.has(k) && bai.getAsJsonObject(k).get("diem").getAsInt() == 1, bai + ", tro " + nl(p, "tro_canh"));
		});
		dong("cc." + ma);
	}

	private void thuLon() {
		mo("6A-26", "cc.lan_dau_san_thu_lon");
		String m = muc, ma = "lan_dau_san_thu_lon";
		Mob[] thu = new Mob[1];
		lam(() -> {
			khang(nguoi(A));
			dungXem(nguoi(B));
			trang(A, ma);
			bam(A, ma, "bat");
			kiem(m, "nut Tim dau mo duong dau", dauVet() != null && dauVet().get("b").getAsInt() == 0, dauVet());
		});
		for (int i = 0; i < 3; i++) {
			int buoc = i;
			lam(() -> { // dấu có thể rơi ngoài mép sân: dời vào trong rồi bước tới
				JsonObject r = dauVet();
				int x = buoc % 2 == 0 ? 10 : -10;
				CcToQuaiLanRong.viTri(r, w, o(x, 1, 0));
				dung(nguoi(A), x, 0);
			});
			cho("doc dau thu " + (i + 1), 200, () -> dauVet() != null && dauVet().get("b").getAsInt() == buoc + 1);
		}
		lam(() -> {
			thu[0] = mang(CcLanDauSanThuLon.DAU).stream().findFirst().orElseThrow();
			String vung = Vung.cua(w, thu[0].blockPosition());
			kiem(m, "dau thu ba dan toi thu dau dan 80 mau, dung loai cua vung", thu[0].getMaxHealth() == 80 && EntityType.getKey(thu[0].getType()).toString().equals(CcLanDauSanThuLon.loaiThu(vung)), thu[0].getName().getString() + " (" + thu[0].getType() + ")");
			kiem(m, "loai thu o Hoa Nguc va bien", CcLanDauSanThuLon.loaiThu("nether").equals("minecraft:wither_skeleton") && CcLanDauSanThuLon.loaiThu("bien_sau").equals("minecraft:drowned"), "wither_skeleton, drowned");
		});
		nghi(40);
		lam(() -> {
			kiem(m, "thu khong ket trong khoi", thu[0].isAlive() && !thu[0].isInWall(), thu[0].getHealth());
			Mob cu = thu[0];
			thu[0] = cu.convertTo(EntityTypes.ZOMBIE, ConversionParams.single(cu, true, false), x -> {}); // đúng đường game đi khi husk ngập nước
			kiem(m, "thu doi dang: dau tro sang con moi, van 80 mau", thu[0].getStringUUID().equals(Json2.chu(dauVet(), "con", "")) && thu[0].getMaxHealth() == 80, dauVet() + ", mau toi da " + thu[0].getMaxHealth());
			ket(A, thu[0]);
			ServerPlayer p = nguoi(A);
			kiem(m, "ha thu: 8 Tro Canh, 2 Dong An, het dau trong so", nl(p, "tro_canh") == 8 && nl(p, "dong_an") == 2 && hs(p, ma, "da") == 1 && dauVet() == null, nl(p, "tro_canh") + " va " + nl(p, "dong_an"));
			dung(p, 0, 0);
			CcToQuaiLanRong.sinh(w, "minecraft:husk", o(5, 1, 5), CcLanDauSanThuLon.DAU, 1, 1);
			kiem(m, "dung duoc mot con thu mo coi de thu don", mang(CcLanDauSanThuLon.DAU).size() == 1, mang(CcLanDauSanThuLon.DAU).size());
		});
		cho("thu khong con trong so thi duoc don", 130, () -> mang(CcLanDauSanThuLon.DAU).isEmpty());
		lam(() -> kiem(m, "thu khong con trong so thi duoc don", true, mang(CcLanDauSanThuLon.DAU).size()));
		dong("cc." + ma);
	}

	private JsonObject dauVet() {
		return CcToQuaiLanRong.con(SoTG.so("cc_lan_dau_san_thu_lon"), "dau").getAsJsonObject(nguoi(A).getStringUUID());
	}

	private void keThu() {
		mo("6A-26", "cc.ke_giet_thanh_ke_thu_co");
		String m = muc, ma = "ke_giet_thanh_ke_thu_co";
		Mob[] x = new Mob[1];
		lam(() -> {
			dung(nguoi(A), -15, -15);
			khang(nguoi(A));
			x[0] = quai(EntityTypes.HUSK, 3, 2, false, 40);
			x[0].addTag(THE_MOD_KHAC);
			biDanh(x[0], nguoi(B), 1000);
		});
		nghi(30); // gục rồi: cơ chế nhớ con quái trong nhịp 20 tick
		lam(() -> {
			if (b.nguoi(B) != null && Guc.dangGuc(b.nguoi(B))) chetThat(B);
		});
		cho("quai thanh ke thu co ten", 100, () -> x[0].entityTags().contains(CcKeGietThanhKeThuCo.KE_THU), () -> "the " + x[0].entityTags() + ", song " + x[0].isAlive() + ", bi giu lai " + x[0].isPersistenceRequired() + ", ten rieng " + x[0].hasCustomName() + ", mau toi da " + x[0].getMaxHealth());
		lam(() -> kiem(m, "quai ha nguoi thi co ten, mau gap ruoi", x[0].hasCustomName() && x[0].getMaxHealth() == 60 && CcToQuaiLanRong.con(SoTG.so("cc_" + ma), "kt").size() == 1, x[0].getName().getString() + ", mau " + x[0].getMaxHealth()));
		goiLai(B);
		lam(() -> {
			ket(B, x[0]);
			ServerPlayer p = nguoi(B);
			kiem(m, "chinh nguoi bi ha tra thu: 8 Tro Canh, 1 Dong An, so sach", hs(p, ma, "tra") == 1 && nl(p, "tro_canh") == 8 && nl(p, "dong_an") == 1 && CcToQuaiLanRong.con(SoTG.so("cc_" + ma), "kt").isEmpty(), nl(p, "tro_canh") + " va " + nl(p, "dong_an"));
		});
		dong("cc." + ma);
	}

	// ---------- Dòng 27: săn mồi, giờ và trăng, di trú, tàn hồn ----------
	private void dong27() {
		mo("6A-27", "cc.chuoi_san_moi");
		String m = muc;
		Mob[] x = new Mob[2];
		lam(() -> {
			x[0] = quai(EntityTypes.ZOMBIE, 0, 4, false, 40);
			x[1] = quai(EntityTypes.SPIDER, 3, 4, false, 40);
			x[0].setTarget(nguoi(A));
		});
		cho("hai bay quay sang nhau", 90, () -> x[0].getTarget() == x[1] && x[1].getTarget() == x[0]);
		lam(() -> {
			ServerPlayer p = nguoi(A);
			kiem(m, "xac song va nhen quay sang can nhau", hs(p, "chuoi_san_moi", "lan") == 1, "cham ngoi " + hs(p, "chuoi_san_moi", "lan") + " lan");
			ket(A, x[0]);
			kiem(m, "tu tay ha con dang san moi: co Tro Canh", nl(p, "tro_canh") >= 1, nl(p, "tro_canh") + ", he so " + NguyenLieu.heSo(p));
		});
		dong("cc.chuoi_san_moi");
		gioVaTrang();
		diTru();
		tanHon();
	}

	private void gioVaTrang() {
		mo("6A-27", "cc.quai_theo_gio_va_trang");
		String m = muc, ma = "quai_theo_gio_va_trang";
		String[] ten = {"Xác Sương Sớm", "Cung Thủ Canh Ba", "Phù Thuỷ Lưỡi Liềm"};
		int[] thuTu = {1, 0, 2}, luc = {23500, 18000, 14000};
		lam(() -> {
			khang(nguoi(A));
			dungXem(nguoi(B));
		});
		for (int g : thuTu) {
			lam(() -> {
				gio(luc[g]);
				for (int i = 0; g == 2 && i < 8 && !LichSan.khuyet(LichSan.pha(w.getOverworldClockTime())); i++) themGio(24000);
			});
			cho(ten[g] + " hien ra", 700, () -> !mang("dq2.lich." + g).isEmpty());
			lam(() -> {
				Mob x = mang("dq2.lich." + g).getFirst();
				long d = w.getOverworldClockTime();
				kiem(m, ten[g] + " ra dung gio, 36 mau", LichSan.gio(d) == g && x.getName().getString().equals(ten[g]) && x.getMaxHealth() == 36 && !x.isInWall(), "gio " + Math.floorMod(d, 24000L) + ", pha trang " + LichSan.pha(d) + ", " + x.getType());
				ket(A, x);
				kiem(m, "ha " + ten[g] + " duoc ghi", hs(nguoi(A), ma, "ha" + g) == 1, "tro " + nl(nguoi(A), "tro_canh") + ", dong an " + nl(nguoi(A), "dong_an"));
			});
		}
		lam(() -> gio(6000));
		nghi(210);
		lam(() -> kiem(m, "giua trua thi khong con nao ra", mang("dq2.lich.0").size() + mang("dq2.lich.1").size() + mang("dq2.lich.2").size() == 0, LichSan.gio(w.getOverworldClockTime())));
		dong("cc." + ma);
	}

	private void diTru() {
		mo("6A-27", "cc.doan_quai_di_tru");
		String m = muc, ma = "doan_quai_di_tru";
		List<Mob> doan = new ArrayList<>();
		Vec3[] cho = new Vec3[1];
		lam(() -> {
			for (String t : List.of(A, B)) nguoi(t).setGameMode(GameType.CREATIVE); // để đoàn đi đường, không đuổi ai
			for (var e : Map.of("cach_phut", 0.05, "bao_truoc_giay", 2.0, "ben", 6.0, "nua", 12.0, "so_con", 6.0, "buoc", 0.05).entrySet()) chinh(ma, e.getKey(), e.getValue());
		});
		cho("doan len duong", 400, () -> !mang("dq2.doan.dau").isEmpty());
		lam(() -> {
			doan.addAll(mang("dq2.doan"));
			cho[0] = trungTam(doan);
			kiem(m, "doan co con dan dau 60 mau", mang("dq2.doan.dau").size() == 1 && mang("dq2.doan.dau").getFirst().getMaxHealth() == 60, doan.size() + " con");
		});
		nghi(160);
		lam(() -> {
			double di = trungTam(doan).distanceTo(cho[0]);
			kiem(m, "doan di duoc", di > 2, Math.round(di * 10) / 10.0 + " khoi sau 8 giay");
			CongTac.dat("cc." + ma, false);
		});
		nghi(90);
		lam(() -> {
			kiem(m, "tat khoa giua duong: khong con nao mat hay ket", doan.stream().filter(Entity::isAlive).noneMatch(Entity::isInWall), doan.stream().filter(Entity::isAlive).count() + "/" + doan.size() + " con con song");
			CongTac.dat("cc." + ma, true);
			Mob dau = mang("dq2.doan.dau").getFirst();
			dung(nguoi(A), dau.getX() - san.getX() - 0.5, dau.getZ() - san.getZ() - 0.5);
			ket(A, dau);
			kiem(m, "ha con dan doan: co Dong An", nl(nguoi(A), "dong_an") >= 1 && daNhan(nguoi(A), ma, "dau") == 4, nl(nguoi(A), "dong_an") + ", suat " + daNhan(nguoi(A), ma, "dau"));
			chinh(ma, "cach_phut", 30);
			chinh(ma, "buoc", 5);
		});
		cho("doan di khoi", 200, () -> doan.stream().noneMatch(Entity::isAlive));
		lam(() -> kiem(m, "bat lai: doan di not roi tan sach", mang("dq2.doan").isEmpty(), mang("dq2.doan").size()));
		dong("cc." + ma);
	}

	private static Vec3 trungTam(List<Mob> ds) {
		List<Mob> song = ds.stream().filter(Entity::isAlive).toList();
		Vec3 v = Vec3.ZERO;
		for (Mob x : song) v = v.add(x.position());
		return song.isEmpty() ? v : v.scale(1.0 / song.size());
	}

	private static UUID maYeu(int yeu) {
		UUID u = UUID.randomUUID();
		while (CcThuPhucTanHon.yeu(u.hashCode(), true, true, true) != yeu) u = UUID.randomUUID();
		return u;
	}

	private void tanHon() {
		mo("6A-27", "cc.thu_phuc_tan_hon");
		String m = muc, ma = "thu_phuc_tan_hon";
		lam(() -> {
			ServerPlayer p = nguoi(A);
			ket(A, quai(EntityTypes.HUSK, 0, 2, false, 40, maYeu(1)));
			kiem(m, "sai cach ket lieu: khong co tan hon", hs(p, ma, "hon") == 0, hs(p, ma, "hon"));

			Mob roi = quai(EntityTypes.HUSK, 0, 2, false, 40, maYeu(0));
			p.setOnGround(false);
			p.fallDistance = 1;
			ket(A, roi);
			p.fallDistance = 0;
			kiem(m, "chem luc dang roi", hs(p, ma, "hon") == 1, hs(p, ma, "hon"));

			Mob ban = quai(EntityTypes.HUSK, 0, 2, false, 40, maYeu(1));
			var ten = EntityTypes.ARROW.create(w, EntitySpawnReason.COMMAND);
			ten.setPos(Vec3.atBottomCenterOf(o(0, 3, 1)));
			ten.setNoGravity(true);
			ten.setDeltaMovement(0, 0, 1.5); // tên đứng yên thì MCEndgame tính ra số hỏng
			w.addFreshEntity(ten);
			ban.setHealth(0.1F);
			b.lenh("damage " + ban.getStringUUID() + " 50 minecraft:arrow by " + ten.getStringUUID() + " from " + A);
			ten.discard();
			kiem(m, "ha bang ten", !ban.isAlive() && hs(p, ma, "hon") == 2, hs(p, ma, "hon"));

			Mob chay = quai(EntityTypes.HUSK, 0, 2, false, 40, maYeu(2));
			chay.igniteForSeconds(10);
			ket(A, chay);
			kiem(m, "don cuoi luc dang boc chay", hs(p, ma, "hon") == 3, hs(p, ma, "hon"));

			trang(A, ma);
			bam(A, ma, "an");
			kiem(m, "doi 3 tan hon lay 2 Dong An", hs(p, ma, "hon") == 0 && nl(p, "dong_an") == 2, "hon " + hs(p, ma, "hon") + ", dong an " + nl(p, "dong_an"));
			bam(A, ma, "an");
			kiem(m, "het hon thi khong doi duoc", hs(p, ma, "hon") == 0 && nl(p, "dong_an") == 2, "dong an " + nl(p, "dong_an"));
			HoSo.ghiSo(p, "cc." + ma + ".hon", 5);
			bam(A, ma, "than");
			kiem(m, "doi 5 tan hon lay 1 Than Hon", hs(p, ma, "hon") == 0 && nl(p, "than_hon") == 1, "hon " + hs(p, ma, "hon") + ", than hon " + nl(p, "than_hon"));
		});
		dong("cc." + ma);
	}
}
