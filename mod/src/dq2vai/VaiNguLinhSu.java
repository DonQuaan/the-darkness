package dq2vai;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2quai.SoQuai;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ngự Linh Sư. Gọi Bầy thả ba hồn sói, mỗi con ghì một con quái nhỏ hay lính của boss: đội rảnh tay đánh boss. Kết Ước buộc máu với một thú:
 * thú gánh bớt đòn và liếm vết thương cho người yếu nhất. Thú thật chỉ nhận hệ số tạm (không lưu vào thế giới), không bao giờ chết vì gánh đòn.
 */
public final class VaiNguLinhSu implements Vai {
	/** Nhãn hồn sói: đồ bắt nhốt phải chừa (dqboss.KhongBat), lỗi thì bỏ luôn được (dqtoiuu.ChanSap). */
	static final String THE = "dq2.giu.honthu";
	static final int TRAN_NGUOI = 3, TRAN_SERVER = 9, SONG_BAY = 400, TAM_THU = 16, TAM_UOC = 24, TOI_DA_THU = 8, NGHI_UOC = 400, CUA_SO_HOI = 200;
	static final double PHAN_CAN = 0.14, PHAN_THU = 0.30, GANH = 0.20, THEM_MAU = 0.60, KIET = 0.15, TRAN_HOI = 0.25, VACH_CAN = 2, TRAN_VACH = 10;
	private static final Identifier UOC = ma("uoc"), DANH = ma("danh"), GIAP = ma("giap");
	private static final Map<UUID, TrangThai> TT = new HashMap<>();
	private static final Map<UUID, SoHoi> HOI = new HashMap<>();

	private static final class TrangThai {
		final List<HonSoi> hon = new ArrayList<>();
		List<LivingEntity> thu = List.of();
		@Nullable LivingEntity muc, uoc;
		int mucLuc, nhipCuoi, dem, nghiToi, batTuToi, canLuc = -1000;
		double phanGanh, vachCho;
		boolean uocGan, motMinh;
	}

	// ---------- phần tính, thử được ngoài game ----------
	/** Thả thêm được mấy hồn thú. */
	static int soGoi(int xin, int cuaMinh, int caServer) {
		return Math.max(0, Math.min(xin, Math.min(TRAN_NGUOI - cuaMinh, TRAN_SERVER - caServer)));
	}

	/** Một miếng cắn mỗi giây bằng phan sức đánh mỗi giây của chủ; tốc đánh lạ thì ép vào [0,5; 2]. */
	static double heCan(double phan, double tocDanh) {
		return phan * (Double.isFinite(tocDanh) ? Math.clamp(tocDanh, 0.5, 2) : 1);
	}

	/** Chia đều cho n con; không có con nào thì cả phần dồn vào một. */
	static double chiaDeu(double tong, int n) {
		return tong / Math.max(1, n);
	}

	/** Chủ đã nhận st sau khi bớt phần f; trả lại số thú phải gánh, bằng đúng phần đã bớt. */
	static double ganhThay(double st, double f) {
		return st > 0 && f > 0 && f < 1 ? st * f / (1 - f) : 0;
	}

	/** Máu của thú sau khi mất: không bao giờ dưới 1, thú đang yếu hơn 1 thì để nguyên. */
	static double conLai(double mau, double mat) {
		return Math.max(Math.min(mau, 1), mau - Math.max(0, mat));
	}

	static boolean kiet(double mau, double toiDa) {
		return mau <= toiDa * KIET;
	}

	/** Khống chế lên boss chỉ còn một phần tư thời gian. */
	static int khongChe(int tick, boolean boss) {
		return boss ? tick / 4 : tick;
	}

	/** Cả bầy chỉ nạp vạch một lần mỗi giây, và tích chờ tối đa 10 điểm. */
	static double vachSauCan(double cho, int luc, int nay) {
		return nay - luc >= 20 ? Math.min(TRAN_VACH, cho + VACH_CAN) : cho;
	}

	/** Chơi đơn được bù: gây thêm 10 %, chịu bớt 7 %. Có bạn thì thôi. */
	static double heChu(boolean nguoiDanh, boolean motMinh, double phanGanh) {
		return nguoiDanh ? motMinh ? 1.10 : 1 : (motMinh ? 0.93 : 1) * (1 - Math.clamp(phanGanh, 0, 0.5));
	}

	/** Từ bậc VII món đã theo một nhánh: món nhánh Bầy Đàn không giữ được ước, bậc XII thì hai nhánh hợp lại. */
	static boolean giuDuocUoc(int bac, String nhanh) {
		return bac < 7 || bac >= 12 || !nhanh.equals("a");
	}

	/** Máu xin chữa một lần: 6 % máu tối đa, theo hiệu quả của ước và phần của người cùng vai. */
	static double mauXin(double mauToiDa, double hieuQua, double phan) {
		return mauToiDa * 0.06 * Math.clamp(hieuQua, 0, 1) * Math.clamp(phan, 0, 1);
	}

	/** Boss, tướng raid, hung thần: không ghì được. Lính của boss thì ghì được. */
	static boolean laBoss(Collection<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	/** Sổ hồi máu của một người: tổng nhận từ mọi Ngự Linh Sư trong 200 tick không quá một phần tư máu tối đa. */
	static final class SoHoi {
		private record Lan(int luc, double so) {}

		private final List<Lan> lan = new ArrayList<>();

		/** Được hồi bao nhiêu trong số xin, và ghi luôn. */
		double nhan(int nay, double xin, double mauToiDa) {
			lan.removeIf(x -> nay - x.luc >= CUA_SO_HOI || x.luc > nay);
			double duoc = Math.min(xin, mauToiDa * TRAN_HOI - lan.stream().mapToDouble(Lan::so).sum());
			if (!(duoc > 1e-6)) return 0;
			lan.add(new Lan(nay, duoc));
			return duoc;
		}

		boolean het(int nay) {
			return lan.stream().allMatch(x -> nay - x.luc >= CUA_SO_HOI || x.luc > nay);
		}
	}

	// ---------- hồn sói ----------
	/** Sói gốc không lưu vào thế giới: tắt server hay gỡ chunk là mất, không để lại sói mồ côi. Miếng cắn đi qua GayDon nên ghi công cho chủ. */
	private static final class HonSoi extends Wolf {
		final ServerPlayer chu;
		final He he;
		final double can;
		int het;

		HonSoi(ServerLevel w, ServerPlayer chu, He he, int bac, int song, double can) {
			super(EntityTypes.WOLF, w);
			this.chu = chu;
			this.he = he;
			this.can = can;
			het = Nhip2.tick() + song;
			addTag(THE);
			setTame(true, false);
			setOwner(chu);
			goc(Attributes.MAX_HEALTH, 20 + 4 * bac);
			goc(Attributes.ARMOR, bac);
			goc(Attributes.MOVEMENT_SPEED, 0.38);
			goc(Attributes.FOLLOW_RANGE, 24);
			setHealth(getMaxHealth());
			setCustomName(Chu.hien("Hồn Sói", he.rgb()));
		}

		private void goc(Holder<Attribute> a, double v) {
			var i = getAttribute(a);
			if (i != null) i.setBaseValue(v);
		}

		@Override
		public boolean doHurtTarget(ServerLevel w, Entity e) {
			if (!(e instanceof LivingEntity l) || !danh(chu, l, can)) return false;
			hat(w, he.hat(), e.position().add(0, e.getBbHeight() * 0.6, 0), 5, 0.25);
			TrangThai st = TT.get(chu.getUUID());
			if (st != null) {
				double v = vachSauCan(st.vachCho, st.canLuc, Nhip2.tick());
				if (v != st.vachCho) st.canLuc = Nhip2.tick();
				st.vachCho = v;
			}
			if (e instanceof Mob m && m.isAlive() && ghiDuoc(m) && !(m.getTarget() instanceof HonSoi x && x != this && x.isAlive())) {
				m.setLastHurtByMob(this);
				keoSang(m, this);
			}
			return true;
		}

		/** Chỉ nhắm thứ chiêu được phép đánh, nếu không nó gặm mãi con bò chủ vừa chém. */
		@Override
		public void setTarget(@Nullable LivingEntity e) {
			super.setTarget(e != null && chu != null && GayDon.duoc(chu, e) ? e : null);
		}

		@Override
		public void die(DamageSource s) {
			setOwnerReference(null); // khỏi gửi chủ dòng báo tử của thú thật
			super.die(s);
		}

		@Override
		public InteractionResult mobInteract(Player p, InteractionHand tay) {
			return InteractionResult.PASS;
		}

		@Override
		public boolean canBeLeashed() {
			return false;
		}

		/** Qua chiều khác thì game dựng lại một con sói thường có chủ và lưu nó mãi, nên hồn sói tan ở cửa. */
		@Override
		public @Nullable Entity teleport(TeleportTransition t) {
			if (t.newLevel() == level()) return super.teleport(t);
			tan();
			return null;
		}

		/** Đang lo một con quái nhỏ: đừng gọi đi chỗ khác. */
		boolean ban() {
			return getTarget() instanceof Mob m && m.isAlive() && ghiDuoc(m) && m.distanceTo(chu) <= 20;
		}

		@Override
		public boolean shouldBeSaved() {
			return false;
		}

		@Override
		public boolean shouldDropExperience() {
			return false;
		}

		@Override
		public boolean fireImmune() {
			return true;
		}

		void tan() {
			if (isRemoved()) return;
			if (level() instanceof ServerLevel w) hat(w, ParticleTypes.POOF, position().add(0, 0.5, 0), 8, 0.25);
			discard();
		}
	}

	/** Đòn của bầy trả lại nhịp bất tử như trước đó: không thì miếng cắn nhỏ nuốt mất một phần nhát chém kế tiếp của chủ và của bạn. */
	private static boolean danh(ServerPlayer p, LivingEntity e, double st) {
		if (!p.isAlive() || Guc.dangGuc(p)) return false;
		int cu = e.damageCooldownTime;
		boolean trung = GayDon.don(p, e, st);
		e.damageCooldownTime = cu; // cả khi trượt: GayDon đã đặt về 0 trước khi đánh
		return trung;
	}

	/** Quái nhỏ kéo được về phía sói. Con hiền chỉ đánh được khi nó đang nhắm người, kéo đi rồi thì sói hết cắn được, nên chừa ra. */
	private static boolean ghiDuoc(Mob m) {
		return !laBoss(m) && (m instanceof Enemy || m.entityTags().contains("dqboss.linh"));
	}

	/** Kéo một con quái quay sang hồn sói. Breeze và người gỗ chỉ giữ được người chơi: ghi sói vào não là chúng bỏ luôn người đang đánh. */
	static void keoSang(Mob m, LivingEntity soi) {
		if (!(m instanceof Breeze || m instanceof Creaking)) SoQuai.nham(m, soi);
	}

	/** Mỗi con sói một quái nhỏ chưa ai ghì, con đang nhắm người đi trước; dư sói thì theo mục chung. */
	private static void chiaMuc(ServerPlayer p, TrangThai st, @Nullable LivingEntity chung) {
		Set<LivingEntity> daNhan = new HashSet<>();
		List<HonSoi> ranh = new ArrayList<>();
		for (HonSoi h : st.hon) if (!h.ban() || !daNhan.add(h.getTarget())) ranh.add(h);
		if (ranh.isEmpty()) return;
		List<Mob> quai = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12), m -> m.onGround() && GayDon.duoc(p, m) && ghiDuoc(m) && dangDu(m)
			&& !daNhan.contains(m) && !(m.getTarget() instanceof HonSoi));
		quai.sort(Comparator.<Mob>comparingInt(m -> m.getTarget() instanceof Player ? 0 : 1).thenComparingDouble(m -> m.distanceToSqr(p)));
		List<Mob> chon = quai.stream().filter(p::hasLineOfSight).limit(ranh.size()).toList(); // con dưới hang sau tường thì sói không tới được
		for (int i = 0; i < ranh.size(); i++) {
			LivingEntity e = i < chon.size() ? chon.get(i) : chung;
			if (e != null) ranh.get(i).setTarget(e);
		}
	}

	/** Enderman, piglin đang yên thì đừng chọc: chỉ tự lao vào con đang nhắm ai đó. */
	private static boolean dangDu(LivingEntity e) {
		return !(e instanceof NeutralMob || e instanceof AbstractPiglin) || e instanceof Mob m && m.getTarget() != null;
	}

	/** Thả tối đa xin con quanh chủ; trả số con đã vào thế giới. */
	private static int goiHon(Luot l, TrangThai st, int xin, int song) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		st.hon.removeIf(h -> h.isRemoved() || !h.isAlive());
		int ca = 0, duoc = 0;
		for (TrangThai x : TT.values()) for (HonSoi h : x.hon) if (!h.isRemoved()) ca++;
		int n = soGoi(xin, st.hon.size(), ca);
		double can = l.st(heCan(PHAN_CAN, p.getAttributeValue(Attributes.ATTACK_SPEED)));
		for (int i = 0; i < n; i++) {
			HonSoi h = new HonSoi(w, p, he(p), l.bac(), song, can);
			double g = Math.toRadians(p.getYRot()) + Math.PI * 2 * (i + 0.5) / n;
			h.snapTo(p.getX() + Math.cos(g) * 1.6, p.getY(), p.getZ() + Math.sin(g) * 1.6, p.getYRot(), 0);
			if (!w.noCollision(h)) h.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
			if (!w.addFreshEntity(h)) continue;
			st.hon.add(h);
			duoc++;
			hat(w, h.he.hat(), h.position().add(0, 0.5, 0), 14, 0.35);
			hat(w, ParticleTypes.SOUL, h.position().add(0, 0.4, 0), 4, 0.25);
		}
		return duoc;
	}

	// ---------- chiêu ----------
	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!l.p().isAlive() || Guc.dangGuc(l.p())) return false;
		TrangThai st = lay(l.p());
		return switch (maChieu) {
			case "goi_bay" -> goiBay(l, st);
			case "ket_uoc" -> ketUoc(l, st);
			default -> false;
		};
	}

	private static boolean goiBay(Luot l, TrangThai st) {
		ServerPlayer p = l.p();
		int n = goiHon(l, st, TRAN_NGUOI, SONG_BAY);
		if (n == 0) {
			Chu.nhanh(p, "Quanh đây đã đủ hồn thú, đợi một con tan rồi gọi tiếp.", ChatFormatting.GRAY);
			return false;
		}
		chiaMuc(p, st, chonMuc(p, st, 16));
		tieng(p.level(), p.position(), "entity.wolf_big.growl", 1.1, 0.8);
		tieng(p.level(), p.position(), "entity.wolf_angry.ambient", 0.9, 0.9);
		return true;
	}

	private static boolean ketUoc(Luot l, TrangThai st) {
		ServerPlayer p = l.p();
		if (st.uoc != null) {
			thaUoc(st);
			Chu.nhanh(p, "Đã thôi Kết Ước.", ChatFormatting.GRAY);
			return true;
		}
		int con = st.nghiToi - Nhip2.tick();
		if (con > 0) {
			Chu.nhanh(p, "Thú còn mệt, đợi " + Math.ceilDiv(con, 20) + " giây.", ChatFormatting.GRAY);
			return false;
		}
		LivingEntity thu = chonNhin(p, quetThu(p, false), LivingEntity::getMaxHealth);
		st.hon.removeIf(h -> h.isRemoved() || !h.isAlive());
		if (thu == null) { // chưa nuôi con nào: một hồn sói ở lại tới khi thôi ước
			if (st.hon.isEmpty() && goiHon(l, st, 1, SONG_BAY) == 0) {
				Chu.nhanh(p, "Không có thú nào của bạn trong 16 khối.", ChatFormatting.GRAY);
				return false;
			}
			st.hon.getLast().het = Nhip2.tick() + (1 << 28);
			thu = st.hon.getLast();
		}
		double hq = Math.clamp(l.hieuQua(), 0, 1);
		var mau = thu.getAttribute(Attributes.MAX_HEALTH);
		float tyLe = thu.getHealth() / thu.getMaxHealth();
		if (mau != null) mau.addOrUpdateTransientModifier(new AttributeModifier(UOC, THEM_MAU * hq, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		thu.setHealth(thu.getMaxHealth() * tyLe);
		st.uoc = thu;
		st.phanGanh = GANH * hq;
		st.uocGan = true;
		duong(p.level(), he(p).hat(), p.position().add(0, 1, 0), thu.position().add(0, thu.getBbHeight() * 0.6, 0));
		hat(p.level(), ParticleTypes.HEART, thu.position().add(0, thu.getBbHeight() + 0.3, 0), 5, 0.3);
		tieng(p.level(), thu.position(), "entity.wolf_cute.pant", 1, 0.9);
		tieng(p.level(), p.position(), "block.amethyst_block.chime", 1, 0.7);
		Chu.nhanh(p, "Đã Kết Ước với " + thu.getName().getString() + ".", ChatFormatting.GREEN);
		return true;
	}

	/** Bỏ ước: trả máu tối đa về như cũ, giữ nguyên tỉ lệ máu. */
	private static void thaUoc(TrangThai st) {
		LivingEntity t = st.uoc;
		st.uoc = null;
		st.uocGan = false;
		st.phanGanh = 0;
		if (t == null || t.isRemoved()) return;
		float tyLe = t.getHealth() / t.getMaxHealth();
		var mau = t.getAttribute(Attributes.MAX_HEALTH);
		if (mau != null && mau.removeModifier(UOC) && t.isAlive()) t.setHealth(t.getMaxHealth() * tyLe);
		if (t instanceof HonSoi h && h.het - Nhip2.tick() > SONG_BAY) h.tan();
	}

	private static void dutUoc(ServerPlayer p, TrangThai st, String vi) {
		thaUoc(st);
		st.nghiToi = Nhip2.tick() + NGHI_UOC;
		tieng(p.level(), p.position(), "entity.wolf_sad.whine", 1, 0.8);
		Chu.nhanh(p, vi, ChatFormatting.RED);
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!p.isAlive() || Guc.dangGuc(p)) return false;
		TrangThai st = lay(p);
		LivingEntity muc = chonMuc(p, st, 16);
		if (muc == null) {
			Chu.nhanh(p, "Nhìn vào con mồi trong 16 khối rồi thổi hiệu lệnh.", ChatFormatting.GRAY);
			return false;
		}
		boolean du = l.bac() >= 8;
		int lau = du ? 120 : 60;
		List<LivingEntity> thu = quetThu(p, true);
		st.hon.removeIf(h -> h.isRemoved() || !h.isAlive());
		if (st.hon.isEmpty() && thu.isEmpty()) goiHon(l, st, TRAN_NGUOI, lau);
		List<LivingEntity> bay = new ArrayList<>(st.hon);
		bay.addAll(thu);
		if (st.uoc != null && !bay.contains(st.uoc)) st.uoc.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, lau, 4, false, false));
		if (bay.isEmpty()) bay.add(p); // server đã đủ hồn thú: chủ tự dẫn đòn
		st.batTuToi = Nhip2.tick() + lau;
		ServerLevel w = p.level();
		for (LivingEntity t : bay) {
			if (t == p) continue;
			t.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, lau, 4, false, false)); // tự hết, không sót lại trên thú thật
			if (t instanceof Mob m) m.setTarget(muc);
			if (t instanceof HonSoi h && h.distanceTo(muc) > 3) h.setDeltaMovement(muc.position().subtract(h.position()).normalize().scale(0.95).add(0, 0.35, 0));
		}
		muc.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, khongChe(60, laBoss(muc)), 3), p);
		tieng(w, p.position(), "item.goat_horn.sound.2", 0.7, 1);
		tieng(w, p.position(), "entity.wolf_big.growl", 1.3, 0.6);
		double phan = chiaDeu(l.st(du ? 2.5 : 1.5), bay.size());
		ParticleOptions hatHe = he(p).hat();
		LivingEntity[] nham = {muc};
		Nhip2.lap(4, bay.size(), i -> {
			if (p.isRemoved() || !p.isAlive() || Guc.dangGuc(p) || p.level() != w) return false;
			if (!GayDon.duoc(p, nham[0])) nham[0] = gan(p, nham[0].position(), 8);
			if (nham[0] == null) return false;
			LivingEntity t = bay.get(i);
			Vec3 toi = nham[0].position().add(0, nham[0].getBbHeight() * 0.5, 0);
			if (t.level() == w) duong(w, hatHe, t.position().add(0, t.getBbHeight() * 0.6, 0), toi);
			hat(w, ParticleTypes.SWEEP_ATTACK, toi, 1, 0.2);
			tieng(w, toi, "entity.wolf_angry.growl", 0.8, 0.9 + 0.08 * i);
			danh(p, nham[0], phan);
			return true;
		});
		return true;
	}

	// ---------- nhịp và móc ----------
	@Override
	public void nhip(Luot l) {
		ServerPlayer p = l.p();
		TrangThai st = lay(p);
		int nay = Nhip2.tick();
		st.nhipCuoi = nay;
		if (nay - st.mucLuc > 100) st.muc = null;
		st.motMinh = l.doi().stream().allMatch(x -> x == p);
		st.hon.removeIf(h -> {
			if (!h.isRemoved() && (nay >= h.het || h.level() != p.level() || h.chu != p)) h.tan();
			return h.isRemoved() || !h.isAlive();
		});
		if (st.dem++ % 4 == 0) chungNhip(l, st);
		if (st.dem % 2 == 0 && !st.hon.isEmpty()) chiaMuc(p, st, chonMuc(p, st, 12));
		if (st.uoc != null) giuUoc(l, st);
	}

	/** Nội tại: thú thật đứng gần cùng chia một phần sức đánh của chủ và mang giáp theo bậc. LopDon đã tính đòn của thú là đòn của chủ nên hệ số bậc, Uy Hiếp có sẵn. */
	private static void chungNhip(Luot l, TrangThai st) {
		List<LivingEntity> moi = quetThu(l.p(), false);
		for (LivingEntity t : st.thu) if (!moi.contains(t)) goHeSo(t);
		st.thu = moi;
		double danh = chiaDeu(l.st(PHAN_THU), (int) moi.stream().filter(t -> t.getAttribute(Attributes.ATTACK_DAMAGE) != null).count());
		for (LivingEntity t : moi) {
			var a = t.getAttribute(Attributes.ATTACK_DAMAGE);
			if (a != null) a.addOrUpdateTransientModifier(new AttributeModifier(DANH, danh, AttributeModifier.Operation.ADD_VALUE));
			var g = t.getAttribute(Attributes.ARMOR);
			if (g != null) g.addOrUpdateTransientModifier(new AttributeModifier(GIAP, l.bac(), AttributeModifier.Operation.ADD_VALUE));
		}
	}

	private static void goHeSo(LivingEntity t) {
		if (t.isRemoved()) return;
		var a = t.getAttribute(Attributes.ATTACK_DAMAGE);
		if (a != null) a.removeModifier(DANH);
		var g = t.getAttribute(Attributes.ARMOR);
		if (g != null) g.removeModifier(GIAP);
	}

	/** Mỗi nửa giây thú tự hồi 1 % máu; mỗi 5 giây nhường máu cho người yếu nhất trong đội. */
	private static void giuUoc(Luot l, TrangThai st) {
		ServerPlayer p = l.p();
		LivingEntity t = st.uoc;
		if (t.isRemoved() || !t.isAlive() || t.level() != p.level()) {
			dutUoc(p, st, "Thú kết ước không còn ở đây.");
			return;
		}
		if (!giuDuocUoc(l.bac(), l.nhanh())) {
			thaUoc(st);
			Chu.nhanh(p, "Vũ khí này theo nhánh Bầy Đàn, không giữ được Kết Ước.", ChatFormatting.GRAY);
			return;
		}
		double xa = t.distanceTo(p);
		st.uocGan = xa <= TAM_THU;
		if (xa > TAM_UOC) {
			dutUoc(p, st, "Thú kết ước ở quá xa, ước đã đứt.");
			return;
		}
		t.heal(t.getMaxHealth() * 0.01F);
		if (st.dem % 4 == 0) duong(p.level(), he(p).hat(), p.position().add(0, 0.8, 0), t.position().add(0, t.getBbHeight() * 0.5, 0));
		if (st.dem % 10 != 0) return;
		List<ServerPlayer> ds = new ArrayList<>(l.doi());
		if (!ds.contains(p)) ds.add(p);
		ServerPlayer yeu = ds.stream().filter(x -> x.isAlive() && !Guc.dangGuc(x) && !VaiCuongChien.dangTiec(x) && x.level() == p.level() && x.distanceTo(p) <= TAM_THU && x.getHealth() < x.getMaxHealth() * 0.6F)
			.min(Comparator.comparingDouble(x -> x.getHealth() / x.getMaxHealth())).orElse(null);
		if (yeu == null || kiet(t.getHealth() * 0.7, t.getMaxHealth())) return;
		int nay = Nhip2.tick();
		HOI.values().removeIf(x -> x.het(nay));
		double hoi = HOI.computeIfAbsent(yeu.getUUID(), k -> new SoHoi()).nhan(nay, mauXin(yeu.getMaxHealth(), st.phanGanh / GANH, yeu == p ? 1 : SoVai.phanChoBan(p)), yeu.getMaxHealth());
		if (hoi <= 0) return;
		float truoc = yeu.getHealth();
		yeu.heal((float) hoi);
		if (yeu != p) SoVai.ghiTro(p, yeu.getHealth() - truoc);
		if (nay >= st.batTuToi) t.setHealth((float) conLai(t.getHealth(), hoi * 0.5));
		hat(p.level(), ParticleTypes.HEART, yeu.position().add(0, 2.1, 0), 2, 0.25);
		tieng(p.level(), yeu.position(), "entity.wolf_cute.pant", 0.7, 1.2);
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float satThuong) {
		TrangThai st = lay(l.p());
		if (s.getEntity() == l.p() && GayDon.duoc(l.p(), nan)) { // thú cắn cũng tới đây, nhưng mục tiêu là do chủ chọn
			st.muc = nan;
			st.mucLuc = Nhip2.tick();
			for (HonSoi h : st.hon) if (!h.ban()) h.setTarget(nan);
		}
		double v = st.vachCho;
		st.vachCho = 0;
		return v;
	}

	@Override
	public double biDanh(Luot l, LivingEntity ke, float satThuong, boolean chan) {
		ServerPlayer p = l.p();
		TrangThai st = lay(p);
		if (st.muc == null || !st.muc.isAlive()) {
			st.muc = ke;
			st.mucLuc = Nhip2.tick();
		}
		LivingEntity t = st.uoc;
		if (t == null || !st.uocGan || t.isRemoved() || !t.isAlive() || Nhip2.tick() < st.batTuToi) return 0;
		double ganh = ganhThay(SoVai.matThat(p, satThuong), st.phanGanh);
		if (ganh <= 0) return 0;
		t.setHealth((float) conLai(t.getHealth(), ganh));
		hat(p.level(), he(p).hat(), t.position().add(0, t.getBbHeight() * 0.6, 0), 6, 0.25);
		if (kiet(t.getHealth(), t.getMaxHealth())) dutUoc(p, st, "Thú kiệt sức, ước đã đứt. Cho nó ăn rồi Kết Ước lại.");
		return 0;
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		TrangThai st = TT.get(p.getUUID());
		return st == null ? 1 : heChu(d.nguoiDanh(), st.motMinh, st.uocGan ? st.phanGanh : 0);
	}

	@Override
	public void roi(ServerPlayer p) {
		don(p.getUUID());
	}

	private static void don(UUID id) {
		TrangThai st = TT.remove(id);
		if (TT.isEmpty()) HOI.clear();
		if (st == null) return;
		thaUoc(st);
		st.thu.forEach(VaiNguLinhSu::goHeSo);
		List.copyOf(st.hon).forEach(HonSoi::tan);
		st.hon.clear();
	}

	private static TrangThai lay(ServerPlayer p) {
		TrangThai st = TT.get(p.getUUID());
		if (st == null) {
			TT.put(p.getUUID(), st = new TrangThai());
			st.nhipCuoi = Nhip2.tick();
			canh(p.getUUID(), st);
		}
		return st;
	}

	/** Khung ngừng gọi nhịp (cất vũ khí, chết) quá 3 giây thì tự dọn, để thú không giữ mãi phần của vai. */
	private static void canh(UUID id, TrangThai st) {
		Nhip2.sau(20, () -> {
			if (TT.get(id) != st) return;
			if (Nhip2.tick() - st.nhipCuoi > 60) don(id);
			else canh(id, st);
		});
	}

	// ---------- chọn ----------
	/** Thú thật của p trong 16 khối, gần trước, tối đa 8 con; san: chỉ con đi săn được (không ngồi, không chở ai, có sức cắn). */
	private static List<LivingEntity> quetThu(ServerPlayer p, boolean san) {
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_THU), e -> e instanceof OwnableEntity o && !(e instanceof HonSoi) && e.isAlive() && o.getOwner() == p
				&& (!san || e instanceof Mob && !e.isVehicle() && !e.isPassenger() && e.getAttribute(Attributes.ATTACK_DAMAGE) != null && !(e instanceof TamableAnimal t && t.isOrderedToSit())))
			.stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(p))).limit(TOI_DA_THU).toList();
	}

	/** Con vừa đánh hay vừa đánh mình trong 5 giây, rồi tới con đang nhìn, rồi con gần nhất. */
	private static @Nullable LivingEntity chonMuc(ServerPlayer p, TrangThai st, double tam) {
		if (st.muc != null && Nhip2.tick() - st.mucLuc <= 100 && GayDon.duoc(p, st.muc) && st.muc.distanceTo(p) <= tam + 8) return st.muc;
		return chonNhin(p, p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(Math.min(tam, 16)), e -> GayDon.duoc(p, e) && dangDu(e) && p.hasLineOfSight(e)), e -> -e.distanceTo(p));
	}

	private static @Nullable LivingEntity gan(ServerPlayer p, Vec3 c, double r) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r), e -> GayDon.duoc(p, e) && dangDu(e)).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(c))).orElse(null);
	}

	/** Con nằm đúng hướng nhìn (lệch dưới 15 độ) được chọn trước; không có thì con điểm cao nhất. */
	private static @Nullable LivingEntity chonNhin(ServerPlayer p, List<LivingEntity> ds, ToDoubleFunction<LivingEntity> diem) {
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
		return ds.stream().max(Comparator.<LivingEntity>comparingInt(e -> e.getBoundingBox().getCenter().subtract(mat).normalize().dot(nhin) > 0.966 ? 1 : 0).thenComparingDouble(diem)).orElse(null);
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || e.getType() == EntityTypes.WARDEN || laBoss(e.entityTags());
	}

	private static He he(ServerPlayer p) {
		var o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		return He.cua(o == null ? "tro" : Json2.chu(o, "he", "tro"));
	}

	// ---------- hình và tiếng ----------
	private static Identifier ma(String s) {
		return Identifier.fromNamespaceAndPath("thapdem", "ngu_linh." + s);
	}

	private static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int n, double toa) {
		w.sendParticles(h, c.x, c.y, c.z, n, toa, toa, toa, 0.02);
	}

	private static void duong(ServerLevel w, ParticleOptions h, Vec3 a, Vec3 b) {
		int n = Math.clamp((int) (a.distanceTo(b) * 1.5), 2, 24);
		for (int i = 0; i <= n; i++) hat(w, h, a.lerp(b, (double) i / n), 1, 0);
	}

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
