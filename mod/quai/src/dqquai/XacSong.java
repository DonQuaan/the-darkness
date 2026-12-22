package dqquai;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/**
 * Xác sống người chơi (mod Zombified Player). Nó mặc bản sao để nhìn: bản sao không có chỉ số, bùa hay vật chứa, mã riêng của món đồ không chạy (EntityEquipmentMixin),
 * và không bao giờ thành vật phẩm rơi.
 * Sức nó quy đổi theo người chủ: chủ cần soDon = thoiGianHa x nhịp đánh đòn đủ lực để hạ, mỗi đòn của nó lấy từ san tới tran phần máu tối đa của chủ.
 * Vì vậy đồ của chủ mạnh hay yếu thì trận đấu vẫn dài và nguy hiểm như nhau (người càng mạnh, nó càng bị hạ so với bản sao thật).
 */
public final class XacSong {
	/** Dấu trong minecraft:custom_data của đồ sao. */
	private static final String SAO = "dqquai_sao";
	private static final String THE = "dqquai.xacsong";
	private static final String THE_CHU = "dqquai.chu.";
	private static final String THE_TAN = "dqquai.tan.";
	private static final String THE_DON = "dqquai.don.";
	private static final String THE_SUC = "dqquai.suc.";
	/** Dấu cho CleanChat của quantri: được hiện trong khung chat. */
	private static final String HIEN = "qt:hien";
	private static final double MAU_IT = 20;
	private static final double MAU_NHIEU = 40;
	private static final List<DataComponentType<?>> NHIN = List.of(DataComponents.ITEM_MODEL, DataComponents.ITEM_NAME, DataComponents.CUSTOM_NAME, DataComponents.TRIM, DataComponents.DYED_COLOR,
		DataComponents.BANNER_PATTERNS, DataComponents.BASE_COLOR, DataComponents.CUSTOM_MODEL_DATA, DataComponents.EQUIPPABLE, DataComponents.PROFILE);

	private static final class HoSo {
		final Mob con;
		final UUID chu;
		final long tan;
		/** Số đòn đủ lực để chủ hạ nó. */
		final int soDon;
		/** Một đòn đủ lực của chủ gây chừng này. */
		final double suc;
		/** Tick của đòn gần nhất, và phần đòn đã nhận trong tick đó. */
		int nhip = -1;
		double phan;

		HoSo(Mob con, UUID chu, long tan, int soDon, double suc) {
			this.con = con;
			this.chu = chu;
			this.tan = tan;
			this.soDon = soDon;
			this.suc = suc;
		}
	}

	/** Các con đang ở trong chunk được nạp. */
	private static final Map<UUID, HoSo> dangCo = new HashMap<>();
	/** chủ -> hạn của những con mới nhất (không trùng nhau nên dùng làm số hiệu), nhiều nhất xsToiDa. Giữ nguyên khi chunk dỡ hay khi con chết, nhờ vậy con cũ nằm ở chunk xa không quay lại được. */
	private static final Map<UUID, TreeSet<Long>> moiNhat = new HashMap<>();
	/** chủ -> giờ game lần nhận thưởng gần nhất */
	private static final Map<UUID, Long> daThuong = new HashMap<>();
	/** quantri.SatThuong.tinh: hệ số vũ khí, cường hoá và độ khó mà đòn thật của người chơi sẽ chịu. */
	private static final @Nullable MethodHandle TINH = timTinh();
	/** Đòn xác sống đang đánh rơi vào nửa giây bất tử của nạn nhân. */
	private static boolean dangBatTu;

	private XacSong() {}

	public static boolean la(Entity e) {
		return !dangCo.isEmpty() && dangCo.containsKey(e.getUUID());
	}

	static int dem(UUID chu) {
		return (int) dangCo.values().stream().filter(h -> h.chu.equals(chu)).count();
	}

	// ---------- Đồ sao ----------
	static boolean laSao(ItemStack s) {
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		return d != null && d.copyTag().contains(SAO);
	}

	static ItemStack sao(ItemStack goc) {
		if (goc.isEmpty()) return ItemStack.EMPTY;
		ItemStack s = new ItemStack(goc.getItem());
		for (var c : NHIN) chep(goc, s, c);
		s.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		s.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, goc.hasFoil());
		s.remove(DataComponents.DEATH_PROTECTION); // bùa bất tử sao không được cứu nó
		s.remove(DataComponents.ATTACK_RANGE); // giáo sao không cho nó tay dài
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putBoolean(SAO, true));
		return s;
	}

	private static <T> void chep(ItemStack tu, ItemStack sang, DataComponentType<T> c) {
		T v = tu.get(c);
		if (v != null) sang.set(c, v);
	}

	/** Trước khi chết và rơi đồ (ZombifiedPlayerMixin): cởi hết đồ sao, đồ thật nó nhặt được (nếu có) vẫn rơi. */
	public static void coiDoSao(Mob m) {
		for (EquipmentSlot o : EquipmentSlot.VALUES) if (laSao(m.getItemBySlot(o))) m.setItemSlot(o, ItemStack.EMPTY);
	}

	/** Lưới cuối: đồ sao không được vào thế giới dưới dạng vật phẩm bằng bất kỳ đường nào; xác sống quá hạn trong chunk cũ thì bỏ. */
	static boolean choVao(Entity e, ServerLevel w) {
		if (e instanceof ItemEntity i) return !laSao(i.getItem());
		if (!(e instanceof Mob) || !e.entityTags().contains(THE)) return true;
		UUID chu = chuCua(e);
		long han = so(e, THE_TAN, 0);
		return chu != null && han > w.getServer().overworld().getGameTime() && conPhep(chu, han);
	}

	private static boolean conPhep(UUID chu, long han) {
		var m = moiNhat.get(chu);
		return m == null || m.size() < CauHinh.xsToiDa || han >= m.first();
	}

	private static void ghiMoi(UUID chu, long han) {
		var m = moiNhat.computeIfAbsent(chu, k -> new TreeSet<>());
		m.add(han);
		while (m.size() > CauHinh.xsToiDa) m.pollFirst();
	}

	// ---------- Sinh ra ----------
	/** Gọi từ ZombifiedPlayerMixin, ngay sau khi mod sinh ra xác sống của người vừa chết. */
	public static void sinhRa(Mob z, Player p) {
		if (!(z.level() instanceof ServerLevel w)) return;
		boolean banXa = p.getMainHandItem().getItem() instanceof ProjectileWeaponItem;
		DamageSource nguon = w.damageSources().playerAttack(p);
		double don = heSoQuantri(z, nguon, banXa ? 6 : EnchantmentHelper.modifyDamage(w, p.getMainHandItem(), z, nguon, (float) khongHieuUng(p, Attributes.ATTACK_DAMAGE)));
		double nhip = banXa ? 1 : Math.clamp(khongHieuUng(p, Attributes.ATTACK_SPEED), 0.8, 1.7); // tay không nhanh hơn nữa cũng vô ích vì quái có nửa giây bất tử sau mỗi đòn
		int soDon = Math.max(3, (int) Math.round(CauHinh.xsThoiGianHa * nhip));
		double mau = Math.clamp(soDon * don, MAU_IT, MAU_NHIEU);

		cong(z, Attributes.MAX_HEALTH, "xs_mau", mau - z.getAttributeBaseValue(Attributes.MAX_HEALTH), Operation.ADD_VALUE);
		cong(z, Attributes.ARMOR, "xs_giap", -z.getAttributeBaseValue(Attributes.ARMOR), Operation.ADD_VALUE);
		cong(z, Attributes.ATTACK_DAMAGE, "xs_danh", Math.clamp(don * 0.35, 1, 5), Operation.ADD_VALUE);
		cong(z, Attributes.MOVEMENT_SPEED, "xs_chay", CauHinh.xsTocDo - 1, Operation.ADD_MULTIPLIED_BASE);
		cong(z, Attributes.KNOCKBACK_RESISTANCE, "xs_li", CauHinh.xsLi, Operation.ADD_VALUE);
		z.setHealth(z.getMaxHealth());
		z.setCanPickUpLoot(false);
		for (EquipmentSlot o : EquipmentSlot.VALUES) {
			if (o.getType() != EquipmentSlot.Type.HAND && o.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
			z.setItemSlot(o, sao(p.getItemBySlot(o)));
			z.setDropChance(o, 0);
		}
		String ten = p.getGameProfile().name();
		z.setCustomName(Component.literal("Xác sống " + ten));
		long han = w.getServer().overworld().getGameTime() + CauHinh.xsPhut * 1200L;
		var truoc = moiNhat.get(p.getUUID());
		if (truoc != null) han = Math.max(han, truoc.last() + 1);
		z.addTag(THE);
		z.addTag(THE_CHU + p.getUUID());
		z.addTag(THE_TAN + han);
		z.addTag(THE_DON + soDon);
		z.addTag(THE_SUC + Math.round(don * 100));
		dangCo.put(z.getUUID(), new HoSo(z, p.getUUID(), han, soDon, don));
		ghiMoi(p.getUUID(), han);
		moiGiay(); // con cũ tan ngay
		if (p instanceof ServerPlayer sp) {
			var o = z.blockPosition();
			sp.sendSystemMessage(hien("☠ Bạn vừa hoá xác sống! Nó mặc y hệt bạn, đang lảng vảng ở " + o.getX() + " " + o.getY() + " " + o.getZ() + " trong " + CauHinh.xsPhut + " phút. Quay lại tự xử mình đi, có thưởng đấy.", ChatFormatting.RED), false);
		}
	}

	/** Chỉ số của người chơi, bỏ phần do hiệu ứng: hồi sinh là mất hết hiệu ứng. */
	private static double khongHieuUng(Player p, Holder<Attribute> a) {
		var x = new AttributeInstance(a, y -> {});
		x.replaceFrom(p.getAttribute(a));
		p.getActiveEffects().forEach(e -> e.getEffect().value().createModifiers(e.getAmplifier(), (b, m) -> {
			if (b.equals(a)) x.removeModifier(m.id());
		}));
		return x.getValue();
	}

	private static @Nullable MethodHandle timTinh() {
		try {
			return MethodHandles.publicLookup().findStatic(Class.forName("quantri.SatThuong"), "tinh", MethodType.methodType(float.class, LivingEntity.class, DamageSource.class, float.class));
		} catch (ReflectiveOperationException e) {
			DqQuai.LOG.warn("[XacSong] khong co quantri.SatThuong, tinh theo Minecraft goc: {}", e.toString());
			return null;
		}
	}

	private static double heSoQuantri(Mob z, DamageSource nguon, float don) {
		if (TINH == null) return don;
		try {
			return (float) TINH.invokeExact((LivingEntity) z, nguon, don);
		} catch (Throwable e) {
			DqQuai.LOG.warn("[XacSong] quantri.SatThuong loi", e);
			return don;
		}
	}

	private static void cong(Mob z, Holder<Attribute> a, String ma, double v, Operation o) {
		var x = z.getAttribute(a);
		if (x != null) x.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("dqquai", ma), v, o));
	}

	private static Component hien(String t, ChatFormatting mau) {
		return Component.literal(t).withStyle(x -> x.withColor(mau).withInsertion(HIEN));
	}

	private static long so(Entity e, String dau, long macDinh) {
		String t = chu(e, dau);
		try {
			return t == null ? macDinh : Long.parseLong(t);
		} catch (NumberFormatException x) {
			return macDinh;
		}
	}

	private static @Nullable String chu(Entity e, String dau) {
		for (String t : e.entityTags()) if (t.startsWith(dau)) return t.substring(dau.length());
		return null;
	}

	private static @Nullable UUID chuCua(Entity e) {
		String t = chu(e, THE_CHU);
		try {
			return t == null ? null : UUID.fromString(t);
		} catch (IllegalArgumentException x) {
			return null;
		}
	}

	// ---------- Sát thương ----------
	/** Phải xem trước khi đòn được nhận: lúc tính sát thương thì đồng hồ bất tử của đòn mới đã chạy rồi. */
	static void truocDon(LivingEntity e, DamageSource s) {
		if (e instanceof Player && s.getEntity() != null && la(s.getEntity())) dangBatTu = e.damageCooldownTime > 10 && !s.is(DamageTypeTags.BYPASSES_COOLDOWN);
	}

	/** Trong nửa giây bất tử, v chỉ là phần nhỉnh hơn đòn trước nên giữ nguyên v; bạn bè tới giúp cũng chỉ có trần. */
	static float danhNguoi(Mob z, Player p, float v) {
		double mau = p.getMaxHealth();
		if (dangBatTu || !dangCo.get(z.getUUID()).chu.equals(p.getUUID())) return (float) Math.min(v, mau * CauHinh.xsTran);
		return (float) (mau * Mth.lerp(z.getRandom().nextDouble(), CauHinh.xsSan, CauHinh.xsTran));
	}

	/** Đòn đủ lực của chủ = 1/soDon máu. Chí mạng, vũ khí mạnh hơn, sát thương phụ mà mod gây thêm trong cùng tick: cả nhát tối đa thêm một phần ba. */
	static float biDanh(Mob z, float v) {
		HoSo h = dangCo.get(z.getUUID());
		if (h.nhip != z.tickCount) {
			h.nhip = z.tickCount;
			h.phan = 0;
		}
		double phan = Math.min(v / h.suc, 4 / 3.0 - h.phan);
		h.phan += phan;
		return (float) (phan * z.getMaxHealth() * 1.0005 / h.soDon);
	}

	// ---------- Vòng đời ----------
	static void khiVao(Entity e) {
		if (!(e instanceof Mob z) || !z.entityTags().contains(THE)) return;
		UUID chu = chuCua(z);
		if (chu == null) return; // choVao đã chặn
		long han = so(z, THE_TAN, 0);
		dangCo.put(z.getUUID(), new HoSo(z, chu, han, (int) Math.max(1, so(z, THE_DON, 10)), Math.max(1, so(z, THE_SUC, 600)) / 100.0));
		ghiMoi(chu, han);
	}

	static void khiRa(Entity e) {
		if (!dangCo.isEmpty()) dangCo.remove(e.getUUID());
	}

	static void quenHet() {
		dangCo.clear();
		moiNhat.clear();
	}

	/** Con quá hạn, hoặc con cũ gặp con mới hơn của cùng chủ (hai chunk nạp lại sau khi khởi động server), thì tan. */
	static void moiGiay() {
		if (dangCo.isEmpty()) return;
		for (HoSo h : List.copyOf(dangCo.values())) {
			if (h.con.level() instanceof ServerLevel w && (w.getServer().overworld().getGameTime() >= h.tan || !conPhep(h.chu, h.tan))) tan(h.con);
		}
	}

	private static void tan(Mob z) {
		if (z.level() instanceof ServerLevel w) {
			w.sendParticles(ParticleTypes.SOUL, z.getX(), z.getY(0.5), z.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
			w.playSound(null, z.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.5f, 0.6f);
		}
		z.discard();
		dangCo.remove(z.getUUID());
	}

	static void khiChet(LivingEntity e, DamageSource s) {
		HoSo h = dangCo.isEmpty() ? null : dangCo.get(e.getUUID());
		if (h == null || !(s.getEntity() instanceof ServerPlayer p) || !(e.level() instanceof ServerLevel w)) return;
		long gio = w.getServer().overworld().getGameTime();
		Long truoc = daThuong.get(h.chu);
		boolean chinhMinh = p.getUUID().equals(h.chu);
		if (truoc != null && gio - truoc < CauHinh.xsNghiPhut * 1200L) {
			p.sendSystemMessage(hien(chinhMinh ? "⚔ Lại hạ chính mình lần nữa. Phần thưởng đang nghỉ, đừng chết cho quen nhé." : "⚔ Bạn vừa tiễn " + e.getName().getString() + " về với đất.", ChatFormatting.GRAY), false);
			return;
		}
		daThuong.put(h.chu, gio);
		if (CauHinh.xsXp > 0) ExperienceOrb.award(w, e.position(), CauHinh.xsXp);
		CauHinh.xsDo.forEach((i, n) -> e.spawnAtLocation(w, new ItemStack(i, n)));
		p.sendSystemMessage(hien(chinhMinh ? "⚔ Bạn đã thắng chính mình! Nhận chút quà rồi sống cẩn thận hơn nhé." : "⚔ Bạn vừa tiễn " + e.getName().getString() + " về với đất, nhặt quà đi nào.", ChatFormatting.GOLD), false);
	}
}
