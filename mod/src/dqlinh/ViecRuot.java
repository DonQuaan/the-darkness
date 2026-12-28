package dqlinh;

import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.DungMay;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Việc ruột của từng loại. Chỉ loại đang mang mới nhận điểm; treo máy, sáng tạo, khán giả, đang gục: không. */
final class ViecRuot {
	private static final TagKey<Block> QUANG = TagKey.create(Registries.BLOCK, Identifier.parse("c:ores"));
	/** Mũ Tướng Quân khi cả server chỉ một người: cạnh thú đã thuần. */
	private static final double HE_THU = 2;
	private static final double TAM_BAN = 16;
	private static final int O_TOI_DA = 4096;
	/** Sống thêm 10 giây; hai lần cách nhau ít nhất 60 giây. */
	private static final int SONG_THEM = 200, CACH = 1200;

	/** Số cá đã câu ở nhịp trước. */
	private static final Map<UUID, Integer> CA = new HashMap<>();
	/** Diêm Vương: nhịp bắt đầu đếm, nhịp được điểm lần trước. */
	private static final Map<UUID, Integer> CHO = new HashMap<>(), LAN = new HashMap<>();
	/** Việc theo đòn đã tính trong nhịp này, để một cú không tính hai lần. */
	private static final Set<String> DA_TINH = new HashSet<>();
	private static int nhipDaTinh = -1;

	private ViecRuot() {}

	static void dangKy() {
		TuKiemLinhViec.khoiDong();
		PlayerBlockBreakEvents.AFTER.register((w, ai, o, khoi, be) -> {
			if (!(ai instanceof ServerPlayer p) || !CongTac.bat("linh")) return;
			try (var d = DemMs.do_("linh")) {
				phaKhoi(p, khoi);
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (Chieu.dangChieu || !(e instanceof ServerPlayer || nguon.getEntity() instanceof ServerPlayer) || !CongTac.bat("linh")) return;
			try (var d = DemMs.do_("linh")) {
				if (e instanceof ServerPlayer p) chiuDon(p, nguon, nhan, chan);
				else if (nguon.getEntity() instanceof ServerPlayer p) danh(p, e, nguon);
			}
		});
		// đòn kết liễu không qua AFTER_DAMAGE
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (e instanceof ServerPlayer p) CHO.remove(p.getUUID());
			else if (!Chieu.dangChieu && nguon.getEntity() instanceof ServerPlayer p && CongTac.bat("linh")) {
				try (var d = DemMs.do_("linh")) {
					danh(p, e, nguon);
				}
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(ViecRuot::cauCa);
	}

	/** Gọi mỗi giây cho từng người khi "linh" bật. */
	static void moiGiay(ServerPlayer p) {
		if (CongTac.bat("linh")) soGo(p);
		vungMoi(p);
		songSot(p);
	}

	/** Hệ số nhân điểm hạ quái của loại này (đúng việc ruột thì heViecRuot). */
	static double heHa(ServerPlayer p, LoaiLinh l, LivingEntity nan, DamageSource nguon) {
		if (Guc.dangGuc(p)) return 1;
		boolean dung = switch (l) {
			case PHARAOH -> nan.level().dimension() == Level.NETHER;
			case HU_KHONG -> nan.level().dimension() == Level.END;
			case HAI_VUONG -> nan.isInWater();
			case TUONG_QUAN -> p.level().getServer().getPlayerList().getPlayers().size() > 1 && coBan(p);
			default -> false;
		};
		if (dung) return CauHinh.heViecRuot;
		return l == LoaiLinh.TUONG_QUAN && p.level().getServer().getPlayerList().getPlayers().size() <= 1 && coThu(p) ? HE_THU : 1;
	}

	/** Người đứng trong hình nón 120 độ sau lưng quái. */
	static boolean laSauLung(ServerPlayer p, LivingEntity nan) {
		Vec3 toi = p.position().subtract(nan.position()).multiply(1, 0, 1);
		return toi.lengthSqr() > 1e-6 && toi.normalize().dot(Vec3.directionFromRotation(0, nan.yBodyRot)) < -0.5;
	}

	static void quenNguoi(UUID ai) {
		CA.remove(ai);
		CHO.remove(ai);
		LAN.remove(ai);
	}

	private static boolean coBan(ServerPlayer p) {
		return p.level().players().stream().anyMatch(q -> q != p && !q.isSpectator() && q.distanceTo(p) <= TAM_BAN);
	}

	private static boolean coThu(ServerPlayer p) {
		return !p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_BAN),
			e -> e instanceof OwnableEntity o && o.getOwner() == p && e.isAlive() && e.distanceTo(p) <= TAM_BAN).isEmpty();
	}

	/** Cộng điểm việc; quai là con quái liên quan, null nếu không có. */
	private static void cong(ServerPlayer p, LoaiLinh l, Entity quai) {
		if (Guc.dangGuc(p)) return;
		double diem = CauHinh.diemViec.getOrDefault(l.ma, 0.0);
		if (quai != null && quai.entityTags().contains("quantri.spawner") || DungMay.itQuai(p) || DungMay.canQuai(p)) diem *= CauHinh.heFarm;
		Hon.cong(p, l, diem, false);
	}

	private static void phaKhoi(ServerPlayer p, BlockState khoi) {
		if (khoi.is(BlockTags.LOGS)) {
			// gỗ tự đặt: mỗi lần đặt là một nợ, phá trả nợ trước rồi mới có điểm
			CompoundTag so = soGo(p);
			long no = so.getLongOr("goNo", 0);
			if (goDaDat(p) - so.getLongOr("goMoc", 0) > no) so.putLong("goNo", no + 1);
			else if (MonLinh.dangMang(p, null).contains(LoaiLinh.MOC_TINH)) cong(p, LoaiLinh.MOC_TINH, null);
		}
		ItemStack cuoc = p.getMainHandItem();
		if (khoi.is(QUANG) && cuoc.is(ItemTags.PICKAXES) && cuoc.getEnchantments().keySet().stream().noneMatch(h -> h.is(Enchantments.SILK_TOUCH))
			&& MonLinh.dangMang(p, null).contains(LoaiLinh.THO_MO)) cong(p, LoaiLinh.THO_MO, null);
	}

	/**
	 * Sổ nợ gỗ trong hồ sơ: goMoc = tổng gỗ đã đặt lúc chốt mốc, goNo = số nợ đã trả. Lưu cùng người chơi nên thoát vào lại không xoá nợ.
	 * Chốt mốc ở lần dùng đầu chứ không lúc JOIN: người giả Carpet nạp dữ liệu sau JOIN.
	 */
	private static CompoundTag soGo(ServerPlayer p) {
		CompoundTag so = HoSo.nhanh(p, "linh");
		if (!so.contains("goMoc")) so.putLong("goMoc", goDaDat(p));
		return so;
	}

	private static long goDaDat(ServerPlayer p) {
		long tong = 0;
		for (Holder<Item> go : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.LOGS)) tong += p.getStats().getValue(Stats.ITEM_USED.get(go.value()));
		return tong;
	}

	/** Đòn của người chơi vào quái (kể cả đòn kết liễu). */
	private static void danh(ServerPlayer p, LivingEntity nan, DamageSource nguon) {
		if (!DqLinh.laQuai(nan)) return;
		var mang = MonLinh.dangMang(p, nguon);
		if (mang.contains(LoaiLinh.LOI_DIEU) && laNen(p, nguon) && moi(p, LoaiLinh.LOI_DIEU, nan)) cong(p, LoaiLinh.LOI_DIEU, nan);
		if (mang.contains(LoaiLinh.NUOT_SANG) && laSauLung(p, nan) && moi(p, LoaiLinh.NUOT_SANG, nan)) cong(p, LoaiLinh.NUOT_SANG, nan);
	}

	/** Cú nện: theo loại sát thương, hoặc đòn chuỳ trực tiếp khi đang đủ đà (phòng mod khác đổi loại sát thương). */
	private static boolean laNen(ServerPlayer p, DamageSource nguon) {
		return nguon.is(DamageTypeTags.IS_MACE_SMASH)
			|| nguon.getDirectEntity() == p && MonLinh.vuKhi(p, nguon).is(Items.MACE) && MaceItem.canSmashAttack(p);
	}

	private static boolean moi(ServerPlayer p, LoaiLinh l, Entity nan) {
		int nay = p.level().getServer().getTickCount();
		if (nay != nhipDaTinh) {
			DA_TINH.clear();
			nhipDaTinh = nay;
		}
		return DA_TINH.add(p.getStringUUID() + l.ma + nan.getStringUUID());
	}

	/** Người chơi chịu đòn mà còn sống. */
	private static void chiuDon(ServerPlayer p, DamageSource nguon, float nhan, boolean chan) {
		var mang = MonLinh.dangMang(p, null);
		Entity ke = nguon.getEntity();
		if (DqLinh.laQuai(ke)) {
			if (chan && mang.contains(LoaiLinh.THACH_VE)) cong(p, LoaiLinh.THACH_VE, ke);
			boolean canChien = nguon.getDirectEntity() == ke && !nguon.is(DamageTypeTags.IS_PROJECTILE) && !nguon.is(DamageTypeTags.IS_EXPLOSION)
				&& !nguon.is(DamageTypes.THORNS) && !nguon.is(DamageTypes.SONIC_BOOM);
			if (canChien && nhan > 0 && mang.contains(LoaiLinh.HEO_VUONG)) cong(p, LoaiLinh.HEO_VUONG, ke);
		}
		int nay = p.level().getServer().getTickCount();
		Integer lan = LAN.get(p.getUUID());
		if (nhan > 0 && p.getHealth() <= 0.3f * p.getMaxHealth() && mang.contains(LoaiLinh.DIEM_VUONG) && (lan == null || nay - lan >= CACH)) {
			CHO.putIfAbsent(p.getUUID(), nay);
		}
	}

	private static void songSot(ServerPlayer p) {
		Integer tu = CHO.get(p.getUUID());
		if (tu == null) return;
		if (!p.isAlive() || Guc.dangGuc(p)) {
			CHO.remove(p.getUUID());
			return;
		}
		int nay = p.level().getServer().getTickCount();
		if (nay - tu < SONG_THEM) return;
		CHO.remove(p.getUUID());
		if (!MonLinh.dangMang(p, null).contains(LoaiLinh.DIEM_VUONG)) return;
		LAN.put(p.getUUID(), nay);
		cong(p, LoaiLinh.DIEM_VUONG, null);
	}

	/** Đặt chân vào ô 256x256 chưa tới. Ô chỉ ghi khi người này đủ điều kiện nhận điểm. */
	private static void vungMoi(ServerPlayer p) {
		if (!p.onGround() || p.getAbilities().flying || p.isPassenger() || p.isFallFlying()) return;
		if (p.isCreative() || p.isSpectator() || TreoMay.dangTreo(p) || Guc.dangGuc(p)) return;
		if (!MonLinh.dangMang(p, null).contains(LoaiLinh.BANG_VUONG)) return;
		long o = (long) (p.level().dimension().identifier().toString().hashCode() & 0xFFFF) << 48
			| (long) (p.getBlockX() >> 8 & 0xFFFFFF) << 24 | p.getBlockZ() >> 8 & 0xFFFFFF;
		CompoundTag nhanh = HoSo.nhanh(p, "linh");
		long[] cu = nhanh.getLongArray("vung").orElseGet(() -> new long[0]);
		for (long x : cu) if (x == o) return;
		long[] ds = Arrays.copyOfRange(cu, Math.max(0, cu.length + 1 - O_TOI_DA), cu.length + 1);
		ds[ds.length - 1] = o;
		nhanh.putLongArray("vung", ds);
		cong(p, LoaiLinh.BANG_VUONG, null);
	}

	/** Không có sự kiện câu cá, nên so thống kê FISH_CAUGHT từng nhịp để còn đúng món đang cầm lúc kéo cần. */
	private static void cauCa(MinecraftServer s) {
		if (!CongTac.bat("linh")) {
			CA.clear();
			CHO.clear();
			return;
		}
		try (var d = DemMs.do_("linh")) {
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				int n = p.getStats().getValue(Stats.CUSTOM.get(Stats.FISH_CAUGHT));
				Integer cu = CA.put(p.getUUID(), n);
				if (cu == null || n <= cu) continue;
				if (MonLinh.loai(p.getMainHandItem()) == LoaiLinh.HAI_VUONG || MonLinh.loai(p.getOffhandItem()) == LoaiLinh.HAI_VUONG) cong(p, LoaiLinh.HAI_VUONG, null);
			}
		}
	}
}
