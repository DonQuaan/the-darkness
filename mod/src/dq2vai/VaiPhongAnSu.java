package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Phong Ấn Sư: khắc ấn lên quái (cả đội đánh nó đau hơn, nó đánh cả đội nhẹ hơn), Xích Trói kéo và giữ một con, Gặt nổ hết ấn lấy lại máu,
 * Khoá Hư Không bắt cả đám đứng im. Ấn ghi theo người khắc; một con mang ấn của nhiều người thì chỉ tính bộ nhiều nhất.
 */
public final class VaiPhongAnSu implements Vai {
	static final int TRAN_AN = 5, SONG_AN = 160, CACH_AN = 10, SO_CON = 32;
	static final double MOI_AN = 0.015, GAT_MOI_AN = 0.18, MAU_MOI_AN = 0.01, TRAN_HOI = 0.25;
	static final int NHIP_HOI = 200, GIU = 60, KHOA = 80;
	static final double TAM_XICH = 10, TAM_GAT = 8, CHO_DUNG = 3;
	/** Đổi chỗ xa hơn chừng này trong một tick là tự dịch chuyển, không phải bị kéo hay đang rơi. */
	static final double NHAY = 4;
	/** Boss đang vướng xích hay bị khoá: đòn của nó còn chừng này (đúng trần giảm của lớp đội). */
	static final double BOSS_VUONG = 0.69;
	static final double VACH_TROI = 10;
	/** Bù khi không có ai trong 48 khối. */
	static final double GAY_MOT_MINH = 1.22, CHIU_MOT_MINH = 0.88;

	/** Ấn của một người trên một con quái; các mốc tính bằng Nhip2.tick(). */
	static final class An {
		int so, het, luc = Integer.MIN_VALUE / 2;
	}

	/** Trạng thái một người chơi. */
	private static final class Nguoi {
		final Map<UUID, An> an = new HashMap<>();
		final ArrayDeque<double[]> hoi = new ArrayDeque<>();
		double vachCho;
		boolean motMinh;
	}

	/** Một con đang bị giữ. he: hệ số đòn của nó trong lúc ấy (1 là chỉ mất chân, 0 là không làm ai đau). */
	private record BiGiu(UUID chu, int het, double he) {}

	private static final Map<UUID, Nguoi> SO = new HashMap<>();
	private static final Map<UUID, BiGiu> GIU_CON = new HashMap<>();
	private static boolean daMoc;

	public VaiPhongAnSu() {
		moc();
	}

	/** Ấn phải có tác dụng với cả đội, không riêng người khắc, nên đi qua lớp ĐỘI (có trần chung) chứ không qua Vai.he. */
	private static synchronized void moc() {
		if (daMoc) return;
		daMoc = true;
		LopDon.them("vai.phong_an_su.an", LuatDon.DOI, VaiPhongAnSu::heDoi);
		LopDon.them("vai.phong_an_su.khoa", LuatDon.VAI, d -> {
			if (d.nguoiDanh() || GIU_CON.isEmpty()) return 1;
			BiGiu g = GIU_CON.get(d.doi().getUUID());
			return g != null && g.he == 0 && g.het > Nhip2.tick() ? 0 : 1;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SO.clear();
			GIU_CON.clear();
		});
	}

	// ---------- Phép tính ----------
	/** Số ấn sau khi khắc thêm; ấn cũ đã tan thì đếm lại từ đầu. */
	static int congAn(int dang, boolean conSong, int them) {
		return Math.clamp((conSong ? dang : 0) + Math.max(0, them), 0, TRAN_AN);
	}

	/** Hệ số của ấn: người đánh con mang ấn thì đau thêm, con mang ấn đánh người thì nhẹ đi. */
	static double heAn(int so, boolean nguoiDanh) {
		double v = MOI_AN * Math.clamp(so, 0, TRAN_AN);
		return nguoiDanh ? 1 + v : 1 - v;
	}

	/** Nhiều người cùng khắc một con: lấy bộ nhiều nhất, không cộng. */
	static int anTinh(int... cua) {
		int max = 0;
		for (int n : cua) max = Math.max(max, n);
		return Math.min(max, TRAN_AN);
	}

	/** Phần của một nhát chém mà Gặt gây ra trên con mang so ấn. */
	static double phanGat(int so) {
		return GAT_MOI_AN * Math.clamp(so, 0, TRAN_AN);
	}

	/** Máu được hồi thật khi xin chừng này, đã hồi daHoi trong 10 giây qua. */
	static double hoiDuoc(double xin, double mauToiDa, double daHoi) {
		return Math.max(0, Math.min(xin, TRAN_HOI * mauToiDa - Math.max(0, daHoi)));
	}

	/** Bỏ các lần hồi đã quá 10 giây ({tick, máu}), trả tổng còn lại. */
	static double tongHoi(ArrayDeque<double[]> hoi, int nay) {
		while (!hoi.isEmpty() && nay - hoi.peekFirst()[0] >= NHIP_HOI) hoi.pollFirst();
		double t = 0;
		for (double[] h : hoi) t += h[1];
		return t;
	}

	/** Thời gian khống chế: theo hiệu quả của lượt chiêu, boss chỉ chịu một phần tư. */
	static int thoiGian(int goc, double hieuQua, boolean boss) {
		return Math.max(1, (int) Math.round(goc * Math.clamp(hieuQua, 0.25, 1) * (boss ? 0.25 : 1)));
	}

	/** Điểm chọn mục tiêu cho xích: gần tâm ngắm trước, rồi mới tới gần người. Âm là không ngắm tới. */
	static double diemNgam(double cos, double cach, double tam) {
		return cos < 0.6 || cach > tam ? -1 : cos * 3 - cach / tam;
	}

	/** Có ngamCach (từ mắt tới chỗ tia nhìn chạm thân) thì con ấy luôn thắng con chỉ ở gần tâm ngắm; âm là tia nhìn không chạm. */
	static double diemChon(double ngamCach, double cos, double cach, double tam) {
		return ngamCach >= 0 && ngamCach <= tam ? 10 - ngamCach / tam : diemNgam(cos, cach, tam);
	}

	/** Lần giữ mới có thay lần cũ không: cũ hết hạn, mới nặng hơn, hoặc nặng bằng mà lâu hơn. Lần ngắn không cắt lần dài. */
	static boolean thayGiu(int hetCu, double heCu, int hetMoi, double heMoi, int nay) {
		return hetCu <= nay || heMoi < heCu || heMoi == heCu && hetMoi > hetCu;
	}

	/** Phần bù của chính mình khi đi một mình; có bạn ở gần thì không. */
	static double heRieng(boolean motMinh, boolean nguoiDanh) {
		return !motMinh ? 1 : nguoiDanh ? GAY_MOT_MINH : CHIU_MOT_MINH;
	}

	/** Dọn chỗ cho một con mới khi sổ ấn đã đầy: bỏ ấn đã tan, vẫn đầy thì bỏ con sắp tan nhất. */
	static void nhuongCho(Map<UUID, An> so, int nay) {
		if (so.size() < SO_CON) return;
		so.values().removeIf(a -> a.het <= nay);
		if (so.size() >= SO_CON) so.entrySet().stream().min(Comparator.comparingInt(m -> m.getValue().het)).map(Map.Entry::getKey).ifPresent(so::remove);
	}

	/** Tốc độ kéo mỗi tick: chậm dần khi tới gần, tới chỗ đứng thì thôi. */
	static double tocKeo(double cach) {
		return cach <= CHO_DUNG ? 0 : Math.clamp((cach - CHO_DUNG) * 0.35, 0.15, 1.1);
	}

	/**
	 * Chỗ con bị giữ phải đứng sau tick này. neo: chỗ nó đứng ở tick trước; toi: đã kéo xong nên ghim hẳn, chỉ còn được rơi; bay: loài bay không rơi nên giữ
	 * cả độ cao. Chưa kéo xong thì chỉ bắt về khi nó tự dịch chuyển đi.
	 */
	static Vec3 choGiu(Vec3 neo, Vec3 nay, boolean toi, boolean bay) {
		if (nay.distanceToSqr(neo) > NHAY * NHAY) return neo;
		return toi ? new Vec3(neo.x, bay ? neo.y : Math.min(neo.y, nay.y), neo.z) : nay;
	}

	/** Boss theo thẻ: thân boss, boss raid, hung thần, con phải đứng yên một chỗ. Lính của boss và quái tinh nhuệ vẫn trói được. */
	static boolean laBoss(Collection<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || laBoss(e.entityTags());
	}

	// ---------- Ấn ----------
	private static double heDoi(LopDon.Don d) {
		if (SO.isEmpty()) return 1;
		UUID u = d.doi().getUUID();
		int nay = Nhip2.tick(), so = 0;
		for (Nguoi n : SO.values()) {
			An a = n.an.get(u);
			if (a != null && a.het > nay) so = anTinh(so, a.so);
		}
		double he = heAn(so, d.nguoiDanh());
		if (!d.nguoiDanh()) {
			BiGiu g = GIU_CON.get(u);
			if (g != null && g.het > nay) he *= g.he;
		}
		return he;
	}

	private static Nguoi cua(ServerPlayer p) {
		return SO.computeIfAbsent(p.getUUID(), u -> new Nguoi());
	}

	private static void khac(ServerPlayer p, LivingEntity e, int them, He he) {
		int nay = Nhip2.tick();
		Map<UUID, An> so = cua(p).an;
		if (!so.containsKey(e.getUUID())) nhuongCho(so, nay);
		An a = so.computeIfAbsent(e.getUUID(), u -> new An());
		int cu = a.het > nay ? a.so : 0;
		a.so = congAn(a.so, a.het > nay, them);
		a.het = nay + SONG_AN;
		a.luc = nay;
		ServerLevel w = p.level();
		// mỗi ấn một nấc cao hơn: nghe là biết đã khắc tới đâu
		am(w, e.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.7, 0.7 + 0.15 * a.so);
		veAn(w, e, a.so, he);
		if (a.so == TRAN_AN && cu < TRAN_AN) {
			am(w, e.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.6, 1.5);
			vong(w, he.hat(), e.position().add(0, 0.15, 0), e.getBbWidth() / 2 + 0.6, 12);
		}
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = l.p();
		if (st <= 0 || !nan.isAlive() || !GayDon.duoc(p, nan)) return 0;
		if (s.getEntity() != p || s.is(DamageTypes.THORNS)) return 0; // thú cắn hộ hay giáp gai đâm lại không phải nhát của mình
		Nguoi n = cua(p);
		An a = n.an.get(nan.getUUID());
		if (a == null || Nhip2.tick() - a.luc >= CACH_AN) khac(p, nan, 1, he(p));
		double v = n.vachCho; // điểm vạch của lần trói vừa rồi, trả vào nhát chém kế
		n.vachCho = 0;
		return v;
	}

	/** Chấm sáng trên đầu con mang ấn: cả đội nhìn là biết nên đánh con nào và còn thiếu mấy ấn. */
	@Override
	public void nhip(Luot l) {
		int nay = Nhip2.tick();
		GIU_CON.values().removeIf(g -> g.het <= nay);
		Nguoi n = cua(l.p());
		n.motMinh = SoVai.motMinh(l.p());
		n.an.values().removeIf(a -> a.het <= nay);
		if (n.an.isEmpty()) return;
		He he = he(l.p());
		int ve = 0;
		for (var m : n.an.entrySet()) {
			if (ve >= 8) break;
			if (l.p().level().getEntity(m.getKey()) instanceof LivingEntity e && e.isAlive() && e.distanceToSqr(l.p()) < 32 * 32) {
				veAn(l.p().level(), e, m.getValue().so, he);
				ve++;
			}
		}
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		Nguoi n = SO.get(p.getUUID());
		return n == null ? 1 : heRieng(n.motMinh, d.nguoiDanh());
	}

	@Override
	public void roi(ServerPlayer p) {
		SO.remove(p.getUUID());
		GIU_CON.values().removeIf(g -> g.chu.equals(p.getUUID()));
	}

	// ---------- Chiêu ----------
	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!duocRa(l.p())) return false;
		return switch (maChieu) {
			case "xich_troi" -> xichTroi(l);
			case "gat" -> gat(l);
			default -> false;
		};
	}

	private static boolean duocRa(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	private boolean xichTroi(Luot l) {
		ServerPlayer p = l.p();
		LivingEntity e = ngam(p);
		if (e == null) {
			Chu.nhanh(p, "Nhìn vào một con quái trong 10 khối rồi hãy ném xích.", ChatFormatting.GRAY);
			return false;
		}
		ServerLevel w = p.level();
		He he = he(p);
		boolean boss = laBoss(e);
		int giu = thoiGian(GIU, l.hieuQua(), boss);
		khac(p, e, 2, he);
		cua(p).vachCho = VACH_TROI;
		am(w, p.position(), SoundEvents.TRIDENT_RETURN, 1, 0.6);
		am(w, e.position(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.6, 0.6);
		am(w, e.position(), he.tieng(), 0.5, 0.8);
		xich(w, p, e, he);
		vong(w, bui(he, 1.3), e.position().add(0, 0.3, 0), e.getBbWidth() / 2 + 0.4, 14);
		if (boss) giuCon(p, e, giu, BOSS_VUONG);
		else keo(p, e, giu + 10, he);
		return true;
	}

	/** Con quái tia nhìn chạm vào, không có thì con gần tâm ngắm nhất; trong tầm xích và không bị tường che. */
	private static LivingEntity ngam(ServerPlayer p) {
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle(), xa = mat.add(nhin.scale(TAM_XICH));
		LivingEntity chon = null;
		double tot = 0;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_XICH), x -> GayDon.duoc(p, x))) {
			AABB than = e.getBoundingBox().inflate(0.25);
			double ngamCach = than.contains(mat) ? 0 : than.clip(mat, xa).map(mat::distanceTo).orElse(-1.0);
			Vec3 d = e.getBoundingBox().getCenter().subtract(mat);
			double diem = diemChon(ngamCach, d.normalize().dot(nhin), Math.max(0, d.length() - e.getBbWidth() / 2), TAM_XICH);
			if (diem > tot && p.hasLineOfSight(e)) {
				tot = diem;
				chon = e;
			}
		}
		return chon;
	}

	/** Kéo về cách người ném ba khối rồi giữ chân tới hết giờ. Con không có trí khôn hoặc đang cưỡi nhau thì chỉ giữ, không kéo. */
	private static void keo(ServerPlayer p, LivingEntity e, int tick, He he) {
		giuCon(p, e, tick, 1);
		boolean dich = e instanceof Mob m && !m.isNoAi() && !e.isPassenger();
		boolean[] toi = {!dich};
		Vec3[] neo = {e.position()};
		Nhip2.lap(1, tick, n -> {
			BiGiu g = GIU_CON.get(e.getUUID());
			if (p.isRemoved() || !e.isAlive() || e.level() != p.level() || g == null || !g.chu.equals(p.getUUID())) return false;
			if (dich) neo[0] = ghim(e, neo[0], toi[0]);
			if (n % 2 == 0) return true;
			int i = n / 2; // kéo và vẽ xích: hai tick một lần
			if (dich) {
				Vec3 d = p.position().subtract(e.position());
				double v = toi[0] || i > 12 ? 0 : tocKeo(d.length());
				if (v == 0) {
					toi[0] = true;
					dungChan(e);
				} else {
					Vec3 h = d.normalize().scale(v);
					e.setDeltaMovement(h.x, Math.clamp(h.y + 0.08, -0.5, 0.5), h.z);
					e.syncVelocity = true;
					e.resetFallDistance();
				}
			}
			if (i % 5 == 0) xich(p.level(), p, e, he);
			return true;
		});
	}

	/** Khựng chân và ghi hệ số đòn của con này; đang bị khoá nặng hơn hay lâu hơn thì giữ nguyên cái cũ. */
	private static void giuCon(ServerPlayer p, LivingEntity e, int tick, double he) {
		int nay = Nhip2.tick();
		BiGiu cu = GIU_CON.get(e.getUUID());
		if (cu == null || thayGiu(cu.het, cu.he, nay + tick, he, nay)) GIU_CON.put(e.getUUID(), new BiGiu(p.getUUID(), nay + tick, he));
		e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, tick, 9, false, false), p);
	}

	/** Con này đang bị một Phong Ấn Sư xích hay khoá: chỗ đứng của nó do người ấy lo. */
	static boolean dangGiu(LivingEntity e) {
		BiGiu g = GIU_CON.get(e.getUUID());
		return g != null && g.het > Nhip2.tick();
	}

	/**
	 * Giữ chỗ đứng trong một tick, trả chỗ đứng mới. Phantom tự đặt vận tốc và enderman tự dịch chuyển ngay trong tick của chúng, nên chỉ xoá vận tốc thì chúng
	 * vẫn trôi đi.
	 */
	static Vec3 ghim(LivingEntity e, Vec3 neo, boolean toi) {
		Vec3 nay = e.position();
		if (e.isPassenger()) return nay;
		if (e instanceof Enderman m) m.setTarget(null); // còn nhắm người đang nhìn thẳng vào nó ở gần thì mỗi nhịp nó lại biến đi một lần
		Vec3 cho = choGiu(neo, nay, toi, e.isNoGravity() || e instanceof Phantom || e instanceof Ghast);
		if (cho.equals(nay)) return nay;
		// trượt qua mép rồi mới rơi: kéo ngang về thì lọt vào trong khối, khi ấy trả hẳn về chỗ cũ
		if (cho.y != neo.y && !e.level().noCollision(e, e.getBoundingBox().move(cho.subtract(nay)))) cho = neo;
		e.setPos(cho);
		return cho;
	}

	/**
	 * Creeper đang phồng thì xẹp lại. Việc phồng của game giữ mục tiêu riêng và đặt lại chiều phồng mỗi tick, nên bỏ mục tiêu của creeper không đủ: phải gọi ở
	 * mọi tick khống chế.
	 */
	static void xep(Mob m) {
		if (m instanceof Creeper c) c.setSwellDir(-1);
	}

	private static void dungChan(LivingEntity e) {
		if (e instanceof Mob m) m.getNavigation().stop();
		e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
		e.syncVelocity = true;
	}

	private boolean gat(Luot l) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		int nay = Nhip2.tick(), tong = 0, ve = 0;
		Map<LivingEntity, Integer> trung = new HashMap<>();
		Nguoi n = cua(p);
		n.an.forEach((u, a) -> {
			if (a.het > nay && w.getEntity(u) instanceof LivingEntity e && GayDon.duoc(p, e) && e.distanceTo(p) - e.getBbWidth() / 2 <= TAM_GAT) trung.put(e, a.so);
		});
		if (trung.isEmpty()) {
			Chu.nhanh(p, "Quanh đây chưa có ấn nào để gặt. Chém vài nhát đã.", ChatFormatting.GRAY);
			return false;
		}
		He he = he(p);
		am(w, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2, 0.5);
		am(w, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2, 0.7);
		vong(w, bui(he, 1.4), p.position().add(0, 1, 0), 2.2, 24);
		for (var m : trung.entrySet()) {
			LivingEntity e = m.getKey();
			int so = m.getValue();
			tong += so;
			if (ve++ < 8) {
				Vec3 c = e.getBoundingBox().getCenter();
				hat(w, he.hat(), c, 4 + so * 2, 0.3, 0.05);
				duong(w, bui(he, 0.9), c, p.position().add(0, 1, 0), 0.8);
			}
			GayDon.don(p, e, l.st(phanGat(so)));
			n.an.remove(e.getUUID());
		}
		am(w, p.position(), he.tieng(), 0.7, 1.1);
		double xin = MAU_MOI_AN * tong * p.getMaxHealth() * l.hieuQua();
		double hoi = hoiDuoc(xin, p.getMaxHealth(), tongHoi(n.hoi, nay));
		if (hoi > 0 && p.isAlive()) {
			n.hoi.addLast(new double[] {nay, hoi});
			p.heal((float) hoi);
		}
		return true;
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!duocRa(p)) return false;
		boolean du = l.bac() >= 8;
		double tam = du ? 9 : 6;
		ServerLevel w = p.level();
		List<LivingEntity> ds = new ArrayList<>(w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(tam),
			x -> GayDon.duoc(p, x) && x.distanceTo(p) - x.getBbWidth() / 2 <= tam));
		if (ds.isEmpty()) {
			Chu.nhanh(p, "Chưa có con quái nào trong " + (int) tam + " khối để khoá.", ChatFormatting.GRAY);
			return false;
		}
		ds.sort(Comparator.comparingDouble(x -> x.distanceToSqr(p)));
		He he = he(p);
		Vec3 c = p.position();
		am(w, c, SoundEvents.BELL_RESONATE, 1.6, 0.6);
		am(w, c, SoundEvents.VAULT_CLOSE_SHUTTER, 1.8, 0.5);
		am(w, c, he.tieng(), 1, 0.6);
		// vòng khoá khép từ ngoài vào: nhìn ra được tầm của chiêu
		Nhip2.lap(3, 4, i -> {
			if (p.isRemoved() || p.level() != w) return false;
			vong(w, i % 2 == 0 ? bui(he, 1.8) : he.hat(), c.add(0, 0.2, 0), tam * (1 - 0.22 * i), 36 - 6 * i);
			return true;
		});
		int goc = du ? KHOA : KHOA / 2, i = 0;
		for (LivingEntity e : ds) {
			if (++i > SO_CON) break;
			boolean boss = laBoss(e);
			khac(p, e, du ? TRAN_AN : 3, he);
			int tick = thoiGian(goc, l.hieuQua(), boss);
			giuCon(p, e, tick, boss ? BOSS_VUONG : 0);
			if (!boss) dungIm(p, e, tick);
			if (i <= 12) vong(w, bui(he, 1.2), e.position().add(0, e.getBbHeight() * 0.6, 0), e.getBbWidth() / 2 + 0.3, 8);
		}
		return true;
	}

	/** Đứng im thật: không đi, không vồ, không giương cung, creeper không phồng. */
	private static void dungIm(ServerPlayer p, LivingEntity e, int tick) {
		if (!(e instanceof Mob m) || m.isNoAi()) return;
		xep(m);
		Vec3[] neo = {e.position()};
		Nhip2.lap(1, tick, i -> {
			BiGiu g = GIU_CON.get(e.getUUID());
			if (!e.isAlive() || g == null || !g.chu.equals(p.getUUID()) || g.he != 0) return false;
			xep(m);
			neo[0] = ghim(e, neo[0], true);
			if (i % 2 == 0) return true;
			if (m instanceof Enemy) m.setTarget(null); // con hiền bị chọc giận mà mất mục tiêu thì đội không đánh được nó nữa
			dungChan(e);
			return true;
		});
	}

	// ---------- Hình và tiếng ----------
	/** Hệ của món đang cầm, để hạt và tiếng đi theo vũ khí. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		return He.cua(o == null ? "tich" : Json2.chu(o, "he", "tich"));
	}

	private static ParticleOptions bui(He he, double co) {
		return new DustParticleOptions(he.rgb(), (float) co);
	}

	private static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int n, double toa, double v) {
		w.sendParticles(h, c.x, c.y, c.z, n, toa, toa, toa, v);
	}

	/** Năm chỗ của ngôi sao ấn trên đầu, có bao nhiêu ấn thì sáng bấy nhiêu chấm. */
	private static void veAn(ServerLevel w, LivingEntity e, int so, He he) {
		ParticleOptions b = bui(he, 1.2);
		for (int i = 0; i < so; i++) {
			double g = Math.PI * 2 * i / TRAN_AN;
			hat(w, b, e.position().add(Math.cos(g) * 0.45, e.getBbHeight() + 0.45, Math.sin(g) * 0.45), 1, 0, 0);
		}
	}

	private static void vong(ServerLevel w, ParticleOptions h, Vec3 c, double r, int n) {
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n;
			hat(w, h, c.add(Math.cos(g) * r, 0, Math.sin(g) * r), 1, 0, 0);
		}
	}

	private static void duong(ServerLevel w, ParticleOptions h, Vec3 a, Vec3 b, double buoc) {
		int n = Math.clamp((int) (a.distanceTo(b) / buoc), 1, 24);
		for (int i = 0; i <= n; i++) hat(w, h, a.lerp(b, (double) i / n), 1, 0, 0);
	}

	private static void xich(ServerLevel w, ServerPlayer p, LivingEntity e, He he) {
		duong(w, bui(he, 0.8), p.position().add(0, 1.1, 0), e.getBoundingBox().getCenter(), 0.5);
	}

	private static void am(ServerLevel w, Vec3 c, SoundEvent s, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, s, SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
