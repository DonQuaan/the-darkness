package dq2vai;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tiễn Thủ: giữ Nhịp Thở bằng tên bắn tay trúng liên tiếp, Mũi Xuyên đi qua cả hàng, Mưa Nỏ tự nhả tên, Sao Mai Mọc trút tên xuống vùng đã đánh dấu.
 * Tên của chiêu là tia tính ngay chứ không sinh mũi tên thật, nên cung và nỏ mượn từ mod khác đều ra chiêu như nhau.
 * Với đội: kẻ trúng chiêu lộ sáng cho mọi người thấy, Sao Mai Mọc còn ghim chân đàn quái (boss một phần tư thời gian).
 */
public final class VaiTienThu implements Vai {
	static final String MA = "tien_thu", MUI_XUYEN = "mui_xuyen", MUA_NO = "mua_no";
	static final int CHUOI_TRAN = 5;
	static final double MOI_CHUOI = 0.03;
	static final double XUYEN = 1.9, XUYEN_YEU = 1.4;
	/** Từ phần này của chiều cao trở lên là đầu. */
	static final double DAU = 0.7;
	static final int DIEM_DAU = 3;
	static final int SO_MUI_NO = 12, CACH_NO = 5;
	static final double HE_NO = 0.45;
	static final int CHO_SAO = 30, GHIM = 60, LO_SAO = 160, LO_XUYEN = 120;
	/** Tầm của chiêu; mỗi lần quét thực thể không quá tầm này. */
	private static final double TAM = 16, KHUC = 8;
	private static final int NHO_MUC = 200, THEO_TEN = 200, MAU_SAO = 0xFFE08A;

	/** Trạng thái của một Tiễn Thủ. */
	private static final class Cung {
		final ChuoiTen ten = new ChuoiTen();
		@Nullable LivingEntity muc;
		int mucLuc, muaToi;
	}

	private static final Map<UUID, Cung> CUNG = new HashMap<>();
	private static boolean daNghe;

	// ---------- Tính toán thuần ----------

	/**
	 * Nhịp Thở: các mũi đang bay gom theo lúc bắn. Một phát (kể cả chùm nhiều mũi) trúng thì thêm một nấc,
	 * cả chùm cắm đất hết mà không mũi nào trúng thì mất chuỗi. Mũi biến mất không rõ lý do thì không tính.
	 */
	static final class ChuoiTen {
		private static final class Phat {
			final int luc;
			int con;
			boolean trung;

			Phat(int luc) {
				this.luc = luc;
			}
		}

		private final Map<UUID, Phat> bay = new HashMap<>();
		private Phat moi;
		private int chuoi;

		int chuoi() {
			return chuoi;
		}

		void ban(UUID ten, int nay) {
			if (moi == null || moi.luc != nay) moi = new Phat(nay);
			moi.con++;
			bay.put(ten, moi);
		}

		/** true khi phát này vừa được tính trúng lần đầu. */
		boolean trung(UUID ten) {
			Phat f = bay.get(ten);
			if (f == null || f.trung) return false;
			f.trung = true;
			chuoi = Math.min(CHUOI_TRAN, chuoi + 1);
			return true;
		}

		/** Mũi cắm xuống khối; trả số nấc vừa mất. */
		int catDat(UUID ten) {
			Phat f = bay.remove(ten);
			if (f == null || --f.con > 0 || f.trung) return 0;
			int mat = chuoi;
			chuoi = 0;
			return mat;
		}

		void bo(UUID ten) {
			Phat f = bay.remove(ten);
			if (f != null) f.con--;
		}

		int dangBay() {
			return bay.size();
		}
	}

	static double heNhip(int chuoi) {
		return 1 + MOI_CHUOI * Math.clamp(chuoi, 0, CHUOI_TRAN);
	}

	static boolean diemYeu(double y, double chan, double cao) {
		return cao > 0 && y >= chan + cao * DAU;
	}

	static double heXuyen(boolean yeu) {
		return yeu ? XUYEN * XUYEN_YEU : XUYEN;
	}

	static int soMuiSao(int bac) {
		return bac < 8 ? 6 : 10;
	}

	/** Đòn của một mũi Sao Mai: cả đợt cộng lại 350 %, bản yếu 210 %. */
	static double heMuiSao(int bac) {
		return (bac < 8 ? 2.1 : 3.5) / soMuiSao(bac);
	}

	static double banKinhSao(int bac) {
		return bac < 8 ? 5 : 8;
	}

	static int khongChe(int tick, boolean boss) {
		return boss ? tick / 4 : tick;
	}

	/** Mũi tên đổi hẳn hướng ngang là đã dội vào ai đó, khác với cắm đất. */
	static boolean doiHuong(double x1, double z1, double x2, double z2) {
		return x1 * x2 + z1 * z2 < 0;
	}

	static boolean laBoss(Collection<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	// ---------- Vai ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		nghe();
		if (!conCam(l.p())) return false;
		return switch (maChieu) {
			case MUI_XUYEN -> muiXuyen(l);
			case MUA_NO -> muaNo(l);
			default -> false;
		};
	}

	private static boolean muiXuyen(Luot l) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		He h = he(p);
		Vec3 a = p.getEyePosition(), b = diemNham(p);
		int so = 0, dau = 0;
		for (LivingEntity e : trenDuong(p, a, b)) {
			boolean yeu = diemYeu(choTrung(e, a, b).y, e.getY(), e.getBbHeight());
			if (!GayDon.don(p, e, l.st(heXuyen(yeu)))) continue;
			so++;
			if (yeu) dau++;
			if (e.isAlive()) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, LO_XUYEN, 0, false, false), p);
			hat(w, h.hat(), giua(e), 14, 0.35, 0.08);
		}
		duong(w, new DustParticleOptions(MAU_SAO, 1.5f), a, b, 2.5);
		duong(w, h.hat(), a, b, 1);
		tieng(w, a, "item.trident.throw", 1, 1.4);
		tieng(w, a, "item.crossbow.shoot", 1, 0.6);
		w.playSound(null, a.x, a.y, a.z, h.tieng(), SoundSource.PLAYERS, 0.6f, 1.3f);
		if (so == 0) Chu.nhanh(p, "Mũi Xuyên không trúng ai", ChatFormatting.GRAY);
		else Chu.nhanh(p, "Mũi Xuyên xuyên " + so + " mục tiêu" + (dau > 0 ? ", " + dau + " trúng đầu" : ""), ChatFormatting.GOLD);
		return true;
	}

	private static boolean muaNo(Luot l) {
		ServerPlayer p = l.p();
		UUID u = p.getUUID();
		Cung c = cung(p);
		int nay = Nhip2.tick();
		if (c.muaToi > nay) return false;
		c.muaToi = nay + SO_MUI_NO * CACH_NO;
		double dame = l.st(HE_NO);
		muiNo(p, dame, 0);
		Nhip2.lap(CACH_NO, SO_MUI_NO - 1, i -> {
			if (CUNG.get(u) != c || !conCam(p)) {
				c.muaToi = 0;
				return false;
			}
			muiNo(p, dame, i + 1);
			return true;
		});
		Chu.nhanh(p, "Mưa Nỏ: cứ ngắm, tên tự nhả", ChatFormatting.AQUA);
		return true;
	}

	/** Một mũi của Mưa Nỏ theo hướng đang ngắm, dừng ở kẻ địch đầu tiên. */
	private static void muiNo(ServerPlayer p, double dame, int i) {
		ServerLevel w = p.level();
		He h = he(p);
		Vec3 a = p.getEyePosition(), b = diemNham(p);
		List<LivingEntity> ds = trenDuong(p, a, b);
		if (!ds.isEmpty()) {
			LivingEntity e = ds.getFirst();
			b = choTrung(e, a, b);
			GayDon.don(p, e, dame);
			hat(w, h.hat(), b, 6, 0.15, 0.05);
		}
		duong(w, new DustParticleOptions(MAU_SAO, 0.7f), a.add(0, -0.25, 0), b, 1.5);
		tieng(w, a, "item.crossbow.shoot", 0.7, 1.2 + 0.06 * i);
	}

	@Override
	public boolean tuyetKy(Luot l) {
		nghe();
		ServerPlayer p = l.p();
		if (!conCam(p)) return false;
		Cung c = cung(p);
		LivingEntity muc = chonMuc(p, c);
		if (muc == null) {
			Chu.nhanh(p, "Chưa có kẻ địch nào để Sao Mai rơi xuống", ChatFormatting.GRAY);
			return false;
		}
		ServerLevel w = p.level();
		UUID u = p.getUUID();
		He h = he(p);
		Vec3 tam = muc.position();
		double r = banKinhSao(l.bac()), dame = l.st(heMuiSao(l.bac()));
		int so = soMuiSao(l.bac());
		for (LivingEntity e : trongVung(p, tam, r)) {
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, LO_SAO, 0, false, false), p);
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, khongChe(GHIM, boss(e)), 1, false, true), p);
		}
		tieng(w, tam, "block.beacon.power_select", 1.4, 1.6);
		w.playSound(null, tam.x, tam.y, tam.z, h.tieng(), SoundSource.PLAYERS, 0.8f, 0.7f);
		// báo trước: vành sáng và ngôi sao trên đầu vùng trong một giây rưỡi
		ParticleOptions sao = new DustParticleOptions(MAU_SAO, 1.6f);
		vong(w, sao, tam, r);
		Nhip2.lap(5, CHO_SAO / 5, k -> {
			if (CUNG.get(u) != c || p.level() != w || !conDung(p)) return false;
			vong(w, sao, tam, r);
			hat(w, ParticleTypes.END_ROD, tam.add(0, 8, 0), 6 + 2 * k, 0.25, 0.02);
			tieng(w, tam, "block.note_block.bell", 1, 1 + 0.15 * k);
			return true;
		});
		Nhip2.sau(CHO_SAO, () -> Nhip2.lap(2, so, i -> {
			if (CUNG.get(u) != c || p.level() != w || !conDung(p)) return false;
			List<LivingEntity> ds = trongVung(p, tam, r);
			LivingEntity e = ds.isEmpty() ? null : ds.get(i % ds.size());
			double g = w.getRandom().nextDouble() * Math.PI * 2, xa = Math.sqrt(w.getRandom().nextDouble()) * r;
			Vec3 toi = e == null ? tam.add(Math.cos(g) * xa, 0.2, Math.sin(g) * xa) : giua(e);
			Vec3 tu = toi.add(Math.cos(g) * 1.5, 8, Math.sin(g) * 1.5);
			duong(w, sao, tu, toi, 0);
			duong(w, h.hat(), tu, toi, 0);
			hat(w, h.hat(), toi, 8, 0.3, 0.1);
			tieng(w, toi, "entity.firework_rocket.blast", 0.8, 1.3 + 0.05 * i);
			if (e != null) GayDon.don(p, e, dame);
			return true;
		}));
		Chu.nhanh(p, "Sao Mai đã đánh dấu, tên sắp trút xuống", ChatFormatting.GOLD);
		return true;
	}

	/** Kẻ vừa trúng tên còn ở gần; không có thì kẻ địch to nhất trong tầm mắt. Tuyệt kỹ bấm lúc đang ngước lên nên không lấy theo hướng nhìn. */
	private static @Nullable LivingEntity chonMuc(ServerPlayer p, Cung c) {
		LivingEntity m = c.muc;
		if (m != null && Nhip2.tick() - c.mucLuc <= NHO_MUC && GayDon.duoc(p, m) && m.distanceToSqr(p) <= 4 * TAM * TAM) return m;
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM), e -> GayDon.duoc(p, e) && p.hasLineOfSight(e))
			.stream().max(Comparator.comparingDouble((LivingEntity e) -> e.getMaxHealth())).orElse(null);
	}

	/** Đang là vai này thì nghe mũi tên, để lần bắn sau được tính Nhịp Thở. */
	@Override
	public void nhip(Luot l) {
		nghe();
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		if (!d.nguoiDanh()) return 1;
		Cung c = cung(p);
		double he = heNhip(c.ten.chuoi()); // mũi này ăn chuỗi đã có, trúng rồi mới lên nấc
		// Sao Mai rơi quanh kẻ vừa bị bắn hay trúng chiêu; nhát đập tay và thú nuôi cắn thì không tính
		if (d.tuChieu() || d.nguon().getDirectEntity() instanceof AbstractArrow) {
			c.muc = d.doi();
			c.mucLuc = Nhip2.tick();
		}
		if (d.nguon().getDirectEntity() instanceof AbstractArrow a && c.ten.trung(a.getUUID())) nhipLen(p, c.ten.chuoi());
		return he;
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		if (!(s.getDirectEntity() instanceof AbstractArrow a) || a instanceof ThrownTrident) return 0;
		Vec3 v = a.getDeltaMovement(), o = a.position();
		Vec3 cho = nan.getBoundingBox().inflate(0.3).clip(o.subtract(v.scale(2)), o.add(v.scale(2))).orElse(o);
		if (!diemYeu(cho.y, nan.getY(), nan.getBbHeight())) return 0;
		Chu.nhanh(l.p(), "Trúng đầu!", ChatFormatting.GOLD);
		hat(l.p().level(), new DustParticleOptions(MAU_SAO, 1.2f), cho, 10, 0.2, 0);
		return DIEM_DAU;
	}

	@Override
	public void roi(ServerPlayer p) {
		CUNG.remove(p.getUUID());
	}

	// ---------- Theo mũi tên bắn tay ----------

	/** Đăng ký muộn: chỉ khi có người thật sự dùng vai này. */
	private static void nghe() {
		if (daNghe) return;
		daNghe = true;
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			try {
				theoTen(e);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[Vai] tien_thu: loi khi theo mui ten", x);
			}
		});
		ServerPlayerEvents.LEAVE.register(p -> CUNG.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> CUNG.clear());
	}

	private static void theoTen(Entity e) {
		if (!(e instanceof AbstractArrow a) || a instanceof ThrownTrident || a.tickCount > 0 || !(a.getOwner() instanceof ServerPlayer p) || !conCam(p)) return;
		Vec3 dau = a.getDeltaMovement();
		if (dau.lengthSqr() < 0.01) return; // tên cũ nạp lại cùng khúc đất
		Cung c = cung(p);
		UUID u = p.getUUID(), ten = a.getUUID();
		c.ten.ban(ten, Nhip2.tick());
		Vec3[] truoc = {dau};
		Nhip2.lap(1, THEO_TEN, i -> {
			if (CUNG.get(u) != c) return false;
			Vec3 v = a.getDeltaMovement();
			if (a.isRemoved() || i == THEO_TEN - 1 || doiHuong(truoc[0].x, truoc[0].z, v.x, v.z)) {
				c.ten.bo(ten);
				return false;
			}
			if (a.shakeTime > 0 || v.lengthSqr() < 1e-6) {
				if (c.ten.catDat(ten) >= 2) Chu.nhanh(p, "Trượt, mất Nhịp Thở", ChatFormatting.GRAY);
				return false;
			}
			truoc[0] = v;
			return true;
		});
	}

	private static void nhipLen(ServerPlayer p, int chuoi) {
		if (p.connection == null) return;
		p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.4f,
			0.9f + 0.15f * chuoi, p.getRandom().nextLong()));
		if (chuoi == CHUOI_TRAN) Chu.nhanh(p, "Nhịp Thở đầy: đau thêm 15 %", ChatFormatting.AQUA);
	}

	// ---------- Đồ dùng ----------

	private static Cung cung(ServerPlayer p) {
		return CUNG.computeIfAbsent(p.getUUID(), u -> new Cung());
	}

	private static boolean conCam(ServerPlayer p) {
		DqVai.Cam c = DqVai.cam(p);
		return c != null && c.vai().equals(MA);
	}

	/** Tên trút chậm phải hỏi lại: người đang gục vẫn isAlive nhưng không còn đánh được. */
	private static boolean conDung(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Cuối đường ngắm: chạm khối đầu tiên, không thì hết tầm. */
	private static Vec3 diemNham(ServerPlayer p) {
		Vec3 a = p.getEyePosition(), b = a.add(p.getLookAngle().scale(TAM));
		HitResult h = p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return h.getType() == HitResult.Type.MISS ? b : h.getLocation();
	}

	/** Kẻ địch nằm trên đoạn a tới b, gần trước. Quét từng khúc ngắn để mỗi hộp quét đều nhỏ. */
	private static List<LivingEntity> trenDuong(ServerPlayer p, Vec3 a, Vec3 b) {
		double dai = a.distanceTo(b);
		Set<LivingEntity> ra = new LinkedHashSet<>();
		for (double t = 0; t < dai; t += KHUC) {
			AABB hop = new AABB(a.lerp(b, t / dai), a.lerp(b, Math.min(1, (t + KHUC) / dai))).inflate(1);
			ra.addAll(p.level().getEntitiesOfClass(LivingEntity.class, hop, e -> {
				AABB than = e.getBoundingBox().inflate(0.35);
				return GayDon.duoc(p, e) && (than.contains(a) || than.clip(a, b).isPresent());
			}));
		}
		List<LivingEntity> ds = new ArrayList<>(ra);
		ds.sort(Comparator.comparingDouble(e -> e.distanceToSqr(a)));
		return ds;
	}

	private static Vec3 choTrung(LivingEntity e, Vec3 a, Vec3 b) {
		return e.getBoundingBox().inflate(0.35).clip(a, b).orElse(a);
	}

	/** Kẻ địch trong vùng tròn, con nhiều máu trước để boss nhận phần tên dư. */
	private static List<LivingEntity> trongVung(ServerPlayer p, Vec3 tam, double r) {
		List<LivingEntity> ds = new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class, new AABB(tam, tam).inflate(r, 6, r),
			e -> GayDon.duoc(p, e) && Math.hypot(e.getX() - tam.x, e.getZ() - tam.z) <= r));
		ds.sort(Comparator.comparingDouble((LivingEntity e) -> -e.getMaxHealth()).thenComparing(Entity::getUUID));
		return ds;
	}

	private static boolean boss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || e.getType() == EntityTypes.WARDEN || laBoss(e.entityTags());
	}

	/** Hệ của món đang cầm; chưa ghi hệ thì là tro. */
	private static He he(ServerPlayer p) {
		var o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		return He.cua(o == null ? "tro" : Json2.chu(o, "he", "tro"));
	}

	private static Vec3 giua(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	private static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int n, double toa, double v) {
		w.sendParticles(h, c.x, c.y, c.z, n, toa, toa, toa, v);
	}

	/** Vệt hạt từ a tới b, chừa đoạn đầu cho khỏi che mắt người bắn. */
	private static void duong(ServerLevel w, ParticleOptions h, Vec3 a, Vec3 b, double chua) {
		double dai = a.distanceTo(b);
		int n = Math.clamp((int) (dai * 1.5), 2, 24);
		for (int i = 0; i <= n; i++) {
			if (dai * i / n >= chua) hat(w, h, a.lerp(b, (double) i / n), 1, 0, 0);
		}
	}

	private static void vong(ServerLevel w, ParticleOptions h, Vec3 c, double r) {
		int n = (int) (r * 6);
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			hat(w, h, c.add(Math.cos(g) * r, 0.15, Math.sin(g) * r), 1, 0, 0);
		}
	}

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
