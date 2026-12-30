package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Chú Sư: sát thương nằm trong chiêu. Lửa Cấm chặn đường, Sương Cấm mua thời gian, Khai Thiên phải đứng niệm.
 * Dư Âm: chiêu cùng hệ liên tiếp thì mạnh dần, đổi hệ thì nổ một tiếng vọng quanh con trúng đầu tiên.
 */
public final class VaiChuSu implements Vai {
	static final String LUA_CAM = "lua_cam", SUONG_CAM = "suong_cam", MA_VAI = "chu_su";
	static final int TRAN_TANG = 3, SONG_DU_AM = 400;
	static final double MOI_TANG = 0.08, PHAN_NO = 0.40, TAM_NO = 3;
	static final double LUA_TONG = 1.80, LUA_DAU = 1.5, LUA_DAI = 9, LUA_BUOC = 0.75, LUA_RONG = 0.8;
	static final int LUA_SONG = 80, LUA_NHIP = 10;
	static final double SUONG = 1.10, TAM_SUONG = 5, CHAM_PHAN = 0.5;
	static final int CHAM = 60, BANG = 20;
	static final int VACH_MOI_CON = 6, TRAN_VACH = 18;
	/** Vạch hiện sau chiêu chừng này tick, để dòng tên chiêu và Dư Âm kịp đọc. */
	static final int CHO_HIEN_VACH = 30;
	static final int NIEM = 60, ROI = 10;
	static final double DUT_NIEM = 0.08, DUOC_NHICH = 2, TAM_THA = 20, TAM_TU_TIM = 16;
	static final String TIENG_PHUT = "entity.blaze.shoot", TIENG_KINH = "block.glass.break", TIENG_TUYET = "block.powder_snow.break";
	private static final Identifier MA_CHAM = Identifier.fromNamespaceAndPath("thapdem", "chu_su_suong_cam");

	/** tang: số tầng cho chiêu sắp ra; no: chiêu này vừa đổi hệ nên nổ dư âm. */
	record DuAm(int tang, boolean no) {}

	record ThienThach(double rong, double he) {}

	/** Trạng thái một người chơi. */
	private static final class Trang {
		String he = "";
		int tang, het;
		/** Tới tick này thì hiện vạch vừa được chiêu cộng thêm; 0 là không có gì chờ. */
		int hienVach;
		/** Đang niệm tới tick này. */
		int niemHet;
	}

	/** Một lần ra chiêu: nhịp sau dùng lại đúng số lúc bấm. */
	private static final class Phep {
		final ServerPlayer p;
		final ServerLevel w;
		final Trang t;
		final He he;
		final double st, hieuQua;
		final int bac;
		final Set<UUID> trung = new HashSet<>();
		double manh = 1;
		/** Hệ của chiêu trước khi còn chờ nổ dư âm, rỗng là không nổ. */
		String noHe = "";

		Phep(Luot l, Trang t) {
			p = l.p();
			w = p.level();
			this.t = t;
			he = he(p);
			st = l.st(1);
			hieuQua = l.hieuQua();
			bac = l.bac();
		}
	}

	private static final Map<UUID, Trang> SO = new HashMap<>();
	/** Quái đang bị sương làm chậm: tick hết hạn muộn nhất. */
	private static final Map<UUID, Integer> CHAM_HET = new HashMap<>();
	private static boolean daMoc;

	public VaiChuSu() {
		moc();
	}

	private static synchronized void moc() {
		if (daMoc) return;
		daMoc = true;
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SO.clear();
			CHAM_HET.clear();
		});
	}

	// ---------- Phép tính ----------
	static DuAm duAm(String heCu, int tangCu, boolean conHan, String heMoi) {
		if (!conHan || heCu.isEmpty()) return new DuAm(0, false);
		return heCu.equals(heMoi) ? new DuAm(Math.clamp(tangCu + 1, 0, TRAN_TANG), false) : new DuAm(0, true);
	}

	static double manhDuAm(int tang) {
		return 1 + MOI_TANG * Math.clamp(tang, 0, TRAN_TANG);
	}

	/** Phần của một đòn gốc mà mỗi nhịp lửa gây ra: cả vệt cháy hết thì đủ LUA_TONG. */
	static double phanNhipLua() {
		return LUA_TONG / (LUA_SONG / LUA_NHIP);
	}

	/** Tổng điểm vạch một lần ra chiêu đem lại khi đã trúng soCon mục tiêu. */
	static int vachChieu(int soCon) {
		return Math.clamp(soCon * (long) VACH_MOI_CON, 0, TRAN_VACH);
	}

	/** Sau khi vạch đi từ truoc lên sau: 2 là vừa đầy, 1 là nhích thêm, 0 là không báo (không đổi, hoặc chưa đủ bậc dùng tuyệt kỹ). */
	static int baoVach(double truoc, double sau, int bac) {
		if (bac < SoVai.BAC_TUYET_KY || sau <= truoc) return 0;
		return sau >= SoVai.VACH_DAY ? 2 : 1;
	}

	/** Thời gian khống chế theo hiệu quả của lượt chiêu; boss chỉ chịu một phần tư. */
	static int thoiGian(int goc, double hieuQua, boolean boss) {
		return Math.max(1, (int) Math.round(goc * Math.clamp(hieuQua, 0.25, 1) * (boss ? 0.25 : 1)));
	}

	/** Lệch (dx, dy, dz) so với một điểm của vệt: thân rộng beRong có chạm lửa không. */
	static boolean chamLua(double dx, double dy, double dz, double beRong) {
		double r = LUA_RONG + beRong / 2;
		return dx * dx + dz * dz <= r * r && dy > -1.5 && dy < 1.5;
	}

	static boolean trongVung(double dx, double dy, double dz, double beRong, double tam) {
		double r = tam + beRong / 2;
		return dx * dx + dz * dz <= r * r && Math.abs(dy) <= 3;
	}

	static boolean dutNiem(double mauMat, double mauToiDa, double nhich) {
		return mauMat > DUT_NIEM * mauToiDa || nhich > DUOC_NHICH;
	}

	/** Bản yếu trước bậc VIII. */
	static ThienThach thienThach(int bac) {
		return bac >= SoVai.BAC_TUYET_KY_DU ? new ThienThach(6, 4.20) : new ThienThach(4, 3.00);
	}

	/** Con quái đang nằm giữa tâm ngắm: điểm càng cao càng được chọn, âm là không ngắm tới. */
	static double diemNgam(double cos, double cach) {
		return cos < 0.9 || cach > TAM_THA ? -1 : cos * 10 - cach / TAM_THA;
	}

	// ---------- Vai ----------
	@Override
	public boolean chieu(Luot l, String maChieu) {
		ServerPlayer p = l.p();
		if (!duocRa(p)) return false;
		if (cua(p).niemHet > Nhip2.tick()) {
			Chu.nhanh(p, "Đang niệm Khai Thiên, đứng yên cho xong đã.", ChatFormatting.YELLOW);
			return false;
		}
		return switch (maChieu) {
			case LUA_CAM -> luaCam(l);
			case SUONG_CAM -> suongCam(l);
			default -> false;
		};
	}

	/** Số chấm quanh người là số tầng Dư Âm đang giữ. Vạch chiêu vừa cộng cũng hiện ở đây, vì khung chỉ tự vẽ phần của đòn đánh thường. */
	@Override
	public void nhip(Luot l) {
		ServerPlayer p = l.p();
		Trang t = SO.get(p.getUUID());
		if (t == null) return;
		if (t.hienVach > 0 && Nhip2.tick() >= t.hienVach) {
			t.hienVach = 0;
			double v = SoVai.vach(p);
			if (v > 0 && v < SoVai.VACH_DAY) Chu.nhanh(p, "Tuyệt kỹ " + SoVai.thanh((int) (v / 10)) + " " + (int) v + "/100", ChatFormatting.AQUA);
		}
		if (t.tang <= 0 || t.het <= Nhip2.tick()) return;
		ParticleOptions h = SUONG_CAM.equals(t.he) ? ParticleTypes.SNOWFLAKE : ParticleTypes.SMALL_FLAME;
		for (int i = 0; i < t.tang; i++) {
			double g = Math.PI * 2 * i / t.tang + Nhip2.tick() * 0.05;
			hat(p.level(), h, p.position().add(Math.cos(g) * 0.7, 1.1, Math.sin(g) * 0.7), 1, 0, 0);
		}
	}

	@Override
	public void roi(ServerPlayer p) {
		SO.remove(p.getUUID());
	}

	private static Trang cua(ServerPlayer p) {
		return SO.computeIfAbsent(p.getUUID(), u -> new Trang());
	}

	private static boolean duocRa(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !Guc.dangGuc(p);
	}

	/** Người ra chiêu còn ở đó và còn đứng được: nhịp sau của chiêu mới chạy tiếp. */
	private static boolean conDo(ServerPlayer p, ServerLevel w, Trang t) {
		return SO.get(p.getUUID()) == t && !p.isRemoved() && p.level() == w && duocRa(p);
	}

	private static boolean laBoss(LivingEntity e) {
		return e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || VaiPhongAnSu.laBoss(e.entityTags());
	}

	// ---------- Đòn và Dư Âm ----------
	private static Phep phep(Luot l, String maChieu, String ten) {
		Trang t = cua(l.p());
		Phep ph = new Phep(l, t);
		int nay = Nhip2.tick();
		DuAm d = duAm(t.he, t.tang, t.het > nay, maChieu);
		if (d.no()) ph.noHe = t.he;
		ph.manh = manhDuAm(d.tang());
		t.he = maChieu;
		t.tang = d.tang();
		t.het = nay + SONG_DU_AM;
		if (d.tang() > 0) Chu.nhanh(ph.p, ten + ", Dư Âm thêm " + Math.round((ph.manh - 1) * 100) + " %", ChatFormatting.LIGHT_PURPLE);
		else if (d.no()) Chu.nhanh(ph.p, ten + ", đổi hệ: dư âm nổ ở con trúng đầu tiên", ChatFormatting.LIGHT_PURPLE);
		// vòng chữ cổ dưới chân: dấu riêng của Chú Sư, chiêu nào cũng có
		vong(ph.w, ParticleTypes.ENCHANT, ph.p.position().add(0, 0.6, 0), 1.1, 16);
		am(ph.w, ph.p.position(), SoundEvents.ENCHANTMENT_TABLE_USE, 0.8, 1.3);
		am(ph.w, ph.p.position(), ph.he.tieng(), 0.5, 1);
		return ph;
	}

	private static void trung(Phep ph, LivingEntity e, double he) {
		if (!GayDon.don(ph.p, e, ph.st * he)) return;
		tinhVach(ph, e);
		if (!ph.noHe.isEmpty()) no(ph, e);
	}

	/** Điểm vào vạch ngay lúc chiêu trúng: đòn chiêu không đi qua danhTrung, chờ đòn thường thì người đứng xa không bao giờ đầy vạch. */
	private static void tinhVach(Phep ph, LivingEntity e) {
		if (!ph.trung.add(e.getUUID())) return;
		double truoc = SoVai.vach(ph.p);
		SoVai.datVach(ph.p, truoc + vachChieu(ph.trung.size()) - vachChieu(ph.trung.size() - 1));
		int bao = baoVach(truoc, SoVai.vach(ph.p), ph.bac);
		if (bao == 1) ph.t.hienVach = Nhip2.tick() + CHO_HIEN_VACH;
		if (bao != 2) return;
		ph.t.hienVach = 0;
		Chu.nhanh(ph.p, "Khai Thiên đã sẵn sàng: nhìn lên trời rồi bấm phím đổi tay (F)", ChatFormatting.GOLD);
		ChieuVai.tieng(ph.p, true);
	}

	private static void no(Phep ph, LivingEntity tam) {
		boolean suong = SUONG_CAM.equals(ph.noHe);
		ph.noHe = "";
		Vec3 c = tam.position().add(0, tam.getBbHeight() * 0.5, 0);
		hat(ph.w, suong ? ParticleTypes.SNOWFLAKE : ParticleTypes.FLAME, c, 30, 0.2, 0.18);
		vong(ph.w, bui(ph.he, 1.4), c, TAM_NO, 22);
		am(ph.w, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.3, 1.4);
		for (LivingEntity e : quaiQuanh(ph.p, tam.position(), TAM_NO)) {
			if (GayDon.don(ph.p, e, ph.st * PHAN_NO)) tinhVach(ph, e);
		}
	}

	private static List<LivingEntity> quaiQuanh(ServerPlayer p, Vec3 c, double tam) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(tam + 1, 3, tam + 1),
			x -> GayDon.duoc(p, x) && trongVung(x.getX() - c.x, x.getY() - c.y, x.getZ() - c.z, x.getBbWidth(), tam));
	}

	// ---------- Lửa Cấm ----------
	private boolean luaCam(Luot l) {
		ServerPlayer p = l.p();
		ServerLevel w = p.level();
		List<Vec3> vet = vet(w, p.position(), p.getYRot());
		if (vet.isEmpty()) {
			Chu.nhanh(p, "Trước mặt là tường, quay ra chỗ trống rồi hãy vạch lửa.", ChatFormatting.GRAY);
			return false;
		}
		Phep ph = phep(l, LUA_CAM, "Lửa Cấm");
		am(w, p.position(), SoundEvents.FIRECHARGE_USE, 1.2, 0.6);
		am(w, p.position(), He.tieng(TIENG_PHUT), 0.8, 0.7);
		chayVet(ph, vet);
		Nhip2.lap(2, LUA_SONG / 2, i -> {
			if (!conDo(p, w, ph.t)) return false;
			int tick = (i + 1) * 2;
			chayMinh(p, vet);
			if (tick % LUA_NHIP == 0 && tick < LUA_SONG) chayVet(ph, vet);
			return true;
		});
		return true;
	}

	/** Các điểm của vệt trên mặt đất, bám bậc thềm một khối; gặp tường thì dừng. */
	private static List<Vec3> vet(ServerLevel w, Vec3 tu, float yaw) {
		Vec3 h = Vec3.directionFromRotation(0, yaw);
		List<Vec3> ra = new ArrayList<>();
		double y = tu.y;
		for (double d = LUA_DAU; d <= LUA_DAU + LUA_DAI; d += LUA_BUOC) {
			double x = tu.x + h.x * d, z = tu.z + h.z * d;
			if (w.getChunkSource().getChunkNow(Mth.floor(x) >> 4, Mth.floor(z) >> 4) == null) break;
			BlockPos o = BlockPos.containing(x, y + 0.01, z).above();
			if (dac(w, o)) break;
			for (int i = 0; i < 4 && !dac(w, o); i++) o = o.below();
			if (dac(w, o)) y = o.getY() + w.getBlockState(o).getCollisionShape(w, o).max(Direction.Axis.Y);
			ra.add(new Vec3(x, y, z));
		}
		return ra;
	}

	private static boolean dac(ServerLevel w, BlockPos o) {
		return !w.getBlockState(o).getCollisionShape(w, o).isEmpty();
	}

	private static void chayVet(Phep ph, List<Vec3> vet) {
		AABB hop = new AABB(vet.getFirst(), vet.getFirst());
		for (int i = 0; i < vet.size(); i++) {
			Vec3 c = vet.get(i);
			hop = hop.minmax(new AABB(c, c));
			hat(ph.w, ParticleTypes.FLAME, c.add(0, 0.25, 0), 3, 0.2, 0.02);
			if (i % 2 == 0) hat(ph.w, ph.he.hat(), c.add(0, 0.8, 0), 1, 0.2, 0.01);
		}
		am(ph.w, vet.get(vet.size() / 2), SoundEvents.FIRE_AMBIENT, 1.5, 0.8);
		for (LivingEntity e : ph.w.getEntitiesOfClass(LivingEntity.class, hop.inflate(2), x -> GayDon.duoc(ph.p, x))) {
			for (Vec3 c : vet) {
				if (!chamLua(e.getX() - c.x, e.getY() - c.y, e.getZ() - c.z, e.getBbWidth())) continue;
				// đòn chiêu không có hướng nên game hất quái đi bất kỳ đâu; lửa dưới đất không được tự hất con đang đứng trong nó ra ngoài
				Vec3 da = e.getDeltaMovement();
				trung(ph, e, phanNhipLua() * ph.manh);
				e.setDeltaMovement(da);
				break;
			}
		}
	}

	/** Lửa không chừa người vạch ra nó: bước vào vệt thì cháy hai giây. */
	private static void chayMinh(ServerPlayer p, List<Vec3> vet) {
		for (Vec3 c : vet) {
			if (!chamLua(p.getX() - c.x, p.getY() - c.y, p.getZ() - c.z, 0)) continue;
			p.igniteForTicks(40);
			return;
		}
	}

	// ---------- Sương Cấm ----------
	private boolean suongCam(Luot l) {
		Phep ph = phep(l, SUONG_CAM, "Sương Cấm");
		ServerPlayer p = ph.p;
		ServerLevel w = ph.w;
		Vec3 c = p.position();
		am(w, c, He.tieng(TIENG_KINH), 1.3, 0.5);
		am(w, c, He.tieng(TIENG_TUYET), 1.6, 0.7);
		Nhip2.lap(2, 4, i -> {
			double r = TAM_SUONG * (i + 2) / 5;
			vong(w, ParticleTypes.SNOWFLAKE, c.add(0, 0.3, 0), r, 30);
			vong(w, bui(ph.he, 1.3), c.add(0, 0.15, 0), r, 18);
			return true;
		});
		vong(w, ParticleTypes.SNOWFLAKE, c.add(0, 0.3, 0), TAM_SUONG / 5, 10);
		// sương dập lửa: gỡ được cả vệt lửa của chính mình lẫn đồng đội đang cháy
		p.clearFire();
		for (ServerPlayer q : l.doi()) {
			if (q.level() == w && q.isOnFire() && trongVung(q.getX() - c.x, q.getY() - c.y, q.getZ() - c.z, q.getBbWidth(), TAM_SUONG)) {
				q.clearFire();
				am(w, q.position(), SoundEvents.FIRE_EXTINGUISH, 0.8, 1.2);
			}
		}
		for (LivingEntity e : quaiQuanh(p, c, TAM_SUONG)) {
			trung(ph, e, SUONG * ph.manh);
			if (!e.isAlive()) continue;
			boolean boss = laBoss(e);
			lamCham(e, thoiGian(CHAM, ph.hieuQua, boss));
			hat(w, ParticleTypes.SNOWFLAKE, e.position().add(0, e.getBbHeight() * 0.5, 0), 8, 0.3, 0.02);
			if (!boss) dongBang(e, thoiGian(BANG, ph.hieuQua, false));
		}
		return true;
	}

	/** Thuộc tính tạm, không lưu theo quái; lần làm chậm dài hơn thì lần ngắn không gỡ sớm. */
	private static void lamCham(LivingEntity e, int tick) {
		AttributeInstance a = e.getAttribute(Attributes.MOVEMENT_SPEED);
		if (a == null) return;
		a.addOrUpdateTransientModifier(new AttributeModifier(MA_CHAM, -CHAM_PHAN, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		UUID u = e.getUUID();
		CHAM_HET.merge(u, Nhip2.tick() + tick, Math::max);
		Nhip2.sau(tick, () -> {
			if (CHAM_HET.getOrDefault(u, 0) > Nhip2.tick()) return;
			CHAM_HET.remove(u);
			a.removeModifier(MA_CHAM);
		});
	}

	private static void dongBang(LivingEntity e, int tick) {
		if (!(e instanceof Mob m) || m.isNoAi()) return;
		VaiPhongAnSu.xep(m);
		Vec3[] neo = {m.position()};
		Nhip2.lap(1, tick, i -> {
			if (!m.isAlive() || m.isRemoved()) return false;
			VaiPhongAnSu.xep(m);
			// đồng đội đang xích con này thì để xích kéo nó đi
			neo[0] = VaiPhongAnSu.dangGiu(m) ? m.position() : VaiPhongAnSu.ghim(m, neo[0], true);
			if (i % 2 == 0) return true;
			if (m instanceof Enemy) m.setTarget(null); // con hiền mà mất mục tiêu thì đội không đánh được nó nữa
			m.getNavigation().stop();
			m.setDeltaMovement(0, Math.min(0, m.getDeltaMovement().y), 0);
			m.syncVelocity = true;
			if (i % 6 == 1) vong((ServerLevel) m.level(), ParticleTypes.SNOWFLAKE, m.position().add(0, m.getBbHeight() * 0.5, 0), m.getBbWidth() / 2 + 0.25, 8);
			return true;
		});
	}

	// ---------- Khai Thiên ----------
	@Override
	public boolean tuyetKy(Luot l) {
		ServerPlayer p = l.p();
		if (!duocRa(p)) return false;
		Trang t = cua(p);
		if (t.niemHet > Nhip2.tick()) return false;
		t.niemHet = Nhip2.tick() + NIEM + 4;
		ServerLevel w = p.level();
		He he = he(p);
		ThienThach tt = thienThach(l.bac());
		double st = l.st(tt.he());
		Vec3 cho = p.position();
		double[] mau = {p.getHealth() + p.getAbsorptionAmount(), 0};
		Chu.nhanh(p, "Đứng yên niệm ba giây, xoay mắt tới chỗ muốn thiên thạch rơi.", ChatFormatting.GOLD);
		am(w, cho, SoundEvents.BEACON_ACTIVATE, 1.6, 0.6);
		Nhip2.lap(2, NIEM / 2, i -> {
			if (!conDo(p, w, t)) {
				t.niemHet = 0;
				return false;
			}
			double nay = p.getHealth() + p.getAbsorptionAmount();
			mau[1] += Math.max(0, mau[0] - nay);
			mau[0] = nay;
			if (dutNiem(mau[1], p.getMaxHealth(), p.position().distanceTo(cho)) || !MA_VAI.equals(Mon2.vai(p.getMainHandItem()))) {
				t.niemHet = 0;
				am(w, p.position(), SoundEvents.BEACON_DEACTIVATE, 1.4, 1.4);
				hat(w, ParticleTypes.LARGE_SMOKE, p.position().add(0, 1.2, 0), 14, 0.3, 0.02);
				Chu.nhanh(p, "Niệm bị đứt, mất vạch: trúng đòn nặng, bước đi hoặc cất trượng.", ChatFormatting.RED);
				return false;
			}
			double g = i * 0.6;
			hat(w, ParticleTypes.END_ROD, p.position().add(Math.cos(g), i * 0.08, Math.sin(g)), 1, 0, 0);
			hat(w, ParticleTypes.END_ROD, p.position().add(-Math.cos(g), i * 0.08, -Math.sin(g)), 1, 0, 0);
			if (i % 5 == 0) {
				Vec3 d = diemTha(p);
				vong(w, bui(he, 1.8), d.add(0, 0.2, 0), tt.rong(), 36);
				vong(w, ParticleTypes.FLAME, d.add(0, 0.2, 0), tt.rong() * (1 - i / 30.0), 20);
				am(w, p.position(), SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2, 0.6 + i * 0.045);
				am(w, d, SoundEvents.BEACON_AMBIENT, 1.4, 1.6);
			}
			if (i == NIEM / 2 - 1) {
				t.niemHet = 0;
				tha(p, w, t, he, diemTha(p), tt.rong(), st);
			}
			return true;
		});
		return true;
	}

	/** Thiên thạch rơi nửa giây rồi nổ; điểm rơi đã chốt, không đổi theo mắt nữa. */
	private static void tha(ServerPlayer p, ServerLevel w, Trang t, He he, Vec3 d, double rong, double st) {
		am(w, d, He.tieng(TIENG_PHUT), 2, 0.5);
		vong(w, bui(he, 2.2), d.add(0, 0.25, 0), rong, 48);
		Nhip2.lap(2, ROI / 2, i -> {
			Vec3 c = d.add(0, 12 * (1 - (i + 1.0) / (ROI / 2)) + 0.5, 0);
			hat(w, ParticleTypes.FLAME, c, 24, 0.5, 0.05);
			hat(w, ParticleTypes.LAVA, c, 4, 0.4, 0);
			hat(w, bui(he, 3), c, 12, 0.6, 0);
			if (i < ROI / 2 - 1) return true;
			hat(w, ParticleTypes.EXPLOSION_EMITTER, d.add(0, 1, 0), 1, 0, 0);
			hat(w, he.hat(), d.add(0, 0.5, 0), 60, rong / 3, 0.1);
			vong(w, ParticleTypes.FLAME, d.add(0, 0.3, 0), rong, 48);
			am(w, d, SoundEvents.GENERIC_EXPLODE.value(), 2.5, 0.6);
			am(w, d, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2, 0.7);
			am(w, d, he.tieng(), 1.5, 0.6);
			if (!conDo(p, w, t)) return false;
			for (LivingEntity e : quaiQuanh(p, d, rong)) GayDon.don(p, e, st);
			return false;
		});
	}

	/** Chỗ thiên thạch sẽ rơi: con đang ngắm, mặt đất đang nhìn, không có thì con quái gần nhất (boss trước). */
	private static Vec3 diemTha(ServerPlayer p) {
		ServerLevel w = p.level();
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
		List<LivingEntity> ds = w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_TU_TIM), x -> GayDon.duoc(p, x));
		LivingEntity chon = null;
		double tot = 0;
		for (LivingEntity e : ds) {
			Vec3 d = e.getBoundingBox().getCenter().subtract(mat);
			double diem = diemNgam(d.normalize().dot(nhin), d.length());
			if (diem > tot && p.hasLineOfSight(e)) {
				tot = diem;
				chon = e;
			}
		}
		if (chon != null) return chon.position();
		if (nhin.y < 0.3) {
			var h = w.clip(new ClipContext(mat, mat.add(nhin.scale(TAM_THA)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (h.getType() == HitResult.Type.BLOCK) return h.getLocation();
		}
		return ds.stream().min(Comparator.<LivingEntity, Boolean>comparing(x -> !laBoss(x)).thenComparingDouble(x -> x.distanceToSqr(p)))
			.map(LivingEntity::position).orElseGet(() -> p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(6)));
	}

	// ---------- Hình và tiếng ----------
	/** Hệ của món đang cầm, để hạt và tiếng đi theo vũ khí. */
	private static He he(ServerPlayer p) {
		JsonObject o = Mon2.duLieu(Mon2.ma(p.getMainHandItem()));
		return He.cua(o == null ? "tro" : Json2.chu(o, "he", "tro"));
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

	private static void am(ServerLevel w, Vec3 c, SoundEvent s, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, s, SoundSource.PLAYERS, (float) to, (float) cao);
	}
}
