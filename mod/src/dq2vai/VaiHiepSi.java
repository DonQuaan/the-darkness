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
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hiệp Sĩ: giơ khiên đúng nhịp để gom Dấu Thề; Gánh Thề nhận thay một phần đòn của một bạn (đi một mình thì dựng khiên máu);
 * Tuyên Án tiêu dấu thành một nhát chém và đánh dấu mục tiêu cho cả đội; Thành Luỹ Bình Minh đỡ cho mỗi người một đòn chí mạng.
 */
public final class VaiHiepSi implements Vai {
	static final String GANH_THE = "ganh_the", TUYEN_AN = "tuyen_an";
	/** Dấu Thề: tối đa, số tick còn hiệu lực từ dấu mới nhất, cửa đỡ đúng nhịp, khoảng cách giữa hai dấu. */
	static final int TRAN_DAU = 3, SONG_DAU = 160, CUA_DO = 8, CACH_DAU = 10;
	static final double MOI_DAU = 0.04, VACH_DO = 12;
	static final double CHEM_MOI_DAU = 0.25, AN_DOI = 0.05, PHAN_GANH = 0.35, PHAN_KHIEN = 0.12;
	static final int SONG_AN = 100, SONG_GANH = 120;
	static final double TAM_GANH = 12, TAM_CHEM = 5;
	/** Ngắm lệch trong khoảng này (cos) thì coi là đang chọn người ấy để gánh. */
	private static final double NGAM_BAN = 0.92;
	private static final int MAU_VANG = 0xF2C14E;
	/** Tiếng riêng của vai, chồng lên tiếng của hệ vũ khí. */
	static final String TIENG_DAU = "item.armor.equip_iron", TIENG_XICH = "item.armor.equip_chain", TIENG_KHIEN = "item.shield.block",
		TIENG_CHEM = "entity.player.attack.sweep", TIENG_AN = "block.anvil.land", TIENG_TU_VA = "item.goat_horn.sound.0",
		TIENG_LUY = "block.beacon.power_select", TIENG_CUU = "item.totem.use";
	private static final Identifier MA_KHIEN = Identifier.fromNamespaceAndPath("dq2", "vai_hiep_si_khien");
	/** Đứng trước pha mặc định để thấy đòn trước các cửa đỡ của vũ khí, và giữ người trước khi mod gục xử lý cái chết. */
	private static final Identifier PHA = Identifier.fromNamespaceAndPath("dq2", "vai_hiep_si");
	/** Mod cho gục nghe cái chết ở pha này; không xếp trước nó thì người được che gục mất rồi Thành Luỹ mới được hỏi. */
	private static final Identifier PHA_GUC = Identifier.fromNamespaceAndPath("balm", "high");

	/** Trạng thái một Hiệp Sĩ. */
	private static final class Si {
		int dau, hetDau, lucDau = -CACH_DAU, lucNhip = Integer.MIN_VALUE / 2, khien;
		double vach;
	}

	/** Lời thề đang gánh cho một bạn. */
	private record Ganh(ServerPlayer si, double phan, double chiu, int het) {}

	/** Máu cộng khiên của bạn được gánh ngay trước một đòn. */
	private record Truoc(double mau, int luc) {}

	private record An(double he, int het) {}

	/** Ai dựng Thành Luỹ cho người này, hết ở tick nào. */
	private record Luy(UUID si, int het) {}

	private static final Map<UUID, Si> SI = new HashMap<>();
	/** Theo người ĐƯỢC gánh. */
	private static final Map<UUID, Ganh> GANH = new HashMap<>();
	private static final Map<UUID, Truoc> TRUOC = new HashMap<>();
	/** Theo con quái bị tuyên án. */
	private static final Map<UUID, An> AN = new HashMap<>();
	/** Theo người được Thành Luỹ che, chưa dùng lượt đỡ. */
	private static final Map<UUID, Luy> LUY = new HashMap<>();
	private static boolean daMoc;

	public VaiHiepSi() {
		moc();
	}

	private static synchronized void moc() {
		if (daMoc) return;
		daMoc = true;
		LopDon.them("vai.hiep_si.ganh", LuatDon.VAI, VaiHiepSi::heGanh);
		LopDon.them("vai.hiep_si.an", LuatDon.DOI, VaiHiepSi::heAn);
		Nhip2.BI_DANH.add((p, ke, s, st) -> traGanh(p));
		Nhip2.RA.add(p -> quen(p.getUUID()));
		Nhip2.moi(200, s -> donCu(Nhip2.tick()));
		ServerLivingEntityEvents.ALLOW_DAMAGE.addPhaseOrdering(PHA, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(PHA, (e, s, st) -> {
			try {
				if (e instanceof ServerPlayer p) doDon(p, s, st);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[Vai] hiep_si loi khi xet don do", x);
			}
			return true; // chỉ nhìn, không bao giờ chặn đòn
		});
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(PHA, PHA_GUC);
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(PHA, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(PHA, (e, s, st) -> {
			try {
				return !(e instanceof ServerPlayer p) || !luyDo(p, s);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[Vai] hiep_si loi khi do don chi mang", x);
				return true;
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SI.clear();
			GANH.clear();
			TRUOC.clear();
			AN.clear();
			LUY.clear();
		});
	}

	// ---------- Phép tính ----------

	/** Số dấu còn hiệu lực lúc nay. */
	static int soDau(int dang, int het, int nay) {
		return het > nay ? Math.clamp(dang, 0, TRAN_DAU) : 0;
	}

	static int congDau(int dang, int het, int nay) {
		return Math.min(TRAN_DAU, soDau(dang, het, nay) + 1);
	}

	static double heDau(int so, boolean nguoiDanh) {
		return nguoiDanh ? 1 + MOI_DAU * Math.clamp(so, 0, TRAN_DAU) : 1;
	}

	/** Khiên đã chắn được (qua độ trễ tre) và mới giơ chừng 0,4 giây; khiên trễ lâu vẫn còn 4 tick để đỡ đúng nhịp. */
	static boolean dungNhip(int daGio, int tre) {
		return daGio >= tre && daGio <= Math.max(CUA_DO, tre + 4);
	}

	static double heChem(int soDau) {
		return 1 + CHEM_MOI_DAU * Math.clamp(soDau, 0, TRAN_DAU);
	}

	/** Phần cho bạn sau hiệu quả của lượt chiêu và phần giảm khi nhiều người cùng vai. */
	private static double phanThat(double hieuQua, double cungVai) {
		return Math.clamp(hieuQua * cungVai, 0, 1);
	}

	static double heAnDoi(double hieuQua, double cungVai) {
		return 1 + AN_DOI * phanThat(hieuQua, cungVai);
	}

	static double phanGanh(double hieuQua, double cungVai) {
		return PHAN_GANH * phanThat(hieuQua, cungVai);
	}

	/** Phần đòn chuyển sang Hiệp Sĩ, tính từ máu bạn thật sự mất sau khi đã được giảm phan. */
	static double ganhChuyen(double matThat, double phan) {
		return matThat > 0 && phan > 0 && phan < 1 ? matThat * phan / (1 - phan) : 0;
	}

	/** Hiệp Sĩ trả bao nhiêu: qua hệ số chịu của vai, và không bao giờ xuống dưới 1 máu. */
	static double ganhTra(double chuyen, double chiu, double mau, double khien) {
		double v = Math.min(chuyen * chiu, mau + khien - 1);
		return v > 0 ? v : 0;
	}

	static double vachSau(double vach, double them) {
		return Math.min(SoVai.VACH_DAY, vach + Math.max(0, them));
	}

	/** Gánh mỗi 1 % máu tối đa được một điểm vạch. */
	static double vachGanh(double tra, double mauToiDa) {
		return mauToiDa > 0 ? Math.max(0, tra) / mauToiDa * 100 : 0;
	}

	static double mauKhien(double mauToiDa, double hieuQua) {
		return Math.max(0, mauToiDa) * PHAN_KHIEN * Math.clamp(hieuQua, 0, 1);
	}

	/** Người được gánh: đang ngắm ai thì chọn người đó, không thì người còn ít phần máu nhất. -1 khi không có ai. */
	static int chonBan(double[] cos, double[] mau) {
		int ngam = -1, yeu = -1;
		for (int i = 0; i < mau.length; i++) {
			if (cos[i] >= NGAM_BAN && (ngam < 0 || cos[i] > cos[ngam])) ngam = i;
			if (yeu < 0 || mau[i] < mau[yeu]) yeu = i;
		}
		return ngam >= 0 ? ngam : yeu;
	}

	/** Điểm chọn mục tiêu cho Tuyên Án: gần tâm ngắm trước, rồi gần người. Âm là ngoài tầm chém. */
	static double diemChem(double cos, double cach) {
		return cos < 0.5 || cach > TAM_CHEM ? -1 : cos * 3 - cach / TAM_CHEM;
	}

	/** Đòn tới từ phía trước thì khiên mới chắn được; thẳng đứng hay sát người thì tính là trước mặt. */
	static boolean truocMat(double nhinX, double nhinZ, double toiX, double toiZ) {
		return nhinX * toiX + nhinZ * toiZ >= 0;
	}

	static double tamLuy(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 5 : 7;
	}

	static int songLuy(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 80 : 120;
	}

	/** Bạn được che ngắn hơn khi trong đội có Hiệp Sĩ khác đứng trước. */
	static int songLuyBan(int song, double cungVai) {
		return (int) Math.round(song * Math.clamp(cungVai, 0, 1));
	}

	// ---------- Vai ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!conDung(l.p())) return false;
		return switch (maChieu) {
			case GANH_THE -> ganhThe(l);
			case TUYEN_AN -> tuyenAn(l);
			default -> false;
		};
	}

	private static boolean ganhThe(Luot l) {
		ServerPlayer p = l.p();
		List<ServerPlayer> ban = ban(l, TAM_GANH);
		He h = he(p);
		if (ban.isEmpty()) return khienMinh(p, mauKhien(p.getMaxHealth(), l.hieuQua()), h);
		double phan = phanGanh(l.hieuQua(), SoVai.phanChoBan(p));
		if (!(phan > 0)) return false;
		ban.removeIf(q -> daCoNguoiGanh(p, q, phan));
		if (ban.isEmpty()) {
			Chu.nhanh(p, "Bạn quanh đây đã có Hiệp Sĩ khác gánh, đợi lời thề ấy hết", ChatFormatting.GRAY);
			return false;
		}
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
		double[] cos = new double[ban.size()], mau = new double[ban.size()];
		for (int i = 0; i < mau.length; i++) {
			ServerPlayer q = ban.get(i);
			cos[i] = giua(q).subtract(mat).normalize().dot(nhin);
			mau[i] = q.getHealth() / (double) q.getMaxHealth();
		}
		ServerPlayer q = ban.get(chonBan(cos, mau));
		int het = Nhip2.tick() + SONG_GANH;
		GANH.values().removeIf(g -> g.si == p); // mỗi lúc một lời thề
		Ganh g = new Ganh(p, phan, Json2.so(l.vai(), "chiu", 1), het);
		GANH.put(q.getUUID(), g);
		long phanTram = Math.round(phan * 100);
		Chu.nhanh(p, "Gánh Thề: nhận thay " + phanTram + " % đòn của " + q.getGameProfile().name() + " trong 6 giây", ChatFormatting.GOLD);
		Chu.nhanh(q, p.getGameProfile().name() + " đang gánh " + phanTram + " % đòn cho bạn", ChatFormatting.GOLD);
		ServerLevel w = p.level();
		tieng(w, p.position(), TIENG_XICH, 1, 0.8);
		tieng(w, q.position(), TIENG_XICH, 1, 1.2);
		w.playSound(null, q.getX(), q.getY(), q.getZ(), h.tieng(), SoundSource.PLAYERS, 0.4f, 1.3f);
		Nhip2.lap(4, SONG_GANH / 4, k -> {
			if (GANH.get(q.getUUID()) != g || !conDung(p) || !conDung(q) || p.level() != q.level()) return false;
			// xa quá 24 khối hay Hiệp Sĩ sắp cạn máu thì không gánh được: tắt sợi nối để cả hai thấy
			if (ganhNoi(p, q)) day(p.level(), giua(p), giua(q), k % 3 == 0 ? h.hat() : vang(0.7f));
			return true;
		});
		return true;
	}

	/** Người này đang được một Hiệp Sĩ khác gánh phần không nhỏ hơn phần mình gánh được. */
	private static boolean daCoNguoiGanh(ServerPlayer p, ServerPlayer q, double phan) {
		Ganh g = GANH.get(q.getUUID());
		return g != null && g.si != p && g.het > Nhip2.tick() && g.phan >= phan && ganhNoi(g.si, q);
	}

	/** Không có bạn nào trong tầm: lời thề quay về mình thành khiên máu 6 giây. */
	private static boolean khienMinh(ServerPlayer p, double them, He h) {
		AttributeInstance a = p.getAttribute(Attributes.MAX_ABSORPTION);
		if (a == null || !(them > 0)) return false;
		float truoc = p.getAbsorptionAmount();
		a.addOrUpdateTransientModifier(new AttributeModifier(MA_KHIEN, them, AttributeModifier.Operation.ADD_VALUE));
		p.setAbsorptionAmount((float) (truoc + them));
		Si s = si(p);
		int lan = ++s.khien;
		Nhip2.sau(SONG_GANH, () -> {
			if (SI.get(p.getUUID()) == s && s.khien == lan) goKhien(p);
		});
		Chu.nhanh(p, "Không có bạn trong 12 khối, lời thề dựng khiên che bạn 6 giây", ChatFormatting.GOLD);
		ServerLevel w = p.level();
		vong(w, vang(1.2f), p.position().add(0, 0.9, 0), 0.9, 16);
		hat(w, h.hat(), giua(p), 10, 0.35, 0.02);
		tieng(w, p.position(), TIENG_XICH, 1, 1);
		tieng(w, p.position(), TIENG_KHIEN, 0.8, 1.3);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), h.tieng(), SoundSource.PLAYERS, 0.4f, 1.3f);
		return true;
	}

	/** Bỏ trần khiên đã nới; game cắt phần khiên vượt trần còn lại (táo vàng vẫn giữ phần của nó). */
	private static void goKhien(ServerPlayer p) {
		AttributeInstance a = p.getAttribute(Attributes.MAX_ABSORPTION);
		if (a != null && a.removeModifier(MA_KHIEN)) p.setAbsorptionAmount(p.getAbsorptionAmount());
	}

	private static boolean tuyenAn(Luot l) {
		ServerPlayer p = l.p();
		LivingEntity muc = mucChem(p);
		if (muc == null) {
			Chu.nhanh(p, "Chưa có quái trong tầm chém", ChatFormatting.GRAY);
			return false;
		}
		Si s = si(p);
		int nay = Nhip2.tick(), dau = soDau(s.dau, s.hetDau, nay), cu = s.dau;
		s.dau = 0; // dấu dồn hết vào nhát này, không cộng thêm lần nữa qua hệ số nội tại
		if (!GayDon.don(p, muc, l.st(heChem(dau)))) {
			s.dau = cu;
			Chu.nhanh(p, "Nhát phán không ăn vào, chờ nó hở rồi chém lại", ChatFormatting.GRAY);
			return false;
		}
		double he = heAnDoi(l.hieuQua(), SoVai.phanChoBan(p));
		An cuAn = AN.get(muc.getUUID());
		An an = new An(cuAn != null && cuAn.het > nay ? Math.max(he, cuAn.he) : he, nay + SONG_AN);
		AN.put(muc.getUUID(), an);
		Chu.nhanh(p, "Tuyên án với " + dau + " dấu: cả đội đánh nó đau hơn trong 5 giây", ChatFormatting.GOLD);
		ServerLevel w = p.level();
		He h = he(p);
		Vec3 c = muc.position().add(0, muc.getBbHeight() * 0.6, 0);
		hat(w, ParticleTypes.SWEEP_ATTACK, c, 1 + dau, 0.3, 0);
		hat(w, h.hat(), c, 8 + 6 * dau, 0.35, 0.08);
		hat(w, vang(1.4f), c, 10, 0.4, 0);
		tieng(w, c, TIENG_CHEM, 1, 0.8);
		tieng(w, c, TIENG_AN, 0.35, 1.6);
		w.playSound(null, c.x, c.y, c.z, h.tieng(), SoundSource.PLAYERS, 0.5f, 0.9f);
		// vòng vàng trên đầu: cả đội thấy con nào đang mang án
		Nhip2.lap(10, SONG_AN / 10, k -> {
			if (AN.get(muc.getUUID()) != an || !muc.isAlive() || muc.isRemoved() || !(muc.level() instanceof ServerLevel mw)) return false;
			vong(mw, vang(0.9f), muc.position().add(0, muc.getBbHeight() + 0.4, 0), Math.min(1.5, muc.getBbWidth() / 2 + 0.2), 10);
			return true;
		});
		return true;
	}

	private static @Nullable LivingEntity mucChem(ServerPlayer p) {
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
		LivingEntity tot = null;
		double diem = -1;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_CHEM), x -> GayDon.duoc(p, x))) {
			AABB hop = e.getBoundingBox();
			Vec3 toi = new Vec3((hop.minX + hop.maxX) / 2, Math.clamp(mat.y, hop.minY, hop.maxY), (hop.minZ + hop.maxZ) / 2).subtract(mat);
			double cach = Math.sqrt(hop.distanceToSqr(mat));
			double d = diemChem(cach < 0.01 ? 1 : toi.normalize().dot(nhin), cach);
			if (d > diem && p.hasLineOfSight(e)) {
				diem = d;
				tot = e;
			}
		}
		return tot;
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!conDung(p)) return false;
		double tam = tamLuy(l.bac()), cungVai = SoVai.phanChoBan(p);
		int song = songLuy(l.bac()), nay = Nhip2.tick();
		List<ServerPlayer> ai = new ArrayList<>(ban(l, tam));
		ai.add(p);
		ServerLevel w = p.level();
		He h = he(p);
		for (ServerPlayer q : ai) {
			int dai = q == p ? song : songLuyBan(song, cungVai);
			if (dai <= 0) continue;
			Luy cu = LUY.get(q.getUUID());
			if (cu != null && cu.het >= nay + dai) continue; // đang được che lâu hơn thì giữ nguyên
			Luy x = new Luy(p.getUUID(), nay + dai);
			LUY.put(q.getUUID(), x);
			if (q != p) Chu.nhanh(q, p.getGameProfile().name() + " dựng Thành Luỹ: bạn sống qua một đòn chí mạng trong " + ChieuVai.giay(dai) + " giây", ChatFormatting.GOLD);
			Nhip2.lap(10, dai / 10, k -> {
				if (LUY.get(q.getUUID()) != x || !conDung(q)) return false;
				vong(q.level(), vang(1f), q.position().add(0, 0.1, 0), 0.8, 8);
				return true;
			});
		}
		Vec3 c = p.position();
		vong(w, vang(2f), c.add(0, 0.2, 0), tam, 48);
		vong(w, h.hat(), c.add(0, 1.2, 0), tam, 24);
		hat(w, ParticleTypes.END_ROD, giua(p), 30, 0.5, 0.15);
		tieng(w, c, TIENG_TU_VA, 1.6, 1);
		tieng(w, c, TIENG_LUY, 1, 0.9);
		w.playSound(null, c.x, c.y, c.z, h.tieng(), SoundSource.PLAYERS, 0.8f, 0.7f);
		return true;
	}

	@Override
	public void nhip(Luot l) {
		ServerPlayer p = l.p();
		int nay = Nhip2.tick();
		Si s = si(p);
		s.lucNhip = nay;
		int dau = soDau(s.dau, s.hetDau, nay);
		for (int i = 0; i < dau; i++) {
			double g = nay * 0.15 + Math.PI * 2 * i / dau;
			hat(p.level(), vang(0.8f), p.position().add(Math.cos(g) * 0.7, 1.3, Math.sin(g) * 0.7), 1, 0, 0);
		}
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		return rutVach(l.p());
	}

	@Override
	public double biDanh(Luot l, LivingEntity ke, float st, boolean chan) {
		return rutVach(l.p());
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		Si s = SI.get(p.getUUID());
		return s == null ? 1 : heDau(soDau(s.dau, s.hetDau, Nhip2.tick()), d.nguoiDanh());
	}

	@Override
	public void roi(ServerPlayer p) {
		goKhien(p);
		quen(p.getUUID());
	}

	// ---------- Móc ----------

	/** Một đòn của quái sắp tới Hiệp Sĩ đang cầm vũ khí của vai: khiên mới giơ và quay đúng hướng thì được dấu. */
	private static void doDon(ServerPlayer p, DamageSource s, float st) {
		Si v = SI.get(p.getUUID());
		int nay = Nhip2.tick();
		if (v == null || nay - v.lucNhip > 20 || nay - v.lucDau < CACH_DAU || !(st > 0)) return;
		if (!(s.getEntity() instanceof LivingEntity ke) || ke instanceof Player || !conDung(p)) return;
		ItemStack khien = p.getItemBlockingWith();
		BlocksAttacks chan = khien == null ? null : khien.get(DataComponents.BLOCKS_ATTACKS);
		if (chan == null || !dungNhip(p.getTicksUsingItem(), chan.blockDelayTicks())) return;
		// đòn xuyên khiên (ma thuật, tiếng gầm, tên xuyên giáp) thì game không chắn, nên cũng không phải đỡ đúng nhịp
		if (chan.bypassedBy().map(loai -> loai.contains(s.typeHolder())).orElse(false)) return;
		if (s.getDirectEntity() instanceof AbstractArrow ten && ten.getPierceLevel() > 0) return;
		Vec3 tu = s.getSourcePosition(), nhin = Vec3.directionFromRotation(0, p.getYHeadRot());
		if (tu == null || !truocMat(nhin.x, nhin.z, tu.x - p.getX(), tu.z - p.getZ())) return;
		themDau(p, v, nay);
	}

	/**
	 * Đòn boss bị đỡ sạch ngay trong chiêu thì không có sát thương, doDon không thấy được: chiêu ấy gọi vào đây.
	 * Người không theo vai, chưa cầm vũ khí của vai hay vừa được dấu thì không có gì xảy ra.
	 */
	public static void doSach(ServerPlayer p) {
		Si v = SI.get(p.getUUID());
		int nay = Nhip2.tick();
		if (v != null && nay - v.lucNhip <= 20 && nay - v.lucDau >= CACH_DAU && conDung(p)) themDau(p, v, nay);
	}

	private static void themDau(ServerPlayer p, Si v, int nay) {
		v.dau = congDau(v.dau, v.hetDau, nay);
		v.hetDau = nay + SONG_DAU;
		v.lucDau = nay;
		v.vach = vachSau(v.vach, VACH_DO);
		Chu.nhanh(p, "Đỡ đúng nhịp! Dấu Thề " + v.dau + "/" + TRAN_DAU, ChatFormatting.GOLD);
		ServerLevel w = p.level();
		hat(w, ParticleTypes.ENCHANTED_HIT, giua(p).add(Vec3.directionFromRotation(0, p.getYHeadRot()).scale(0.6)), 10, 0.2, 0.1);
		hat(w, he(p).hat(), giua(p), 6, 0.3, 0.02);
		tieng(w, p.position(), TIENG_DAU, 1, 0.9 + 0.25 * v.dau);
	}

	/** Lớp hệ số trên đòn bạn đang được gánh phải chịu; nhớ máu trước đòn để trả đúng phần cho Hiệp Sĩ. */
	private static double heGanh(LopDon.Don d) {
		if (d.nguoiDanh() || GANH.isEmpty()) return 1;
		ServerPlayer ban = d.nguoi();
		Ganh g = GANH.get(ban.getUUID());
		int nay = Nhip2.tick();
		if (g == null || g.het <= nay || !ganhNoi(g.si, ban)) return 1;
		TRUOC.put(ban.getUUID(), new Truoc(ban.getHealth() + ban.getAbsorptionAmount(), nay));
		return 1 - g.phan;
	}

	private static boolean ganhNoi(ServerPlayer si, ServerPlayer ban) {
		return conDung(si) && !si.isCreative() && si.level() == ban.level() && si.distanceToSqr(ban) <= SoVai.TAM_DOI * SoVai.TAM_DOI
			&& si.getHealth() + si.getAbsorptionAmount() > 1.5;
	}

	/** Sau khi bạn đã mất máu: trừ phần gánh vào khiên rồi vào máu của Hiệp Sĩ. */
	private static void traGanh(ServerPlayer ban) {
		Truoc t = TRUOC.remove(ban.getUUID());
		Ganh g = GANH.get(ban.getUUID());
		if (t == null || g == null || t.luc != Nhip2.tick()) return;
		ServerPlayer si = g.si;
		double mat = t.mau - (ban.getHealth() + ban.getAbsorptionAmount());
		double khien = si.getAbsorptionAmount();
		double tra = ganhTra(ganhChuyen(mat, g.phan), g.chiu, si.getHealth(), khien);
		if (!(tra > 0)) return;
		double tuKhien = Math.min(khien, tra);
		si.setAbsorptionAmount((float) (khien - tuKhien));
		si.setHealth((float) Math.max(1, si.getHealth() - (tra - tuKhien)));
		Si s = si(si);
		s.vach = vachSau(s.vach, vachGanh(tra, si.getMaxHealth()));
		ServerLevel w = si.level();
		day(w, giua(ban), giua(si), vang(1.3f));
		tieng(w, si.position(), TIENG_KHIEN, 0.8, 0.8);
		Chu.nhanh(si, "Bạn vừa gánh đòn cho " + ban.getGameProfile().name(), ChatFormatting.YELLOW);
	}

	private static double heAn(LopDon.Don d) {
		if (!d.nguoiDanh() || AN.isEmpty()) return 1;
		An a = AN.get(d.doi().getUUID());
		return a != null && a.het > Nhip2.tick() ? a.he : 1;
	}

	/** true: Thành Luỹ đã giữ người này lại ở 1 máu, mỗi người một lần. Lệnh giết và hư không thì không đỡ. */
	private static boolean luyDo(ServerPlayer p, DamageSource s) {
		if (LUY.isEmpty()) return false;
		Luy x = LUY.get(p.getUUID());
		if (x == null || x.het <= Nhip2.tick() || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || Guc.dangGuc(p)) return false;
		LUY.remove(p.getUUID());
		p.setHealth(1);
		Nhip2.sau(1, () -> {
			if (p.isRemoved()) return;
			ServerLevel w = p.level();
			hat(w, vang(1.6f), giua(p), 24, 0.5, 0);
			hat(w, ParticleTypes.END_ROD, giua(p), 12, 0.2, 0.2);
			tieng(w, p.position(), TIENG_CUU, 0.6, 1.3);
			Chu.nhanh(p, "Thành Luỹ Bình Minh đỡ đòn chí mạng, lùi ra hồi máu ngay!", ChatFormatting.GOLD);
		});
		return true;
	}

	/** Người này thoát hay thôi vai: bỏ mọi thứ họ đang giữ và đang được giữ. */
	private static void quen(UUID u) {
		SI.remove(u);
		TRUOC.remove(u);
		GANH.remove(u);
		GANH.values().removeIf(g -> g.si.getUUID().equals(u));
		LUY.remove(u);
		LUY.values().removeIf(x -> x.si.equals(u));
	}

	private static void donCu(int nay) {
		GANH.values().removeIf(g -> g.het <= nay);
		TRUOC.values().removeIf(t -> t.luc < nay);
		AN.values().removeIf(a -> a.het <= nay);
		LUY.values().removeIf(x -> x.het <= nay);
	}

	// ---------- Đồ dùng ----------

	private static Si si(ServerPlayer p) {
		return SI.computeIfAbsent(p.getUUID(), u -> new Si());
	}

	private static double rutVach(ServerPlayer p) {
		Si s = SI.get(p.getUUID());
		if (s == null) return 0;
		double v = s.vach;
		s.vach = 0;
		return v;
	}

	private static boolean conDung(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Bạn còn đứng được trong tầm, không kể chính mình. */
	private static List<ServerPlayer> ban(Luot l, double tam) {
		ServerPlayer p = l.p();
		List<ServerPlayer> ra = new ArrayList<>();
		for (ServerPlayer q : l.doi()) if (q != p && conDung(q) && q.level() == p.level() && q.distanceToSqr(p) <= tam * tam) ra.add(q);
		return ra;
	}

	/** Hệ của món đang cầm; chưa ghi hệ thì là tro. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		String ma = o == null ? "" : Json2.chu(o, "he", "");
		return He.cua(ma.isEmpty() ? "tro" : ma);
	}

	private static ParticleOptions vang(float co) {
		return new DustParticleOptions(MAU_VANG, co);
	}

	private static Vec3 giua(ServerPlayer q) {
		return q.position().add(0, q.getBbHeight() * 0.6, 0);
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

	/** Sợi nối giữa hai người, mỗi nửa khối một hạt. */
	private static void day(ServerLevel w, Vec3 a, Vec3 b, ParticleOptions h) {
		int n = Math.clamp((int) (a.distanceTo(b) * 2), 1, 48);
		for (int i = 0; i <= n; i++) hat(w, h, a.lerp(b, (double) i / n), 1, 0, 0);
	}

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
