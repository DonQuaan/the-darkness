package dqquai;

import dqchung.CongTac;
import dqchung.SoDo;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import org.jspecify.annotations.Nullable;

/**
 * Quay hạng cho quái sinh tự nhiên. Máu, tốc độ, cỡ là modifier lưu theo quái; sát thương nhân ở bước cuối (sauTru) và chỉ khi nạn nhân là người chơi.
 * Farm: sát thương không do người chơi gây ra (rơi, dung nham, ngạt, golem...) được nhân theo đúng tỷ lệ máu nên số đòn để chết y như quái thường;
 * cú rơi nặng thì trả hẳn về quái thường trước khi tính, để con sống sót còn đúng số máu như Minecraft gốc.
 */
public final class XepHang {
	private static final Identifier MAU = ma("mau");
	private static final Identifier TOC_DO = ma("tocdo");
	private static final Identifier CO = ma("co");
	/** Rơi dư tối đa chừng này máu vẫn được chừa lại 1 máu (xem conMotMau). */
	private static final float ROI_DU = 6;
	/** Cú rơi lấy từ chừng này máu gốc trở lên coi như farm rơi. */
	private static final double ROI_NANG = 0.4;
	private static final double MAU_BOSS = 100;
	/** Creeper không được nhận hiệu ứng (nổ ra mây hiệu ứng vĩnh viễn) nên phát hạt riêng. */
	private static final Set<Mob> creeper = Collections.newSetFromMap(new IdentityHashMap<>());

	/** Người chơi -> thời điểm nhận món hiếm gần nhất (giờ game). */
	static final Map<UUID, Long> lanHiem = new HashMap<>();

	/** Một chỗ đã ra món hiếm (chỗ con quái chết) và lúc đó theo getGameTime, vì đồng hồ ngày có thể đứng. */
	record ChoHiem(ResourceKey<Level> chieu, double x, double y, double z, long luc) {}

	/** Tối đa CHO_TOI_DA chỗ mỗi người, cũ nhất ở đầu. */
	static final Map<UUID, ArrayDeque<ChoHiem>> choHiem = new HashMap<>();
	static final int CHO_TOI_DA = 8;
	static final int CHO_NHO = 24_000;
	private static final double CHO_GAN = 64;
	/** Thẻ trên người chơi: đã được báo một lần (lưu cùng dữ liệu người chơi). */
	static final String DA_BAO = "dqquai.hethiem";

	/** Số ngày cộng thêm khi quay hạng cho một con quái (hệ ô tối); mặc định 0. */
	public static ToIntFunction<Entity> bu = e -> 0;

	/** Hệ số tỉ lệ kim cương và sách của từng người (Nếp Kho Chiến Lợi); mặc định 1. */
	public static ToDoubleFunction<ServerPlayer> heHiem = p -> 1;

	/** 2.0: thay da con quái vừa sinh trước khi quay hạng; mặc định không làm gì. */
	public static java.util.function.Consumer<Mob> truocHang = m -> {};

	private XepHang() {}

	private static Identifier ma(String s) {
		return Identifier.fromNamespaceAndPath("dqquai", s);
	}

	static Hang quay(int ngay, RandomSource r) {
		double[] v = CauHinh.tyLe(ngay);
		double x = r.nextDouble() * 100;
		for (Hang h : Hang.values()) {
			x -= v[h.ordinal()];
			if (x < 0) return h;
		}
		return Hang.THUONG;
	}

	/** Gọi từ NaturalSpawnerMixin, ngay trước khi quái được thêm vào thế giới. */
	public static void sinhTuNhien(Entity e) {
		e.getSelfAndPassengers().forEach(x -> {
			if (x instanceof Mob m) truocHang.accept(m);
			if (x instanceof Mob m && duoc(m)) apDung(m, chinh(m, quay(Ngay.nay() + bu.applyAsInt(m), m.getRandom())));
		});
	}

	/**
	 * Hạng yếu chỉ còn cho quái ngoài trời không nằm trong chiManh: con yếu chết vì rơi/đòn lẻ hoặc sống sai số máu làm hỏng farm,
	 * nên loài hay làm farm và mọi quái trong phòng tối, hang đều chỉ có thể mạnh hơn.
	 */
	static Hang chinh(Mob m, Hang h) {
		if (h != Hang.YEU) return h;
		return !CauHinh.chiManh.contains(m.getType()) && m.level().canSeeSky(BlockPos.containing(m.getX(), m.getEyeY(), m.getZ())) ? h : Hang.THUONG;
	}

	static boolean duoc(Mob m) {
		if (!(m instanceof Enemy) || m.getType().getCategory() != MobCategory.MONSTER || CauHinh.boQua.contains(m.getType())) return false;
		for (String t : m.entityTags()) if (t.startsWith("dqboss") || t.startsWith("dqquai") || t.equals("quantri.spawner")) return false;
		// boss của mod khác, hoặc xác sống đầu đàn mà Minecraft đã cho thêm máu
		return m.getMaxHealth() < MAU_BOSS && m.getMaxHealth() <= m.getAttributeBaseValue(Attributes.MAX_HEALTH) * 1.3;
	}

	static void apDung(Mob m, Hang h) {
		if (h == Hang.THUONG) return;
		m.addTag(h.the);
		dat(m, Attributes.MAX_HEALTH, MAU, h.mau - 1, Operation.ADD_MULTIPLIED_TOTAL);
		dat(m, Attributes.MOVEMENT_SPEED, TOC_DO, h.tocDo - 1, Operation.ADD_MULTIPLIED_BASE);
		if (h.co < 1 || m.level().canSeeSky(BlockPos.containing(m.getX(), m.getEyeY(), m.getZ()))) dat(m, Attributes.SCALE, CO, h.co - 1, Operation.ADD_MULTIPLIED_BASE);
		m.setHealth(m.getMaxHealth());
		if (h.ordinal() < Hang.TINHNHUE.ordinal() || m instanceof Creeper) return;
		// hai hiệu ứng "điềm" không có tác dụng gì lên quái, chỉ để nhìn ra: hạt xanh cho tinh nhuệ, hạt đỏ cho hung thần
		hieuUng(m, h == Hang.HUNGTHAN ? MobEffects.RAID_OMEN : MobEffects.TRIAL_OMEN, true);
		if (h == Hang.HUNGTHAN && m instanceof Spider) hieuUng(m, MobEffects.SPEED, false);
	}

	private static void dat(Mob m, Holder<Attribute> a, Identifier ma, double v, Operation o) {
		var x = m.getAttribute(a);
		if (x != null && v != 0) x.addOrReplacePermanentModifier(new AttributeModifier(ma, v, o));
	}

	private static void hieuUng(Mob m, Holder<MobEffect> e, boolean hien) {
		m.addEffect(new MobEffectInstance(e, MobEffectInstance.INFINITE_DURATION, 0, true, hien));
	}

	static @Nullable Hang cua(Entity e) {
		if (e.entityTags().isEmpty()) return null;
		for (String t : e.entityTags()) {
			if (!t.startsWith(Hang.DAU)) continue;
			for (Hang h : Hang.values()) if (h.the.equals(t)) return h;
		}
		return null;
	}

	/** Bỏ hạng, giữ nguyên phần trăm máu. */
	static void veThuong(Mob m) {
		for (Hang h : Hang.values()) m.removeTag(h.theRoi); // con chuyển đổi (slime tách) không được thừa hưởng phần thưởng
		Hang h = cua(m);
		if (h == null) return;
		m.removeTag(h.the);
		var mau = m.getAttribute(Attributes.MAX_HEALTH);
		if (mau != null && mau.hasModifier(MAU)) {
			double con = m.getHealth() / (1 + mau.getModifier(MAU).amount());
			mau.removeModifier(MAU);
			m.setHealth((float) con);
		}
		bo(m, Attributes.MOVEMENT_SPEED, TOC_DO);
		bo(m, Attributes.SCALE, CO);
		if (h.ordinal() >= Hang.TINHNHUE.ordinal() && !(m instanceof Creeper)) {
			m.removeEffect(MobEffects.RAID_OMEN);
			m.removeEffect(MobEffects.TRIAL_OMEN);
			if (h == Hang.HUNGTHAN && m instanceof Spider) m.removeEffect(MobEffects.SPEED);
		}
		creeper.remove(m);
	}

	private static void bo(Mob m, Holder<Attribute> a, Identifier ma) {
		var x = m.getAttribute(a);
		if (x != null) x.removeModifier(ma);
	}

	// ---------- Sát thương ----------
	private static @Nullable Entity ke(DamageSource s) {
		return s.getEntity() != null ? s.getEntity() : s.getDirectEntity();
	}

	static void truocDon(LivingEntity e, DamageSource s, float st) {
		if (!s.is(DamageTypeTags.IS_FALL) || !(e instanceof Mob m)) return;
		Hang h = cua(m);
		if (h == null || st < m.getMaxHealth() / h.mau * ROI_NANG) return;
		veThuong(m);
		m.addTag(h.theRoi); // vẫn giữ phần thưởng cho người đứng chém trong farm
	}

	/** Hạng để trả thưởng: hạng đang mang, hoặc hạng đã bỏ lúc rơi trong farm. */
	static @Nullable Hang thuong(Mob m) {
		Hang h = cua(m);
		if (h != null) return h;
		for (Hang x : Hang.values()) if (m.entityTags().contains(x.theRoi)) return x;
		return null;
	}

	/** Bước cuối của mọi đòn, sau giáp và bùa. Gọi từ mixin (đường của MCEndgame hoặc của Minecraft). */
	public static float sauTru(LivingEntity nan, DamageSource s, float v) {
		if (!(v > 0)) return v;
		if (nan instanceof Player p) {
			if (!(ke(s) instanceof Mob m)) return v;
			if (XacSong.la(m)) return XacSong.danhNguoi(m, p, v);
			Hang h = cua(m);
			return h == null ? v : (float) (v * h.satThuong);
		}
		if (!(nan instanceof Mob m)) return v;
		if (ke(s) instanceof Player) return XacSong.la(m) ? XacSong.biDanh(m, v) : v;
		Hang h = cua(m);
		if (h != null) v = (float) (v * h.mau * 1.0005); // dư một chút để sai số làm tròn không đòi thêm một đòn
		return s.is(DamageTypeTags.IS_FALL) && conMotMau(m, v) ? m.getHealth() - 1 : v;
	}

	/** Farm enderman đào giếng sâu hơn chuẩn vài khối: con nào cũng chết vì rơi nên có ngọc mà không có XP. Có người đứng chờ ở đáy thì chừa lại 1 máu cho họ chém. */
	private static boolean conMotMau(Mob m, float v) {
		float mau = m.getHealth();
		return m instanceof Enderman && v >= mau && v - mau <= ROI_DU && mau >= m.getMaxHealth() * 0.9f && mau > 1
			&& m.level().hasNearbyAlivePlayer(m.getX(), m.getY(), m.getZ(), 8);
	}

	/** Đòn trúng của hạng cao kèm hiệu ứng xấu ngắn, hợp loài. */
	static void sauDon(LivingEntity e, DamageSource s, float nhan, boolean chan) {
		if (chan || nhan <= 0 || !(e instanceof ServerPlayer p) || !(s.getEntity() instanceof Mob m)) return;
		Hang h = cua(m);
		if (h == null || h.docDon <= 0 || m.getRandom().nextDouble() >= h.docDon) return;
		boolean manh = h == Hang.HUNGTHAN;
		if (m instanceof Zombie) {
			p.addEffect(new MobEffectInstance(MobEffects.HUNGER, manh ? 200 : 100), m);
			if (manh) p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40), m);
		} else if (m instanceof AbstractSkeleton) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, manh ? 60 : 40), m);
		} else if (m instanceof Spider) {
			p.addEffect(new MobEffectInstance(MobEffects.POISON, manh ? 80 : 50), m);
		}
	}

	// ---------- Phần thưởng ----------
	static void khiChet(LivingEntity e, DamageSource s) {
		if (!(e instanceof Mob m) || !(s.getEntity() instanceof ServerPlayer) || !(m.level() instanceof ServerLevel w)) return;
		Hang h = thuong(m);
		if (h == null || !w.getGameRules().get(GameRules.MOB_DROPS)) return;
		int goc = m.getExperienceReward(w, s.getEntity());
		int them = h.xpHeSo > 1 ? (int) Math.max(goc * (h.xpHeSo - 1), h.xpSan) : 0;
		if (them > 0) ExperienceOrb.award(w, m.position(), them);
		int luot = (int) h.rot + (m.getRandom().nextDouble() < h.rot % 1 ? 1 : 0);
		for (int i = 0; i < luot; i++) m.getLootTable().ifPresent(b -> m.dropFromLootTable(w, s, true, b));
		if (!CauHinh.qua.isEmpty() && m.getRandom().nextDouble() < h.qua) m.spawnAtLocation(w, new ItemStack(CauHinh.qua.get(m.getRandom().nextInt(CauHinh.qua.size()))));
		quaHiem(w, m, (ServerPlayer) s.getEntity(), h);
	}

	/** Kim cương, sách phù phép. Mỗi người nghỉ một lúc sau mỗi món, và một chỗ không ra hai món liền, để farm không thành máy in. */
	static void quaHiem(ServerLevel w, Mob m, ServerPlayer p, Hang h) {
		long nay = w.getGameTime();
		Long truoc = lanHiem.get(p.getUUID());
		if (truoc != null && nay - truoc < CauHinh.hiemNghiGiay * 20L) return;
		double he = heHiem.applyAsDouble(p);
		double x = m.getRandom().nextDouble();
		boolean kimCuong = x < h.kimCuong * he;
		if (!kimCuong && !(x < h.kimCuong * he + h.sach * he && h.sachBang != null)) return;
		// quay trúng rồi mới xét chỗ: trúng mà chỗ còn "nghỉ" thì không rơi và không tính lượt nghỉ của người đó
		boolean theoCho = CongTac.bat("g9");
		if (theoCho && vuaRaQuanhDay(w, m, p.getUUID(), nay)) {
			if (p.addTag(DA_BAO)) p.sendSystemMessage(Component.literal("Chỗ này hết đồ hiếm một lúc rồi, đi chỗ khác là có tiếp.")
				.withStyle(t -> t.withColor(ChatFormatting.YELLOW).withInsertion("qt:hien")));
			return;
		}
		List<ItemStack> ra = new ArrayList<>();
		if (kimCuong) {
			ra.add(new ItemStack(Items.DIAMOND));
		} else {
			var bang = w.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, h.sachBang));
			ra.addAll(bang.getRandomItems(new LootParams.Builder(w).create(LootContextParamSets.EMPTY)));
		}
		for (ItemStack s : ra) { // sổ đo nguồn "quai": ghi trước khi thả, thả rồi chồng đồ có thể bị người nhặt làm rỗng
			SoDo.ghi("monquy", p.getUUID(), Map.of("nguon", "quai", "mon", BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), "so", s.getCount()));
			m.spawnAtLocation(w, s);
		}
		lanHiem.put(p.getUUID(), nay);
		if (!theoCho) return;
		var ds = choHiem.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
		ds.addLast(new ChoHiem(w.dimension(), m.getX(), m.getY(), m.getZ(), nay));
		if (ds.size() > CHO_TOI_DA) ds.removeFirst();
	}

	private static boolean vuaRaQuanhDay(ServerLevel w, Mob m, UUID ai, long nay) {
		var ds = choHiem.get(ai);
		if (ds == null) return false;
		for (ChoHiem c : ds) if (nay - c.luc <= CHO_NHO && c.chieu == w.dimension() && m.distanceToSqr(c.x, c.y, c.z) <= CHO_GAN * CHO_GAN) return true;
		return false;
	}

	// ---------- Hạt cho creeper ----------
	static void khiVao(Entity e) {
		if (!(e instanceof Creeper c)) return;
		Hang h = cua(c);
		if (h != null && h.ordinal() >= Hang.TINHNHUE.ordinal()) creeper.add(c);
	}

	static void khiRa(Entity e) {
		if (e instanceof Creeper c) creeper.remove(c);
	}

	static void quenHet() {
		lanHiem.clear();
		choHiem.clear();
		creeper.clear();
	}

	static void moiGiay() {
		for (Mob m : creeper) {
			if (!m.isAlive() || !(m.level() instanceof ServerLevel w)) continue;
			w.sendParticles(cua(m) == Hang.HUNGTHAN ? ParticleTypes.RAID_OMEN : ParticleTypes.TRIAL_OMEN, m.getX(), m.getY(0.6), m.getZ(), 2, 0.3, 0.4, 0.3, 0);
		}
	}
}
