package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ảnh Sát: đánh sau lưng thì đau, đánh trực diện thì yếu. Tan Vào Đêm làm quái thường mất dấu để vòng ra sau, Kết Liễu dứt điểm mục tiêu
 * sắp gục, Bảy Bước nhảy lần lượt ra sau lưng cả đám. Đội cần vai này lúc boss còn ít máu và đang quay mặt về người đỡ đòn.
 */
public final class VaiAnhSat implements Vai {
	static final String TAN = "tan_vao_dem", KET_LIEU = "ket_lieu";
	static final double LUNG = 1.22, TRUC_DIEN = 0.92, THEM_KE = 0.60, TRAN_HE = 1.6;
	static final double NGUONG = 0.20, PHAN_KET_LIEU = 2.0, PHAN_KET_LIEU_BOSS = 1.4, PHAN_BUOC = 0.80;
	static final double TAM_KET_LIEU = 5, TAM_BUOC = 14, TAM_QUEN = 16;
	static final int QUEN = 60, SONG_KE = 120, NHIP_BUOC = 3, CACH_LUNG = 8, BUOC_YEU = 4, BUOC_DU = 7, NHAT_BOSS_YEU = 2, NHAT_BOSS = 4;
	static final double VACH_LUNG = 4, VACH_HA = 15;

	/** Trạng thái một người chơi; các mốc tính bằng Nhip2.tick(). */
	static final class Nguoi {
		int keDen;
		double keHq;
		/** Đòn đã ăn phần cộng: game tính lại cùng đòn ấy (cùng tick, cùng mục tiêu) thì vẫn ra một số. */
		int keLuc = -1;
		@Nullable UUID keMuc;
		int lungLuc = Integer.MIN_VALUE / 2;
		/** Số thứ tự chuỗi Bảy Bước và Tan Vào Đêm đang chạy; chuỗi cũ tự dừng. */
		int buoc, tan;
		/** Đang ra đòn của Bảy Bước: hạ quái lúc này không cộng vạch, kẻo tuyệt kỹ tự nạp lại cho chính nó. */
		boolean dangBuoc;
		double vachCho;
	}

	private static final Map<UUID, Nguoi> SO = new HashMap<>();
	private static boolean daMoc;

	public VaiAnhSat() {
		moc();
	}

	private static synchronized void moc() {
		if (daMoc) return;
		daMoc = true;
		Nhip2.HA_QUAI.add(VaiAnhSat::haQuai);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> SO.clear());
	}

	// ---------- Phép tính ----------
	/** Người đánh đứng phía nào của mục tiêu quay theo yaw: 1 sau lưng (cung 120 độ), -1 trực diện (cung 120 độ), 0 bên hông. */
	static int phia(float yaw, double dx, double dz) {
		double dai = Math.sqrt(dx * dx + dz * dz);
		if (!(dai > 1e-3)) return 0;
		double a = Math.toRadians(yaw);
		double cos = (-Math.sin(a) * dx + Math.cos(a) * dz) / dai;
		return cos <= -0.5 + 1e-9 ? 1 : cos >= 0.5 - 1e-9 ? -1 : 0;
	}

	/** Hệ số của một đòn: phía đứng nhân phần "đòn kế", không quá trần của khung. */
	static double heGay(int phia, double themKe) {
		double v = phia > 0 ? LUNG : phia < 0 ? TRUC_DIEN : 1;
		return Math.min(TRAN_HE, v * (1 + Math.max(0, themKe)));
	}

	/** Phần cộng của Tan Vào Đêm cho đòn này (0 khi không còn), dùng xong là hết. */
	static double anKe(Nguoi n, int nay, UUID muc) {
		boolean cungDon = n.keLuc == nay && muc.equals(n.keMuc);
		if (!cungDon) {
			if (nay >= n.keDen) return 0;
			n.keDen = 0;
			n.keLuc = nay;
			n.keMuc = muc;
		}
		return THEM_KE * Math.clamp(n.keHq, 0, 1);
	}

	static boolean sapGuc(double mau, double toiDa) {
		return mau > 0 && toiDa > 0 && mau < NGUONG * toiDa;
	}

	static double phanKetLieu(boolean boss) {
		return boss ? PHAN_KET_LIEU_BOSS : PHAN_KET_LIEU;
	}

	static int soBuoc(int bac) {
		return bac >= SoVai.BAC_TUYET_KY_DU ? BUOC_DU : BUOC_YEU;
	}

	/** Số nhát chém thêm vào boss khi còn thừa bước: boss nhận tổng 4 nhát (dưới bậc VIII là 2), cả chuỗi không quá số bước. */
	static int nhatThem(int soMuc, int bac) {
		int tong = bac >= SoVai.BAC_TUYET_KY_DU ? NHAT_BOSS : NHAT_BOSS_YEU;
		return Math.clamp(soBuoc(bac) - soMuc, 0, tong - 1);
	}

	/** Góc lệch thử lần lượt khi tới sau lưng một con lần thứ lan (từ 0): lần đầu thẳng lưng, các lần sau đổi bên trái, phải. */
	static double[] thuLech(int lan) {
		return switch (lan % 3) {
			case 1 -> new double[] {35, -35, 0};
			case 2 -> new double[] {-35, 35, 0};
			default -> new double[] {0, 35, -35};
		};
	}

	/** Độ lệch {dx, dz} của chỗ đứng sau lưng mục tiêu quay theo yaw; lech xoay chỗ ấy sang hai bên. */
	static double[] choSau(float yaw, double cach, double lech) {
		double a = Math.toRadians(yaw + 180 + lech);
		return new double[] {-Math.sin(a) * cach, Math.cos(a) * cach};
	}

	/** Thứ tự nhảy: từ chỗ đang đứng tới mục tiêu gần nhất, rồi từ đó tới con gần nhất còn lại. Mỗi vị trí là {x, y, z}. */
	static List<Integer> thuTu(double[] tu, List<double[]> cho) {
		List<Integer> ra = new ArrayList<>(), con = new ArrayList<>();
		for (int i = 0; i < cho.size(); i++) con.add(i);
		double[] o = tu;
		while (!con.isEmpty()) {
			double[] tai = o;
			Integer gan = con.stream().min(Comparator.comparingDouble(i -> cach2(tai, cho.get(i)))).orElseThrow();
			con.remove(gan);
			ra.add(gan);
			o = cho.get(gan);
		}
		return ra;
	}

	private static double cach2(double[] a, double[] b) {
		double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
		return x * x + y * y + z * z;
	}

	/** Điểm chọn mục tiêu: gần tâm ngắm trước, rồi mới tới gần người. Âm là không ngắm tới. */
	static double diemNgam(double cos, double cach, double tam) {
		return cos < 0.6 || cach > tam ? -1 : cos * 3 - cach / tam;
	}

	/** Tia ngắm chạm thân (ngamCach từ 0) thì hơn mọi con chỉ nằm gần tâm ngắm; không chạm mới xét góc tới tâm thân. */
	static double diemNgam(double ngamCach, double cos, double cach, double tam) {
		return ngamCach >= 0 && ngamCach <= tam ? 10 - ngamCach / tam : diemNgam(cos, cach, tam);
	}

	static double vachThem(double dang, double them) {
		return Math.clamp(dang + Math.max(0, them), 0, SoVai.VACH_DAY);
	}

	/** Boss theo thẻ: thân boss, boss raid, hung thần, con phải giữ. Lính của boss vẫn là quái thường. */
	static boolean laBoss(Collection<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || laBoss(e.entityTags());
	}

	private static int phia(LivingEntity e, ServerPlayer p) {
		return phia(e.yBodyRot, p.getX() - e.getX(), p.getZ() - e.getZ());
	}

	// ---------- Nội tại, vạch ----------
	/** Sau Gáy. Chỉ tính đòn của chính người này: thú nuôi và gai trên giáp không ăn phần sau lưng, cũng không tiêu "đòn kế". */
	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		if (!d.nguoiDanh() || d.nguon().getEntity() != p || d.nguon().is(DamageTypes.THORNS)) return 1;
		Nguoi n = SO.get(p.getUUID());
		return heGay(phia(d.doi(), p), n == null ? 0 : anKe(n, Nhip2.tick(), d.doi().getUUID()));
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = l.p();
		if (nan == null || st <= 0) return 0;
		Nguoi n = cua(p);
		double v = rutVach(n);
		int nay = Nhip2.tick();
		if (s.getEntity() == p && nay - n.lungLuc >= CACH_LUNG && phia(nan, p) > 0) {
			n.lungLuc = nay;
			v += VACH_LUNG;
			ServerLevel w = p.level();
			Vec3 c = nan.getBoundingBox().getCenter();
			hat(w, heCua(p).hat(), c, 6, 0.2, 0.05);
			hat(w, ParticleTypes.CRIT, c, 6, 0.2, 0.2);
			am(w, c, SoundEvents.PLAYER_ATTACK_CRIT, 0.6, 1.5);
		}
		return v;
	}

	@Override
	public double biDanh(Luot l, LivingEntity ke, float st, boolean chan) {
		Nguoi n = SO.get(l.p().getUUID());
		return n == null ? 0 : rutVach(n);
	}

	private static double rutVach(Nguoi n) {
		double v = n.vachCho;
		n.vachCho = 0;
		return v;
	}

	/** Đòn hạ gục không đi qua danhTrung nên điểm kết liễu gom ở đây, trả vào lần đánh hay bị đánh kế tiếp. */
	private static void haQuai(ServerPlayer p, LivingEntity e, DamageSource s) {
		Nguoi n = SO.get(p.getUUID());
		if (n == null || n.dangBuoc || s.getEntity() != p || !(e instanceof Enemy || laBoss(e))) return;
		if ("anh_sat".equals(Mon2.vai(p.getMainHandItem()))) n.vachCho = vachThem(n.vachCho, VACH_HA);
	}

	/** Đánh dấu con nào đã đủ thấp máu để Kết Liễu, và nhắc mình đang còn "đòn kế". */
	@Override
	public void nhip(Luot l) {
		ServerPlayer p = l.p();
		Nguoi n = cua(p);
		if (!duocRa(p)) return;
		ServerLevel w = p.level();
		if (Nhip2.tick() < n.keDen) hat(w, ParticleTypes.SMOKE, p.position().add(0, 0.9, 0), 6, 0.25, 0.01);
		if (l.nhanh().equals("a")) return;
		He he = null;
		int ve = 0;
		for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_QUEN), x -> GayDon.duoc(p, x) && sapGuc(x.getHealth(), x.getMaxHealth()))) {
			if (++ve > 6) break;
			if (he == null) he = heCua(p);
			Vec3 dinh = e.position().add(0, e.getBbHeight() + 0.4, 0);
			hat(w, bui(he, 1.4), dinh, 3, 0.08, 0);
			hat(w, ParticleTypes.DAMAGE_INDICATOR, dinh, 1, 0, 0);
		}
	}

	@Override
	public void roi(ServerPlayer p) {
		SO.remove(p.getUUID());
	}

	// ---------- Chiêu ----------
	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!duocRa(l.p())) return false;
		return switch (maChieu) {
			case TAN -> tanVaoDem(l);
			case KET_LIEU -> ketLieu(l);
			default -> false;
		};
	}

	private boolean tanVaoDem(Luot l) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		He he = heCua(p);
		Nguoi n = cua(p);
		n.keDen = Nhip2.tick() + SONG_KE;
		n.keHq = l.hieuQua();
		int lan = ++n.tan;
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, QUEN, 0, false, false));
		am(w, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 0.8);
		am(w, p.position(), he.tieng(), 0.5, 0.7);
		hat(w, ParticleTypes.LARGE_SMOKE, p.position().add(0, 1, 0), 24, 0.4, 0.02);
		vong(w, bui(he, 1.3), p.position().add(0, 0.2, 0), 1.2, 16);
		matDau(p, w);
		Nhip2.lap(2, QUEN / 2, i -> {
			if (p.isRemoved() || p.level() != w || !duocRa(p) || SO.get(p.getUUID()) != n || n.tan != lan) return false;
			matDau(p, w);
			return true;
		});
		return true;
	}

	/** Quái thường đang nhắm người này thì quên đi. Boss vẫn nhìn thấy; con hiền bị chọc giận để nguyên, kẻo đội không đánh chiêu vào nó được. */
	private static void matDau(ServerPlayer p, ServerLevel w) {
		for (Mob m : w.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TAM_QUEN), x -> x.getTarget() == p && x instanceof Enemy && !laBoss(x))) {
			m.setTarget(null);
			m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
			m.getNavigation().stop();
		}
	}

	private boolean ketLieu(Luot l) {
		ServerPlayer p = l.p();
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle(), xa = mat.add(nhin.scale(TAM_KET_LIEU));
		LivingEntity chon = null;
		boolean coCon = false;
		double tot = 0;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_KET_LIEU + 3), x -> GayDon.duoc(p, x))) {
			AABB than = e.getBoundingBox();
			Vec3 d = than.getCenter().subtract(mat);
			// boss cao to: đang nhìn thẳng vào chân nó mà tâm thân thì tít trên đầu, nên xét tia ngắm trước
			double ngamCach = than.contains(mat) ? 0 : than.clip(mat, xa).map(mat::distanceTo).orElse(-1.0);
			double diem = diemNgam(ngamCach, d.normalize().dot(nhin), Math.max(0, d.length() - e.getBbWidth() / 2), TAM_KET_LIEU);
			if (diem < 0 || !p.hasLineOfSight(e)) continue;
			coCon = true;
			if (diem > tot && sapGuc(e.getHealth(), e.getMaxHealth())) {
				tot = diem;
				chon = e;
			}
		}
		if (chon == null) {
			Chu.nhanh(p, coCon ? "Nó còn từ một phần năm máu trở lên, đánh thêm đã." : "Đứng sát rồi nhìn vào con quái sắp gục.", ChatFormatting.GRAY);
			return false;
		}
		ServerLevel w = p.level();
		He he = heCua(p);
		Vec3 c = chon.getBoundingBox().getCenter();
		am(w, c, SoundEvents.TRIDENT_HIT, 1.2, 0.6);
		am(w, c, he.tieng(), 0.8, 1.4);
		hat(w, ParticleTypes.SWEEP_ATTACK, c, 2, 0.3, 0);
		hat(w, he.hat(), c, 16, 0.3, 0.15);
		duong(w, bui(he, 1.2), p.position().add(0, 1.1, 0), c);
		if (!GayDon.don(p, chon, l.st(phanKetLieu(laBoss(chon))))) {
			Chu.nhanh(p, "Lúc này nó không nhận đòn.", ChatFormatting.GRAY);
			return false;
		}
		if (chon.isAlive()) return true;
		// hạ được mục tiêu thì dùng lại được ngay, nhưng vẫn là một lần ra chiêu
		ChieuVai.mienHoi(p);
		am(w, c, SoundEvents.PLAYER_ATTACK_CRIT, 1.2, 0.6);
		Chu.nhanh(p, "Kết Liễu hạ được mục tiêu, dùng lại được ngay.", ChatFormatting.GREEN);
		return true;
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!duocRa(p)) return false;
		if (p.isPassenger()) {
			Chu.nhanh(p, "Xuống thú cưỡi hay thuyền rồi mới bước được.", ChatFormatting.GRAY);
			return false;
		}
		ServerLevel w = p.level();
		List<LivingEntity> ds = new ArrayList<>(w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_BUOC),
			x -> GayDon.duoc(p, x) && x.distanceTo(p) - x.getBbWidth() / 2 <= TAM_BUOC && p.hasLineOfSight(x)));
		if (ds.isEmpty()) {
			Chu.nhanh(p, "Không thấy con quái nào trong " + (int) TAM_BUOC + " khối để bước tới.", ChatFormatting.GRAY);
			return false;
		}
		// boss luôn có phần, còn lại lấy con gần nhất
		ds.sort(Comparator.<LivingEntity, Boolean>comparing(x -> !laBoss(x)).thenComparingDouble(x -> x.distanceToSqr(p)));
		List<LivingEntity> chon = ds.subList(0, Math.min(ds.size(), soBuoc(l.bac())));
		List<double[]> cho = chon.stream().map(x -> new double[] {x.getX(), x.getY(), x.getZ()}).toList();
		List<LivingEntity> chuoi = thuTu(new double[] {p.getX(), p.getY(), p.getZ()}, cho).stream().map(chon::get).collect(Collectors.toCollection(ArrayList::new));
		// boss đã được xếp lên đầu danh sách chọn
		if (laBoss(chon.getFirst())) chuoi.addAll(Collections.nCopies(nhatThem(chon.size(), l.bac()), chon.getFirst()));
		Nguoi n = cua(p);
		int lan = ++n.buoc;
		n.vachCho = 0;
		He he = heCua(p);
		double st = l.st(PHAN_BUOC);
		am(w, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4, 0.5);
		am(w, p.position(), he.tieng(), 1, 0.6);
		// đánh dấu trước những con sẽ bị ghé qua
		for (LivingEntity e : chon) vong(w, bui(he, 1.3), e.position().add(0, 0.15, 0), e.getBbWidth() / 2 + 0.5, 12);
		Nhip2.lap(NHIP_BUOC, chuoi.size(), i -> {
			if (p.isRemoved() || p.level() != w || !duocRa(p) || p.isPassenger() || SO.get(p.getUUID()) != n || n.buoc != lan) return false;
			LivingEntity e = chuoi.get(i);
			motBuoc(p, n, e, st, i, Collections.frequency(chuoi.subList(0, i), e), he);
			return true;
		});
		return true;
	}

	private static void motBuoc(ServerPlayer p, Nguoi n, LivingEntity e, double st, int i, int lan, He he) {
		ServerLevel w = p.level();
		if (!GayDon.duoc(p, e) || e.distanceToSqr(p) > 32 * 32) return;
		Vec3 tu = p.position(), den = choDung(w, p, e, thuLech(lan));
		// không còn chỗ đứng an toàn sau lưng nó thì chém từ chỗ đang đứng
		if (den != null && p.connection != null) {
			Vec3 huong = e.getBoundingBox().getCenter().subtract(den.add(0, p.getEyeHeight(), 0));
			float yaw = (float) Math.toDegrees(Math.atan2(-huong.x, huong.z));
			float nghieng = (float) -Math.toDegrees(Math.atan2(huong.y, Math.sqrt(huong.x * huong.x + huong.z * huong.z)));
			if (p.teleportTo(w, den.x, den.y, den.z, Set.of(), yaw, nghieng, true)) {
				p.resetFallDistance();
				duong(w, bui(he, 1.1), tu.add(0, 1, 0), den.add(0, 1, 0));
				hat(w, ParticleTypes.REVERSE_PORTAL, tu.add(0, 1, 0), 12, 0.3, 0.05);
			}
		}
		Vec3 c = e.getBoundingBox().getCenter();
		am(w, c, SoundEvents.ENDERMAN_TELEPORT, 0.7, 1.2 + 0.1 * i);
		am(w, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.3);
		hat(w, ParticleTypes.SWEEP_ATTACK, c, 1, 0, 0);
		hat(w, he.hat(), c, 10, 0.3, 0.1);
		n.dangBuoc = true;
		try {
			GayDon.don(p, e, st);
		} finally {
			n.dangBuoc = false;
		}
	}

	/** Chỗ đứng sau lưng e: đủ rộng cho người, có đất đỡ, không dung nham, không cách một bức tường; null khi không có. */
	private static @Nullable Vec3 choDung(ServerLevel w, ServerPlayer p, LivingEntity e, double[] thu) {
		double cach = e.getBbWidth() / 2 + 0.9;
		for (double lech : thu) {
			double[] d = choSau(e.yBodyRot, cach, lech);
			for (double cao : new double[] {0, 0.6, 1.1, -1}) {
				Vec3 o = e.position().add(d[0], cao, d[1]);
				if (!w.getWorldBorder().isWithinBounds(o.x, o.z)) continue;
				AABB hop = p.getDimensions(Pose.STANDING).makeBoundingBox(o);
				if (!w.noCollision(p, hop) || w.noCollision(p, hop.move(0, -1.2, 0))) continue;
				BlockPos chan = BlockPos.containing(o);
				if (w.getFluidState(chan).getType() instanceof LavaFluid || w.getFluidState(chan.below()).getType() instanceof LavaFluid) continue;
				if (w.clip(new ClipContext(e.getBoundingBox().getCenter(), o.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return o;
			}
		}
		return null;
	}

	private static Nguoi cua(ServerPlayer p) {
		return SO.computeIfAbsent(p.getUUID(), u -> new Nguoi());
	}

	private static boolean duocRa(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	// ---------- Hình và tiếng ----------
	/** Hệ của món đang cầm, để hạt và tiếng đi theo vũ khí. */
	private static He heCua(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		return He.cua(o == null ? "tich" : Json2.chu(o, "he", "tich"));
	}

	private static ParticleOptions bui(He he, double co) {
		return new DustParticleOptions(he.rgb(), (float) co);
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
		int n = Math.clamp((int) (a.distanceTo(b) / 0.5), 1, 28);
		for (int i = 0; i <= n; i++) hat(w, h, a.lerp(b, (double) i / n), 1, 0, 0);
	}

	private static void am(ServerLevel w, Vec3 c, SoundEvent s, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, s, SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
