package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hoả Khí Sư: công diện rộng. Đạn Ria Lửa quét bầy ở gần, Đạn Xuyên Giáp bắn một phát nặng và khoét giáp cho cả đội đánh, Trận Địa Pháo
 * dựng khẩu pháo tạm tự ngắm chỗ quái đông nhất. Bắn liền tay thì nòng nóng: mạnh hơn nhưng nạp chậm hơn, đứng yên mới nguội.
 */
public final class VaiHoaKhiSu implements Vai {
	static final String RIA = "dan_ria_lua", XUYEN = "dan_xuyen_giap";
	static final int PHAT_NONG = 3, LIEN = 100, NGUOI = 40, NAP_THUONG = 25, GIU_GIAP = 120;
	static final double GAY_NONG = 1.10, NAP_CHAM = 0.20, CHIU_MOT_MINH = 0.92, HOI_MOT_MINH = 0.75;
	static final double DON_RIA = 1.30, TAM_RIA = 7, COS_RIA = 0.8, DAY_KHOI = 4, KHOI_MOI_TOC = 4.7;
	static final double DON_XA = 2.20, DON_GAN = 1.20, XA_TU = 16, TAM_XUYEN = 32, THUNG = 0.40;
	static final double DON_PHAO = 0.90, BAN_KINH_PHAO = 3.5, TAM_PHAO = 16;
	/** Khẩu pháo chạy theo nhịp 10 tick, cứ 4 nhịp bắn một phát; đạn rơi sau khi vòng báo hiện BAO tick. */
	static final int NHIP_PHAO = 10, NHIP_MOI_PHAT = 4, BAO = 8;
	static final double VACH_TRUNG = 2;
	private static final int SO_CON = 24;
	static final String TIENG_RIA = "entity.generic.explode", TIENG_LUA = "item.firecharge.use", TIENG_XUYEN = "entity.firework_rocket.large_blast",
		TIENG_NO = "item.crossbow.shoot", TIENG_DAT = "block.anvil.place", TIENG_GIAP = "item.shield.break", TIENG_NGUOI = "block.fire.extinguish";

	/** Nòng súng và trạng thái của một người. Phần đếm nhiệt là phép tính thuần. */
	static final class Nong {
		int phat, lucBan = -1000, lucDong = -1000, phao;
		boolean nong, motMinh;
		double vachCho, heHoi = 1;
		@Nullable Vec3 cho;

		/** Một phát rời nòng; nhiều tên cùng tick là một phát. true khi phát này làm nòng chuyển sang nóng. */
		boolean ban(int nay) {
			if (nay == lucBan) return false;
			if (!nong && nay - lucBan > LIEN) phat = 0;
			lucBan = nay;
			phat++;
			if (nong || phat < PHAT_NONG) return false;
			nong = true;
			return true;
		}

		/** Đứng yên và không bắn đủ 2 giây thì nguội. true khi nòng đang nóng vừa nguội. */
		boolean nghi(int nay, boolean diChuyen) {
			if (diChuyen) lucDong = nay;
			if (phat == 0 || nay - Math.max(lucDong, lucBan) < NGUOI) return false;
			boolean vua = nong;
			nong = false;
			phat = 0;
			return vua;
		}

		double rutVach() {
			double v = vachCho;
			vachCho = 0;
			return v;
		}
	}

	/** Giáp đang bị khoét trên một con: phần giảm và tick hết hạn. */
	private record Giap(double phan, int het) {}

	private static final Map<UUID, Nong> SO = new HashMap<>();
	private static final Map<UUID, Giap> KHOET = new HashMap<>();
	private static final Identifier MA_GIAP = Identifier.fromNamespaceAndPath("thapdem", "hoa_khi.khoet_giap");
	private static boolean daMoc;

	public VaiHoaKhiSu() {
		moc();
	}

	private static synchronized void moc() {
		if (daMoc) return;
		daMoc = true;
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			try {
				roiNong(e);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[Vai] hoa_khi_su loi khi dem phat ban", x);
			}
		});
		// Đạn Ria Lửa hồi nhanh hơn khi đứng một mình; hệ số được ghi ngay lúc ra chiêu
		ChieuVai.HE_HOI.add(p -> {
			Nong n = SO.get(p.getUUID());
			return n == null ? 1 : n.heHoi;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SO.clear();
			KHOET.clear();
		});
	}

	// ---------- Phép tính ----------

	/** Hệ số nhất thời: nòng nóng thì đánh mạnh hơn, đi một mình thì chịu đòn nhẹ hơn. */
	static double heRieng(boolean nguoiDanh, boolean nong, boolean motMinh) {
		if (nguoiDanh) return nong ? GAY_NONG : 1;
		return motMinh ? CHIU_MOT_MINH : 1;
	}

	static double heHoi(String maChieu, boolean motMinh) {
		return motMinh && RIA.equals(maChieu) ? HOI_MOT_MINH : 1;
	}

	/** Số tick khoá món sau mỗi phát khi nòng nóng, bằng 20 % thời gian nạp. */
	static int napCham(int nap) {
		return Math.max(1, (int) Math.round(nap * NAP_CHAM));
	}

	static boolean trongNon(double cos, double cach) {
		return cach <= TAM_RIA && (cos >= COS_RIA || cach <= 1.5 && cos > 0);
	}

	/** Tốc độ hất ra để con quái văng khoảng 4 khối; boss chỉ một phần tư, con kháng đẩy lùi thì bớt theo mức kháng. */
	static double tocDay(boolean boss, double khang) {
		return DAY_KHOI / KHOI_MOI_TOC * (boss ? 0.25 : 1) * (1 - Math.clamp(khang, 0, 1));
	}

	/** Phần nảy lên đi kèm cú hất. Con quái còn ở trên không thì ít bị đất hãm, nên quãng văng phụ thuộc cả số này. */
	static double nayLen(double tocNgang) {
		return Math.min(0.3, tocNgang * 0.6);
	}

	static double heXuyen(double cach) {
		return cach > XA_TU ? DON_XA : DON_GAN;
	}

	static double thungGiap(double hieuQua) {
		return THUNG * Math.clamp(hieuQua, 0, 1);
	}

	/** Lần khoét mới có được ghi đè lần đang còn không: lần yếu hơn không đè lần mạnh. */
	static boolean deLen(double cuPhan, int cuHet, double moiPhan, int nay) {
		return cuHet <= nay || moiPhan >= cuPhan;
	}

	static int soPhat(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 3 : 5;
	}

	/** Số nhịp khẩu pháo đứng: 6 giây cho bản yếu, 10 giây cho bản đủ. */
	static int soNhip(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 12 : 20;
	}

	/** Nhịp thứ i của khẩu pháo có bắn không. */
	static boolean denPhat(int i, int bac) {
		return i % NHIP_MOI_PHAT == 0 && i / NHIP_MOI_PHAT < soPhat(bac);
	}

	static double congCho(double cho, int trung) {
		return Math.min(SoVai.VACH_DAY, cho + VACH_TRUNG * Math.max(0, trung));
	}

	/** Chỗ nên nã: điểm có nhiều con nằm trong tầm nổ nhất, bằng nhau thì gần gốc hơn. -1 khi không có con nào. */
	static int chonCum(List<Vec3> ds, Vec3 goc, double r) {
		int chon = -1, nhat = 0;
		for (int i = 0; i < ds.size(); i++) {
			Vec3 a = ds.get(i);
			int so = 0;
			for (Vec3 b : ds) if (a.distanceToSqr(b) <= r * r) so++;
			if (so > nhat || so == nhat && a.distanceToSqr(goc) < ds.get(chon).distanceToSqr(goc)) {
				chon = i;
				nhat = so;
			}
		}
		return chon;
	}

	/** Boss theo thẻ; lính của boss vẫn bị hất như quái thường. */
	static boolean laBoss(Collection<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || e.getType() == EntityTypes.WARDEN || laBoss(e.entityTags());
	}

	// ---------- Nòng Nóng ----------

	/** Mọi đường đạn vừa rời tay một Hoả Khí Sư đang cầm súng đều tính là một phát, trúng hay trượt. */
	private static void roiNong(Entity e) {
		if (SO.isEmpty() || !(e instanceof Projectile d) || d.tickCount != 0 || d.getDeltaMovement().lengthSqr() < 0.5) return;
		if (!(d.getOwner() instanceof ServerPlayer p)) return;
		Nong n = SO.get(p.getUUID());
		ItemStack sung = p.getMainHandItem();
		if (n == null || !"hoa_khi_su".equals(Mon2.vai(sung)) || !"hoa_khi_su".equals(Noi.vai.vai(p))) return;
		if (n.ban(Nhip2.tick())) {
			Chu.nhanh(p, "Nòng nóng: đánh mạnh thêm 10 %, nạp chậm hơn. Đứng yên 2 giây cho nguội.", ChatFormatting.GOLD);
		}
		if (n.nong) {
			int nap = sung.getItem() instanceof CrossbowItem ? CrossbowItem.getChargeDuration(sung, p) : NAP_THUONG;
			p.getCooldowns().addCooldown(sung, napCham(nap));
		}
	}

	@Override
	public void nhip(Luot l) {
		ServerPlayer p = l.p();
		Nong n = cua(p);
		n.motMinh = l.doi().isEmpty();
		Vec3 nay = p.position();
		boolean di = n.cho != null && n.cho.distanceToSqr(nay) > 0.04;
		n.cho = nay;
		if (n.nghi(Nhip2.tick(), di)) {
			tieng(p.level(), nay, TIENG_NGUOI, 0.5, 1.4);
			Chu.nhanh(p, "Nòng đã nguội.", ChatFormatting.GRAY);
		}
		if (n.nong) hat(p.level(), ParticleTypes.SMOKE, tayPhai(p), 4, 0.08, 0.01);
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		Nong n = SO.get(p.getUUID());
		return n == null ? 1 : heRieng(d.nguoiDanh(), n.nong, n.motMinh);
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		Nong n = SO.get(l.p().getUUID());
		return n == null ? 0 : n.rutVach();
	}

	@Override
	public double biDanh(Luot l, LivingEntity ke, float st, boolean chan) {
		Nong n = SO.get(l.p().getUUID());
		return n == null ? 0 : n.rutVach();
	}

	@Override
	public void roi(ServerPlayer p) {
		SO.remove(p.getUUID());
	}

	// ---------- Chiêu ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		ServerPlayer p = l.p();
		if (!conDung(p)) return false;
		Nong n = cua(p);
		n.motMinh = l.doi().isEmpty();
		n.heHoi = heHoi(maChieu, n.motMinh);
		return switch (maChieu) {
			case RIA -> riaLua(l, n);
			case XUYEN -> xuyenGiap(l, n);
			default -> false;
		};
	}

	private static boolean riaLua(Luot l, Nong n) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle(), xa = mat.add(nhin.scale(TAM_RIA));
		List<LivingEntity> ds = new ArrayList<>(w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_RIA + 1), e -> {
			if (!GayDon.duoc(p, e)) return false;
			AABB hop = e.getBoundingBox();
			boolean giua = trongNon(hop.getCenter().subtract(mat).normalize().dot(nhin), Math.sqrt(hop.distanceToSqr(mat)));
			return (giua || hop.clip(mat, xa).isPresent()) && p.hasLineOfSight(e);
		}));
		if (ds.isEmpty()) {
			Chu.nhanh(p, "Chưa có quái trước nòng trong 7 khối.", ChatFormatting.GRAY);
			return false;
		}
		ds.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		He he = he(p);
		tieng(w, p.position(), TIENG_RIA, 0.7, 1.7);
		tieng(w, p.position(), TIENG_LUA, 1, 0.7);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), he.tieng(), SoundSource.PLAYERS, 0.7f, 0.8f);
		loeNon(w, mat, nhin, he);
		int trung = 0;
		for (LivingEntity e : ds.subList(0, Math.min(SO_CON, ds.size()))) {
			boolean boss = laBoss(e);
			if (!GayDon.don(p, e, l.st(DON_RIA))) continue;
			trung++;
			hat(w, ParticleTypes.FLAME, e.getBoundingBox().getCenter(), 8, 0.25, 0.04);
			if (e.isAlive() && !e.isPassenger()) hatLui(e, p, nhin, boss);
		}
		n.vachCho = congCho(n.vachCho, trung);
		return true;
	}

	/** Đẩy con quái ra xa người bắn. */
	private static void hatLui(LivingEntity e, ServerPlayer p, Vec3 nhin, boolean boss) {
		Vec3 ra = e.position().subtract(p.position()).multiply(1, 0, 1);
		ra = (ra.lengthSqr() < 1e-4 ? nhin.multiply(1, 0, 1) : ra).normalize();
		double v = tocDay(boss, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		if (v <= 0) return;
		e.setDeltaMovement(ra.x * v, nayLen(v), ra.z * v);
		e.syncVelocity = true;
	}

	private static boolean xuyenGiap(Luot l, Nong n) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle(), cuoi = mat.add(nhin.scale(TAM_XUYEN));
		HitResult tuong = w.clip(new ClipContext(mat, cuoi, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (tuong.getType() != HitResult.Type.MISS) cuoi = tuong.getLocation();
		double tam = mat.distanceTo(cuoi), cach = Double.MAX_VALUE;
		LivingEntity chon = null;
		// dò từng đoạn ngắn dọc đường đạn để không bao giờ quét một hộp lớn
		for (double s = 0; s < tam && cach > s; s += 4) {
			AABB doan = new AABB(mat.add(nhin.scale(s)), mat.add(nhin.scale(Math.min(s + 4, tam)))).inflate(1);
			for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, doan, x -> GayDon.duoc(p, x))) {
				AABB hop = e.getBoundingBox().inflate(0.35);
				double c = hop.contains(mat) ? 0 : hop.clip(mat, cuoi).map(mat::distanceTo).orElse(Double.MAX_VALUE);
				if (c < cach) {
					cach = c;
					chon = e;
				}
			}
		}
		if (chon == null) {
			Chu.nhanh(p, "Đường ngắm chưa có quái. Ngắm thẳng vào một con trong 32 khối.", ChatFormatting.GRAY);
			return false;
		}
		He he = he(p);
		Vec3 dich = mat.add(nhin.scale(cach));
		tieng(w, p.position(), TIENG_XUYEN, 1.6, 0.7);
		tieng(w, p.position(), TIENG_NO, 1.2, 0.5);
		w.playSound(null, dich.x, dich.y, dich.z, he.tieng(), SoundSource.PLAYERS, 0.8f, 1.4f);
		duong(w, new DustParticleOptions(he.rgb(), 1.1f), mat.add(nhin.scale(1.2)), dich);
		hat(w, ParticleTypes.LARGE_SMOKE, mat.add(nhin), 6, 0.1, 0.02);
		hat(w, ParticleTypes.CRIT, dich, 20, 0.3, 0.4);
		hat(w, he.hat(), dich, 10, 0.3, 0.05);
		boolean khoet = khoetGiap(chon, thungGiap(l.hieuQua())); // khoét trước để chính phát này được hưởng
		if (GayDon.don(p, chon, l.st(heXuyen(cach)))) n.vachCho = congCho(n.vachCho, 1);
		if (khoet) {
			tieng(w, dich, TIENG_GIAP, 1, 0.8);
			Chu.nhanh(p, "Đã khoét giáp. Dồn đòn trong 6 giây!", ChatFormatting.GOLD);
			if (laBoss(chon)) for (ServerPlayer q : l.doi()) Chu.nhanh(q, p.getGameProfile().name() + " vừa khoét giáp boss. Dồn đòn trong 6 giây!", ChatFormatting.GOLD);
		}
		return true;
	}

	/** Giảm giáp và độ cứng tạm thời, mọi người đánh con này đều được hưởng. Con không có giáp thì thôi. */
	private static boolean khoetGiap(LivingEntity e, double phan) {
		AttributeInstance giap = e.getAttribute(Attributes.ARMOR);
		if (giap == null || giap.getValue() <= 0 || phan <= 0) return false;
		int nay = Nhip2.tick();
		Giap cu = KHOET.get(e.getUUID());
		if (cu != null && !deLen(cu.phan, cu.het, phan, nay)) return true;
		KHOET.put(e.getUUID(), new Giap(phan, nay + GIU_GIAP));
		datGiap(e, phan);
		Nhip2.sau(GIU_GIAP, () -> {
			Giap g = KHOET.get(e.getUUID());
			if (g != null && g.het > Nhip2.tick()) return;
			KHOET.remove(e.getUUID());
			datGiap(e, 0);
		});
		return true;
	}

	/** phan 0 là trả giáp lại như cũ. Hệ số tạm không ghi xuống đĩa. */
	private static void datGiap(LivingEntity e, double phan) {
		for (var thuoc : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS)) {
			AttributeInstance a = e.getAttribute(thuoc);
			if (a == null) continue;
			a.removeModifier(MA_GIAP);
			if (phan > 0) a.addTransientModifier(new AttributeModifier(MA_GIAP, -phan, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	// ---------- Trận Địa Pháo ----------

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!conDung(p)) return false;
		ServerLevel w = p.level();
		if (w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_PHAO), e -> GayDon.duoc(p, e) && p.hasLineOfSight(e)).isEmpty()) {
			Chu.nhanh(p, "Chưa thấy con quái nào trong 16 khối, để dành pháo đã.", ChatFormatting.GRAY);
			return false;
		}
		Nong n = cua(p);
		int luot = ++n.phao, bac = l.bac(), nhip = soNhip(bac);
		double dame = l.st(DON_PHAO);
		He he = he(p);
		BlockPos o = datPhao(p, nhip * NHIP_PHAO + NHIP_PHAO);
		Vec3 cho = o == null ? p.position() : Vec3.atBottomCenterOf(o);
		tieng(w, cho, TIENG_DAT, 1.2, 0.6);
		tieng(w, cho, TIENG_LUA, 1.2, 0.5);
		vong(w, new DustParticleOptions(he.rgb(), 1.6f), cho.add(0, 0.2, 0), 1.2, 16);
		Nhip2.lap(NHIP_PHAO, nhip, i -> {
			if (SO.get(p.getUUID()) != n || n.phao != luot || !conDung(p) || p.level() != w) {
				if (o != null && KhoiTam.la(w, o)) KhoiTam.go(w, o);
				return false;
			}
			hat(w, ParticleTypes.CAMPFIRE_COSY_SMOKE, cho.add(0, 1.2, 0), 2, 0.1, 0.01);
			hat(w, he.hat(), cho.add(0, 1.1, 0), 3, 0.2, 0.01);
			if (denPhat(i, bac)) na(p, w, cho, dame, he);
			return true;
		});
		return true;
	}

	/** Đặt khẩu pháo (một khối tạm) trước mặt, chỗ trống có nền đỡ; không có chỗ thì pháo đứng tại chân người bắn, không đặt khối. */
	private static @Nullable BlockPos datPhao(ServerPlayer p, int song) {
		ServerLevel w = p.level();
		Vec3 huong = Vec3.directionFromRotation(0, p.getYRot()); // lúc bấm tuyệt kỹ người chơi đang ngước lên, chỉ lấy hướng quay
		for (double xa : new double[] {2.5, 1.5}) {
			BlockPos giua = BlockPos.containing(p.position().add(huong.scale(xa)));
			for (int cao : new int[] {0, -1, 1}) {
				BlockPos o = giua.above(cao);
				if (!w.isLoaded(o) || w.getBlockState(o.below()).getCollisionShape(w, o.below()).isEmpty()) continue;
				if (!w.getEntitiesOfClass(LivingEntity.class, new AABB(o)).isEmpty()) continue; // không dựng đè lên người hay quái
				if (KhoiTam.dat(w, o, Blocks.POLISHED_BASALT.defaultBlockState(), song, p.getUUID())) return o;
			}
		}
		return null;
	}

	/** Một phát pháo: chọn chỗ quái đông nhất, báo vòng đỏ, rồi nổ. Chỉ gây sát thương, không phá khối. */
	private static void na(ServerPlayer p, ServerLevel w, Vec3 cho, double dame, He he) {
		Vec3 nong = cho.add(0, 1.6, 0);
		List<Vec3> ds = w.getEntitiesOfClass(LivingEntity.class, new AABB(cho, cho).inflate(TAM_PHAO), e -> GayDon.duoc(p, e)
			&& w.clip(new ClipContext(nong, e.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS)
			.stream().map(Entity::position).toList();
		int chon = chonCum(ds, cho, BAN_KINH_PHAO);
		if (chon < 0) return;
		Vec3 dich = ds.get(chon);
		tieng(w, cho, TIENG_RIA, 1.4, 0.8);
		tieng(w, cho, TIENG_NO, 1, 0.5);
		hat(w, ParticleTypes.LARGE_SMOKE, nong, 8, 0.15, 0.05);
		vong(w, new DustParticleOptions(0xFF5030, 1.4f), dich.add(0, 0.15, 0), BAN_KINH_PHAO, 24);
		Nhip2.sau(BAO, () -> {
			if (p.isRemoved() || p.level() != w) return;
			hat(w, ParticleTypes.EXPLOSION, dich.add(0, 0.8, 0), 4, 0.9, 0);
			hat(w, he.hat(), dich.add(0, 0.5, 0), 30, 1.4, 0.08);
			tieng(w, dich, TIENG_XUYEN, 1.2, 0.6);
			w.playSound(null, dich.x, dich.y, dich.z, he.tieng(), SoundSource.PLAYERS, 1f, 0.6f);
			for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, new AABB(dich, dich).inflate(BAN_KINH_PHAO),
				x -> GayDon.duoc(p, x) && x.getBoundingBox().distanceToSqr(dich) <= BAN_KINH_PHAO * BAN_KINH_PHAO)) {
				// trả lại nhịp bất tử như trước: pháo tự bắn, không được nuốt mất mũi tên và nhát chém kế tiếp của cả đội
				int cu = e.damageCooldownTime;
				GayDon.don(p, e, dame);
				e.damageCooldownTime = cu;
			}
		});
	}

	// ---------- Đồ dùng ----------

	private static Nong cua(ServerPlayer p) {
		return SO.computeIfAbsent(p.getUUID(), u -> new Nong());
	}

	private static boolean conDung(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Hệ của món đang cầm; chưa ghi hệ thì là tro. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		String ma = o == null ? "" : Json2.chu(o, "he", "");
		return He.cua(ma.isEmpty() ? "tro" : ma);
	}

	private static Vec3 tayPhai(ServerPlayer p) {
		Vec3 nhin = p.getLookAngle();
		return p.getEyePosition().add(nhin.scale(0.9)).add(-nhin.z * 0.3, -0.35, nhin.x * 0.3);
	}

	/** Chớp lửa đầu nòng toả theo hình nón, nhìn là biết đạn ria với tới đâu. */
	private static void loeNon(ServerLevel w, Vec3 mat, Vec3 nhin, He he) {
		Vec3 ngang = new Vec3(-nhin.z, 0, nhin.x);
		ngang = ngang.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : ngang.normalize();
		ParticleOptions bui = new DustParticleOptions(he.rgb(), 1.2f);
		for (int i = -4; i <= 4; i++) {
			Vec3 huong = nhin.add(ngang.scale(i * 0.17)).normalize();
			for (double r = 1.5; r <= TAM_RIA; r += 1.2) hat(w, r < 4 ? ParticleTypes.FLAME : bui, mat.add(huong.scale(r)).add(0, -0.25, 0), 1, 0.05, 0.01);
		}
		hat(w, ParticleTypes.LARGE_SMOKE, mat.add(nhin), 10, 0.2, 0.03);
	}

	private static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int n, double toa, double v) {
		w.sendParticles(h, c.x, c.y, c.z, n, toa, toa, toa, v);
	}

	private static void vong(ServerLevel w, ParticleOptions h, Vec3 c, double r, int n) {
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			hat(w, h, c.add(Math.cos(g) * r, 0, Math.sin(g) * r), 1, 0, 0);
		}
	}

	private static void duong(ServerLevel w, ParticleOptions h, Vec3 a, Vec3 b) {
		int n = Math.clamp((int) (a.distanceTo(b) * 2), 1, 64);
		for (int i = 0; i <= n; i++) hat(w, h, a.lerp(b, (double) i / n), 1, 0, 0);
	}

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
