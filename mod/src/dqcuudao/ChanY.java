package dqcuudao;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import dqchung.SoVung;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Chín chân ý và chính đạo (công tắc "cuudao.chany"). Trạng thái tạm chỉ nằm trong RAM. */
public final class ChanY {
	private static final String KHOA_CHINH = "cuudao.chinh", KHOA_PHUT = "cuudao.chinhphut";
	private static final int CAP_CHON = 20, PHUT_DOI = 600, PHI_DOI = 1000;
	/** Số giây khom đứng yên để Địa Nhãn và Đất Lành chạy. */
	private static final int GIAY_KHOM = 3;
	private static final int BAN_KINH_QUET = 10, TOI_DA_QUANG = 24, GIAY_HAT = 8;
	static final long HOI_NHAN = 90 * 20, HOI_DAT = 5 * 60 * 20;
	private static final long HAN_DOAT_THE = 8 * 20;
	private static final int GIAY_CHAY = 10;
	static final long HAN_THO_CA = 30 * 20;
	private static final double XA_THO_CA = 16, XA_DAI_KHACH = 8;
	private static final int ME_MOI_LUOT = 20;

	static final Identifier MA_DOAT_THE = ma("y_doatthe"), MA_VAN_LY = ma("y_vanly"), MA_DONG_TAM = ma("y_dongtam");

	static final class Nguoi {
		@Nullable Vec3 truoc;
		int dung;
		/** Đã bắn trong lần khom này. */
		boolean ban;
		int chay, ngung;
		/** Đoạt Thế còn hiệu lực tới trước nhịp này; 0 = không. */
		long doatThe;
		List<BlockPos> quang = List.of();
		int conHat;
		@Nullable LivingEntity thu;
	}

	static final Map<UUID, Nguoi> NGUOI = new HashMap<>();
	/** Nhịp hết hồi của Địa Nhãn và Đất Lành. */
	static final Map<UUID, Long> CHO_NHAN = new HashMap<>(), CHO_DAT = new HashMap<>();
	/** Nhịp gần nhất mỗi người được cộng điểm Kiến Tạo. */
	static final Map<UUID, Long> XAY = new HashMap<>();
	private static final Map<UUID, Integer> ME = new HashMap<>();
	private static long nhipQuet = Long.MIN_VALUE;
	private static boolean dangDai;
	/** Gửi một điểm hạt quặng cho đúng một người; bài thử tráo. */
	static BiConsumer<ServerPlayer, BlockPos> hat = ChanY::guiHat;

	private ChanY() {}

	private static Identifier ma(String ten) {
		return Identifier.fromNamespaceAndPath("the-darkness", "cuudao/" + ten);
	}

	static void dangKy() {
		ServerPlayerEvents.LEAVE.register(p -> {
			go(p);
			XAY.remove(p.getUUID());
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((nan, nguon, goc, mat, chan) -> {
			if (NGUOI.isEmpty() || nguon.getEntity() == null) return;
			if (nan instanceof ServerPlayer p) vaoTran(p);
			if (nguon.getEntity() instanceof ServerPlayer p) vaoTran(p);
		});
		// đòn kết liễu không phát AFTER_DAMAGE
		ServerLivingEntityEvents.AFTER_DEATH.register((nan, nguon) -> {
			if (!NGUOI.isEmpty() && nguon.getEntity() instanceof ServerPlayer p) vaoTran(p);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			NGUOI.clear();
			CHO_NHAN.clear();
			CHO_DAT.clear();
			XAY.clear();
			ME.clear();
			nhipQuet = Long.MIN_VALUE;
		});
	}

	/** null khi tắt cuudao.chany hoặc chưa Kim Đan. */
	public static @Nullable Dao chinh(ServerPlayer p) {
		if (!CongTac.bat("cuudao.chany") || !TuVi.daMo(p) || CanhGioi.cua(p) < 3) return null;
		return Dao.cua(HoSo.docChu(p, KHOA_CHINH));
	}

	/** Chọn hoặc đổi chính đạo; null = xong, khác null = lý do. */
	public static @Nullable String chon(ServerPlayer p, Dao d) {
		if (!CongTac.bat("cuudao.chany") || !TuVi.daMo(p)) return DqCuuDao.CHUA_MO;
		if (CanhGioi.cua(p) < 3) return "Phải tới Kim Đan mới chọn được chính đạo.";
		if (TuVi.cap(p, d) < CAP_CHON) return "Đạo " + d.ten + " phải từ cấp " + CAP_CHON + ".";
		Dao cu = Dao.cua(HoSo.docChu(p, KHOA_CHINH));
		if (cu == d) return d.ten + " đang là chính đạo.";
		if (cu != null) {
			long con = HoSo.docSo(p, KHOA_PHUT) + PHUT_DOI - HoSo.phut(p);
			if (con > 0) return "Còn " + con + " phút chơi nữa mới đổi được chính đạo.";
			if (!KinhNghiem.tru(p, PHI_DOI)) return "Đổi chính đạo cần " + PHI_DOI + " XP.";
		}
		HoSo.ghiChu(p, KHOA_CHINH, d.ma);
		HoSo.ghiSo(p, KHOA_PHUT, HoSo.phut(p));
		go(p);
		return null;
	}

	/** Đoạt Thế: +2 % sát thương khi còn hạn. Đường đánh: thoát trước khi đọc HoSo. */
	static double gay(ServerPlayer p) {
		Nguoi n = NGUOI.get(p.getUUID());
		if (n == null || n.doatThe <= nhip(p) || chinh(p) != Dao.SATPHAT) return 0;
		return 0.02;
	}

	/** Thợ Cả: 1 hoặc 1.1. Lời hỏi cho Kiến Tạo cũng là dấu "người này vừa đặt khối". */
	static double nhanDiem(ServerPlayer p, Dao d) {
		if (d != Dao.KIENTAO || !CongTac.bat("cuudao.chany")) return 1;
		long nay = nhip(p);
		XAY.put(p.getUUID(), nay);
		boolean toi = chinh(p) == Dao.KIENTAO;
		for (ServerPlayer q : p.level().players()) {
			Long luc = XAY.get(q.getUUID());
			if (q == p || luc == null || nay - luc > HAN_THO_CA || q.isSpectator() || q.distanceToSqr(p) > XA_THO_CA * XA_THO_CA) continue;
			if (toi || chinh(q) == Dao.KIENTAO) return 1.1;
		}
		return 1;
	}

	/** Mỗi giây cho người đã khai mở. */
	static void giay(ServerPlayer p) {
		Dao d = chinh(p);
		if (d == null) {
			go(p);
			return;
		}
		Nguoi n = NGUOI.computeIfAbsent(p.getUUID(), k -> new Nguoi());
		Vec3 nay = p.position(), truoc = n.truoc;
		n.truoc = nay;
		if (n.doatThe > 0 && n.doatThe <= nhip(p)) {
			n.doatThe = 0;
			bo(p, Attributes.MOVEMENT_SPEED, MA_DOAT_THE);
		}
		switch (d) {
			case KHAISON, DIENVIEN -> khom(p, n, d, truoc);
			case VIENDU -> vanLy(p, n, truoc);
			case NGUTHU -> dongTam(p, n);
			default -> {}
		}
	}

	private static void khom(ServerPlayer p, Nguoi n, Dao d, @Nullable Vec3 truoc) {
		if (n.conHat > 0) {
			n.conHat--;
			for (BlockPos q : n.quang) hat.accept(p, q);
		}
		if (!p.isShiftKeyDown() || p.isSpectator()) {
			n.dung = 0;
			n.ban = false;
			return;
		}
		if (truoc == null || truoc.distanceToSqr(p.position()) >= 0.01) {
			n.dung = 0;
			return;
		}
		// mau khom dau chi lam moc: du GIAY_KHOM giay khi co them GIAY_KHOM mau nua
		if (++n.dung <= GIAY_KHOM || n.ban) return;
		if (d == Dao.KHAISON) diaNhan(p, n);
		else datLanh(p, n);
	}

	private static void diaNhan(ServerPlayer p, Nguoi n) {
		if (!p.getMainHandItem().is(ItemTags.PICKAXES)) return;
		long nay = nhip(p);
		if (CHO_NHAN.getOrDefault(p.getUUID(), Long.MIN_VALUE) > nay) {
			n.ban = true;
			return;
		}
		long nhipServer = p.level().getServer().getTickCount();
		if (nhipServer == nhipQuet) return; // mỗi nhịp một lần quét toàn server: thử lại ở giây sau
		nhipQuet = nhipServer;
		n.ban = true;
		CHO_NHAN.put(p.getUUID(), nay + HOI_NHAN);
		n.quang = quet(p.level(), p.blockPosition());
		n.conHat = GIAY_HAT - 1;
		for (BlockPos q : n.quang) hat.accept(p, q);
	}

	/** Tối đa 24 quặng gần nhất trong khối 21³, chỉ đọc chunk đã nạp. */
	static List<BlockPos> quet(ServerLevel w, BlockPos o) {
		Set<Block> them = new HashSet<>();
		for (String id : CauHinh.quangThem) BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).ifPresent(them::add);
		List<BlockPos> ds = new ArrayList<>();
		int r = BAN_KINH_QUET;
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-r, -r, -r), o.offset(r, r, r))) {
			if (w.isOutsideBuildHeight(q) || !w.isLoaded(q)) continue;
			var st = w.getBlockState(q);
			if (st.is(ConventionalBlockTags.ORES) || them.contains(st.getBlock())) ds.add(q.immutable());
		}
		ds.sort(Comparator.comparingDouble(q -> q.distSqr(o)));
		return List.copyOf(ds.subList(0, Math.min(TOI_DA_QUANG, ds.size())));
	}

	private static void guiHat(ServerPlayer p, BlockPos q) {
		p.level().sendParticles(p, ParticleTypes.END_ROD, true, true, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 6, 0.6, 0.6, 0.6, 0);
	}

	private static void datLanh(ServerPlayer p, Nguoi n) {
		ServerLevel w = p.level();
		BlockPos ruong = p.getOnPos();
		if (!(w.getBlockState(ruong).getBlock() instanceof FarmlandBlock)) return;
		n.ban = true;
		long nay = nhip(p);
		if (CHO_DAT.getOrDefault(p.getUUID(), Long.MIN_VALUE) > nay) return;
		List<int[]> cam = SoVung.cacVung.apply(w.dimension().identifier().toString());
		int lon = 0;
		for (BlockPos q : BlockPos.betweenClosed(ruong.offset(-2, 1, -2), ruong.offset(2, 1, 2))) {
			var st = w.getBlockState(q);
			if (!(st.getBlock() instanceof CropBlock cay) || cay.isMaxAge(st) || trongVung(cam, q)) continue;
			w.setBlock(q, cay.getStateForAge(cay.getAge(st) + 1), Block.UPDATE_CLIENTS);
			w.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0);
			lon++;
		}
		if (lon > 0) CHO_DAT.put(p.getUUID(), nay + HOI_DAT);
	}

	private static boolean trongVung(List<int[]> ds, BlockPos q) {
		for (int[] v : ds) if (q.getX() >= v[0] && q.getZ() >= v[1] && q.getX() <= v[2] && q.getZ() <= v[3]) return true;
		return false;
	}

	/** Chạy liền 10 giây thì nhanh hơn 15 %; dừng quá một giây thì mất. */
	private static void vanLy(ServerPlayer p, Nguoi n, @Nullable Vec3 truoc) {
		boolean chay = truoc != null && p.isSprinting() && !p.isPassenger() && !p.isFallFlying()
			&& p.position().subtract(truoc).horizontalDistanceSqr() >= 1;
		if (chay) {
			n.ngung = 0;
			if (++n.chay >= GIAY_CHAY) them(p, Attributes.MOVEMENT_SPEED, MA_VAN_LY, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		} else if (n.chay < GIAY_CHAY || ++n.ngung > 1) {
			n.chay = 0;
			n.ngung = 0;
			bo(p, Attributes.MOVEMENT_SPEED, MA_VAN_LY);
		}
	}

	/** Bị đánh hoặc đánh ai: đếm lại Vạn Lý. */
	private static void vaoTran(ServerPlayer p) {
		Nguoi n = NGUOI.get(p.getUUID());
		if (n == null) return;
		n.chay = 0;
		n.ngung = 0;
		bo(p, Attributes.MOVEMENT_SPEED, MA_VAN_LY);
	}

	/** Thú đang cầm cương thêm máu tối đa bằng 30 % của chủ. */
	private static void dongTam(ServerPlayer p, Nguoi n) {
		LivingEntity thu = p.getVehicle() instanceof LivingEntity v && !(v instanceof Player) && v.getFirstPassenger() == p ? v : null;
		if (n.thu != thu) xuongThu(n);
		n.thu = thu;
		if (thu != null) them(thu, Attributes.MAX_HEALTH, MA_DONG_TAM, 0.3 * p.getMaxHealth(), AttributeModifier.Operation.ADD_VALUE);
	}

	private static void xuongThu(Nguoi n) {
		LivingEntity thu = n.thu;
		if (thu == null) return;
		n.thu = null;
		bo(thu, Attributes.MAX_HEALTH, MA_DONG_TAM);
		if (thu.getHealth() > thu.getMaxHealth()) thu.setHealth(thu.getMaxHealth());
	}

	/** Đoạt Thế: hạ quái có hạng; hạ liên tiếp chỉ gia hạn, không cộng dồn. */
	static void haQuai(ServerPlayer p, boolean hang) {
		if (!hang || chinh(p) != Dao.SATPHAT) return;
		NGUOI.computeIfAbsent(p.getUUID(), k -> new Nguoi()).doatThe = nhip(p) + HAN_DOAT_THE;
		them(p, Attributes.MOVEMENT_SPEED, MA_DOAT_THE, 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	/** Đãi Khách: bạn ở gần được no và bão hoà bằng nửa món vừa ăn; không kèm hiệu ứng. */
	public static void anXong(ServerPlayer p, ItemStack mon) {
		FoodProperties an = mon.get(DataComponents.FOOD);
		if (dangDai || an == null || chinh(p) != Dao.HOATHUC) return;
		FoodProperties nua = new FoodProperties(an.nutrition() / 2, an.saturation() / 2, false);
		dangDai = true;
		try {
			for (ServerPlayer q : p.level().players()) {
				if (q == p || q.isSpectator() || Guc.dangGuc(q) || q.distanceToSqr(p) > XA_DAI_KHACH * XA_DAI_KHACH) continue;
				q.getFoodData().eat(nua);
			}
		} finally {
			dangDai = false;
		}
	}

	/** Lưới Trời: cứ 20 mẻ thì thêm một lượt kho báu tại phao. Bên gọi (NgheStat) chỉ gọi với mẻ còn tươi trước khi cộng điểm. */
	public static void me(ServerPlayer p, String loaiBen) {
		if (chinh(p) != Dao.NGUAN) return;
		UUID id = p.getUUID();
		int so = ME.merge(id, 1, Integer::sum);
		if (so < ME_MOI_LUOT) return;
		ME.remove(id);
		ServerLevel w = p.level();
		Vec3 cho = p.fishing != null ? p.fishing.position() : p.position();
		LootParams.Builder ts = new LootParams.Builder(w).withParameter(LootContextParams.ORIGIN, cho)
			.withParameter(LootContextParams.TOOL, p.getMainHandItem()).withLuck(p.getLuck());
		if (p.fishing != null) ts.withParameter(LootContextParams.THIS_ENTITY, p.fishing);
		var bang = w.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING_TREASURE);
		for (ItemStack mon : bang.getRandomItems(ts.create(LootContextParamSets.FISHING))) {
			ItemEntity roi = new ItemEntity(w, cho.x, cho.y, cho.z, mon);
			// bay về phía người câu như mẻ câu thường
			double dx = p.getX() - cho.x, dy = p.getY() - cho.y, dz = p.getZ() - cho.z;
			roi.setDeltaMovement(dx * 0.1, dy * 0.1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08, dz * 0.1);
			w.addFreshEntity(roi);
		}
	}

	/** Tiết Linh: trả từ 3 cấp ở đe thì hoàn 30 %, làm tròn xuống, tối đa 10. */
	public static void sauDe(ServerPlayer p, int capTra) {
		if (capTra < 3 || p.hasInfiniteMaterials() || chinh(p) != Dao.PHUKHI) return;
		p.giveExperienceLevels((int) Math.min(10, capTra * 3L / 10));
	}

	/** Gỡ mọi tác dụng tạm; thời gian hồi và số mẻ giữ nguyên. */
	static void go(ServerPlayer p) {
		bo(p, Attributes.MOVEMENT_SPEED, MA_DOAT_THE);
		bo(p, Attributes.MOVEMENT_SPEED, MA_VAN_LY);
		Nguoi n = NGUOI.remove(p.getUUID());
		if (n != null) xuongThu(n);
	}

	private static long nhip(ServerPlayer p) {
		return p.level().getGameTime();
	}

	private static void them(LivingEntity ai, Holder<Attribute> thuocTinh, Identifier id, double so, AttributeModifier.Operation phep) {
		AttributeInstance a = ai.getAttribute(thuocTinh);
		if (a == null) return;
		AttributeModifier cu = a.getModifier(id);
		if (cu == null || cu.amount() != so) a.addOrUpdateTransientModifier(new AttributeModifier(id, so, phep));
	}

	private static void bo(LivingEntity ai, Holder<Attribute> thuocTinh, Identifier id) {
		AttributeInstance a = ai.getAttribute(thuocTinh);
		if (a != null) a.removeModifier(id);
	}
}
