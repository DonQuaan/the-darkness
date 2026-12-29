package dqlinh;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.DonDung;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Chiêu của món đã qua Thức I. Hồi chiêu và mọi hiệu lực chỉ nằm trong RAM. */
final class Chieu {
	static final String THE = "dqlinh.vat";
	/** +5 % sát thương của Mũ Tướng Quân. */
	static final double HE_DOI = 0.05;
	/** Đang ra đòn của chiêu: việc ruột bỏ qua đòn này. */
	static boolean dangChieu;
	/** Món mà đòn chiêu đang ra được tính cho (điểm hồn, sát thương hồn), thay cho món đang cầm. */
	static ItemStack vuKhiChieu = ItemStack.EMPTY;
	/** MCEndgame tính lại đòn playerAttack theo món đang cầm và độ hồi; loại này giữ nguyên số đưa vào, chỉ nhân hệ số người đánh. */
	private static final ResourceKey<DamageType> GIU_NGUYEN = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("mcendgame", "generic_attack"));
	private static final boolean CO_MCE = FabricLoader.getInstance().isModLoaded("mcendgame");
	/** Số nhịp hồi trừ đi mỗi nhịp; chỉ bài thử đặt khác 1. */
	static int tocDoThu = 1;
	private static final Logger LOG = LoggerFactory.getLogger("dqlinh");
	/** Đã báo một lần là mixin của DonDung không áp. */
	private static boolean daBao;
	/** Cho bài thử: lời từ chối gần nhất của dung(). */
	static String loiCuoi = "";

	private record HieuUng(LivingEntity ai, Holder<MobEffect> loai, int bac, int het) {}

	/** goc: chỗ đứng lúc bị trói. */
	private record Troi(Mob m, Vec3 goc, int het) {}

	private record Vat(ServerLevel w, UUID id, int het) {}

	/** Vách của Khiên Thạch Vệ. */
	private record Vach(ServerLevel w, Vec3 goc, Vec3 huong, int het) {}

	private record Lap(ServerPlayer p, LivingEntity nan, float dame, ItemStack vuKhi, int luc) {}

	private record Don(int luc, float mau) {}

	/** Nhịp hồi còn lại theo người. */
	static final Map<UUID, int[]> HOI = new HashMap<>();
	/** Nhịp gần nhất người này đánh hoặc bị đánh. */
	static final Map<UUID, Integer> GIAO_CHIEN = new HashMap<>();
	private static final Set<UUID> NGOI = new HashSet<>();
	private static final Map<UUID, Integer> LAN_NGOI = new HashMap<>();
	private static final List<HieuUng> HIEU_UNG = new ArrayList<>();
	private static final List<Troi> TROI = new ArrayList<>();
	private static final List<Vat> VAT = new ArrayList<>();
	private static final Set<UUID> CUA_SO = new HashSet<>();
	private static final List<Entity> MO_COI = new ArrayList<>();
	private static final List<Vach> VACH = new ArrayList<>();
	/** Người đang được +5 % (SucLinh giữ hạn), để gỡ khi huỷ. */
	private static final Set<UUID> DOI = new HashSet<>();
	/** Chuỳ Thiên Lôi: {nhịp hết, độ cao rơi lớn nhất đã thấy}. */
	private static final Map<UUID, double[]> SET = new HashMap<>();
	/** Thương Tĩnh Lặng: nhịp hết chờ đòn kế. */
	private static final Map<UUID, Integer> CHO_LAP = new HashMap<>();
	private static final List<Lap> LAP = new ArrayList<>();
	private static final Map<UUID, ArrayDeque<Don>> CHIU = new HashMap<>();
	/** Máu + hấp thụ ngay trước đòn đang nhận. */
	private static final Map<UUID, Float> TRUOC = new HashMap<>();

	private static MinecraftServer may;

	private Chieu() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> may = s);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			may = null;
			huyHet();
			HOI.clear();
			GIAO_CHIEN.clear();
			NGOI.clear();
			LAN_NGOI.clear();
			CHIU.clear();
			TRUOC.clear();
			CUA_SO.clear();
			MO_COI.clear();
		});
		ServerPlayerEvents.LEAVE.register(p -> {
			UUID id = p.getUUID();
			NGOI.remove(id);
			LAN_NGOI.remove(id);
			GIAO_CHIEN.remove(id);
			CHIU.remove(id);
			TRUOC.remove(id);
			SET.remove(id);
			CHO_LAP.remove(id);
			SucLinh.xoaChieuGay(id);
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE) && !CUA_SO.contains(e.getUUID())) MO_COI.add(e);
		});
		// vật mồ côi phải dọn cả khi hệ đang tắt
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (MO_COI.isEmpty()) return;
			MO_COI.forEach(Entity::discard);
			MO_COI.clear();
		});
		// sự kiện sau đòn chỉ có số trước giáp, nên máu thực mất phải đo bằng chênh lệch
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, nguon, st) -> {
			if (e instanceof ServerPlayer p) TRUOC.put(p.getUUID(), p.getHealth() + p.getAbsorptionAmount());
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> sauDon(e, nguon, goc, nhan));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (may != null && !dangChieu && nguon.getEntity() instanceof ServerPlayer p && p != e) GIAO_CHIEN.put(p.getUUID(), may.getTickCount());
		});
		LenhChoi.dang("chieu", (p, them) -> dung(p), () -> may != null && CongTac.bat("linh") && CongTac.bat("linh.chieu"));
		TuKiemLinhChieu.khoiDong();
	}

	static Component chu(String t) {
		return Component.literal(t).withStyle(x -> x.withColor(ChatFormatting.LIGHT_PURPLE).withInsertion("qt:hien"));
	}

	/** Chiêu đang đeo; null nếu chưa đeo. */
	private static LoaiLinh daChon(ServerPlayer p) {
		LoaiLinh l = LoaiLinh.theoMa(HoSo.docChu(p, "linh.chon"));
		return l != null && l.huyenThoai() ? l : null;
	}

	/** Số giây hồi còn lại. */
	static int conHoi(ServerPlayer p) {
		int[] c = HOI.get(p.getUUID());
		return c == null ? 0 : Math.ceilDiv(c[0], 20);
	}

	static boolean dung(ServerPlayer p) {
		LoaiLinh l = daChon(p);
		String vi = null;
		if (!CongTac.bat("linh") || !CongTac.bat("linh.chieu")) vi = "Chiêu đang tắt.";
		else if (Guc.dangGuc(p)) vi = Guc.CHUA_DUNG;
		else if (!p.isAlive() || p.isSpectator()) vi = "Lúc này không dùng được chiêu.";
		else if (l == null) vi = "Bạn chưa đeo chiêu nào.";
		else if (!Hon.daThuc(p, l)) vi = l.ten + " chưa qua Thức I.";
		else if (!MonLinh.dangMang(p, null).contains(l)) vi = "Cần mang " + l.ten + " mới dùng được chiêu.";
		else if (conHoi(p) > 0) vi = "Chiêu còn " + conHoi(p) + " giây";
		else vi = chay(p, l, p.level(), p.level().getServer().getTickCount());
		if (vi != null) {
			loiCuoi = vi;
			p.sendOverlayMessage(chu(vi));
			return false;
		}
		if (CauHinh.hoiChieuGiay > 0) HOI.put(p.getUUID(), new int[] {CauHinh.hoiChieuGiay * 20});
		return true;
	}

	/** null là đã chạy; ngược lại là lý do, không tính hồi. */
	private static String chay(ServerPlayer p, LoaiLinh l, ServerLevel w, int nay) {
		switch (l) {
			case MOC_TINH -> {
				for (LivingEntity e : quanh(p, 5, Chieu::khongChe)) {
					hieuUng(e, MobEffects.SLOWNESS, 9, 40, nay);
					if (e instanceof Mob m) {
						m.getNavigation().stop();
						dungChan(m);
						TROI.add(new Troi(m, m.position(), nay + 40));
					}
				}
			}
			case THO_MO -> {
				for (LivingEntity e : quanh(p, 4, Chieu::khongChe)) {
					hieuUng(e, MobEffects.SLOWNESS, 1, 30, nay);
					hieuUng(e, MobEffects.WEAKNESS, 0, 30, nay);
				}
			}
			case PHARAOH -> vetNang(p, w, nay);
			case TUONG_QUAN -> {
				for (ServerPlayer q : w.players()) if (!q.isSpectator() && q.distanceToSqr(p) <= 16 * 16) {
					SucLinh.chieuGay(q, HE_DOI, 160);
					DOI.add(q.getUUID());
				}
			}
			case HEO_VUONG -> huc(p, w);
			case BANG_VUONG -> {
				p.removeEffect(MobEffects.SLOWNESS);
				p.setTicksFrozen(0);
				hieuUng(p, MobEffects.SPEED, 1, 100, nay);
			}
			case LOI_DIEU -> SET.put(p.getUUID(), new double[] {nay + 160, 0});
			case HAI_VUONG -> {
				for (ServerPlayer q : w.players()) if (!q.isSpectator() && q.isAlive() && !Guc.dangGuc(q) && q.distanceToSqr(p) <= 8 * 8) q.heal(4);
			}
			case THACH_VE -> {
				Vec3 h = huongNgang(p);
				VACH.add(new Vach(w, p.position(), h, nay + 80));
				hienKhoi(w, p.position().add(h.scale(2)), p.getYRot(), "light_blue_stained_glass", -1.5, 0, 0, 3, 2, 0.1, nay + 80);
			}
			case NUOT_SANG -> CHO_LAP.put(p.getUUID(), nay + 160);
			case DIEM_VUONG -> {
				double tong = 0;
				for (Don d : CHIU.getOrDefault(p.getUUID(), new ArrayDeque<>())) if (nay - d.luc <= 60) tong += d.mau;
				if (tong <= 0) return "Chưa chịu đòn nào để hoàn lại.";
				p.heal((float) Math.min(6, tong * 0.3));
				CHIU.remove(p.getUUID());
			}
			case HU_KHONG -> {
				if (p.isPassenger()) return "Đang cưỡi thì chưa dùng được chiêu này.";
				return dichChuyen(p, w) ? null : "Không thấy mục tiêu có chỗ đứng phía sau.";
			}
			default -> {
				return "Món này không có chiêu.";
			}
		}
		return null;
	}

	// ---- mục tiêu và đòn ----

	/** Quái còn sống mà chiêu được phép đụng tới. */
	private static boolean laQuai(Entity e) {
		return e.isAlive() && DqLinh.laQuai(e);
	}

	/** Luật nhãn của dqboss.KhongBat (qua BossApi), thêm Wither và Rồng. */
	private static boolean laBoss(Entity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || BossApi.khongBat(e);
	}

	private static boolean khongChe(LivingEntity e) {
		return !laBoss(e);
	}

	private static List<LivingEntity> quanh(ServerPlayer p, double r, Predicate<LivingEntity> them) {
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> laQuai(e) && e.distanceToSqr(p) <= r * r && them.test(e));
	}

	/**
	 * Đúng một đòn ghi công cho người chơi, không bị nuốt vì nửa giây bất tử. dame là số trước giáp.
	 * Không có thực thể trực tiếp, nên không hệ nào đọc được món đang cầm từ đòn này.
	 */
	private static void don(ServerPlayer p, LivingEntity e, float dame, ItemStack vuKhi) {
		ServerLevel w = (ServerLevel) e.level();
		var loai = w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
		var kieu = loai.get(GIU_NGUYEN).orElseGet(() -> loai.getOrThrow(DamageTypes.PLAYER_ATTACK));
		dangChieu = true;
		vuKhiChieu = vuKhi;
		try {
			e.damageCooldownTime = 0;
			DonDung.ep(e, p, dame); // MCEndgame: đòn ra đúng dame dù đồ có chỉ số tăng sát thương
			// số chia trước chỉ còn tác dụng khi mixin của DonDung không áp được (MCEndgame đổi hàm)
			float mau = e.getHealth() + e.getAbsorptionAmount();
			e.hurtServer(w, new DamageSource(kieu, null, p), CO_MCE ? (float) (dame / heSoThuoc(p)) : dame);
			// đòn bị đỡ hay né cũng không đi qua tinh(), nên chỉ báo khi quái mất máu thật
			if (CO_MCE && !daBao && DonDung.conCho() && e.getHealth() + e.getAbsorptionAmount() < mau) {
				daBao = true;
				LOG.warn("Chieu: don trung ma khong ep duoc so truoc giap (MCEndgame doi ham?), sat thuong chieu co the sai");
			}
		} finally {
			DonDung.thoi();
			dangChieu = false;
			vuKhiChieu = ItemStack.EMPTY;
		}
	}

	/** Phần MCEndgame nhân thêm từ thuộc tính sát thương của người đánh; chia trước để đòn ra đúng số. */
	private static double heSoThuoc(ServerPlayer p) {
		double cong = 1, nhan = 1;
		for (AttributeModifier m : p.getAttribute(Attributes.ATTACK_DAMAGE).getModifiers()) {
			if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) cong += m.amount();
			else if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) nhan *= 1 + m.amount();
		}
		double he = cong * nhan;
		return he > 0 ? he : 1;
	}

	/** Đòn của Vệt nắng và Sét: sát thương gốc của chính món huyền thoại, không theo món đang cầm. */
	private static void donMon(ServerPlayer p, List<LivingEntity> ds, LoaiLinh l) {
		ItemStack mon = BossApi.monHuyenThoai(l.ma, p.level().registryAccess());
		double dame = p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
		for (var m : mon.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			if (m.attribute().equals(Attributes.ATTACK_DAMAGE) && m.modifier().operation() == AttributeModifier.Operation.ADD_VALUE
				&& m.slot().test(EquipmentSlot.MAINHAND)) dame += m.modifier().amount();
		}
		for (LivingEntity e : ds) don(p, e, (float) dame, mon);
	}

	private static Vec3 huongNgang(ServerPlayer p) {
		return Vec3.directionFromRotation(0, p.getYRot());
	}

	private static void vetNang(ServerPlayer p, ServerLevel w, int nay) {
		Vec3 h = huongNgang(p), goc = p.position();
		List<LivingEntity> ds = new ArrayList<>(w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(9), e -> {
			if (!laQuai(e) || !p.hasLineOfSight(e)) return false;
			Vec3 d = e.position().subtract(goc);
			double doc = d.x * h.x + d.z * h.z, ngang = Math.abs(d.x * h.z - d.z * h.x);
			return doc > 0 && doc <= 8 && ngang <= 0.75 + e.getBbWidth() / 2 && Math.abs(d.y) <= 2;
		}));
		ds.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		donMon(p, ds.subList(0, Math.min(6, ds.size())), LoaiLinh.PHARAOH);
		hienKhoi(w, goc.add(0, 1, 0), p.getYRot(), "yellow_stained_glass", -0.1, 0, 0, 0.2, 0.1, 8, nay + 10);
	}

	private static boolean trong(ServerPlayer p, ServerLevel w, Vec3 cho) {
		AABB hop = p.getDimensions(Pose.STANDING).makeBoundingBox(cho);
		return w.noCollision(p, hop) && !w.getBlockState(BlockPos.containing(cho)).is(Blocks.LAVA);
	}

	/** Lao tới tối đa 6 khối (dừng trước khối cản), quái dọc đường bị hất. */
	private static void huc(ServerPlayer p, ServerLevel w) {
		Vec3 h = huongNgang(p), goc = p.position();
		double xa = 0;
		if (!p.isPassenger()) while (xa < 6 && trong(p, w, goc.add(h.scale(xa + 0.25)))) xa += 0.25;
		double tam = Math.min(6, xa + 1.5);
		for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(7), x -> laQuai(x) && !laBoss(x) && p.hasLineOfSight(x))) {
			Vec3 d = e.position().subtract(goc);
			double doc = d.x * h.x + d.z * h.z, ngang = Math.abs(d.x * h.z - d.z * h.x);
			if (doc < 0 || doc > tam || ngang > 1 + e.getBbWidth() / 2 || Math.abs(d.y) > 2) continue;
			e.setDeltaMovement(h.x * 1.2, 0.45, h.z * 1.2);
			e.syncVelocity = true;
		}
		if (xa > 0) {
			Vec3 toi = goc.add(h.scale(xa));
			p.teleportTo(toi.x, toi.y, toi.z);
		}
	}

	/** Ra sau lưng quái nhìn thấy gần tâm ngắm nhất trong 12 khối; chỗ tới phải đứng được và cùng phía tường với mục tiêu. */
	private static boolean dichChuyen(ServerPlayer p, ServerLevel w) {
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
		List<LivingEntity> ds = new ArrayList<>(w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12),
			e -> laQuai(e) && !laBoss(e) && e.distanceToSqr(p) <= 144 && p.hasLineOfSight(e) && e.getBoundingBox().getCenter().subtract(mat).normalize().dot(nhin) > 0.5));
		ds.sort(Comparator.comparingDouble(e -> -e.getBoundingBox().getCenter().subtract(mat).normalize().dot(nhin)));
		for (LivingEntity e : ds) {
			Vec3 h = Vec3.directionFromRotation(0, e.getYRot());
			for (double lui : new double[] {1.5, 1, 2}) {
				for (int cao : new int[] {0, 1, -1}) {
					Vec3 cho = e.position().subtract(h.scale(lui + e.getBbWidth() / 2)).add(0, cao, 0);
					if (!trong(p, w, cho) || w.noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(cho).move(0, -0.1, 0))) continue;
					if (w.clip(new ClipContext(e.getEyePosition(), cho.add(0, 1.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
					p.teleportTo(cho.x, cho.y, cho.z);
					p.resetFallDistance();
					return true;
				}
			}
		}
		return false;
	}

	// ---- hiệu lực và vật hiển thị ----

	private static void hieuUng(LivingEntity e, Holder<MobEffect> loai, int bac, int nhip, int nay) {
		e.addEffect(new MobEffectInstance(loai, nhip, bac));
		HIEU_UNG.add(new HieuUng(e, loai, bac, nay + nhip));
	}

	private static void dungChan(Mob m) {
		Vec3 v = m.getDeltaMovement();
		m.setDeltaMovement(0, Math.min(0, v.y), 0);
		m.syncVelocity = true;
	}

	/** Quái tự đặt vận tốc (nhện vồ, quái bay, người Ender dịch chuyển) vẫn rời chỗ được trong một nhịp: kéo về chỗ bị trói. */
	private static void giu(Troi t) {
		dungChan(t.m);
		if (Math.hypot(t.m.getX() - t.goc.x, t.m.getZ() - t.goc.z) > 0.1) t.m.setPos(t.goc.x, t.m.getY(), t.goc.z);
	}

	/** Một khối trưng bày phóng thành tấm hoặc cột, tự mất ở nhịp het. */
	private static void hienKhoi(ServerLevel w, Vec3 c, float yaw, String khoi, double tx, double ty, double tz, double sx, double sy, double sz, int het) {
		String s = "{block_state:{id:\"minecraft:" + khoi + "\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:["
			+ tx + "f," + ty + "f," + tz + "f],scale:[" + sx + "f," + sy + "f," + sz + "f]},brightness:{sky:15,block:15}}";
		Entity e;
		try {
			e = EntityType.loadEntityRecursive(EntityTypes.BLOCK_DISPLAY, TagParser.parseCompoundFully(s), w, EntitySpawnReason.COMMAND, x -> x);
		} catch (CommandSyntaxException x) {
			throw new IllegalStateException(s, x);
		}
		if (e == null) throw new IllegalStateException("khong tao duoc khoi trung bay");
		e.snapTo(c.x, c.y, c.z, yaw, 0);
		e.addTag(THE);
		CUA_SO.add(e.getUUID()); // ghi trước khi thêm, để ENTITY_LOAD không coi là mồ côi
		w.addFreshEntity(e);
		VAT.add(new Vat(w, e.getUUID(), het));
	}

	private static void goVat(Vat v) {
		CUA_SO.remove(v.id);
		// chunk đã dỡ thì không thấy; nạp lại sẽ bị xoá như mồ côi
		Entity e = v.w.getEntity(v.id);
		if (e != null) e.discard();
	}

	/** Gỡ mọi hiệu lực và vật đang chạy; thời gian hồi giữ nguyên. */
	static void huyHet() {
		int nay = may == null ? 0 : may.getTickCount();
		for (HieuUng h : HIEU_UNG) {
			MobEffectInstance co = h.ai.getEffect(h.loai);
			// hiệu ứng mạnh hơn hay dài hơn của nguồn khác thì để yên
			if (co != null && co.getAmplifier() == h.bac && co.getDuration() <= h.het - nay + 1) h.ai.removeEffect(h.loai);
		}
		HIEU_UNG.clear();
		VAT.forEach(Chieu::goVat);
		VAT.clear();
		TROI.clear();
		VACH.clear();
		DOI.forEach(SucLinh::xoaChieuGay);
		DOI.clear();
		SET.clear();
		CHO_LAP.clear();
		LAP.clear();
	}

	// ---- sự kiện và nhịp ----

	private static void sauDon(LivingEntity e, DamageSource nguon, float goc, float nhan) {
		if (may == null || dangChieu) return;
		int nay = may.getTickCount();
		Entity ke = nguon.getEntity();
		if (e instanceof ServerPlayer p) {
			if (ke instanceof LivingEntity && ke != p) GIAO_CHIEN.put(p.getUUID(), nay);
			Float truoc = TRUOC.remove(p.getUUID());
			float mat = truoc == null ? 0 : truoc - p.getHealth() - p.getAbsorptionAmount();
			if (mat > 0) {
				var ds = CHIU.computeIfAbsent(p.getUUID(), x -> new ArrayDeque<>());
				while (!ds.isEmpty() && nay - ds.peekFirst().luc > 60) ds.pollFirst();
				ds.add(new Don(nay, mat));
			}
		}
		if (ke instanceof ServerPlayer p && p != e) {
			GIAO_CHIEN.put(p.getUUID(), nay);
			Integer het = CHO_LAP.get(p.getUUID());
			if (het != null && nay < het && nguon.getDirectEntity() == p && laQuai(e)) {
				CHO_LAP.remove(p.getUUID());
				// MCEndgame bỏ qua "goc"; "nhan" là số trước giáp, chưa qua HeSoMoi và SatThuong, bằng 0 khi đòn bị đỡ
				LAP.add(new Lap(p, e, CO_MCE ? nhan : goc, MonLinh.vuKhi(p, nguon).copy(), nay + 11));
			}
		}
	}

	/** Gọi mỗi nhịp khi "linh" bật. */
	static void tick(MinecraftServer s) {
		boolean bat = CongTac.bat("linh.chieu");
		if (!bat) huyHet();
		for (var it = HOI.entrySet().iterator(); it.hasNext();) {
			var x = it.next();
			if ((x.getValue()[0] -= tocDoThu) > 0) continue;
			it.remove();
			ServerPlayer p = s.getPlayerList().getPlayer(x.getKey());
			if (p != null && bat) p.sendOverlayMessage(chu("Chiêu đã sẵn sàng"));
		}
		if (!bat) return;
		int nay = s.getTickCount();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			shift(p, nay);
			set(p, nay);
		}
		TROI.removeIf(t -> nay >= t.het || !t.m.isAlive());
		TROI.forEach(Chieu::giu);
		HIEU_UNG.removeIf(h -> nay >= h.het || !h.ai.isAlive());
		CHO_LAP.values().removeIf(het -> nay >= het);
		VACH.removeIf(v -> nay >= v.het);
		VACH.forEach(Chieu::xoaDan);
		VAT.removeIf(v -> {
			if (nay < v.het) return false;
			goVat(v);
			return true;
		});
		for (Lap l : List.copyOf(LAP)) {
			if (nay < l.luc) continue;
			LAP.remove(l);
			if (l.nan.isAlive() && l.p.isAlive() && !Guc.dangGuc(l.p) && l.nan.level() == l.p.level()) {
				DonDung.lap(l.nan, l.p, l.vuKhi);
				don(l.p, l.nan, l.dame, l.vuKhi);
			}
		}
	}

	private static void shift(ServerPlayer p, int nay) {
		UUID id = p.getUUID();
		if (!p.isShiftKeyDown()) {
			NGOI.remove(id);
			return;
		}
		if (!NGOI.add(id)) return;
		Integer truoc = LAN_NGOI.put(id, nay);
		if (truoc == null || nay - truoc > CauHinh.shiftNhip) return;
		LAN_NGOI.remove(id);
		Integer danh = GIAO_CHIEN.get(id);
		if (danh == null || nay - danh > CauHinh.giaoChienGiay * 20) return;
		LoaiLinh l = daChon(p);
		if (l != null && MonLinh.dangMang(p, null).contains(l)) dung(p);
	}

	/** Cú rơi kế của Chuỳ Thiên Lôi: rơi từ 1,5 khối trở lên rồi chạm đất (hoặc đòn đập xoá độ rơi). */
	private static void set(ServerPlayer p, int nay) {
		double[] o = SET.get(p.getUUID());
		if (o == null) return;
		if (nay >= o[0] || !p.isAlive() || Guc.dangGuc(p)) {
			SET.remove(p.getUUID());
			return;
		}
		double roi = p.fallDistance;
		if (o[1] >= 1.5 && (p.onGround() || roi == 0)) {
			SET.remove(p.getUUID());
			ServerLevel w = p.level();
			// sét giả bằng khối trưng bày: sét thật có thể cạo đồng, kích cột thu lôi
			hienKhoi(w, p.position(), 0, "sea_lantern", -0.15, 0, -0.15, 0.3, 8, 0.3, nay + 8);
			w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1, 1);
			donMon(p, quanh(p, 3, x -> true), LoaiLinh.LOI_DIEU);
		} else o[1] = Math.max(o[1], roi);
	}

	/** Xoá đạn của quái ở nửa phía trước vách, trong 4 khối quanh chỗ dựng; xét cả chỗ đạn sắp tới. */
	private static void xoaDan(Vach v) {
		for (Projectile d : v.w.getEntitiesOfClass(Projectile.class, AABB.ofSize(v.goc, 16, 12, 16), x -> x.getOwner() != null && DqLinh.laQuai(x.getOwner()))) {
			for (double k = 0; k <= 1; k += 0.25) {
				Vec3 r = d.position().add(d.getDeltaMovement().scale(k)).subtract(v.goc.add(0, 1, 0));
				if (r.lengthSqr() <= 16 && r.x * v.huong.x + r.z * v.huong.z > 0) {
					d.discard();
					break;
				}
			}
		}
	}
}
