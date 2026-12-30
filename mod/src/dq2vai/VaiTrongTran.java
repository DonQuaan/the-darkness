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
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Trống Trận: chơi lại đúng mỗi 4 giây thì khúc nhạc giữ đủ sức, lệch nhịp còn 60 %. Khải Hoàn cho bạn trong 14 khối đánh mạnh và chạy nhanh hơn,
 * Trấn Hồn làm quái trong 14 khối đánh yếu đi, Khúc Tổng Tấn Công rút ngắn hồi chiêu đang chạy của cả đội.
 * Đi một mình (không ai trong 48 khối) thì khúc nhạc dồn vào chính người chơi.
 */
public final class VaiTrongTran implements Vai {
	static final String KHAI_HOAN = "khai_hoan", UY_HIEP = "uy_hiep";
	/** Một nhịp 4 giây; lệch dưới 0,35 giây vẫn là đúng nhịp. */
	static final int NHIP = 80, LECH = 7;
	/** Khúc nhạc ngân tới hết cửa sổ của nhịp sau; im từ hai nhịp trở lên thì lần bấm kế là nổi khúc mới. */
	static final int NGAN = NHIP + LECH, QUEN = 2 * NHIP;
	/** Khung gọi nhip() mỗi 10 tick khi còn cầm nhạc khí; quá từng này không được gọi là đã buông, nhạc tắt. */
	static final int GIU_TAY = 11;
	static final double LECH_CON = 0.6, VACH_NHIP = 7;
	static final double TAM_KHUC = 14;
	static final double CONG = 0.11, TOC = 0.05, GIAM = 0.11, GIAM_BOSS = 0.06;
	static final double GAY_MOT_MINH = 1.32, CHIU_MOT_MINH = 0.82, KHUC_MOT_MINH = 1.32;
	static final int CHUA = Integer.MIN_VALUE / 2;
	/** Tiếng riêng của vai, chồng lên tiếng của hệ vũ khí. */
	static final String TIENG_TRONG = "block.note_block.basedrum", TIENG_CHUONG = "block.note_block.bell", TIENG_GAM = "block.note_block.didgeridoo",
		TIENG_LAC = "block.note_block.snare", TIENG_DEM = "block.note_block.hat", TIENG_TU_VA = "item.goat_horn.sound.1";
	private static final Identifier TOC_MA = Identifier.fromNamespaceAndPath("thapdem", "vai_trong_tran_toc");
	private static final int MAU_KHAI_HOAN = 0xFFD24A, MAU_UY_HIEP = 0x8B2E2E;

	/** Trạng thái của một Trống Trận; các mốc tính bằng Nhip2.tick(). */
	static final class Khuc {
		String nhanh = "a";
		/** Nhịp gần nhất, hết ngân, tự giữ đủ sức tới, lần cuối còn cầm nhạc khí. */
		int luc = CHUA, het = CHUA, giu = CHUA, thay = CHUA, lan;
		/** chia: phần cho bạn (hiệu quả chiêu nhân luật cùng vai). */
		double suc, chia = 1;
		boolean motMinh;

		/** Sức của khúc nhạc lúc này: 0 là im. */
		double sucLuc(int nay) {
			if (nay - thay > GIU_TAY) return 0;
			if (nay < giu) return 1;
			return nay < het ? suc : 0;
		}
	}

	enum KieuNhip { MOI, DUNG, SOM, MUON }

	enum KetTuyet { RUT, DE_DANH, TU_NGAN }

	private static final Map<UUID, Khuc> KHUC = new HashMap<>();
	/** Ai đang được Trống Trận cộng tốc chạy. */
	private static final Set<UUID> CHAY = new HashSet<>();
	private static boolean daMoc;

	public VaiTrongTran() {
		moc();
	}

	/** Khúc nhạc tác động lên đòn của người khác nên đi qua lớp ĐỘI (có trần chung), không qua Vai.he. */
	private static synchronized void moc() {
		if (daMoc) return;
		daMoc = true;
		LopDon.them("vai.trong_tran.khuc", LuatDon.DOI, VaiTrongTran::heDoi);
		Nhip2.moi(5, VaiTrongTran::chinhToc);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			KHUC.clear();
			CHAY.clear();
		});
	}

	// ---------- Phép tính ----------

	/** cach: số tick từ nhịp trước. */
	static KieuNhip xetNhip(boolean daChoi, int cach) {
		if (!daChoi || cach < 0 || cach >= QUEN) return KieuNhip.MOI;
		if (Math.abs(cach - NHIP) < LECH) return KieuNhip.DUNG;
		return cach < NHIP ? KieuNhip.SOM : KieuNhip.MUON;
	}

	static double sucNhip(KieuNhip n) {
		return n == KieuNhip.SOM || n == KieuNhip.MUON ? LECH_CON : 1;
	}

	/** Chỉ nhịp đúng mới cộng vạch, nên bấm loạn không nạp được tuyệt kỹ. */
	static double vachSau(double vach, KieuNhip n) {
		return n == KieuNhip.DUNG ? Math.min(100, vach + VACH_NHIP) : vach;
	}

	/** Phần vạch ghép sau dòng báo đúng nhịp: thanh vạch của khung không vẽ lại khi vạch lên nhờ nhịp. */
	static String duoiVach(KieuNhip n, int bac, double vach) {
		return n != KieuNhip.DUNG || bac < SoVai.BAC_TUYET_KY || vach >= SoVai.VACH_DAY ? "" : ". Tuyệt kỹ " + (int) vach + "/100";
	}

	/**
	 * Tiếng đếm phải phát sớm chừng này tick: tiếng đi tới máy rồi cú bấm đi về mất đúng một lượt đi về,
	 * không trừ thì người mạng chậm bấm đúng tiếng trống vẫn bị báo muộn.
	 */
	static int buTre(int treMs) {
		return Math.clamp(treMs / 50, 0, 10);
	}

	/**
	 * Khúc này có tính vào đòn không. gay: người trong đòn là bên đánh; minh: người ấy là chính người đánh trống.
	 * Đòn của mình không tự cộng; Trấn Hồn che cả mình, trừ khi đi một mình vì phần đó đã nằm trong he().
	 */
	static boolean apDung(boolean gay, String nhanh, boolean minh, boolean motMinh) {
		return nhanh.equals(gay ? "a" : "b") && !(minh && (gay || motMinh));
	}

	/**
	 * duoc: số bạn vừa được rút hồi; dangCam: số bạn đang cầm vũ khí của vai. Có người theo vai mà không chờ hồi thì để dành;
	 * người đã nhận vai nhưng đang cầm đồ thường không tính, kẻo đứng cạnh họ là không bao giờ dùng được tuyệt kỹ.
	 */
	static KetTuyet ketTuyet(int duoc, int dangCam) {
		return duoc > 0 ? KetTuyet.RUT : dangCam > 0 ? KetTuyet.DE_DANH : KetTuyet.TU_NGAN;
	}

	/** Đòn của bạn đang nghe Khải Hoàn. */
	static double heGay(double chia, double suc) {
		return 1 + CONG * chia * suc;
	}

	/** Đòn của con quái đang đứng trong khúc Trấn Hồn. */
	static double heChiu(double chia, double suc, boolean boss) {
		return 1 - (boss ? GIAM_BOSS : GIAM) * chia * suc;
	}

	/** Đi một mình: gây thêm 32 %, chịu bớt 18 % khi khúc nhạc đủ sức. */
	static double heMotMinh(double suc, boolean nguoiDanh) {
		return nguoiDanh ? 1 + (GAY_MOT_MINH - 1) * suc : 1 - (1 - CHIU_MOT_MINH) * suc;
	}

	static double tocThem(boolean motMinh, double chia, double suc) {
		return TOC * suc * (motMinh ? KHUC_MOT_MINH : chia);
	}

	static double tamTuyet(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 14 : 20;
	}

	/** Phần hồi chiêu được rút, sau luật cùng vai. */
	static double phanBot(int bac, double phanBan) {
		return (bac < SoVai.BAC_TUYET_KY_DU ? 0.20 : 0.40) * Math.clamp(phanBan, 0, 1);
	}

	/** Không có ai để rút hồi chiêu thì khúc nhạc tự giữ đủ sức từng này tick. */
	static int giuKhuc(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 120 : 200;
	}

	/** Boss theo thẻ: thân boss, boss raid, hung thần, con phải đứng yên một chỗ. Lính của boss tính như quái thường. */
	static boolean laBoss(Collection<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	// ---------- Vai ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		String nhanh = maChieu.equals(KHAI_HOAN) ? "a" : maChieu.equals(UY_HIEP) ? "b" : "";
		ServerPlayer p = l.p();
		if (nhanh.isEmpty() || !conDung(p)) return false;
		int nay = Nhip2.tick();
		Khuc k = khuc(p);
		KieuNhip n = xetNhip(k.luc != CHUA, nay - k.luc);
		k.nhanh = nhanh;
		k.luc = k.thay = nay;
		k.het = nay + NGAN;
		k.suc = sucNhip(n);
		k.chia = l.hieuQua() * SoVai.phanChoBan(p);
		k.motMinh = SoVai.motMinh(p);
		int lan = ++k.lan;
		He he = he(p);
		List<ServerPlayer> nghe = nguoiNghe(l, TAM_KHUC);
		veKhuc(p, he, nhanh.equals("a"), n, nghe);
		if (n == KieuNhip.MOI) for (ServerPlayer q : nghe) {
			Chu.nhanh(q, p.getGameProfile().name() + (nhanh.equals("a") ? " nổi khúc Khải Hoàn, đánh mạnh lên!" : " nổi khúc Trấn Hồn, quái chùn tay!"), ChatFormatting.GOLD);
		}
		demNhip(p, k, lan);
		double truoc = SoVai.vach(p), sau = vachSau(truoc, n);
		if (nay < k.giu) Chu.nhanh(p, "Khúc nhạc đang tự ngân, chưa cần canh nhịp", ChatFormatting.GREEN);
		else baoNhip(p, n, k.motMinh, nghe.size(), duoiVach(n, l.bac(), sau));
		if (sau > truoc) {
			SoVai.datVach(p, sau);
			if (sau >= SoVai.VACH_DAY && l.bac() >= SoVai.BAC_TUYET_KY) {
				Chu.nhanh(p, ChieuVai.tenTuyetKy(l.vai()) + " đã sẵn sàng: đứng thẳng, nhìn lên trời rồi bấm F", ChatFormatting.GOLD);
				ChieuVai.tieng(p, true);
			}
		}
		return true;
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!conDung(p)) return false;
		double tam = tamTuyet(l.bac()), phan = phanBot(l.bac(), SoVai.phanChoBan(p));
		int dangCam = 0, duoc = 0;
		for (ServerPlayer q : nguoiNghe(l, tam)) {
			String vai = DqVai.ma(q);
			if (vai.isEmpty()) continue;
			if (DqVai.dangCam(q)) dangCam++;
			if (ChieuVai.botHoi(q, vai, phan) <= 0) continue;
			duoc++;
			ChieuVai.tieng(q, true);
			Chu.nhanh(q, p.getGameProfile().name() + " thúc trống: hồi chiêu của bạn ngắn đi " + Math.round(phan * 100) + " %", ChatFormatting.GOLD);
			q.level().sendParticles(ParticleTypes.NOTE, q.getX(), q.getY() + q.getBbHeight() + 0.4, q.getZ(), 8, 0.4, 0.3, 0.4, 1);
		}
		KetTuyet ket = ketTuyet(duoc, dangCam);
		if (ket == KetTuyet.DE_DANH) {
			Chu.nhanh(p, "Chưa bạn nào đang chờ hồi chiêu, để dành trống đã", ChatFormatting.GRAY);
			return false;
		}
		He he = he(p);
		if (ket == KetTuyet.RUT) {
			Chu.nhanh(p, "Tổng tấn công! " + duoc + " người được rút hồi chiêu", ChatFormatting.GOLD);
		} else {
			// đi một mình, hay quanh đây không ai đang cầm vũ khí vai: khúc nhạc tự ngân, khỏi canh nhịp
			int nay = Nhip2.tick();
			Khuc k = khuc(p);
			if (k.luc == CHUA) k.nhanh = l.nhanh().equals("b") ? "b" : "a";
			k.thay = nay;
			k.giu = nay + giuKhuc(l.bac());
			k.chia = SoVai.phanChoBan(p);
			k.motMinh = SoVai.motMinh(p);
			Chu.nhanh(p, "Khúc nhạc tự ngân " + giuKhuc(l.bac()) / 20 + " giây, cứ đánh đi", ChatFormatting.GOLD);
		}
		loang(p, he, new DustParticleOptions(MAU_KHAI_HOAN, 1.8f), tam);
		tieng(p, TIENG_TU_VA, 2, 1);
		tieng(p, TIENG_TRONG, 1.5, 0.6);
		tieng(p, TIENG_CHUONG, 1.2, 1.4);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), he.tieng(), SoundSource.PLAYERS, 0.8f, 0.9f);
		return true;
	}

	@Override
	public void nhip(Luot l) {
		ServerPlayer p = l.p();
		Khuc k = KHUC.get(p.getUUID());
		if (k == null) return;
		int nay = Nhip2.tick();
		k.thay = nay;
		k.motMinh = SoVai.motMinh(p);
		if (k.sucLuc(nay) > 0) p.level().sendParticles(ParticleTypes.NOTE, p.getX(), p.getY() + p.getBbHeight() + 0.5, p.getZ(), 1, 0.3, 0.1, 0.3, 1);
	}

	/** Phần của chính mình khi đi một mình; có bạn thì khúc nhạc dành cho bạn. */
	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		Khuc k = KHUC.get(p.getUUID());
		return k == null || !k.motMinh ? 1 : heMotMinh(k.sucLuc(Nhip2.tick()), d.nguoiDanh());
	}

	@Override
	public void roi(ServerPlayer p) {
		KHUC.remove(p.getUUID());
		if (CHAY.remove(p.getUUID())) boToc(p);
	}

	// ---------- Tác dụng kéo dài ----------

	/** Khải Hoàn cộng đòn cho bạn đứng trong khúc; Trấn Hồn bớt đòn của quái đứng trong khúc. */
	private static double heDoi(LopDon.Don d) {
		if (KHUC.isEmpty()) return 1;
		ServerPlayer nguoi = d.nguoi();
		boolean gay = d.nguoiDanh(), boss = !gay && laBoss(d.doi());
		int nay = Nhip2.tick();
		double he = 1;
		for (var m : KHUC.entrySet()) {
			Khuc k = m.getValue();
			boolean minh = m.getKey().equals(nguoi.getUUID());
			double suc = k.sucLuc(nay);
			if (suc <= 0 || !apDung(gay, k.nhanh, minh, k.motMinh)) continue;
			if (!((minh ? nguoi : nguoi.level().getPlayerByUUID(m.getKey())) instanceof ServerPlayer trong)) continue;
			if ((gay ? nguoi : d.doi()).distanceToSqr(trong) > TAM_KHUC * TAM_KHUC) continue;
			he *= gay ? heGay(k.chia, suc) : heChiu(k.chia, suc, boss);
		}
		return he;
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || e.getType() == EntityTypes.WARDEN || laBoss(e.entityTags());
	}

	/** Cộng tốc cho người đang nghe Khải Hoàn, gỡ của người đã ra ngoài hay khi nhạc tắt. */
	private static void chinhToc(MinecraftServer s) {
		if (KHUC.isEmpty() && CHAY.isEmpty()) return;
		int nay = Nhip2.tick();
		Map<UUID, Double> moi = new HashMap<>();
		KHUC.forEach((u, k) -> {
			double suc = k.sucLuc(nay);
			ServerPlayer p = suc > 0 && k.nhanh.equals("a") ? s.getPlayerList().getPlayer(u) : null;
			if (p == null) return;
			if (k.motMinh) moi.merge(u, tocThem(true, k.chia, suc), Math::max);
			else for (ServerPlayer q : p.level().players()) {
				if (q != p && !q.isSpectator() && q.distanceToSqr(p) <= TAM_KHUC * TAM_KHUC) moi.merge(q.getUUID(), tocThem(false, k.chia, suc), Math::max);
			}
		});
		CHAY.removeIf(u -> {
			if (moi.containsKey(u)) return false;
			ServerPlayer q = s.getPlayerList().getPlayer(u);
			if (q != null) boToc(q);
			return true;
		});
		moi.forEach((u, v) -> {
			ServerPlayer q = s.getPlayerList().getPlayer(u);
			AttributeInstance a = q == null ? null : q.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a == null) return;
			AttributeModifier cu = a.getModifier(TOC_MA);
			if (cu == null || cu.amount() != v) a.addOrUpdateTransientModifier(new AttributeModifier(TOC_MA, v, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			CHAY.add(u);
		});
	}

	private static void boToc(ServerPlayer p) {
		AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (a != null) a.removeModifier(TOC_MA);
	}

	// ---------- Đồ dùng ----------

	private static Khuc khuc(ServerPlayer p) {
		return KHUC.computeIfAbsent(p.getUUID(), u -> new Khuc());
	}

	private static boolean conDung(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Bạn trong tầm còn đứng được, không kể chính mình. */
	private static List<ServerPlayer> nguoiNghe(Luot l, double tam) {
		ServerPlayer p = l.p();
		List<ServerPlayer> ra = new ArrayList<>();
		for (ServerPlayer q : l.doi()) if (q != p && conDung(q) && q.level() == p.level() && q.distanceToSqr(p) <= tam * tam) ra.add(q);
		return ra;
	}

	// ---------- Hình và tiếng ----------

	private static void baoNhip(ServerPlayer p, KieuNhip n, boolean motMinh, int nghe, String vach) {
		String ai = (motMinh ? "" : nghe == 0 ? ". Chưa bạn nào trong 14 khối" : ", " + nghe + " người nghe") + vach;
		switch (n) {
			case MOI -> Chu.nhanh(p, "Nổi trống! Nghe đếm hai tiếng, tới tiếng trống thì bấm tiếp" + ai, ChatFormatting.AQUA);
			case DUNG -> Chu.nhanh(p, "Đúng nhịp, khúc nhạc đủ sức" + ai, ChatFormatting.GREEN);
			case SOM -> Chu.nhanh(p, "Sớm nhịp, khúc nhạc còn 60 %" + ai, ChatFormatting.YELLOW);
			case MUON -> Chu.nhanh(p, "Muộn nhịp, khúc nhạc còn 60 %" + ai, ChatFormatting.YELLOW);
		}
	}

	/** Đếm vào nhịp: hai tiếng gõ nhỏ ở giây thứ 3 và 3,5, tiếng trống ở giây thứ 4, phát sớm theo độ trễ mạng. Chỉ người đánh trống nghe. */
	private static void demNhip(ServerPlayer p, Khuc k, int lan) {
		int bu = p.connection == null ? 0 : buTre(p.connection.latency());
		for (int cho : new int[] {NHIP - 20, NHIP - 10, NHIP}) {
			Nhip2.sau(cho - bu, () -> {
				if (KHUC.get(p.getUUID()) != k || k.lan != lan || p.connection == null || !conDung(p) || k.sucLuc(Nhip2.tick()) <= 0) return;
				boolean trong = cho == NHIP;
				var tieng = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(He.tieng(trong ? TIENG_TRONG : TIENG_DEM));
				p.connection.send(new ClientboundSoundPacket(tieng, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), trong ? 1f : 0.5f, trong ? 1f : 1.6f, p.getRandom().nextLong()));
			});
		}
	}

	/** Mỗi khúc một hình: Khải Hoàn vòng vàng và nốt nhạc trên đầu bạn, Trấn Hồn vòng đỏ sẫm và khói trên đầu quái. */
	private static void veKhuc(ServerPlayer p, He he, boolean khaiHoan, KieuNhip n, List<ServerPlayer> nghe) {
		ServerLevel w = p.level();
		boolean lac = n == KieuNhip.SOM || n == KieuNhip.MUON;
		loang(p, he, new DustParticleOptions(khaiHoan ? MAU_KHAI_HOAN : MAU_UY_HIEP, lac ? 0.8f : 1.4f), TAM_KHUC);
		tieng(p, TIENG_TRONG, 1.2, khaiHoan ? 1 : 0.6);
		tieng(p, lac ? TIENG_LAC : khaiHoan ? TIENG_CHUONG : TIENG_GAM, 1, lac ? 0.6 : khaiHoan ? 1.2 : 0.7);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), he.tieng(), SoundSource.PLAYERS, 0.35f, khaiHoan ? 1.4f : 0.7f);
		if (khaiHoan) {
			for (ServerPlayer q : nghe) {
				w.sendParticles(ParticleTypes.NOTE, q.getX(), q.getY() + q.getBbHeight() + 0.4, q.getZ(), 3, 0.3, 0.1, 0.3, 1);
				w.sendParticles(he.hat(), q.getX(), q.getY() + 1, q.getZ(), 4, 0.3, 0.4, 0.3, 0.01);
			}
			return;
		}
		int so = 0;
		for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_KHUC),
				x -> GayDon.duoc(p, x) && x.distanceToSqr(p) <= TAM_KHUC * TAM_KHUC)) {
			w.sendParticles(ParticleTypes.SMOKE, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 6, 0.25, 0.1, 0.25, 0.01);
			w.sendParticles(he.hat(), e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 3, 0.2, 0.1, 0.2, 0.01);
			if (++so >= 12) break;
		}
	}

	/** Sóng âm loang từ chân người đánh trống ra tới mép tầm, để ai cũng thấy khúc nhạc với tới đâu. */
	private static void loang(ServerPlayer p, He he, ParticleOptions bui, double tam) {
		ServerLevel w = p.level();
		Vec3 c = p.position().add(0, 0.25, 0);
		Nhip2.lap(2, 4, i -> {
			double r = tam * (i + 1) / 4;
			int n = 14 + 10 * i;
			for (int j = 0; j < n; j++) {
				double g = Math.PI * 2 * j / n;
				ParticleOptions h = j % 4 == 0 ? he.hat() : bui;
				w.sendParticles(h, c.x + Math.cos(g) * r, c.y, c.z + Math.sin(g) * r, 1, 0, 0, 0, 0);
			}
			return true;
		});
	}

	/** Hệ của món đang cầm, để hạt và tiếng đi theo vũ khí. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		return He.cua(o == null ? "tro" : Json2.chu(o, "he", "tro"));
	}

	private static void tieng(ServerPlayer p, String ma, double to, double cao) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
