package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Thương Kỵ: vào, đâm, ra. Đánh đúng đầu mũi giáo thì đau hơn; Đâm Lao lao xuyên và ngắt chiêu boss đang niệm; Vòng Kích mở khoảng trống;
 * Cột Sáng nhảy lên rồi cắm xuống. Không có chiêu nào lên bạn.
 */
public final class VaiThuongKy implements Vai {
	static final String DAM_LAO = "dam_lao", VONG_KICH = "vong_kich";
	/** Đúng Tầm: khoảng cách từ mắt tới mép con bị đánh. */
	static final double TAM_TU = 2.8, TAM_DEN = 4, SAT = 1.5, HE_DUNG = 1.12, HE_SAT = 0.90;
	static final double XA_BO = 8, XA_CUOI = 14, HE_LAO = 1.5, HE_QUET = 1.2, TAM_QUET = 4.5;
	/** Tick choáng của Đâm Lao và tick ghìm chân của Vòng Kích, trên quái thường. */
	static final int CHOANG = 20, KHOANG_TRONG = 30;
	static final double VACH_NGAT = 25, VACH_TAM = 2;
	static final int NHIP_TAM = 4;
	/** Mỗi tick lướt nhiều nhất từng này khối; lớn hơn thì máy người chơi giật. */
	private static final double BUOC = 1.5;
	/** Bề ngang mũi lao tính từ thân con bị đâm. */
	private static final double RONG = 1.4;
	/** Một tick mà đi xa hơn từng này khối là đã bị dịch chuyển chỗ khác, thôi lao. */
	private static final double NHAY_XA = 8;
	/** Máy người chơi báo vị trí về trễ, quét thêm ít tick sau khi đã thôi đẩy. */
	private static final int TRE = 3;
	/** Cột Sáng: tốc độ cắm xuống, và số tick chờ chạm đất nhiều nhất. */
	private static final double ROI = 3;
	private static final int CHO_ROI = 30;
	static final String TIENG_LAO = "item.trident.riptide_1", TIENG_DAM = "item.trident.hit", TIENG_NGAT = "item.shield.break",
		TIENG_QUET = "entity.player.attack.sweep", TIENG_GIO = "entity.breeze.wind_burst", TIENG_VOT = "item.trident.riptide_3",
		TIENG_CAM = "item.mace.smash_ground_heavy", TIENG_SAM = "item.trident.thunder";

	/**
	 * Hệ boss gắn vào đây: cắt chiêu boss đang niệm nếu chiêu ấy có cờ "ngat", trả true khi đã cắt. Chưa gắn thì không ngắt được gì,
	 * boss chỉ choáng một phần tư như mọi khống chế khác.
	 */
	public static volatile BiPredicate<ServerPlayer, LivingEntity> NGAT = (p, boss) -> false;

	/** Trạng thái của một Thương Kỵ. */
	static final class Thuong {
		double vachCho;
		int lucTam = -1000, banDen;

		/** Lấy hết điểm vạch đang chờ. */
		double rut() {
			double v = vachCho;
			vachCho = 0;
			return v;
		}
	}

	/** Số của Cột Sáng theo bậc: hệ số đòn, độ cao nhảy, bán kính cắm. */
	record Cot(double he, double cao, double tam) {}

	private static final Map<UUID, Thuong> SO = new HashMap<>();

	// ---------- Tính toán thuần ----------

	static boolean dungTam(double cach) {
		return cach >= TAM_TU && cach <= TAM_DEN;
	}

	static double heTam(double cach) {
		return dungTam(cach) ? HE_DUNG : cach < SAT ? HE_SAT : 1;
	}

	/** Điểm vạch thêm cho một nhát đúng tầm; quét trúng cả đàn chỉ tính một lần. */
	static double diemTam(Thuong t, double cach, int nay) {
		if (!dungTam(cach) || nay - t.lucTam < NHIP_TAM) return 0;
		t.lucTam = nay;
		return VACH_TAM;
	}

	/** Thời gian khống chế: theo hiệu quả của lượt chiêu, boss chỉ chịu một phần tư. */
	static int thoiGian(int goc, double hieuQua, boolean boss) {
		return Math.max(1, (int) Math.round(goc * Math.clamp(hieuQua, 0.25, 1) * (boss ? 0.25 : 1)));
	}

	/** Boss theo thẻ; lính của boss thì vẫn choáng và đẩy được. */
	static boolean theBoss(Set<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	/** Số tick đẩy để đi hết xa khối mà mỗi tick không quá BUOC. */
	static int soBuoc(double xa) {
		return Math.max(1, (int) Math.ceil(xa / BUOC - 1e-9));
	}

	/** Hướng nhìn ép xuống mặt ngang; nhìn thẳng lên hay xuống thì lấy hướng mặt đang quay. */
	static Vec3 huongNgang(Vec3 nhin, float yaw) {
		double dai = Math.hypot(nhin.x, nhin.z);
		if (dai > 0.05) return new Vec3(nhin.x / dai, 0, nhin.z / dai);
		double goc = Math.toRadians(yaw);
		return new Vec3(-Math.sin(goc), 0, Math.cos(goc));
	}

	/** Đường mũi lao ab có chạm thân (nới thêm RONG) không; tính theo cả khối thân nên boss to, cao không bị lọt. */
	static boolean chamDuong(AABB than, Vec3 a, Vec3 b) {
		AABB k = than.inflate(RONG);
		return k.contains(a) || k.clip(a, b).isPresent();
	}

	static boolean trongVong(double dx, double dz, double rong, double tam) {
		return Math.hypot(dx, dz) - rong / 2 <= tam;
	}

	/** Vận tốc đẩy con quái ở (dx, dz) ra xa người quét, đủ lùi chừng 3 khối. Đứng trùng chỗ thì đẩy về phía trước mặt. */
	static Vec3 vanDay(double dx, double dz, Vec3 truocMat) {
		double dai = Math.hypot(dx, dz);
		Vec3 h = dai > 1e-4 ? new Vec3(dx / dai, 0, dz / dai) : truocMat;
		return new Vec3(h.x * 0.48, 0.3, h.z * 0.48);
	}

	static Cot cot(int bac) {
		return bac < 8 ? new Cot(2, 6, 3) : new Cot(3, 10, 4);
	}

	/** Số tick đi lên khi bật với vận tốc đứng v, theo trọng lực của game. */
	static int tickLenDinh(double v) {
		int n = 0;
		for (double u = v; u > 0 && n < 80; u = (u - 0.08) * 0.98) n++;
		return n;
	}

	static double dinhNhay(double v) {
		double y = 0, u = v;
		for (int i = tickLenDinh(v); i > 0; i--) {
			y += u;
			u = (u - 0.08) * 0.98;
		}
		return y;
	}

	/** Vận tốc đứng cần có để lên tới cao khối. */
	static double vanNhay(double cao) {
		double duoi = 0, tren = 4;
		for (int i = 0; i < 40; i++) {
			double giua = (duoi + tren) / 2;
			if (dinhNhay(giua) < cao) duoi = giua;
			else tren = giua;
		}
		return tren;
	}

	// ---------- Vai ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!conDung(l.p()) || dangBan(l.p())) return false;
		return switch (maChieu) {
			case DAM_LAO -> damLao(l);
			case VONG_KICH -> vongKich(l);
			default -> false;
		};
	}

	private static boolean damLao(Luot l) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		Entity xe = p.getRootVehicle();
		if (xe != p && !(xe instanceof Mob)) {
			Chu.nhanh(p, "Xuống thuyền hay xe rồi mới lao được", ChatFormatting.GRAY);
			return false;
		}
		if (xe.getControllingPassenger() instanceof Player khac && khac != p) {
			Chu.nhanh(p, "Phải là người cầm cương mới lao được", ChatFormatting.GRAY);
			return false;
		}
		double xa = xe != p ? XA_CUOI : XA_BO, dame = l.st(HE_LAO);
		int buoc = soBuoc(xa);
		Vec3 huong = huongNgang(p.getLookAngle(), p.getYRot()), v = huong.scale(xa / buoc);
		Thuong t = cua(p);
		t.banDen = Nhip2.tick() + buoc + TRE;
		He h = he(p);
		day(p, xe, v);
		tieng(w, p.position(), TIENG_LAO, 1, 1.3);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), h.tieng(), SoundSource.PLAYERS, 0.8f, 1.2f);
		Set<UUID> daDam = new HashSet<>();
		Vec3[] truoc = {giua(xe)};
		boolean[] daNgat = {false};
		Nhip2.lap(1, buoc + TRE, i -> {
			if (SO.get(p.getUUID()) != t || !conDung(p) || p.level() != w || p.getRootVehicle() != xe) return false;
			Vec3 nay = giua(xe), mui = nay.add(huong.scale(1.5));
			if (nay.distanceToSqr(truoc[0]) > NHAY_XA * NHAY_XA) return false; // ngọc ender, /tp: không được quét cả quãng nhảy
			p.resetFallDistance();
			xe.resetFallDistance();
			if (i < buoc - 1) day(p, xe, v);
			else if (i == buoc - 1) day(p, xe, v.scale(0.2));
			for (int k = 0; k <= 4; k++) hat(w, h.hat(), truoc[0].lerp(mui, k / 4.0), 2, 0.1, 0.01);
			hat(w, ParticleTypes.CRIT, mui, 6, 0.15, 0.2);
			dam(l, t, truoc[0], mui, dame, daDam, daNgat, h);
			truoc[0] = nay;
			return true;
		});
		return true;
	}

	/** Đâm mọi con chưa trúng nằm dọc đoạn ab: sát thương, choáng, ngắt chiêu boss (mỗi lần lao chỉ tính một lần ngắt). */
	private static void dam(Luot l, Thuong t, Vec3 a, Vec3 b, double dame, Set<UUID> daDam, boolean[] daNgat, He h) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		AABB hop = new AABB(a, b).inflate(RONG + 2);
		for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, hop, x -> chamDuong(x.getBoundingBox(), a, b) && trungDuoc(p, x))) {
			if (!daDam.add(e.getUUID())) continue;
			boolean boss = laBoss(e);
			GayDon.don(p, e, dame);
			hat(w, h.hat(), giua(e), 12, 0.3, 0.05);
			tieng(w, giua(e), TIENG_DAM, 1, 1);
			if (!e.isAlive()) continue;
			ghim(p, e, thoiGian(CHOANG, l.hieuQua(), boss), 9);
			if (!boss || daNgat[0] || !ngat(p, e)) continue;
			daNgat[0] = true;
			t.vachCho += VACH_NGAT;
			tieng(w, giua(e), TIENG_NGAT, 1.5, 1.4);
			hat(w, ParticleTypes.END_ROD, giua(e).add(0, e.getBbHeight() * 0.6, 0), 24, 0.4, 0.15);
			Chu.nhanh(p, "Ngắt được chiêu của boss!", ChatFormatting.GOLD);
			for (ServerPlayer q : l.doi()) Chu.nhanh(q, p.getGameProfile().name() + " vừa ngắt chiêu của boss, dồn đòn đi!", ChatFormatting.GOLD);
		}
	}

	private static boolean ngat(ServerPlayer p, LivingEntity boss) {
		try {
			return NGAT.test(p, boss);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Vai] thuong_ky loi khi ngat chieu boss", e);
			return false;
		}
	}

	private static boolean vongKich(Luot l) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		List<LivingEntity> quanh = quanh(p, TAM_QUET);
		if (quanh.isEmpty()) {
			Chu.nhanh(p, "Quanh bạn chưa có gì để quét", ChatFormatting.GRAY);
			return false;
		}
		He h = he(p);
		double dame = l.st(HE_QUET);
		Vec3 truocMat = huongNgang(p.getLookAngle(), p.getYRot());
		for (LivingEntity e : quanh) {
			boolean boss = laBoss(e);
			GayDon.don(p, e, dame);
			if (!e.isAlive()) continue;
			ghim(p, e, thoiGian(KHOANG_TRONG, l.hieuQua(), boss), 4);
			if (boss) continue;
			e.setDeltaMovement(vanDay(e.getX() - p.getX(), e.getZ() - p.getZ(), truocMat));
			e.syncVelocity = true;
		}
		tieng(w, p.position(), TIENG_QUET, 1.4, 0.6);
		tieng(w, p.position(), TIENG_GIO, 0.8, 1.3);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), h.tieng(), SoundSource.PLAYERS, 0.8f, 0.9f);
		Vec3 c = p.position().add(0, 1, 0);
		for (int i = 0; i < 8; i++) hat(w, ParticleTypes.SWEEP_ATTACK, c.add(Math.cos(Math.PI * i / 4) * 2.2, 0, Math.sin(Math.PI * i / 4) * 2.2), 1, 0, 0);
		// vòng loang ra tới mép tầm quét để thấy chiêu với tới đâu
		Nhip2.lap(1, 3, k -> {
			vong(w, h.hat(), c.add(0, -0.6, 0), TAM_QUET * (k + 1) / 3, 16 + 10 * k);
			return true;
		});
		return true;
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!conDung(p) || dangBan(p)) return false;
		ServerLevel w = p.level();
		Cot c = cot(l.bac());
		int trong = 0;
		while (trong < c.cao() && w.noCollision(p, p.getBoundingBox().move(0, trong + 1, 0))) trong++;
		if (trong < 2) {
			Chu.nhanh(p, "Trần thấp quá, ra chỗ thoáng rồi hãy dựng Cột Sáng", ChatFormatting.GRAY);
			return false;
		}
		if (p.isPassenger()) p.stopRiding();
		double v = vanNhay(trong), dame = l.st(c.he());
		int len = tickLenDinh(v), nay = Nhip2.tick();
		Thuong t = cua(p);
		t.banDen = nay + len + CHO_ROI;
		He h = he(p);
		mien(p);
		day(p, p, new Vec3(0, v, 0));
		tieng(w, p.position(), TIENG_VOT, 1.3, 1);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), h.tieng(), SoundSource.PLAYERS, 1, 0.8f);
		vong(w, h.hat(), p.position(), c.tam(), 32);
		boolean[] daBay = {false}; // mạng trễ thì lúc đầu server còn thấy người đứng dưới đất
		Nhip2.lap(1, len + CHO_ROI, i -> {
			if (SO.get(p.getUUID()) != t || !conDung(p) || p.level() != w) return false;
			mien(p);
			p.resetFallDistance();
			hat(w, h.hat(), giua(p), 6, 0.25, 0.01);
			hat(w, ParticleTypes.END_ROD, p.position(), 3, 0.1, 0.01);
			if (i == len) day(p, p, new Vec3(0, -ROI, 0));
			daBay[0] |= !p.onGround();
			if (i <= len + 1 || !(daBay[0] && p.onGround()) && i < len + CHO_ROI - 1) return true;
			cam(p, w, c, dame, h);
			t.banDen = 0;
			return false;
		});
		return true;
	}

	/** Chạm đất: cột sáng dựng lên và đánh mọi con trong vòng. */
	private static void cam(ServerPlayer p, ServerLevel w, Cot c, double dame, He h) {
		Vec3 dat = p.position();
		for (LivingEntity e : quanh(p, c.tam())) {
			GayDon.don(p, e, dame);
			hat(w, h.hat(), giua(e), 10, 0.3, 0.05);
		}
		tieng(w, dat, TIENG_CAM, 1.5, 0.8);
		tieng(w, dat, TIENG_SAM, 1, 1.2);
		w.playSound(null, dat.x, dat.y, dat.z, h.tieng(), SoundSource.PLAYERS, 1, 0.6f);
		vong(w, h.hat(), dat, c.tam(), 40);
		vong(w, ParticleTypes.END_ROD, dat, c.tam() / 2, 20);
		Nhip2.lap(2, 8, k -> {
			for (int i = 0; i < 10; i++) hat(w, ParticleTypes.END_ROD, dat.add(0, i + k * 0.12, 0), 2, 0.25, 0.01);
			hat(w, h.hat(), dat.add(0, 1 + k, 0), 8, 0.6, 0.03);
			return true;
		});
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = l.p();
		Thuong t = cua(p);
		if (s.getDirectEntity() != p) return t.rut();
		double cach = cach(p, nan), diem = diemTam(t, cach, Nhip2.tick());
		if (diem > 0) {
			hat(p.level(), he(p).hat(), giua(nan), 6, 0.2, 0.04);
			hat(p.level(), ParticleTypes.END_ROD, giua(nan), 5, 0.15, 0.08);
		} else if (cach < SAT) hat(p.level(), ParticleTypes.SMOKE, giua(nan), 6, 0.2, 0.01); // dí sát: khói xịt thay cho tia sáng
		return diem + t.rut();
	}

	@Override
	public double biDanh(Luot l, LivingEntity ke, float st, boolean chan) {
		Thuong t = SO.get(l.p().getUUID());
		return t == null ? 0 : t.rut();
	}

	/** Đúng Tầm chỉ tính cho nhát tự tay đâm chém, không tính đòn chiêu và giáo ném. */
	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		if (!d.nguoiDanh() || d.tuChieu() || d.nguon().getDirectEntity() != p) return 1;
		return heTam(cach(p, d.doi()));
	}

	@Override
	public void roi(ServerPlayer p) {
		SO.remove(p.getUUID());
	}

	// ---------- Đồ dùng ----------

	private static Thuong cua(ServerPlayer p) {
		return SO.computeIfAbsent(p.getUUID(), u -> new Thuong());
	}

	private static boolean dangBan(ServerPlayer p) {
		Thuong t = SO.get(p.getUUID());
		if (t == null || Nhip2.tick() >= t.banDen) return false;
		Chu.nhanh(p, "Đang dở chiêu trước, đợi một nhịp", ChatFormatting.GRAY);
		return true;
	}

	private static boolean conDung(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || e.getType() == EntityTypes.WARDEN || theBoss(e.entityTags());
	}

	private static double cach(ServerPlayer p, LivingEntity e) {
		return Math.sqrt(e.getBoundingBox().distanceToSqr(p.getEyePosition()));
	}

	/** Mục tiêu đánh được trong vòng tròn bán kính tam quanh chân người. */
	private static List<LivingEntity> quanh(ServerPlayer p, double tam) {
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(tam + 1, 2, tam + 1),
			e -> trongVong(e.getX() - p.getX(), e.getZ() - p.getZ(), e.getBbWidth(), tam) && trungDuoc(p, e));
	}

	/** Đánh được, không phải con đang cưỡi, và không bị tường che. */
	private static boolean trungDuoc(ServerPlayer p, LivingEntity e) {
		return GayDon.duoc(p, e) && e.getRootVehicle() != p.getRootVehicle() && p.hasLineOfSight(e);
	}

	private static void ghim(ServerPlayer p, LivingEntity e, int tick, int capCham) {
		e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, tick, capCham, false, false), p);
		e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, tick, 1, false, false), p);
		e.stopUsingItem();
		if (e instanceof Mob m) m.getNavigation().stop();
	}

	/** Lúc bay không ăn đòn nào; hiệu ứng ngắn nên tự hết ngay sau khi chạm đất. */
	private static void mien(ServerPlayer p) {
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 10, 4, false, false));
	}

	/** Đẩy người, hoặc con thú đang cưỡi: cả hai do máy người chơi điều khiển nên phải gửi gói riêng. */
	private static void day(ServerPlayer p, Entity vat, Vec3 v) {
		vat.setDeltaMovement(v);
		if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(vat.getId(), v));
	}

	/** Hệ của món đang cầm; chưa ghi hệ thì là tro. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		String ma = o == null ? "" : Json2.chu(o, "he", "");
		return He.cua(ma.isEmpty() ? "tro" : ma);
	}

	private static Vec3 giua(Entity e) {
		return e.position().add(0, e.getBbHeight() / 2, 0);
	}

	private static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int n, double toa, double v) {
		w.sendParticles(h, c.x, c.y, c.z, n, toa, toa, toa, v);
	}

	private static void vong(ServerLevel w, ParticleOptions h, Vec3 c, double r, int n) {
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			hat(w, h, c.add(Math.cos(g) * r, 0.15, Math.sin(g) * r), 1, 0, 0);
		}
	}

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
