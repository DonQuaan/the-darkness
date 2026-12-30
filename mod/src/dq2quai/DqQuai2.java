package dq2quai;

import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Lenh2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.loi.LuatDon;
import dqboss.DqBoss;
import dqchung.DonDung;
import dqchung.Guc;
import dqchung.HoSo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Khung chạy các loài quái 2.0: nối sổ (SoQuai) với nhịp game, đòn đánh, cái chết, phần thưởng và lệnh /dq20 quai. */
final class DqQuai2 implements Goi2 {
	/** Mỗi con được xét một lần trong chừng này tick. */
	static final int CHU_KY = 10;
	/** Không ai trong chừng này khối thì con quái chỉ sống như thường. */
	private static final double GAN = 48;
	private static final double DUOI = 16;
	/** Người chạy xa hơn chừng này thì con quái được khung chỉ mục tiêu thôi đuổi. */
	private static final double BO = 32;
	/** Quái của trận raid: sân rộng, cửa cách bệ tới chừng 74 khối, nên thay cho GAN và BO là đúng tầm nhìn TranRaid đặt cho chúng. */
	private static final double TRAN = 96;
	static final int HOI_CHAM = 20;
	private static final double RONG_CHAM = 0.35;
	/** Dơi được khung lái: khối mỗi tick. */
	private static final double TOC_DOI = 0.3;
	/** Ốc anh vũ chỉ lao được khi mục tiêu còn trong chừng 11 khối: xa hơn số này thì khung đưa nó lại gần. */
	private static final double GAN_LAO = 8;
	private static final int LENH_TOI_DA = 20;
	/** Các nết tự lo chỗ đứng của con quái; khung không đuổi thay. */
	private static final List<String> TU_DI = List.of("giu_khoang_cach", "rinh_sau", "canh_giu");
	/**
	 * Bậc của lớp chịu đòn trong LopDon. Bậc CO_CHE bị LuatDon ép chung về [0,70; 1,35], giáp 0,2 hay điểm yếu 2,2 của nết sẽ mất tác dụng;
	 * bậc KHE đứng cùng phía sau Uy Hiếp mà nhân đủ, nên giữ được khoảng [0,05; 2,2] của SoQuai.chiu.
	 */
	static final int BAC = LuatDon.KHE;
	/** Múc cá, kỳ nhông vào xô xét sau mọi bên khác: chỗ nào cấm chạm thì đã chặn trước. */
	private static final Identifier PHA_XO = Identifier.fromNamespaceAndPath("dq2", "muc_xo");
	/** Pha xếp sau pha mặc định: Runeforged đặt lại máu cho quái ngay trong ENTITY_LOAD ở pha mặc định. */
	private static final Identifier PHA_XAC = Identifier.fromNamespaceAndPath("dq2", "xac_dang_nga");
	/** Pha xếp trước pha mặc định: xem con vừa nạp có đang ngã không, khi Runeforged chưa kịp trả máu. */
	private static final Identifier PHA_XAC_TRUOC = Identifier.fromNamespaceAndPath("dq2", "xac_truoc");
	/** Thân đang ngã vừa nạp lên, chờ pha sau đưa máu về 0. Giữ yếu: pha giữa có ném lỗi thì cũng không kẹt lại. */
	private static final Set<Entity> XAC = Collections.newSetFromMap(new WeakHashMap<>());
	/** Chỉ số các nết cộng tạm vào con quái. */
	private static final List<Identifier> TAM = List.of(NetTheoDan.DAN, NetManhDem.DANH, NetManhDem.TOC, NetManhMua.DANH);

	@Override
	public void dangKy() {
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> thu(() -> {
			if (e instanceof AbstractArrow t) tenBan(t);
			else SoQuai.nap(e);
		}));
		// Con được lưu lúc đang ngã mà nạp lại thì Runeforged trả cho một chút máu: thành xác sống, hạ được lần nữa và rơi đồ lần nữa.
		// Đưa máu về 0 để nó ngã nốt; die() không chạy lại. Boss trong sổ trận do SoTran lo nên chừa ra.
		// Xét ở pha trước để bắt cả con bị hạ đúng nhịp chunk tắt (máu 0 mà chưa kịp đếm nhịp ngã), và cả thú không thuộc loài địch mà mod này dùng làm quái.
		ServerEntityEvents.ENTITY_LOAD.addPhaseOrdering(PHA_XAC_TRUOC, Event.DEFAULT_PHASE);
		ServerEntityEvents.ENTITY_LOAD.addPhaseOrdering(Event.DEFAULT_PHASE, PHA_XAC);
		ServerEntityEvents.ENTITY_LOAD.register(PHA_XAC_TRUOC, (e, w) -> {
			if (dangNga(e)) XAC.add(e);
		});
		ServerEntityEvents.ENTITY_LOAD.register(PHA_XAC, (e, w) -> {
			boolean truoc = XAC.remove(e);
			if ((truoc || dangNga(e)) && e instanceof LivingEntity x && !x.entityTags().contains(DqBoss.THE)) x.setHealth(0);
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> SoQuai.bo(e));
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> thu(() -> SoQuai.hoaCon(moi)));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, s) -> thu(() -> chet(e, s)));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> SoQuai.quenHet());
		// đồ bị cắp còn treo từ phiên trước về chủ ngay lúc mở, kể cả khi nd.quai đang tắt
		ServerLifecycleEvents.SERVER_STARTED.register(s -> thu(() -> NetCapDo.traMoCoi(s)));
		UseEntityCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, PHA_XO);
		UseEntityCallback.EVENT.register(PHA_XO, (p, w, tay, e, cham) -> p instanceof ServerPlayer x && !x.isSpectator() && e instanceof Mob m && m.isAlive() ? mucXo(x, tay, m) : InteractionResult.PASS);
		Nhip2.moi(1, s -> nhip(Nhip2.tick()));
		Nhip2.BI_DANH.add(DqQuai2::danhTrung);
		Nhip2.HA_QUAI.add(DqQuai2::haQuai);
		LopDon.them("dq2quai.net", BAC, DqQuai2::chiu);
		Lenh2.dang("quai", DqQuai2::lenh);
	}

	private static void thu(Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] loi trong khung quai", e);
		}
	}

	// ---------- Nhịp ----------
	/** Con mang số id này có tới lượt ở tick nay không: đều đặn mỗi CHU_KY tick, các con rải lệch nhau. */
	static boolean denLuot(int id, int nay) {
		return Math.floorMod(id + nay, CHU_KY) == 0;
	}

	private static void nhip(int nay) {
		if (SoQuai.SO.isEmpty()) return;
		// chọn trước rồi mới chạy: nết gọi bầy, phân thân thêm con vào sổ ngay trong lúc này
		List<SoQuai.Song> luot = new ArrayList<>();
		for (SoQuai.Song s : SoQuai.SO.values()) if (denLuot(s.m.getId(), nay)) luot.add(s);
		if (luot.isEmpty()) return;
		boolean bat = Bat.co("nd.quai");
		for (SoQuai.Song s : luot) thu(() -> motCon(s, nay, bat));
	}

	private static void motCon(SoQuai.Song s, int nay, boolean bat) {
		Mob m = s.m;
		if (m.isRemoved() || !(m.level() instanceof ServerLevel w) || w.getEntity(m.getUUID()) != m) {
			SoQuai.bo(m); // dựng xong mà không thêm được vào thế giới
			return;
		}
		if (SoQuai.coChu(m)) {
			SoQuai.goThe(m);
			SoQuai.bo(m);
			return;
		}
		SoQuai.giuDe(m, s.loai);
		if (!bat) {
			goTam(m);
			return;
		}
		if (!m.isAlive()) return;
		if (w.getNearestPlayer(m, tamXet(quaiTran(m))) == null) return;
		if (s.loai.dich()) {
			if (khungChi(m)) duoi(s, w, nay);
			// thầy phép của game không có việc nào tự đi tới mục tiêu: trong trận thì dắt nó vào tầm, kẻo đứng mãi ở cửa
			else if (m instanceof Evoker && quaiTran(m) && !dangOm(m) && !SoQuai.dangKhoa(m) && m.getTarget() != null && m.distanceToSqr(m.getTarget()) > DUOI * DUOI) diToi(m, m.getTarget());
		} else if (m instanceof Fox && s.loai.cham()) duoiKeChoc(s, w, nay);
		if ((s.loai.cham() || m instanceof Drowned) && nay - s.chamLuc >= HOI_CHAM) cham(s, w, nay);
		for (SoQuai.Gan g : List.copyOf(s.net)) {
			if (!m.isAlive()) return;
			if (netNghi(g.ma(), dangOm(m))) continue;
			SoQuai.chay(g, x -> x.net().nhip(x.con(), nay));
		}
	}

	/** Kẻ cắp đang ôm đồ chạy. Hỏi sổ của nết cắp đồ chứ không nhìn viền sáng: tên quang phổ, cúp soi quái, ổ quái sắp dọn xong cũng làm quái phát sáng. */
	/** Thân sống (không phải người) đang trong lúc ngã: đã đếm nhịp ngã hoặc máu đã cạn. */
	private static boolean dangNga(Entity e) {
		return e instanceof LivingEntity x && !(e instanceof Player) && (x.deathTime > 0 || !(x.getHealth() > 0));
	}

	static boolean dangOm(Mob m) {
		return NetCapDo.dangOm(m);
	}

	/** Đang ôm đồ thì chỉ lo chạy, mọi nết khác nghỉ. */
	static boolean netNghi(String net, boolean om) {
		return om && !net.equals("cap_do");
	}

	/** Hệ vừa tắt: gỡ phần sức nết cộng tạm, con quái còn lại đúng chỉ số của loài. Bật lại thì nết tự cộng. */
	private static void goTam(Mob m) {
		for (Holder<Attribute> a : List.of(Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED)) {
			AttributeInstance x = m.getAttribute(a);
			if (x != null) for (Identifier ma : TAM) x.removeModifier(ma);
		}
	}

	private static boolean danhDuoc(Player p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && !(p instanceof ServerPlayer x && Guc.dangGuc(x));
	}

	private static boolean quaiTran(Mob m) {
		return m.entityTags().contains(SoQuai.THE_TRAN);
	}

	/** Không ai trong chừng này khối thì khung bỏ lượt của con quái. */
	static double tamXet(boolean tran) {
		return tran ? TRAN : GAN;
	}

	/** Mục tiêu còn đáng đuổi: cùng chiều và chưa chạy quá BO khối. */
	static boolean conDuoi(boolean cungChieu, double xa2) {
		return conDuoi(cungChieu, xa2, false);
	}

	/** Như trên, quái của trận thì đuổi tới TRAN khối. */
	static boolean conDuoi(boolean cungChieu, double xa2, boolean tran) {
		double bo = tran ? TRAN : BO;
		return cungChieu && xa2 <= bo * bo;
	}

	/**
	 * Nết trong TU_DI có được khung để tự lo chỗ đứng không. Quái của trận chỉ được khi đã vào trong BO khối, vì giữ khoảng cách và rình sau không
	 * tự đi từ xa hơn; nết canh giữ bỏ qua quái của trận (NetCanhGiu.nhip) nên không bao giờ được.
	 */
	static boolean mienDat(String net, double xa2, boolean tran) {
		return !tran || !net.equals("canh_giu") && xa2 <= BO * BO;
	}

	/** Người gần nhất còn đánh được trong tầm nhìn ra; người đang gục hay đang xây đứng gần hơn không che mất người khác. */
	private static @Nullable ServerPlayer nguoiGan(Mob m, ServerLevel w) {
		ServerPlayer chon = null;
		double gan = DUOI * DUOI;
		for (ServerPlayer p : w.players()) {
			double d = m.distanceToSqr(p);
			if (d > gan || !danhDuoc(p) || !nhinRa(d, p.getVisibilityPercent(w, m))) continue;
			gan = d;
			chon = p;
		}
		return chon;
	}

	/** Tầm nhắm co lại khi người rón rén hay tàng hình, như luật nhắm của quái gốc: tàng hình không giáp thì phải sát 2 khối mới lộ. */
	static boolean nhinRa(double xa2, double ro) {
		double tam = Math.max(2, DUOI * Math.min(1, ro));
		return xa2 <= tam * tam;
	}

	/** Thân thú hay quái trung tính (enderman): không bao giờ tự gây sự với người. */
	private static boolean khongTuGay(Mob m) {
		return !(m instanceof Enemy) || m instanceof NeutralMob;
	}

	/** Thân mà khung phải chỉ mục tiêu: loại không tự gây sự, và quái địch có lúc bỏ qua người (xem canChi). */
	static boolean khungChi(Mob m) {
		return khongTuGay(m) || m instanceof Spider || m instanceof Drowned || m instanceof Creaking || m instanceof Piglin;
	}

	/**
	 * Ngay lúc này thân có đang bỏ qua người không: nhện ở chỗ sáng, xác đuối lúc trời sáng, người gỗ chưa bị ai nhìn, heo gặp người mặc vàng. Heo
	 * đang chạy khỏi thứ nó sợ thì để nó chạy. Người gỗ bị nhìn thì vẫn đứng im như thân gốc.
	 */
	private static boolean canChi(Mob m) {
		if (khongTuGay(m)) return true;
		if (m instanceof Spider) return m.getLightLevelDependentMagicValue() >= 0.5f;
		if (m instanceof Drowned) return m.level().isBrightOutside();
		if (m instanceof Creaking x) return !x.isActive();
		return m instanceof Piglin && !m.getBrain().hasMemoryValue(MemoryModuleType.AVOID_TARGET);
	}

	/** Đòn lên người này có phải do khung gây hộ không. Xác đuối lúc trời sáng chỉ tự đánh người ở dưới nước: người trên cạn thì khung đánh thay. */
	static boolean khungDanh(Mob m, SoQuai.Loai l, LivingEntity nan) {
		return l.cham() || l.dich() && l.danh() > 0 && nan instanceof Player && m instanceof Drowned x && !x.okTarget(nan);
	}

	/** Loài thù địch trên thân không tự gây sự: khung chỉ mục tiêu, thân không biết đánh thì khung dắt tới sát người. */
	private static void duoi(SoQuai.Song s, ServerLevel w, int nay) {
		Mob m = s.m;
		if (dangOm(m) || SoQuai.dangKhoa(m)) return; // đừng kéo kẻ cắp hay con đang bị bắt bỏ chạy về phía người
		LivingEntity dich = m.getTarget();
		if (dich != null && (!conDuoi(dich.level() == w, m.distanceToSqr(dich), quaiTran(m)) || dich instanceof Player p && !danhDuoc(p))) {
			SoQuai.boNham(m);
			dich = null;
		}
		if (!(dich instanceof Player) && canChi(m)) {
			ServerPlayer p = nguoiGan(m, w);
			// quái địch gốc phải thấy người mới nhắm
			if (p != null && (khongTuGay(m) || m.hasLineOfSight(p))) {
				// ong có mục tiêu là nổi giận, đốt một phát rồi rụng ngòi mà chết: chỉ dắt nó tới, đòn chạm đốt thay
				if (!(m instanceof Bee)) SoQuai.nham(m, p);
				dich = p;
			}
		}
		if (dich == null) return;
		if (m instanceof AbstractNautilus) {
			// mối thù có hạn, còn mục tiêu thường thì không: hết hạn là nhắc lại
			if (!m.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT)) SoQuai.nham(m, dich);
			if (m.distanceToSqr(dich) > GAN_LAO * GAN_LAO) apSat(s, dich, nay);
		} else if (khungDanh(m, s.loai, dich)) apSat(s, dich, nay);
	}

	/** Cáo trung lập: thân gốc bị đánh chỉ biết chạy. Ai vừa đánh nó thì nó quay lại đuổi; game quên người đánh sau 5 giây yên, lúc ấy nó thôi. */
	private static void duoiKeChoc(SoQuai.Song s, ServerLevel w, int nay) {
		Mob m = s.m;
		if (dangOm(m)) return;
		if (m.getLastHurtByMob() instanceof ServerPlayer p && p.level() == w && danhDuoc(p)) {
			if (m.getTarget() != p) SoQuai.nham(m, p);
			apSat(s, p, nay);
		} else if (m.getTarget() instanceof Player) SoQuai.boNham(m);
	}

	/** Dắt con quái tới tận chỗ người để đòn chạm với tới, trừ khi một nết đang tự lo chỗ đứng. */
	private static void apSat(SoQuai.Song s, LivingEntity dich, int nay) {
		Mob m = s.m;
		if (m.isVehicle()) return;
		boolean tran = quaiTran(m);
		for (String n : TU_DI) if (s.co(n) && mienDat(n, m.distanceToSqr(dich), tran)) return;
		if (!(m instanceof net.minecraft.world.entity.ambient.Bat x)) diToi(m, dich);
		else if (nay - s.chamLuc >= HOI_CHAM) bayToi(x, dich); // vừa cắn xong thì để nó lượn ra, người chơi có nhịp đánh trả
	}

	/** Đi tới đúng ô của người: đường đi mặc định của game dừng cách một ô, thân nhỏ đứng đó thì hộp người và hộp quái chưa chạm nhau. */
	static void diToi(Mob m, LivingEntity dich) {
		m.getNavigation().moveTo(dich, 0, 1.1);
	}

	/** Dơi không dùng đường đi, mỗi tick nó bay về một điểm ngẫu nhiên: khung lái thẳng vào người cho tới lượt sau. */
	private static void bayToi(net.minecraft.world.entity.ambient.Bat m, LivingEntity dich) {
		if (m.isNoAi()) return;
		m.setResting(false);
		Nhip2.lap(2, CHU_KY / 2, i -> {
			if (!m.isAlive() || !dich.isAlive() || dich.level() != m.level() || NetDayLui.dangBan(m)) return false;
			Vec3 d = dich.position().add(0, dich.getBbHeight() * 0.6, 0).subtract(m.position());
			double xa = d.length();
			if (xa > 0.3) m.setDeltaMovement(d.scale(Math.min(TOC_DOI, xa / 2) / xa));
			return true;
		});
	}

	/** Đòn chạm: thân chạm người thì người mất chi_so.danh máu. Loài trung lập chỉ chạm đau với người đã gây với nó. */
	private static void cham(SoQuai.Song s, ServerLevel w, int nay) {
		Mob m = s.m;
		var hop = m.getBoundingBox().inflate(RONG_CHAM);
		for (ServerPlayer p : List.copyOf(w.players())) {
			if (!hop.intersects(p.getBoundingBox()) || !danhDuoc(p) || m.hasPassenger(p) || !khungDanh(m, s.loai, p)) continue;
			if (!s.loai.dich() && m.getTarget() != p && m.getLastHurtByMob() != p) continue;
			s.chamLuc = nay;
			s.dangCham = true;
			try {
				if (!gay(m, p, phanCon(m, s.loai.danh()))) return;
			} finally {
				s.dangCham = false;
			}
			// thân thú hiền không vung tay: hạt và tiếng của hệ cho người chơi biết vừa mất máu vì chạm vào nó
			w.sendParticles(s.loai.he().hat(), p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(), 8, 0.25, 0.3, 0.25, 0.02);
			w.playSound(null, m.getX(), m.getY(), m.getZ(), s.loai.he().tieng(), SoundSource.HOSTILE, 0.7f, 1.3f);
			return;
		}
	}

	/**
	 * Con m gây cho nan đúng st máu (trước giáp và độ khó), dưới tên một đòn của chính nó. Khung và mọi nết đều gây đòn qua đây: có MCEndgame thì
	 * đòn mang tên quái được tính lại từ chỉ số đánh tay, số truyền vào bị bỏ, nên vũng 2 máu thành trọn một nhát còn thân không có chỉ số ấy
	 * (ngựa) đánh ra 0.
	 */
	static boolean gay(Mob m, LivingEntity nan, double st) {
		if (!(st > 0) || !(nan.level() instanceof ServerLevel w)) return false;
		DonDung.ep(nan, m, (float) st);
		try {
			return nan.hurtServer(w, w.damageSources().mobAttack(m), (float) st);
		} finally {
			DonDung.thoi(); // đòn bị đỡ trọn hay không vào thì số ép còn treo
		}
	}

	/** Đòn chạm không đi qua chỉ số của thân, nên con nhỏ tách ra phải được giảm ở đây. */
	static double danhCham(double danh, boolean conNho) {
		return conNho ? danh * NetPhanThan.PHAN_DANH : danh;
	}

	/** Số đau lấy thẳng từ dữ liệu (đòn chạm, vật ném, vũng, nổ xác) khi con này ra đòn: con nhỏ tách ra thì giảm. */
	static double phanCon(Mob m, double st) {
		return danhCham(st, m.entityTags().contains(NetPhanThan.CON));
	}

	// ---------- Đòn và cái chết ----------
	/** Sát thương gốc của mũi tên để trúng thẳng thì đúng bằng danh: game lấy tốc độ bay (quái bắn 1,6) nhân số này rồi làm tròn lên. */
	static double gocTen(double danh) {
		return Math.max(0.5, danh - 0.5) / 1.6;
	}

	/** Tên của thân cầm cung, nỏ không lấy chỉ số sát thương của con bắn: gắn vào lúc tên vừa bay ra, gồm cả phần nết đang cộng thêm. */
	private static void tenBan(AbstractArrow t) {
		SoQuai.Song s = t.getOwner() instanceof Mob m ? SoQuai.cua(m) : null;
		if (s == null || s.loai.danh() <= 0 || !Bat.co("nd.quai")) return;
		var a = s.m.getAttribute(Attributes.ATTACK_DAMAGE);
		t.setBaseDamage(gocTen(a == null ? s.loai.danh() : a.getValue()));
	}

	private static double chiu(LopDon.Don d) {
		if (!d.nguoiDanh()) return 1;
		SoQuai.Song s = SoQuai.cua(d.doi());
		return s == null || s.net.isEmpty() || !Bat.co("nd.quai") ? 1 : SoQuai.chiu(s.net, d.nguon());
	}

	private static void danhTrung(ServerPlayer p, LivingEntity ke, DamageSource nguon, float st) {
		SoQuai.Song s = SoQuai.cua(ke);
		if (s == null || s.dangTrung || !Bat.co("nd.quai")) return;
		s.dangTrung = true;
		try {
			for (SoQuai.Gan g : List.copyOf(s.net)) SoQuai.chay(g, x -> x.net().danhTrung(x.con(), p, st));
		} finally {
			s.dangTrung = false;
		}
	}

	private static void chet(LivingEntity e, DamageSource nguon) {
		SoQuai.Song s = SoQuai.cua(e);
		if (s == null || !Bat.co("nd.quai")) return;
		for (SoQuai.Gan g : List.copyOf(s.net)) SoQuai.chay(g, x -> x.net().chet(x.con(), nguon));
	}

	/** Quái lồng và quái trong trận không rơi nguyên liệu, món: trận tự trả thưởng, còn lồng thì thành máy in. */
	static boolean duocRoi(Iterable<String> the) {
		for (String t : the) if (t.equals("quantri.spawner") || t.equals(SoQuai.THE_TRAN)) return false;
		return true;
	}

	/** Con do nết gọi bầy, phân thân sinh ra: hạ nó không tính vào số đã hạ của loài, kẻo sổ săn và việc đếm quái thành chỗ cày. */
	static boolean conPhu(Iterable<String> the) {
		for (String t : the) if (t.equals(NetGoiBay.THE_DUOC_GOI) || t.equals(NetPhanThan.CON)) return true;
		return false;
	}

	private static void haQuai(ServerPlayer p, LivingEntity e, DamageSource nguon) {
		SoQuai.Song s = SoQuai.cua(e);
		if (s == null || !Bat.co("nd.quai") || SoQuai.coChu(s.m) || conPhu(e.entityTags())) return;
		SoQuai.Loai l = s.loai;
		HoSo.congSo(p, Mon2.khoa("quai." + l.ma()), 1);
		if (!duocRoi(e.entityTags())) return;
		l.thuong().forEach((ma, so) -> NguyenLieu.roi(p, ma, so));
		Mon2.thuTrao(p, "quai", l.ma(), 0.02, 60, l.ten());
	}

	// ---------- Xô ----------
	/** Con này múc vào xô thì phải nhớ loài: có thẻ loài và không ở trong trận (lính của trận thì để game tự lo, không cho mang ra ngoài). */
	static boolean nhoXo(Iterable<String> the) {
		boolean loai = false;
		for (String t : the) {
			if (t.equals(SoQuai.THE_TRAN)) return false;
			loai |= t.startsWith(SoQuai.THE);
		}
		return loai;
	}

	/**
	 * Phần phải ghi thêm vào xô: xô gốc chỉ nhớ tên, máu, màu. Thẻ thì chép đủ (kể cả thẻ lồng, thẻ con gọi ra, để múc rồi thả không rửa được
	 * chúng), trừ chỗ canh cũ kẻo thả ra nó dịch về nơi ấy. Chỉ số chép nguyên. Lúc thả game nạp phần này trước khi con vật vào thế giới, nên
	 * khung nhận ra nó như một con vừa nạp vùng.
	 */
	static CompoundTag phanXo(CompoundTag day) {
		CompoundTag giu = new CompoundTag();
		ListTag the = new ListTag();
		for (Tag t : day.getListOrEmpty("Tags")) {
			String x = t.asString().orElse("");
			if (!x.isEmpty() && !x.startsWith(NetCanhGiu.THE)) the.add(StringTag.valueOf(x));
		}
		giu.put("Tags", the);
		Tag so = day.get("attributes");
		if (so != null) giu.put("attributes", so.copy());
		return giu;
	}

	/** Làm đúng việc của Bucketable.bucketMobPickup, thêm phần nhớ loài. Xô được dựng xong hết rồi mới đụng tới tay người và con vật. */
	private static InteractionResult mucXo(ServerPlayer p, InteractionHand tay, Mob m) {
		if (!(m instanceof Bucketable b) || !nhoXo(m.entityTags()) || !b.canBePickedUpWithBucket(p.getItemInHand(tay))) return InteractionResult.PASS;
		ItemStack xo;
		try {
			xo = b.getBucketItemStack();
			b.saveToBucketTag(xo);
			var ra = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, m.registryAccess());
			m.saveWithoutId(ra);
			xo.set(DataComponents.ENTITY_DATA, TypedEntityData.<EntityType<?>>of(m.getType(), phanXo(ra.buildResult())));
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong ghi duoc loai vao xo", e);
			return InteractionResult.PASS;
		}
		m.playSound(b.getPickupSound(), 1, 1);
		p.setItemInHand(tay, ItemUtils.createFilledResult(p.getItemInHand(tay), p, xo, false));
		CriteriaTriggers.FILLED_BUCKET.trigger(p, xo);
		m.dropLeash();
		m.discard();
		return InteractionResult.SUCCESS;
	}

	// ---------- Lệnh ----------
	/** Số con trong lệnh, ép [1; LENH_TOI_DA]; chữ không phải số thì 1. */
	static int soCon(@Nullable String chu) {
		if (chu == null || !chu.matches("\\d{1,4}")) return 1;
		return Math.max(1, Math.min(LENH_TOI_DA, Integer.parseInt(chu)));
	}

	private static void lenh(CommandSourceStack n, String[] a) {
		if (a.length == 0 || a[0].isEmpty()) {
			Lenh2.tra(n, "Cách dùng: /dq20 quai <mã> [số con]. Có " + Kho2.tatCa("quai").size() + " loài, đang sống " + SoQuai.SO.size() + " con.");
			return;
		}
		if (!Bat.co("nd.quai")) {
			Lenh2.tra(n, "Quái mới đang tắt. Bật bằng /congtac nd.quai bat rồi gọi lại.");
			return;
		}
		SoQuai.Loai l = SoQuai.loai(a[0]);
		if (l == null) {
			List<String> gan = Kho2.tatCa("quai").keySet().stream().filter(x -> x.contains(a[0])).limit(8).toList();
			Lenh2.tra(n, "Không có loài " + a[0] + "." + (gan.isEmpty() ? "" : " Gần giống: " + String.join(", ", gan)));
			return;
		}
		ServerLevel w = n.getLevel();
		if (!GoiQuai2.raDuoc(w.getDifficulty(), l)) {
			Lenh2.tra(n, "Độ khó Yên bình không cho " + l.ten() + " xuất hiện. Đổi độ khó rồi gọi lại.");
			return;
		}
		int can = soCon(a.length > 1 ? a[1] : null), duoc = 0;
		for (int i = 0; i < can; i++) {
			if (!(l.than().create(w, EntitySpawnReason.COMMAND) instanceof Mob m)) break;
			double goc = i * Math.PI * 2 / can, xa = can == 1 ? 0 : 1.5;
			Vec3 o = n.getPosition().add(Math.cos(goc) * xa, 0, Math.sin(goc) * xa);
			m.snapTo(o.x, o.y, o.z, m.getRandom().nextFloat() * 360, 0);
			if (SoQuai.mac(m, l.ma(), null) && w.addFreshEntity(m)) duoc++;
			else SoQuai.bo(m);
		}
		Lenh2.tra(n, "Đã gọi " + duoc + " con " + l.ten() + ".");
	}
}
