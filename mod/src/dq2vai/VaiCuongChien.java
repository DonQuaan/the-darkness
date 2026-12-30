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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/**
 * Cuồng Chiến: đánh cược bằng máu của mình. Càng mất máu đánh càng đau (Khát), Đổi Máu trả máu để hút lại bằng đòn đánh,
 * Lốc Thép chém cả đám đứng quanh, Bữa Tiệc Tro khoá mọi nguồn hồi máu để đổi lấy sức đánh và chỉ trả máu theo số quái đã hạ.
 * Vai này không có chiêu lên bạn: phần cho đội là sát thương cao và dọn lính quanh boss.
 */
public final class VaiCuongChien implements Vai {
	static final String MA = "cuong_chien", DOI_MAU = "doi_mau", LOC_THEP = "loc_thep";
	static final double KHAT_NAC = 0.03, KHAT_TRAN = 0.18;
	static final float DOI_MAT = 0.12f;
	static final int HUT_TICK = 100;
	static final double HUT_DON = 0.02, HUT_TRAN = 0.10;
	/** Quay 50 tick, mỗi 10 tick chém một lượt. */
	static final int LOC_TICK = 50, LOC_NHIP = 10;
	static final double LOC_HE = 0.45, LOC_TAM = 3.5;
	private static final int MAU_HUYET = 0xB71C1C, MAU_THEP = 0xC9D1D6, MAU_TRO = 0x6E625C;
	/** Tiếng riêng của vai, chồng lên tiếng của hệ vũ khí. */
	static final String TIENG_DOI = "entity.warden.heartbeat", TIENG_HUT = "entity.generic.drink", TIENG_LOC = "item.trident.riptide_1",
		TIENG_CHEM = "entity.player.attack.sweep", TIENG_TIEC = "entity.ravager.roar", TIENG_TAN = "block.respawn_anchor.deplete";

	/** Một Bữa Tiệc Tro đang mở. */
	static final class Tiec {
		final int bac;
		/** Máu không được vượt mức này: hạ xuống thì theo, hồi lên thì bị kéo về. */
		float tran;
		int quai;

		Tiec(int bac, float tran) {
			this.bac = bac;
			this.tran = tran;
		}
	}

	static final class Trang {
		/** Cửa sổ hút máu của Đổi Máu. */
		int hutDen;
		double hutDa, hutHq;
		/** Số thứ tự lượt quay, để lượt cũ tự tắt khi có lượt mới. */
		int loc;
		/** Vạch do tự trả máu, trả cho khung ở lần đánh hay bị đánh kế tiếp. */
		double vach;
		Tiec tiec;
	}

	static final Map<UUID, Trang> NGUOI = new HashMap<>();

	static {
		// Vai không có móc "hạ quái"; đòn kết liễu cũng không đi qua danhTrung nên nghe ở danh sách chung.
		Nhip2.HA_QUAI.add((p, e, s) -> haQuai(p, e));
	}

	// ---------- Tính toán thuần ----------

	/** Hệ số của Khát theo phần máu còn lại: mỗi 10 % đã mất thêm 3 %, trần 18 %. */
	static double heKhat(double mauCon) {
		if (!Double.isFinite(mauCon)) return 1;
		double mat = Math.clamp(1 - mauCon, 0, 1);
		return 1 + Math.min(KHAT_TRAN, Math.floor(mat * 10 + 1e-6) * KHAT_NAC);
	}

	/** Hệ số nhất thời của một đòn đánh ra; đòn nhận vào không đổi. */
	static double heDanh(boolean nguoiDanh, double mauCon, double themTiec) {
		return nguoiDanh ? heKhat(mauCon) * (1 + themTiec) : 1;
	}

	/** Máu còn lại sau khi trả giá Đổi Máu; tính theo máu đang có nên không bao giờ tự giết mình. */
	static float mauSauDoi(float mau) {
		return mau * (1 - DOI_MAT);
	}

	/** Phần máu tối đa đòn này được hút, khi đã hút daHut trong lần dùng này. */
	static double phanHut(double daHut, double hieuQua) {
		return Math.max(0, Math.min(HUT_DON * hieuQua, HUT_TRAN * hieuQua - daHut));
	}

	static int tickTiec(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 120 : 160;
	}

	static double themTiec(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 0.20 : 0.35;
	}

	/** Lần chạy thứ k của Lốc Thép (từ 0, mỗi 2 tick một lần) có phải một lượt chém không. */
	static boolean luotChem(int k) {
		return (k + 1) * 2 % LOC_NHIP == 0;
	}

	/**
	 * Độ đói trả lại khi Bữa Tiệc kéo máu từ mau về tran. Hồi tự nhiên của game đã tính đói (no 20 và còn no lâu: tối đa 6 điểm, mỗi 6 điểm
	 * một máu; no 18 trở lên: 6 điểm một máu), không trả lại thì một bữa tiệc ăn sạch thanh đói. Lượng hồi không khớp hai mức ấy là từ nguồn khác.
	 */
	static float hoanDoi(float tran, float mau, float toiDa, int no, float noLau) {
		if (!(mau > tran) || no < 18) return 0;
		float gia = no >= 20 && noLau > 0 ? Math.min(noLau, 6) : 6;
		return Math.abs(Math.min(toiDa, tran + gia / 6) - mau) < 1e-3f ? gia : 0;
	}

	/** Phần máu hồi lúc tiệc tàn. */
	static double hoiTiec(int quai, int bac) {
		return Math.min(1, Math.max(0, quai) * (bac < SoVai.BAC_TUYET_KY_DU ? 0.04 : 0.06));
	}

	/** Điểm vạch cộng thêm để mỗi 1 % máu mất được một điểm, trừ phần khung đã cộng cho một đòn phải chịu. */
	static double vachThem(double matMau, double toiDa, double chung) {
		double diem = matMau / toiDa * 100;
		return Double.isFinite(diem) ? Math.max(0, diem - chung) : 0;
	}

	/** Đang giữa Bữa Tiệc Tro: máu hồi vào bị kéo về ngay, nên người hồi máu bỏ qua người này. */
	static boolean dangTiec(ServerPlayer p) {
		return dangTiec(p.getUUID());
	}

	static boolean dangTiec(UUID ai) {
		Trang t = NGUOI.get(ai);
		return t != null && t.tiec != null;
	}

	// ---------- Vai ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!conDung(l.p())) return false;
		return switch (maChieu) {
			case DOI_MAU -> doiMau(l);
			case LOC_THEP -> locThep(l);
			default -> false;
		};
	}

	private static boolean doiMau(Luot l) {
		ServerPlayer p = l.p();
		Trang t = trang(p);
		if (t.tiec != null) {
			Chu.nhanh(p, "Đang giữa Bữa Tiệc Tro, không hút lại máu được", ChatFormatting.GRAY);
			return false;
		}
		float truoc = p.getHealth();
		p.setHealth(mauSauDoi(truoc));
		t.vach += vachThem(truoc - p.getHealth(), p.getMaxHealth(), 0);
		t.hutDen = Nhip2.tick() + HUT_TICK;
		t.hutDa = 0;
		t.hutHq = l.hieuQua();
		ServerLevel w = p.level();
		hat(w, new DustParticleOptions(MAU_HUYET, 1.4f), giua(p), 30, 0.5, 0);
		hat(w, he(p).hat(), giua(p), 12, 0.4, 0.02);
		tieng(w, p.position(), TIENG_DOI, 1.2, 1.2);
		tiengHe(p, 0.8);
		// vòng đỏ dưới chân suốt cửa sổ hút, để biết còn bao lâu phải đánh
		Nhip2.lap(4, HUT_TICK / 4, k -> {
			if (NGUOI.get(p.getUUID()) != t || !conDung(p) || Nhip2.tick() >= t.hutDen) return false;
			vong(p.level(), new DustParticleOptions(MAU_HUYET, 0.8f), p.position(), 0.8, 8, k * 0.4);
			return true;
		});
		return true;
	}

	private static boolean locThep(Luot l) {
		ServerPlayer p = l.p();
		Trang t = trang(p);
		int luot = ++t.loc;
		double st = l.st(LOC_HE);
		He h = he(p);
		tieng(p.level(), p.position(), TIENG_LOC, 1, 0.8);
		tiengHe(p, 0.7);
		Nhip2.lap(2, LOC_TICK / 2, k -> {
			if (NGUOI.get(p.getUUID()) != t || t.loc != luot || !conDung(p)) return false;
			DqVai.Cam c = DqVai.cam(p);
			if (c == null || !c.vai().equals(MA)) return false; // đổi sang món khác thì lốc dừng
			ServerLevel w = p.level();
			double goc = k * 0.9;
			vong(w, new DustParticleOptions(MAU_THEP, 1.2f), p.position().add(0, 0.8, 0), LOC_TAM, 6, goc);
			vong(w, h.hat(), p.position().add(0, 0.8, 0), LOC_TAM * 0.6, 3, -goc);
			if (luotChem(k)) quet(p, t, st);
			return true;
		});
		return true;
	}

	/** Một lượt chém của Lốc Thép. */
	private static void quet(ServerPlayer p, Trang t, double st) {
		ServerLevel w = p.level();
		Vec3 c = giua(p);
		List<LivingEntity> ds = w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(LOC_TAM),
			e -> GayDon.duoc(p, e) && e.getBoundingBox().distanceToSqr(c) <= LOC_TAM * LOC_TAM && p.hasLineOfSight(e));
		boolean conSong = false;
		for (LivingEntity e : ds) {
			if (!conDung(p)) return;
			if (!GayDon.don(p, e, st)) continue;
			hat(w, ParticleTypes.SWEEP_ATTACK, e.position().add(0, e.getBbHeight() * 0.5, 0), 1, 0, 0);
			conSong |= e.isAlive();
		}
		tieng(w, p.position(), TIENG_CHEM, 0.8, 0.7);
		if (conSong) hut(p, t); // con bị hạ đã được tính ở haQuai
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!conDung(p)) return false;
		Trang t = trang(p);
		if (t.tiec != null) {
			Chu.nhanh(p, "Bữa Tiệc Tro còn đang mở", ChatFormatting.GRAY);
			return false;
		}
		Tiec tiec = new Tiec(l.bac(), p.getHealth());
		t.tiec = tiec;
		t.hutDen = 0;
		ServerLevel w = p.level();
		ParticleOptions tro = new DustParticleOptions(MAU_TRO, 1.8f);
		for (int i = 1; i <= 3; i++) vong(w, tro, p.position(), i, 8 * i, 0);
		hat(w, he(p).hat(), giua(p), 40, 0.6, 0.08);
		tieng(w, p.position(), TIENG_TIEC, 1.2, 0.8);
		tiengHe(p, 0.6);
		int dai = tickTiec(l.bac());
		Nhip2.lap(1, dai, k -> nhipTiec(p, t, tiec, k, dai));
		return true;
	}

	/** Mỗi tick của Bữa Tiệc: chặn hồi máu, vẽ, nhắc giờ, và kết thúc ở tick cuối. */
	private static boolean nhipTiec(ServerPlayer p, Trang t, Tiec tiec, int k, int dai) {
		if (NGUOI.get(p.getUUID()) != t || t.tiec != tiec) return false;
		if (!conDung(p)) { // gục hay chết giữa tiệc thì mất phần thưởng
			t.tiec = null;
			return false;
		}
		float mau = p.getHealth();
		if (mau > tiec.tran) {
			float hoan = hoanDoi(tiec.tran, mau, p.getMaxHealth(), p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel());
			if (hoan > 0) p.causeFoodExhaustion(-hoan);
			p.setHealth(tiec.tran);
		} else tiec.tran = mau;
		ServerLevel w = p.level();
		if (k % 5 == 0) {
			vong(w, new DustParticleOptions(MAU_TRO, 1.2f), p.position(), 0.9, 8, k * 0.1);
			hat(w, he(p).hat(), giua(p), 3, 0.35, 0.02);
		}
		if (k < dai - 1) {
			if (k % 20 == 19) Chu.nhanh(p, "Bữa Tiệc Tro còn " + ChieuVai.giay(dai - 1 - k) + " giây, đã hạ " + tiec.quai, ChatFormatting.RED);
			return true;
		}
		t.tiec = null;
		double phan = hoiTiec(tiec.quai, tiec.bac);
		if (phan > 0) p.heal((float) (phan * p.getMaxHealth()));
		tieng(w, p.position(), TIENG_TAN, 1, 0.9);
		hat(w, ParticleTypes.HEART, giua(p).add(0, 0.8, 0), Math.min(8, tiec.quai), 0.4, 0);
		Chu.nhanh(p, tiec.quai == 0 ? "Tiệc tàn: chưa hạ được con nào nên không hồi máu"
			: "Tiệc tàn: hạ " + tiec.quai + " quái, hồi " + Math.round(phan * 100) + " % máu", ChatFormatting.GOLD);
		return false;
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = l.p();
		Trang t = NGUOI.get(p.getUUID());
		if (t == null) return 0;
		if (hut(p, t)) {
			Vec3 tu = nan.position().add(0, nan.getBbHeight() * 0.6, 0), toi = giua(p);
			ParticleOptions huyet = new DustParticleOptions(MAU_HUYET, 1f);
			for (int i = 0; i <= 5; i++) hat(p.level(), huyet, tu.lerp(toi, i / 5.0), 1, 0.05, 0);
		}
		return rutVach(t);
	}

	@Override
	public double biDanh(Luot l, LivingEntity ke, float st, boolean chan) {
		ServerPlayer p = l.p();
		Trang t = NGUOI.get(p.getUUID());
		return (t == null ? 0 : rutVach(t)) + vachThem(SoVai.matThat(p, st), p.getMaxHealth(), SoVai.diem(l.vai(), "bi_danh"));
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		Trang t = NGUOI.get(p.getUUID());
		Tiec tiec = t == null ? null : t.tiec;
		return heDanh(d.nguoiDanh(), p.getHealth() / (double) p.getMaxHealth(), tiec == null ? 0 : themTiec(tiec.bac));
	}

	@Override
	public void roi(ServerPlayer p) {
		NGUOI.remove(p.getUUID());
	}

	// ---------- Đồ dùng ----------

	/** Con quái vừa bị p hạ: tính cho Bữa Tiệc, hoặc là đòn kết liễu trong cửa sổ hút máu. */
	private static void haQuai(ServerPlayer p, LivingEntity e) {
		Trang t = NGUOI.get(p.getUUID());
		if (t == null || !conDung(p) || !laQuai(e)) return;
		if (t.tiec != null) t.tiec.quai++;
		else if (DqVai.cam(p) != null) hut(p, t);
	}

	private static boolean laQuai(LivingEntity e) {
		if (e instanceof Enemy) return true;
		for (String tag : e.entityTags()) if (tag.startsWith("dqboss") || tag.startsWith("dq2.thu")) return true;
		return false;
	}

	/** Hút máu của Đổi Máu cho một đòn; true khi thật sự hồi được. Đang đầy máu thì không tốn vào trần. */
	private static boolean hut(ServerPlayer p, Trang t) {
		if (t.tiec != null || Nhip2.tick() >= t.hutDen || !conDung(p)) return false;
		double phan = phanHut(t.hutDa, t.hutHq);
		if (phan <= 0) return false;
		float truoc = p.getHealth();
		p.heal((float) (phan * p.getMaxHealth()));
		double that = (p.getHealth() - truoc) / (double) p.getMaxHealth();
		if (!(that > 0)) return false;
		t.hutDa += that;
		tieng(p.level(), p.position(), TIENG_HUT, 0.5, 0.6);
		return true;
	}

	private static double rutVach(Trang t) {
		double v = t.vach;
		t.vach = 0;
		return v;
	}

	private static Trang trang(ServerPlayer p) {
		return NGUOI.computeIfAbsent(p.getUUID(), u -> new Trang());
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

	private static Vec3 giua(ServerPlayer p) {
		return p.position().add(0, p.getBbHeight() * 0.6, 0);
	}

	private static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int n, double toa, double v) {
		if (n > 0) w.sendParticles(h, c.x, c.y, c.z, n, toa, toa, toa, v);
	}

	private static void vong(ServerLevel w, ParticleOptions h, Vec3 c, double r, int n, double lech) {
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * i / n + lech;
			hat(w, h, c.add(Math.cos(g) * r, 0.15, Math.sin(g) * r), 1, 0, 0);
		}
	}

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}

	private static void tiengHe(ServerPlayer p, double cao) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), he(p).tieng(), SoundSource.PLAYERS, 0.5f, (float) cao);
	}
}
