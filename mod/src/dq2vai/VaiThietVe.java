package dq2vai;

import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dq2quai.SoQuai;
import dqchung.Guc;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Thiết Vệ: vai đỡ đòn. Đòn của vai sinh thù gấp ba nên quái quay sang đánh mình, Trấn Địa gom quái, Da Gai trả đòn, Cổng Đóng dựng vách
 * chặn đạn và quái thường. Thù chỉ ghi cho con mà một Thiết Vệ đang cầm vũ khí đã đánh hoặc khiêu khích; hết Thiết Vệ thì trả quái về nết cũ.
 */
public final class VaiThietVe implements Vai {
	static final String TRAN_DIA = "tran_dia", DA_GAI = "da_gai";
	static final double THU_VE_SI = 3, THEM_KHIEU = 20, TAM_THU = 16;
	/** Con quái không ai đánh từng này tick thì quên thù; một Thiết Vệ còn cầm vũ khí của vai nếu nhịp gần nhất chưa quá CON_GIU tick. */
	static final int NHO_THU = 200, CON_GIU = 20, SO_CON = 64;
	static final double TAM_DIA = 6, CHAM = 0.40;
	static final int GIU_DIA = 80;
	static final double PHAN_GAI = 0.40, TRAN_GAI = 0.03;
	static final int SONG_GAI = 120, CUA_SO_GAI = 20;
	static final double GAY_MOT_MINH = 1.20, CHIU_MOT_MINH = 0.98, VACH_KHIEU = 8;
	static final double CAO_VACH = 3, XA_VACH = 2.5, DAY_VACH = 0.15;
	private static final String THE_VACH = "dq2.vach";
	private static final int MAU_THEP = 0x9FB4C7;
	static final String TIENG_DAM = "block.anvil.land", TIENG_KHIEN = "item.shield.block", TIENG_GAI = "enchant.thorns.hit",
		TIENG_GIAP = "item.armor.equip_netherite", TIENG_CONG = "block.iron_door.close", TIENG_CHUONG = "block.bell.resonate", TIENG_MO = "block.iron_door.open";
	static final String KINH_VACH = "light_gray_stained_glass";
	private static final Identifier ID_CHAM = Identifier.fromNamespaceAndPath("thapdem", "tran_dia");

	/** Trạng thái một Thiết Vệ. */
	private static final class Giu {
		int lucCam = Integer.MIN_VALUE / 2, gaiHet;
		double gaiHieuQua, vachCho;
		/** Máu cộng tim vàng ngay trước đòn đang tới, để đo phần mất thật. */
		double mauTruoc;
		boolean motMinh;
		@Nullable Cong cong;
	}

	/** Thù của một con quái, theo người; khieu là Thiết Vệ đang ép nó nhìn tới tick hetKhieu. */
	private static final class Thu {
		final Mob con;
		final Map<UUID, Double> diem = new HashMap<>();
		int luc, hetKhieu;
		@Nullable UUID khieu;

		Thu(Mob con) {
			this.con = con;
		}
	}

	/** Một vách đang dựng. phia: con nào đang ở bên nào của vách. */
	private static final class Cong {
		final ServerLevel w;
		final Mat mat;
		final List<Entity> vat = new ArrayList<>();
		final Map<UUID, Integer> phia = new HashMap<>();

		Cong(ServerLevel w, Mat mat) {
			this.w = w;
			this.mat = mat;
		}
	}

	private static final Map<UUID, Giu> GIU = new HashMap<>();
	private static final Map<UUID, Thu> THU = new HashMap<>();
	/** Gai đã trả vào từng boss trong một giây qua, chung cho mọi Thiết Vệ. */
	private static final Map<UUID, SoGai> GAI = new HashMap<>();
	/** Con đang bị chậm và lúc hết chậm. */
	private static final Map<UUID, Integer> DANG_CHAM = new HashMap<>();
	private static final Set<UUID> VAT = new HashSet<>();
	private static boolean daMoc;

	public VaiThietVe() {
		moc();
	}

	private static synchronized void moc() {
		if (daMoc) return;
		daMoc = true;
		Thu2A.khai();
		LopDon.nghe(VaiThietVe::ghiThu);
		// số sát thương trong sự kiện là số trước giáp: đúng thứ Da Gai cần, còn vạch thì phải tự đo máu trước và sau đòn
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, s, st) -> {
			if (e instanceof ServerPlayer p && GIU.get(p.getUUID()) instanceof Giu g) g.mauTruoc = p.getHealth() + p.getAbsorptionAmount();
			return true; // chỉ ghi lại, không chặn đòn
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, goc, nhan, chan) -> {
			if (!(e instanceof ServerPlayer p) || !(s.getEntity() instanceof LivingEntity ke) || ke instanceof Player) return;
			try {
				traGai(p, ke, goc);
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[Vai] thiet ve loi khi tra gai", x);
			}
		});
		Nhip2.moi(10, s -> giuThu());
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e.entityTags().contains(THE_VACH) && !VAT.contains(e.getUUID())) Nhip2.sau(1, e::discard);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> GIU.values().forEach(VaiThietVe::phaCong));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			GIU.clear();
			THU.clear();
			GAI.clear();
			DANG_CHAM.clear();
			VAT.clear();
		});
	}

	// ---------- Tính toán thuần ----------

	static double thu(double st, boolean veSi) {
		return Double.isFinite(st) && st > 0 ? st * (veSi ? THU_VE_SI : 1) : 0;
	}

	/** Điểm của người vừa khiêu khích: vượt hẳn người đang đứng đầu. */
	static double khieuKhich(Map<UUID, Double> diem) {
		double cao = 0;
		for (double d : diem.values()) cao = Math.max(cao, d);
		return cao * 1.2 + THEM_KHIEU;
	}

	/** Người quái phải đánh: người đang khiêu khích, không thì người nhiều thù nhất; bằng điểm thì giữ người đang đánh. null khi không ai đánh được. */
	static @Nullable UUID chon(Map<UUID, Double> diem, @Nullable UUID dang, @Nullable UUID khieu, Predicate<UUID> duoc) {
		if (khieu != null && duoc.test(khieu)) return khieu;
		UUID ra = null;
		double cao = 0;
		for (var m : diem.entrySet()) {
			double d = m.getValue();
			if ((d > cao || d == cao && m.getKey().equals(dang)) && duoc.test(m.getKey())) {
				ra = m.getKey();
				cao = d;
			}
		}
		return ra;
	}

	/** Thời gian khống chế: theo hiệu quả của lượt chiêu, boss chỉ chịu một phần tư. */
	static int thoiGian(int goc, double hieuQua, boolean boss) {
		return Math.max(1, (int) Math.round(goc * Math.clamp(hieuQua, 0.25, 1) * (boss ? 0.25 : 1)));
	}

	/** Sổ gai đã trả vào một boss trong một giây gần nhất. */
	static final class SoGai {
		private final ArrayDeque<double[]> ds = new ArrayDeque<>();

		/** Bỏ lần đã quá một giây; true khi sổ rỗng. */
		boolean trong(int nay) {
			ds.removeIf(x -> nay - x[0] >= CUA_SO_GAI || x[0] > nay);
			return ds.isEmpty();
		}

		/** Xin trả xin sát thương, được bao nhiêu theo trần 3 % máu mỗi giây thì ghi và trả về. */
		double cho(int nay, double xin, double mauToiDa) {
			trong(nay);
			double da = 0;
			for (double[] x : ds) da += x[1];
			double duoc = Math.max(0, Math.min(xin, TRAN_GAI * mauToiDa - da));
			if (duoc > 0) ds.add(new double[] {nay, duoc});
			return duoc;
		}
	}

	static double phanGai(double truocGiam, double hieuQua) {
		return Double.isFinite(truocGiam) && truocGiam > 0 ? truocGiam * PHAN_GAI * hieuQua : 0;
	}

	/** Phần vạch cộng thêm ngoài điểm nền của tệp vai, để tổng là một điểm mỗi 1 % máu mất. */
	static double vachChiu(double st, double mauToiDa, double nen) {
		double v = st / mauToiDa * 100 - Math.max(0, nen);
		return Double.isFinite(v) && v > 0 ? Math.min(100, v) : 0;
	}

	static double heRieng(boolean motMinh, boolean nguoiDanh) {
		return !motMinh ? 1 : nguoiDanh ? GAY_MOT_MINH : CHIU_MOT_MINH;
	}

	static int rongVach(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 5 : 9;
	}

	static int songVach(int bac) {
		return bac < SoVai.BAC_TUYET_KY_DU ? 100 : 160;
	}

	/** Mặt vách thẳng đứng: tâm chân (x, y, z), pháp tuyến ngang (nx, nz), nửa bề rộng, bề cao. */
	record Mat(double x, double y, double z, double nx, double nz, double nua, double cao) {
		/** Vách cách người đứng xa khối, chắn ngang hướng yaw (độ). */
		static Mat truoc(double px, double py, double pz, double yaw, double xa, int rong) {
			double g = Math.toRadians(yaw), nx = -Math.sin(g), nz = Math.cos(g);
			return new Mat(px + nx * xa, py, pz + nz * xa, nx, nz, rong / 2.0, CAO_VACH);
		}

		/** Khoảng cách có dấu tới mặt vách; dương là phía xa người dựng. */
		double lech(double px, double pz) {
			return (px - x) * nx + (pz - z) * nz;
		}

		/** Độ lệch dọc theo vách tính từ giữa. */
		double doc(double px, double pz) {
			return (pz - z) * nx - (px - x) * nz;
		}

		/** Đoạn đi từ a tới b có cắt tấm vách không. */
		boolean xuyen(double ax, double ay, double az, double bx, double by, double bz) {
			double a = lech(ax, az), b = lech(bx, bz);
			if (a * b > 0) return false;
			double t = a == b ? 0 : a / (a - b);
			double cx = ax + (bx - ax) * t, cy = ay + (by - ay) * t, cz = az + (bz - az) * t;
			return Math.abs(doc(cx, cz)) <= nua && cy >= y - 0.5 && cy <= y + cao;
		}
	}

	/** Con ở phía phia (1 hoặc -1) đang cách mặt lech phải dời bao nhiêu theo pháp tuyến để không lọt qua; 0 là chưa chạm. */
	static double canDay(double lech, int phia, double gioiHan) {
		return lech * phia < gioiHan ? phia * gioiHan - lech : 0;
	}

	/** Boss theo thẻ: thân boss, boss raid, hung thần, con giữ chỗ. Lính của boss thì không. */
	static boolean laBoss(Collection<String> the) {
		if (the.contains("dqboss.linh")) return false;
		for (String t : the) if (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu") || t.startsWith("dqquai.hang.hungthan")) return true;
		return false;
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || e.getType() == EntityTypes.WARDEN || laBoss(e.entityTags());
	}

	// ---------- Thù Hận ----------

	/** Chạy ngay trong lúc tính sát thương: phải nhẹ và không để lỗi lọt ra. */
	private static void ghiThu(LopDon.Don d, double st) {
		try {
			if (GIU.isEmpty() || !(d.doi() instanceof Mob m)) return;
			UUID u = d.nguoi().getUUID();
			int nay = Nhip2.tick();
			boolean veSi = dangGiu(u, nay);
			Thu t = THU.get(m.getUUID());
			if (t == null) {
				if (!veSi || !GayDon.duoc(d.nguoi(), m) || THU.size() >= SO_CON) return;
				t = new Thu(m);
				THU.put(m.getUUID(), t);
			}
			double them = thu(st, veSi);
			if (them <= 0) return;
			t.diem.merge(u, them, Double::sum);
			t.luc = nay;
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Vai] thiet ve loi khi ghi thu", e);
		}
	}

	private static boolean dangGiu(UUID u, int nay) {
		Giu g = GIU.get(u);
		return g != null && nay - g.lucCam <= CON_GIU;
	}

	private static void giuThu() {
		int nay = Nhip2.tick();
		GAI.values().removeIf(s -> s.trong(nay));
		THU.values().removeIf(t -> {
			if (!t.con.isAlive() || t.con.isRemoved() || nay - t.luc > NHO_THU && t.hetKhieu <= nay) return true;
			// không còn Thiết Vệ nào đang giữ con này thì trả nó về nết cũ
			if (t.diem.keySet().stream().noneMatch(u -> dangGiu(u, nay))) return true;
			if (!t.con.isNoAi()) {
				ServerPlayer p = nguoiGiuMat(t, nay);
				if (p != null) giuMat(t.con, p);
			}
			return false;
		});
	}

	/** Mỗi nhịp giữ mắt: đang nhìn người khác thì chỉ sang. Đã nhắm đúng người thì thân đọc não vẫn ghi lại mối thù, kẻo nó theo mối thù cũ mà đổi người. */
	static void giuMat(Mob m, ServerPlayer p) {
		if (m.getTarget() == p) {
			if (SoQuai.danhTheoTri(m)) SoQuai.nhoDich(m.getBrain(), p, false);
		} else if (SoQuai.conThay(m, p)) nham(m, p);
	}

	private static @Nullable ServerPlayer nguoiGiuMat(Thu t, int nay) {
		if (!(t.con.level() instanceof ServerLevel w)) return null;
		UUID dang = t.con.getTarget() instanceof ServerPlayer x ? x.getUUID() : null;
		double tam = SoQuai.tamNham(t.con, TAM_THU); // người ngoài tầm nhìn của thân heo, breeze thì không giữ nổi
		UUID ai = chon(t.diem, dang, t.hetKhieu > nay ? t.khieu : null, u -> {
			ServerPlayer p = w.getServer().getPlayerList().getPlayer(u);
			return p != null && conDung(p) && !p.isCreative() && p.level() == w && p.distanceToSqr(t.con) <= tam * tam;
		});
		return ai == null ? null : w.getServer().getPlayerList().getPlayer(ai);
	}

	/** Cho hệ boss tự chọn mục tiêu: người con này đang phải nhìn vì có Thiết Vệ giữ, null khi không có. */
	public static @Nullable ServerPlayer nguoiGiuMat(Mob quai) {
		Thu t = quai == null ? null : THU.get(quai.getUUID());
		return t == null ? null : nguoiGiuMat(t, Nhip2.tick());
	}

	/** Thân đọc não (họ piglin, breeze...) được ghi đúng ô như khung quái; warden và thân khác vẫn ghi ô mục tiêu, không có ô ấy thì game bỏ qua. */
	static void nham(Mob m, ServerPlayer p) {
		SoQuai.nham(m, p);
		if (!SoQuai.danhTheoTri(m)) m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, p);
	}

	// ---------- Vai ----------

	@Override
	public boolean chieu(Luot l, String maChieu) {
		if (!conDung(l.p())) return false;
		Giu g = giu(l.p());
		return switch (maChieu) {
			case TRAN_DIA -> tranDia(l, g);
			case DA_GAI -> daGai(l, g);
			default -> false;
		};
	}

	private static boolean tranDia(Luot l, Giu g) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		List<Mob> ds = w.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TAM_DIA),
			m -> GayDon.duoc(p, m) && m.distanceTo(p) - m.getBbWidth() / 2 <= TAM_DIA);
		if (ds.isEmpty()) {
			Chu.nhanh(p, "Chưa có quái nào trong 6 khối để trấn.", ChatFormatting.GRAY);
			return false;
		}
		int nay = Nhip2.tick();
		He he = he(p);
		for (Mob m : ds) {
			boolean boss = laBoss(m);
			int tick = thoiGian(GIU_DIA, l.hieuQua(), boss);
			cham(m, tick);
			Thu t = THU.get(m.getUUID());
			if (t == null && THU.size() < SO_CON) THU.put(m.getUUID(), t = new Thu(m));
			if (t != null) {
				// con thường thì điểm vọt lên đầu nên hết ép vẫn đánh mình; boss chỉ quay sang trong lúc ép
				if (!boss || t.diem.isEmpty()) t.diem.put(p.getUUID(), khieuKhich(t.diem));
				else t.diem.putIfAbsent(p.getUUID(), THEM_KHIEU);
				t.luc = nay;
				t.khieu = p.getUUID();
				t.hetKhieu = nay + tick;
			}
			if (!m.isNoAi() && !p.isCreative()) nham(m, p);
			hat(w, he.hat(), m.position().add(0, m.getBbHeight() * 0.6, 0), 6, 0.2, 0.02);
		}
		g.vachCho = VACH_KHIEU;
		tieng(w, p.position(), TIENG_DAM, 0.7, 0.6);
		tieng(w, p.position(), TIENG_KHIEN, 1.2, 0.6);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), he.tieng(), SoundSource.PLAYERS, 0.6f, 0.7f);
		Vec3 c = p.position().add(0, 0.15, 0);
		hat(w, ParticleTypes.CLOUD, c, 16, 0.5, 0.05);
		Nhip2.lap(1, 4, i -> {
			vong(w, i % 2 == 0 ? thep(1.6) : he.hat(), c, TAM_DIA * (i + 1) / 4, 16 + 10 * i);
			return true;
		});
		Chu.nhanh(p, "Trấn Địa: " + ds.size() + " kẻ địch quay sang bạn", ChatFormatting.AQUA);
		return true;
	}

	private static void cham(Mob m, int tick) {
		UUID u = m.getUUID();
		datToc(m, true);
		DANG_CHAM.merge(u, Nhip2.tick() + tick, Math::max);
		Nhip2.sau(tick, () -> {
			Integer het = DANG_CHAM.get(u);
			if (het == null || het > Nhip2.tick()) return;
			DANG_CHAM.remove(u);
			datToc(m, false);
		});
	}

	private static void datToc(Mob m, boolean cham) {
		for (var thuocTinh : List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED)) {
			AttributeInstance a = m.getAttribute(thuocTinh);
			if (a == null) continue;
			if (cham) a.addOrUpdateTransientModifier(new AttributeModifier(ID_CHAM, -CHAM, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			else a.removeModifier(ID_CHAM);
		}
	}

	private static boolean daGai(Luot l, Giu g) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		He he = he(p);
		int het = Nhip2.tick() + SONG_GAI;
		g.gaiHet = het;
		g.gaiHieuQua = l.hieuQua();
		tieng(w, p.position(), TIENG_GIAP, 1.3, 0.6);
		tieng(w, p.position(), TIENG_GAI, 1, 0.7);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), he.tieng(), SoundSource.PLAYERS, 0.5f, 1.3f);
		// vòng gai xoay quanh người suốt lúc còn hiệu lực, đồng đội nhìn là biết đang trả đòn
		Nhip2.lap(3, SONG_GAI / 3, i -> {
			if (GIU.get(p.getUUID()) != g || g.gaiHet != het) return false;
			if (!conDung(p)) {
				g.gaiHet = 0; // gục hay chết thì gai tắt cùng vòng gai, không để hiệu lực chạy ngầm
				return false;
			}
			for (int k = 0; k < 6; k++) {
				double goc = Math.PI * 2 * k / 6 + i * 0.35;
				Vec3 c = p.position().add(Math.cos(goc) * 0.9, 0.5 + (k % 2) * 0.7, Math.sin(goc) * 0.9);
				hat(p.level(), k % 2 == 0 ? thep(0.9) : he.hat(), c, 1, 0, 0);
			}
			return true;
		});
		return true;
	}

	private static void traGai(ServerPlayer p, LivingEntity ke, float truocGiam) {
		Giu g = GIU.get(p.getUUID());
		int nay = Nhip2.tick();
		if (g == null || g.gaiHet <= nay || !dangGiu(p.getUUID(), nay) || !conDung(p)) return;
		double xin = phanGai(truocGiam, g.gaiHieuQua);
		if (xin <= 0) return;
		// đánh trả sang tick sau, không chen vào giữa đòn đang tính
		Nhip2.sau(1, () -> {
			if (p.isRemoved() || !GayDon.duoc(p, ke)) return;
			double duoc = laBoss(ke) ? GAI.computeIfAbsent(ke.getUUID(), u -> new SoGai()).cho(Nhip2.tick(), xin, ke.getMaxHealth()) : xin;
			if (duoc <= 0 || !GayDon.don(p, ke, duoc)) return;
			ServerLevel w = p.level();
			Vec3 c = ke.getBoundingBox().getCenter();
			hat(w, he(p).hat(), c, 8, 0.3, 0.05);
			hat(w, thep(1), c, 6, 0.3, 0);
			tieng(w, c, TIENG_GAI, 0.8, 1.2);
		});
	}

	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!conDung(p)) return false;
		ServerLevel w = p.level();
		Giu g = giu(p);
		phaCong(g);
		He he = he(p);
		int rong = rongVach(l.bac()), song = songVach(l.bac());
		// lấy hướng quay người, vì lúc bấm tuyệt kỹ người chơi đang ngước lên trời
		Cong c = new Cong(w, Mat.truoc(p.getX(), p.getY(), p.getZ(), p.getYRot(), XA_VACH, rong));
		dung(c, he, p.getYRot(), rong);
		g.cong = c;
		tieng(w, p.position(), TIENG_CONG, 2, 0.5);
		tieng(w, p.position(), TIENG_CHUONG, 1.2, 0.6);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), he.tieng(), SoundSource.PLAYERS, 1f, 0.6f);
		Nhip2.lap(1, song, i -> {
			if (g.cong != c) return false;
			if (p.isRemoved() || p.level() != w) { // hồi sinh hay sang chiều khác: gỡ luôn, không để vách còn đó mà không chặn
				phaCong(g);
				return false;
			}
			chan(p, c);
			if (i % 5 == 0) veVach(c, he);
			return true;
		});
		Nhip2.sau(song + 1, () -> {
			if (g.cong != c) return;
			tieng(w, new Vec3(c.mat.x(), c.mat.y(), c.mat.z()), TIENG_MO, 1.5, 0.6);
			phaCong(g);
		});
		return true;
	}

	private static void dung(Cong c, He he, float yaw, int rong) {
		Mat m = c.mat;
		for (int i = 0; i < rong; i++) {
			double doc = i - (rong - 1) / 2.0;
			tam(c, KINH_VACH, m.x() - m.nz() * doc, m.y(), m.z() + m.nx() * doc, yaw, -0.5, 0, 1, m.cao());
		}
		tam(c, he.khoi(), m.x(), m.y(), m.z(), yaw, -rong / 2.0, m.cao(), rong, 0.25);
	}

	/** Dữ liệu của một khối trưng bày làm vách. */
	static String theVach(String khoi, double tx, double ty, double sx, double sy) {
		return String.format(Locale.ROOT, "{block_state:{id:\"minecraft:%s\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
			+ "translation:[%.3ff,%.3ff,%.3ff],scale:[%.3ff,%.3ff,%.3ff]},brightness:{sky:15,block:15},view_range:2f,Tags:[\"%s\"]}",
			khoi, tx, ty, -DAY_VACH / 2, sx, sy, DAY_VACH, THE_VACH);
	}

	/** Một khối trưng bày dẹt: lệch ngang tx, cao ty so với chỗ đặt, rộng sx, cao sy, dày DAY_VACH. */
	private static void tam(Cong c, String khoi, double x, double y, double z, float yaw, double tx, double ty, double sx, double sy) {
		String s = theVach(khoi, tx, ty, sx, sy);
		try {
			Entity e = EntityType.loadEntityRecursive(EntityTypes.BLOCK_DISPLAY, TagParser.parseCompoundFully(s), c.w, EntitySpawnReason.COMMAND, v -> v);
			if (e == null) return;
			e.snapTo(x, y, z, yaw, 0);
			VAT.add(e.getUUID()); // ghi sổ trước khi thêm, để ENTITY_LOAD không coi là đồ sót
			if (c.w.addFreshEntity(e)) c.vat.add(e);
			else VAT.remove(e.getUUID());
		} catch (CommandSyntaxException e) {
			Khoi2.LOG.error("[Vai] thiet ve khong dung duoc vach", e);
		}
	}

	/** Một tick của vách: nuốt đạn địch bay ngang, đẩy quái thường về phía của nó. */
	private static void chan(ServerPlayer p, Cong c) {
		Mat m = c.mat;
		ServerLevel w = c.w;
		AABB hop = new AABB(m.x() - m.nua() - 1.5, m.y() - 1, m.z() - m.nua() - 1.5, m.x() + m.nua() + 1.5, m.y() + m.cao() + 1, m.z() + m.nua() + 1.5);
		for (Projectile d : w.getEntitiesOfClass(Projectile.class, hop.inflate(3), x -> cuaDich(x.getOwner()))) {
			Vec3 o = d.position(), v = d.getDeltaMovement();
			if (!m.xuyen(o.x - v.x, o.y - v.y, o.z - v.z, o.x + v.x, o.y + v.y, o.z + v.z)) continue;
			d.discard();
			hat(w, ParticleTypes.CRIT, o, 6, 0.15, 0.1);
			tieng(w, o, TIENG_KHIEN, 0.8, 1.3);
		}
		Set<UUID> ganVach = new HashSet<>();
		for (Mob q : w.getEntitiesOfClass(Mob.class, hop, x -> GayDon.duoc(p, x) && !laBoss(x))) {
			double r = q.getBbWidth() / 2;
			// đi vòng qua đầu vách là chuyện được phép, lần chạm sau tính lại phía
			if (Math.abs(m.doc(q.getX(), q.getZ())) > m.nua() + r || q.getY() > m.y() + m.cao() || q.getY() + q.getBbHeight() < m.y()) continue;
			ganVach.add(q.getUUID());
			double lech = m.lech(q.getX(), q.getZ());
			int phia = c.phia.computeIfAbsent(q.getUUID(), u -> lech >= 0 ? 1 : -1);
			double day = canDay(lech, phia, DAY_VACH / 2 + r);
			if (day == 0) continue;
			// chỗ bị đẩy tới là khối đặc thì thôi dời, kẻo quái kẹt trong tường rồi chết ngạt
			if (w.noCollision(q, q.getBoundingBox().move(m.nx() * day, 0, m.nz() * day))) q.setPos(q.getX() + m.nx() * day, q.getY(), q.getZ() + m.nz() * day);
			q.setDeltaMovement(m.nx() * phia * 0.1, q.getDeltaMovement().y, m.nz() * phia * 0.1);
			q.syncVelocity = true;
			q.getNavigation().stop();
		}
		// con đã rời khu vách thì quên phía, để lần sau nó tới từ bên kia không bị kéo xuyên qua vách
		c.phia.keySet().retainAll(ganVach);
	}

	/** Đạn không phải của người chơi hay thú nuôi của họ thì coi là đạn địch. */
	private static boolean cuaDich(@Nullable Entity chu) {
		return !(chu instanceof Player) && !(chu instanceof OwnableEntity o && o.getOwnerReference() != null);
	}

	private static void veVach(Cong c, He he) {
		Mat m = c.mat;
		for (double doc = -m.nua(); doc <= m.nua(); doc += 1) {
			Vec3 chanVach = new Vec3(m.x() - m.nz() * doc, m.y() + 0.1, m.z() + m.nx() * doc);
			hat(c.w, thep(1.2), chanVach, 1, 0.1, 0);
			hat(c.w, he.hat(), chanVach.add(0, m.cao() + 0.3, 0), 1, 0.1, 0.01);
		}
	}

	private static void phaCong(Giu g) {
		Cong c = g.cong;
		if (c == null) return;
		g.cong = null;
		for (Entity e : c.vat) {
			VAT.remove(e.getUUID()); // vật đang ở chunk đã dỡ thì lần nạp sau ENTITY_LOAD bỏ nốt
			e.discard();
		}
		c.vat.clear();
	}

	@Override
	public void nhip(Luot l) {
		Giu g = giu(l.p());
		g.motMinh = SoVai.motMinh(l.p());
	}

	@Override
	public double danhTrung(Luot l, LivingEntity nan, net.minecraft.world.damagesource.DamageSource s, float st) {
		return rutVach(l.p());
	}

	@Override
	public double biDanh(Luot l, LivingEntity ke, float st, boolean chan) {
		ServerPlayer p = l.p();
		Giu g = giu(p);
		// st của khung là số trước giáp; một điểm cho mỗi 1 % máu thì phải tính theo phần mất thật
		double mat = g.mauTruoc - p.getHealth() - p.getAbsorptionAmount();
		g.mauTruoc = 0;
		return rutVach(p) + vachChiu(mat, p.getMaxHealth(), SoVai.diem(l.vai(), "bi_danh"));
	}

	/** Điểm của lần khiêu khích vừa rồi, trả vào lần chạm trận kế tiếp vì khung chỉ hỏi điểm lúc đó. */
	private static double rutVach(ServerPlayer p) {
		Giu g = giu(p);
		double v = g.vachCho;
		g.vachCho = 0;
		return v;
	}

	@Override
	public double he(ServerPlayer p, LopDon.Don d) {
		Giu g = GIU.get(p.getUUID());
		return g == null ? 1 : heRieng(g.motMinh, d.nguoiDanh());
	}

	@Override
	public void roi(ServerPlayer p) {
		UUID u = p.getUUID();
		Giu g = GIU.remove(u);
		if (g != null) phaCong(g);
		for (Thu t : THU.values()) {
			t.diem.remove(u);
			if (u.equals(t.khieu)) t.khieu = null;
		}
		if (GIU.isEmpty()) { // không còn Thiết Vệ nào: sổ thù và sổ gai hết việc
			THU.clear();
			GAI.clear();
		}
	}

	// ---------- Đồ dùng ----------

	/** Trạng thái của Thiết Vệ này; gọi từ lớp vai nghĩa là đang cầm vũ khí của vai. */
	private static Giu giu(ServerPlayer p) {
		Giu g = GIU.computeIfAbsent(p.getUUID(), u -> new Giu());
		g.lucCam = Nhip2.tick();
		return g;
	}

	private static boolean conDung(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Hệ của món đang cầm; chưa ghi hệ thì là tro. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		return He.cua(o == null ? "tro" : Json2.chu(o, "he", "tro"));
	}

	private static ParticleOptions thep(double co) {
		return new DustParticleOptions(MAU_THEP, (float) co);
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

	private static void tieng(ServerLevel w, Vec3 c, String ma, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, He.tieng(ma), SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
