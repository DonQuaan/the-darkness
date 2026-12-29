package dqkhu;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SuatTai;
import dqquai.XepHang;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Trận Chiến và Thủ Khu. Chỉ một trận trên cả server. */
final class TranKhu {
	/** Thẻ của mọi quái trong trận. */
	static final String THE = "dqkhu.quai";
	private static final int THA_MOI_GIAY = 3;
	private static final int LINH_VANH_2 = 4;
	private static final int VONG_DEN = 32;
	/** Chênh cao tối đa so với Rễ để còn tính là có mặt. */
	private static final int VONG_CAO = 16;
	private static final double CO_THU_KHU = 1.6;
	private static final double NHIP_CHAN_MO = 38;
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");

	record Khoa(BanCo.O o, int i) {}

	static final class Nguoi {
		double coMat;
		int trung, biTrung;
	}

	static final class Tran {
		BanCo.O o;
		BanCo.OSo os;
		/** Chỉ số Rễ; với Thủ Khu là Rễ cuối. */
		int i;
		boolean thu;
		BlockPos tam;
		/** Bán kính vòng giữ của trận này. */
		int vong;
		SuatTai.The suat;
		/** Giây có người trong vòng; giây đã trôi của hạn Thủ Khu; giây vòng trống liền nhau. */
		double tuoi, han, trong;
		final Map<UUID, Nguoi> nguoi = new LinkedHashMap<>();
		final Map<UUID, Mob> quai = new LinkedHashMap<>();
		@Nullable Mob boss;
	}

	static @Nullable Tran dang;
	/** Rễ vừa tan -> số giây còn phải chờ. */
	static final Map<Khoa, Double> CHO = new HashMap<>();
	private static final List<Entity> MO_COI = new ArrayList<>();
	private static @Nullable MinecraftServer may;

	/** Hệ số đồng hồ, chỉ bài thử đổi. */
	static double tua = 1;
	/** Các nguồn bên ngoài; bài thử thay được. Hệ vắng thì coi như không có gì. */
	static BooleanSupplier raidBan = TranKhu::raidDangBan;
	static BooleanSupplier trangMau = TranKhu::dangTrangMau;
	static BooleanSupplier vanKhep = () -> FabricLoader.getInstance().getObjectShare().get("dqtoiuu:dangKhep") instanceof BooleanSupplier b && b.getAsBoolean();
	static BiPredicate<ServerLevel, BlockPos> bossGan = (w, p) -> dqboss.RaidApi.coTranGan(w, Vec3.atCenterOf(p));
	static DoubleSupplier nhipMs = () -> may == null ? 0 : SuatTai.nhipNs(may) / 1e6;
	static Predicate<SuatTai.The> duocChay = SuatTai.The::duocChay;

	private TranKhu() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> may = s);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			may = null;
			dang = null;
			CHO.clear();
			MO_COI.clear();
		});
		// quái còn sót (sập giữa trận, chunk dỡ rồi nạp lại) thì xoá ở nhịp sau
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE) && (dang == null || !dang.quai.containsKey(e.getUUID()))) MO_COI.add(e);
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (MO_COI.isEmpty()) return;
			MO_COI.forEach(Entity::discard);
			MO_COI.clear();
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> hoaLoai(cu, moi));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> don(e, nguon.getEntity()));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			don(e, nguon.getEntity()); // đòn kết liễu không qua AFTER_DAMAGE
			Tran t = dang;
			if (t != null && e == t.boss && may != null) {
				try (var d = DemMs.do_("khu")) {
					thang(may, t);
				}
			}
		});
		TuKiemTranKhu.khoiDong();
	}

	private static boolean raidDangBan() {
		return may != null && may.isDedicatedServer() && (dqraid.RaidApi.dangBao() || dqraid.RaidApi.dangDanh());
	}

	private static boolean dangTrangMau() {
		try {
			return Class.forName("anchikai.ssbm.ServerSideBloodMoon").getField("bloodMoonActive").getBoolean(null);
		} catch (ClassNotFoundException e) {
			return false; // không có mod trăng máu
		} catch (ReflectiveOperationException e) {
			LOG.error("[Khu] khong doc duoc trang mau: {}", e.toString());
			return false;
		}
	}

	// ---------- Mở ----------
	static boolean moChien(ServerPlayer p, BanCo.O o, int i) {
		if (!moChung(p, o)) return false;
		BanCo.OSo os = BanCo.oSo(o);
		if (i < 0 || i >= os.re.size() || os.re.get(i).xong) return tuChoi(p, "Rễ này đã xong.");
		if (CHO.containsKey(new Khoa(o, i))) return tuChoi(p, "Rễ vừa tan, chờ thêm " + (int) Math.ceil(CHO.get(new Khoa(o, i))) + " giây.");
		ServerLevel w = p.level();
		if (!Re.soatCho(w, o, i)) return tuChoi(p, "Chỗ Rễ chưa dùng được.");
		return mo(p, o, os, i, false, Re.datCho(w, o, i));
	}

	static boolean moThuKhu(ServerPlayer p, BanCo.O o) {
		if (!moChung(p, o)) return false;
		BanCo.OSo os = BanCo.oSo(o);
		if (os.thu) return tuChoi(p, "Ô này đã qua Thủ Khu.");
		if (os.cuoi < 0 || os.cuoi >= os.re.size() || !os.re.stream().allMatch(r -> r.xong)) return tuChoi(p, "Còn Rễ chưa dọn.");
		ServerLevel w = p.level();
		BlockPos cho = Re.datCho(w, o, os.cuoi);
		if (cho == null) return tuChoi(p, "Chỗ Rễ cuối chưa nạp.");
		if (!Re.kiemCho(w, cho)) return tuChoi(p, "Chỗ Rễ cuối sát nhà hoặc công trình.");
		return mo(p, o, os, os.cuoi, true, cho);
	}

	private static boolean moChung(ServerPlayer p, BanCo.O o) {
		if (!CongTac.bat("khu") || !BanCo.sanSang() || p.level().dimension() != Level.OVERWORLD) return false;
		if (!hopLe(p)) return tuChoi(p, "Lúc này bạn chưa đánh được.");
		if (dang != null) return tuChoi(p, "Đang có một trận khác, đợi xong đã.");
		if (raidBan.getAsBoolean()) return tuChoi(p, "Đang có raid.");
		if (trangMau.getAsBoolean()) return tuChoi(p, "Đang trăng máu.");
		if (vanKhep.getAsBoolean() || nhipMs.getAsDouble() > NHIP_CHAN_MO) return tuChoi(p, "Server đang nặng, thử lại sau.");
		if (!BanCo.moDuoc(o)) return tuChoi(p, "Ô này chưa mở được.");
		return true;
	}

	private static boolean mo(ServerPlayer p, BanCo.O o, BanCo.OSo os, int i, boolean thu, BlockPos tam) {
		ServerLevel w = p.level();
		// Đèn cấp 5 của người mở nới vòng giữ
		int vong = Den.cap(p) >= 5 ? Math.max(CauHinh.vong, VONG_DEN) : CauHinh.vong;
		if (!trongVong(p, tam, vong)) return tuChoi(p, "Đứng gần Rễ hơn.");
		if (bossGan.test(w, tam)) return tuChoi(p, "Đang có trận boss gần đây.");
		Tran t = new Tran();
		t.o = o;
		t.os = os;
		t.i = i;
		t.thu = thu;
		t.tam = tam;
		t.vong = vong;
		t.suat = SuatTai.xin(SuatTai.Loai.RE, "re " + o.i() + "," + o.j() + "/" + i, () -> dang == t);
		if (t.suat == null) return tuChoi(p, "Server đang bận, thử lại sau.");
		dang = t;
		if (thu && !thaThuKhu(w, t)) {
			ketThuc();
			return tuChoi(p, "Không gọi được Thủ Khu ở đây.");
		}
		return true;
	}

	private static boolean tuChoi(ServerPlayer p, String vi) {
		p.sendSystemMessage(Component.literal(vi));
		return false;
	}

	private static boolean hopLe(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && !Guc.dangGuc(p);
	}

	/** Rễ này đang có trận Chiến. */
	static boolean dangDanh(BanCo.O o, int i) {
		return dang != null && !dang.thu && dang.i == i && dang.o.equals(o);
	}

	/** Người này đang đứng trong vòng của trận đang chạy. */
	static boolean dangTrong(ServerPlayer p) {
		return dang != null && p.level().dimension() == Level.OVERWORLD && trongVong(p, dang.tam, dang.vong);
	}

	private static boolean trongVong(ServerPlayer p, BlockPos tam, int vong) {
		double dx = p.getX() - tam.getX() - 0.5, dz = p.getZ() - tam.getZ() - 0.5;
		return dx * dx + dz * dz <= (double) vong * vong && Math.abs(p.getY() - tam.getY()) <= VONG_CAO;
	}

	private static List<ServerPlayer> coMat(ServerLevel w, BlockPos tam, int vong) {
		return w.players().stream().filter(p -> hopLe(p) && trongVong(p, tam, vong)).toList();
	}

	// ---------- Nhịp mỗi giây ----------
	static void tick(MinecraftServer s) {
		CHO.replaceAll((k, v) -> v - tua);
		CHO.values().removeIf(v -> v <= 0);
		Tran t = dang;
		if (t == null) return;
		if (BanCo.oSo(t.o) != t.os || !t.os.sang.isEmpty() || (!t.thu && t.os.re.get(t.i).xong) || (t.boss != null && t.boss.isRemoved())) {
			ketThuc();
			return;
		}
		ServerLevel w = s.overworld();
		List<ServerPlayer> co = coMat(w, t.tam, t.vong);
		double xa = t.vong + 16.0;
		t.quai.values().removeIf(m -> {
			if (m != t.boss && m.isAlive() && m.distanceToSqr(Vec3.atCenterOf(t.tam)) > xa * xa) m.discard();
			return !m.isAlive() || m.isRemoved();
		});
		if (co.isEmpty()) {
			t.trong += tua;
			if (t.trong >= CauHinh.trongGiay) {
				if (!t.thu) CHO.put(new Khoa(t.o, t.i), (double) CauHinh.choLaiGiay);
				ketThuc();
				return;
			}
		} else {
			t.trong = 0;
		}
		boolean chay = duocChay.test(t.suat);
		if (chay) {
			if (t.thu) t.han += tua;
			if (!co.isEmpty()) {
				t.tuoi += tua;
				for (ServerPlayer p : co) t.nguoi.computeIfAbsent(p.getUUID(), u -> new Nguoi()).coMat += tua;
			}
		}
		int giay = CauHinh.chienGiay[vanh(t.os)];
		if (!t.thu && t.tuoi >= giay) {
			thang(s, t);
			return;
		}
		if (t.thu && t.han >= CauHinh.thuKhuGiay) {
			ketThuc();
			return;
		}
		if (chay && !t.thu && !co.isEmpty()) {
			int con = tran(co.size(), nhipMs.getAsDouble()) - t.quai.size();
			for (int n = Math.min(con, THA_MOI_GIAY); n > 0; n--) thaLinh(w, t);
		}
		for (Mob m : t.quai.values()) if (m.getTarget() == null && !co.isEmpty()) m.setTarget(co.get(w.getRandom().nextInt(co.size())));
		String chu = t.thu
			? "Thủ Khu: còn " + (int) Math.max(0, CauHinh.thuKhuGiay - t.han) + " giây · quái " + t.quai.size()
			: "Giữ vòng " + (int) t.tuoi + "/" + giay + " giây · quái " + t.quai.size();
		for (ServerPlayer p : co) p.sendOverlayMessage(Component.literal(chu));
	}

	/** Trần quái sống; server nặng thì giảm theo mẫu 38/42 ms của raid. */
	static int tran(int nguoi, double ms) {
		int tran = Math.min(CauHinh.tranQuai, 4 + 2 * nguoi);
		int giam = ms > 42 ? tran * 3 / 5 : ms > 38 ? tran * 4 / 5 : tran;
		return Math.max(Math.min(2, tran), giam);
	}

	private static int vanh(BanCo.OSo os) {
		return Math.clamp(os.sau, 1, 2) - 1;
	}

	// ---------- Đủ công và kết thúc ----------
	private static void don(LivingEntity nan, @Nullable Entity ke) {
		Tran t = dang;
		if (t == null) return;
		if (nan instanceof ServerPlayer p) {
			if (ke != null && t.quai.containsKey(ke.getUUID())) t.nguoi.computeIfAbsent(p.getUUID(), u -> new Nguoi()).biTrung++;
		} else if (ke instanceof ServerPlayer p && t.quai.containsKey(nan.getUUID())) {
			t.nguoi.computeIfAbsent(p.getUUID(), u -> new Nguoi()).trung++;
		}
	}

	static boolean duCong(Nguoi n, double tuoi) {
		return n.coMat * 2 >= tuoi && (n.trung >= 1 || n.biTrung >= 5);
	}

	private static void thang(MinecraftServer s, Tran t) {
		ketThuc();
		if (BanCo.oSo(t.o) != t.os) return;
		long tt = (t.thu ? CauHinh.ttThuKhu : CauHinh.ttRe)[vanh(t.os)];
		if (t.thu) {
			if (t.os.thu) return;
			t.os.thu = true;
		} else {
			BanCo.xongRe(t.o, t.i, "chien");
		}
		t.nguoi.forEach((u, n) -> {
			if (!duCong(n, t.tuoi)) return;
			if (!t.thu) Tinh.daThuong(t.o, t.i, u);
			ServerPlayer p = s.getPlayerList().getPlayer(u);
			if (p != null && p.isAlive()) {
				HoSo.congTanTinh(p, tt, "khu");
				p.sendSystemMessage(Component.literal((t.thu ? "Hạ được Thủ Khu" : "Giữ được Rễ") + ": nhận Tàn Tinh."));
			} else {
				BanCo.no(u, tt);
			}
		});
	}

	/** Lối ra chung: xoá quái còn sống, trả suất. Rễ giữ nguyên. */
	private static void ketThuc() {
		Tran t = dang;
		if (t == null) return;
		dang = null;
		for (Mob m : t.quai.values()) if (m.isAlive()) m.discard();
		t.quai.clear();
		SuatTai.tra(t.suat);
	}

	static void huyHet() {
		ketThuc();
	}

	// ---------- Thả quái ----------
	private static @Nullable BlockPos choTha(ServerLevel w, Tran t) {
		RandomSource r = w.getRandom();
		for (int n = 0; n < 8; n++) {
			double goc = r.nextDouble() * Math.PI * 2, xa = 6 + r.nextDouble() * Math.max(0, CauHinh.vong - 8);
			int x = t.tam.getX() + (int) Math.round(Math.cos(goc) * xa), z = t.tam.getZ() + (int) Math.round(Math.sin(goc) * xa);
			if (w.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
			BlockPos p = new BlockPos(x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			if (w.isPositionEntityTicking(p)) return p;
		}
		return null;
	}

	private static EntityType<? extends Mob> loai(ServerLevel w, BlockPos p) {
		var q = w.getBiome(p);
		if (q.is(BiomeTags.IS_OCEAN) || q.is(BiomeTags.IS_RIVER)) return EntityTypes.DROWNED;
		int n = w.getRandom().nextInt(4);
		if (n == 0) return EntityTypes.SPIDER;
		if (n == 1) return EntityTypes.SKELETON;
		return q.is(Biomes.DESERT) || q.is(BiomeTags.IS_BADLANDS) ? EntityTypes.HUSK : EntityTypes.ZOMBIE;
	}

	private static void thaLinh(ServerLevel w, Tran t) {
		BlockPos p = choTha(w, t);
		if (p == null) return;
		Mob m = loai(w, p).create(w, EntitySpawnReason.EVENT);
		if (m == null) return;
		m.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, w.getRandom().nextFloat() * 360, 0);
		// không finalizeSpawn (nó đẻ thêm thú cưỡi không thẻ) nên tự đưa cung
		if (m.getType() == EntityTypes.SKELETON) {
			m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
			m.setDropChance(EquipmentSlot.MAINHAND, 0);
		}
		if (CongTac.bat("khu.quai") && w.getServer().isDedicatedServer()) xepHang(m, CauHinh.buNgay[vanh(t.os)]);
		them(w, t, m);
	}

	/** Hạng quái với số ngày bù của độ sâu, chỉ cho con này. */
	private static void xepHang(Mob m, int bu) {
		ToIntFunction<Entity> cu = XepHang.bu;
		XepHang.bu = e -> bu;
		try {
			XepHang.sinhTuNhien(m);
		} finally {
			XepHang.bu = cu;
		}
	}

	private static boolean them(ServerLevel w, Tran t, Mob m) {
		m.addTag(THE);
		m.setPersistenceRequired();
		m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		t.quai.put(m.getUUID(), m); // ghi TRƯỚC khi thêm, để ENTITY_LOAD không coi là quái sót
		if (w.addFreshEntity(m)) return true;
		t.quai.remove(m.getUUID());
		return false;
	}

	private static boolean thaThuKhu(ServerLevel w, Tran t) {
		EntityType<? extends Mob> loai = loai(w, t.tam);
		if (loai == EntityTypes.SKELETON) loai = EntityTypes.ZOMBIE; // hệ số sát thương chỉ ăn vào đòn cận chiến
		Entity e;
		try {
			// bảng đồ rỗng: Thủ Khu không rơi gì
			e = EntityType.loadEntityRecursive(loai, TagParser.parseCompoundFully("{DeathLootTable:\"minecraft:empty\"}"), w, EntitySpawnReason.EVENT, x -> x);
		} catch (CommandSyntaxException x) {
			throw new IllegalStateException(x);
		}
		if (!(e instanceof Mob m)) return false;
		m.addTag(dqboss.DqBoss.KHONG_ROI);
		m.snapTo(t.tam.getX() + 0.5, t.tam.getY(), t.tam.getZ() + 0.5, 0, 0);
		int nguoi = Math.max(1, coMat(w, t.tam, t.vong).size());
		m.getAttribute(Attributes.SCALE).addOrReplacePermanentModifier(new AttributeModifier(ma("co"), CO_THU_KHU - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		m.getAttribute(Attributes.ATTACK_DAMAGE).addOrReplacePermanentModifier(new AttributeModifier(ma("don"), 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		double mau = CauHinh.thuKhuMau[vanh(t.os)] * (1 + 0.5 * (nguoi - 1));
		double tranMau = ((RangedAttribute) Attributes.MAX_HEALTH.value()).getMaxValue();
		if (mau > tranMau) LOG.warn("[Khu] mau Thu Khu {} vuot tran {}, kep o tran", mau, tranMau);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(kepMau(mau, tranMau));
		m.setHealth(m.getMaxHealth());
		t.boss = m;
		if (!them(w, t, m)) return false;
		if (vanh(t.os) == 1) for (int n = 0; n < LINH_VANH_2; n++) thaLinh(w, t);
		return true;
	}

	/** Máu Thủ Khu không vượt trần thuộc tính của game (mod khác có thể đổi trần). */
	static double kepMau(double mau, double tran) {
		return Math.min(mau, tran);
	}

	/** Quái của trận hoá loài (xác sống chìm nước): trận nhận con mới. Gọi trước khi con mới vào thế giới. */
	private static void hoaLoai(Mob cu, Mob moi) {
		Tran t = dang;
		if (t == null || t.quai.remove(cu.getUUID()) == null) return;
		moi.addTag(THE);
		moi.setPersistenceRequired();
		moi.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		if (cu == t.boss) {
			khongRoiDo(moi);
			for (var a : List.of(Attributes.SCALE, Attributes.ATTACK_DAMAGE, Attributes.MAX_HEALTH)) moi.getAttribute(a).replaceFrom(cu.getAttribute(a));
			moi.setHealth(cu.getHealth());
			t.boss = moi;
		}
		t.quai.put(moi.getUUID(), moi);
	}

	/** Bảng đồ không chép sang con mới, và chỉ đặt được qua dữ liệu lưu. */
	private static void khongRoiDo(Mob m) {
		m.addTag(dqboss.DqBoss.KHONG_ROI);
		var ra = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, m.registryAccess());
		m.saveWithoutId(ra);
		CompoundTag tag = ra.buildResult();
		tag.putString("DeathLootTable", "minecraft:empty");
		m.load(TagValueInput.create(ProblemReporter.DISCARDING, m.registryAccess(), tag));
	}

	private static Identifier ma(String s) {
		return Identifier.fromNamespaceAndPath("the-darkness", "khu/" + s);
	}
}
