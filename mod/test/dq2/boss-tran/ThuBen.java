package dqboss;

import chung.Kiem;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dqchung.CongTac;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lớp bền của boss dữ liệu: ai bị chia, chia bao nhiêu, phần máu vượt trần của game, cửa phá và máu boss tự hồi sau khi quy đổi.
 * Người, boss và thế giới là lớp con rỗng; LopDon.ap, Tran.choDanh, Tran.sauDon, DlTran.danh, cửa Lộ Lõi và ba chiêu tự hồi là mã thật.
 */
public class ThuBen {
	private static class TheGioi extends ServerLevel {
		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public MinecraftServer getServer() { return MAY; }
		@Override public RandomSource getRandom() { return NGAU; }
		@Override public List<ServerPlayer> players() { return List.of(); }
		@Override public ResourceKey<Level> dimension() { return Level.OVERWORLD; }
		@SuppressWarnings("unchecked")
		@Override public <T extends Entity> List<T> getEntitiesOfClass(Class<T> lop, AABB hop, Predicate<? super T> loc) {
			return QUANH.stream().map(e -> (T) e).filter(loc).toList();
		}
		@Override public void playSound(@Nullable Entity e, double x, double y, double z, SoundEvent s, SoundSource n, float to, float cao) {}
		@Override public <T extends ParticleOptions> int sendParticles(T h, boolean xa, boolean luon, double x, double y, double z, int n, double dx, double dy, double dz, double toc) { return 0; }
	}

	private static class Nguoi extends ServerPlayer {
		private Nguoi() {
			super(null, null, null, null);
		}

		@Override public UUID getUUID() { return MA; }
		@Override public ServerLevel level() { return THE_GIOI; }
		@Override public boolean isAlive() { return true; }
		@Override public Vec3 position() { return new Vec3(0, 0, -2); }
		@Override public float distanceTo(Entity e) { return 2; }
	}

	private static class Than extends Zombie {
		UUID ma;
		float mau;
		AttributeInstance toiDa;
		Set<String> the;

		private Than() {
			super((net.minecraft.world.level.Level) null);
		}

		@Override public UUID getUUID() { return ma; }
		@Override public Set<String> entityTags() { return the == null ? Set.of() : the; }
		@Override public Vec3 position() { return Vec3.ZERO; }
		@Override public boolean isAlive() { return mau > 0; }
		@Override public boolean swing(InteractionHand tay, SwingAnimation a, boolean gui) { return false; }
		@Override public float getHealth() { return mau; }
		@Override public void setHealth(float v) { mau = Math.clamp(v, 0, getMaxHealth()); }
		@Override public @Nullable AttributeInstance getAttribute(Holder<Attribute> a) { return a == Attributes.MAX_HEALTH ? toiDa : null; }
		@Override public double getAttributeValue(Holder<Attribute> a) { return toiDa.getValue(); }
	}

	private static final UUID MA = UUID.randomUUID();
	private static final List<Entity> QUANH = new ArrayList<>();
	private static ServerLevel THE_GIOI;
	private static final RandomSource NGAU = RandomSource.create(1);
	private static MinecraftServer MAY;
	private static ServerPlayer P;
	private static DamageSource CUA_NGUOI;

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	private static void dat(Entity e, String ten, Object v) throws Exception {
		Field f = Entity.class.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(e, v);
	}

	private static LoaiBoss loai(String ma, double mau, boolean hangS) {
		return new LoaiBoss(ma, "Thử", mau, 5, 8, 0.27, 1.5, LoaiBoss.Kieu.BO, 0x29B6F6, BossBarColor.BLUE, EntityTypes.ZOMBIE, l -> {
			l.soGd = 3;
			l.cuoiRieng = hangS;
			l.loi = java.util.Collections.nCopies(6, List.of()); // không câu nào để nói
		});
	}

	/** Trận có boss đầy máu với máu gốc mau trên thuộc tính máu thật của game. */
	private static Tran tran(LoaiBoss l, double mau) throws Exception {
		Tran t = new Tran(l, UUID.randomUUID(), THE_GIOI, Vec3.ZERO);
		Than m = rong(Than.class);
		m.ma = t.id;
		m.toiDa = new AttributeInstance(Attributes.MAX_HEALTH, x -> {});
		m.toiDa.setBaseValue(mau);
		m.mau = m.getMaxHealth();
		dat(m, "dimensions", EntityDimensions.scalable(0.6f, 2));
		dat(m, "position", Vec3.ZERO);
		t.boss = m;
		SoTran.dang.put(t.id, t);
		return t;
	}

	/** Một đòn như trong game: xin đánh, qua các lớp của LopDon, trừ máu, rồi để trận chốt. Trả số máu boss mất. */
	private static double danh(Tran t, float st) {
		float truoc = t.boss.getHealth();
		if (!t.choDanh(CUA_NGUOI, st)) return -1;
		t.boss.setHealth(truoc - LopDon.ap(t.boss, CUA_NGUOI, st));
		t.sauDon(CUA_NGUOI);
		return truoc - t.boss.getHealth();
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		CauHinh.heSoMau = 1;
		CauHinh.mauMoiNguoi = 0.45;
		CauHinh.nguoiToiDa = 6;
		CauHinh.tranMoiDon = 0.12;
		CauHinh.tamDanhXa = 36;
		CauHinh.choangTran = 0.03;
		CauHinh.banKinhSan = 48;
		MAY = rong(DedicatedServer.class);
		THE_GIOI = rong(TheGioi.class);
		P = rong(Nguoi.class);
		dat(P, "position", new Vec3(0, 0, -2)); // sau lưng boss đang nhìn về +z
		CUA_NGUOI = new DamageSource(Holder.direct(new DamageType("nguoi", 0)), P);
		DlBen.dangKy();
		so();
		lop();
		tranMotDon();
		cua();
		duLieu();
		tuHoi();
		xacNuoiTrum();
		coTranGan();
		Kiem.xong();
	}

	private static void so() {
		Kiem.gan("boss B, A chưa chạm trần thì không chia", DlBen.he(false, 2430, 2430), 1, 1e-9);
		Kiem.gan("boss S chia đúng hằng", DlBen.he(true, 2360, 2360), DlBen.HANG_S, 1e-9);
		Kiem.gan("boss A vượt trần hai lần thì chia 2", DlBen.he(false, 16384, 8192), 2, 1e-9);
		Kiem.gan("boss S vượt trần thì nhân cả hai", DlBen.he(true, 16384, 8192), 2 * DlBen.HANG_S, 1e-9);
		Kiem.dung("số hỏng không làm nhẹ đòn", DlBen.he(false, 0, 0) == 1 && DlBen.he(false, Double.NaN, 100) == 1, "");
		// cửa phá phải đếm được đúng bằng lúc chưa có lớp bền, kể cả nhát quá trần 12 %
		double toiDa = 2400, tran = toiDa * 0.12, lech = 0;
		for (double he : new double[] {1, 1.5, 3.7}) for (double st = 1; st < 1500; st *= 1.3) {
			double cu = Math.min(st, tran), mat = Math.min(st / he, tran);
			lech = Math.max(lech, Math.abs(DlBen.truocBen((float) mat, he, tran) - cu));
		}
		Kiem.gan("sát thương tính cho cửa phá y như khi chưa có lớp bền", lech, 0, 1e-3);
		Kiem.gan("đòn lúc choáng vượt trần thì không bị kéo xuống", DlBen.truocBen(400, 1.5, 288), 400, 1e-6);
		Kiem.gan("ba xích hồi 3 máu, boss S chỉ nhận 2", DlBen.hoi(500, 503, 1.5), 502, 1e-4);
		Kiem.gan("không hồi thì giữ nguyên", DlBen.hoi(600, 600, 1.5), 600, 1e-4);
	}

	private static void lop() throws Exception {
		List<Double> ghi = new ArrayList<>();
		LopDon.nghe((d, st) -> ghi.add(st));
		Tran s = tran(loai("thu_s", 1000, true), 1000), aa = tran(loai("thu_a", 1000, false), 1000), goc = tran(LoaiBoss.HU_KHONG, 1000);
		Kiem.gan("boss S: 30 còn 20", LopDon.ap(s.boss, CUA_NGUOI, 30), 20, 1e-4);
		Kiem.gan("Uy Hiếp và sổ công vẫn ghi số chưa chia", ghi.getLast(), 30, 1e-4);
		Kiem.gan("boss A: giữ nguyên", LopDon.ap(aa.boss, CUA_NGUOI, 30), 30, 1e-6);
		Kiem.gan("boss gốc mạnh nhất: giữ nguyên", LopDon.ap(goc.boss, CUA_NGUOI, 30), 30, 1e-6);
		double game = aa.boss.getMaxHealth(), tranMau = Attributes.MAX_HEALTH.value().sanitizeValue(1e9);
		Kiem.dung("máu 1000 nằm trong trần của game", game == 1000 && tranMau >= 1000, tranMau);
		Tran sau = tran(loai("thu_sau", 1000, false), tranMau * 2.5), sauS = tran(loai("thu_sau_s", 1000, true), tranMau * 2.5), gocSau = tran(LoaiBoss.HU_KHONG, tranMau * 2.5);
		Kiem.gan("trùm A tầng sâu: máu dừng ở trần, đòn chia 2,5", LopDon.ap(sau.boss, CUA_NGUOI, 30), 12, 1e-3);
		Kiem.gan("trùm S tầng sâu: chia cả 1,5", LopDon.ap(sauS.boss, CUA_NGUOI, 30), 8, 1e-3);
		Kiem.gan("boss gốc vượt trần: như cũ, không chia", LopDon.ap(gocSau.boss, CUA_NGUOI, 30), 30, 1e-6);
		Than la = rong(Than.class);
		la.ma = UUID.randomUUID();
		la.toiDa = new AttributeInstance(Attributes.MAX_HEALTH, x -> {});
		Kiem.gan("con không thuộc trận nào: giữ nguyên", LopDon.ap(la, CUA_NGUOI, 30), 30, 1e-6);
		SoTran.dang.clear();
	}

	private static void tranMotDon() throws Exception {
		CongTac.dat("g10", false);
		Tran s = tran(loai("thu_tran", 1000, true), 1000);
		Kiem.gan("đòn thường mất đúng phần đã chia", danh(s, 90), 60, 1e-3);
		Kiem.gan("đòn 10.000 vẫn dừng ở 12 %", danh(s, 10_000), 120, 1e-2);
		Kiem.gan("sổ góp công ghi máu thật", s.gop.get(MA), 180, 1e-2);
		Kiem.gan("thanh máu theo máu thật", s.tyLeMau(), 0.82, 1e-5);
		float moc = 1000 * s.loai.nguong(1);
		s.boss.setHealth(moc + 10);
		danh(s, 90);
		Kiem.dung("qua mốc thì sang giai đoạn 2, máu dừng đúng mốc", s.gd == 2 && Math.abs(s.boss.getHealth() - moc) < 1e-2, s.gd + " " + s.boss.getHealth());
		Kiem.gan("vừa sang giai đoạn thì miễn đòn", danh(s, 90), -1, 0);
		SoTran.dang.clear();
	}

	/** Cửa Lộ Lõi thật: số nhát phá xong phải như lúc chưa có lớp bền. */
	private static int nhatPha(Tran t, float st) throws Exception {
		var tao = Class.forName("dqboss.CpLoLoi$Loi").getDeclaredConstructor(Tran.class, int.class, double.class, int.class);
		tao.setAccessible(true);
		CachPha.Dang loi = (CachPha.Dang) tao.newInstance(t, 100, 0.05, 80);
		Field mo = loi.getClass().getDeclaredField("mo"), xong = loi.getClass().getDeclaredField("choPha");
		mo.setAccessible(true);
		xong.setAccessible(true);
		mo.setBoolean(loi, true);
		int n = 0;
		while (!xong.getBoolean(loi) && n < 200) {
			n++;
			loi.danh(P, CUA_NGUOI, LopDon.ap(t.boss, CUA_NGUOI, st));
		}
		return n;
	}

	private static void cua() throws Exception {
		Tran s = tran(loai("thu_cua_s", 1000, true), 1000), aa = tran(loai("thu_cua_a", 1000, false), 1000);
		int na = nhatPha(aa, 11), ns = nhatPha(s, 11);
		Kiem.dung("Lộ Lõi: boss S phá bằng đúng số nhát của boss A cùng máu", na == 5 && ns == na, na + " " + ns);

		// phá bộ phận nghe qua DlNghe: phải nhận số trước lớp bền; cách phá thì nhận máu thật
		Field f = DlTran.class.getDeclaredField("SO");
		f.setAccessible(true);
		@SuppressWarnings("unchecked")
		Map<Tran, Object> so = (Map<Tran, Object>) f.get(null);
		var tao = Class.forName("dqboss.DlTran$So").getDeclaredConstructor(int.class);
		tao.setAccessible(true);
		Object x = tao.newInstance(0);
		Field chay = x.getClass().getDeclaredField("dangChay"), pha = x.getClass().getDeclaredField("pha");
		chay.setAccessible(true);
		pha.setAccessible(true);
		chay.setBoolean(x, true);
		float[] thay = new float[2];
		@SuppressWarnings("unchecked")
		DlTran.Day<CachPha.Dang> day = (DlTran.Day<CachPha.Dang>) pha.get(x);
		day.them(new CachPha.Dang() {
			@Override public void nhip(int tuoi) {}
			@Override public void danh(ServerPlayer p, DamageSource n, float st) { thay[0] = st; }
			@Override public void don() {}
		});
		so.put(s, x);
		DlNghe.them(new DlNghe.NgheTran() {
			@Override public void danh(Tran t, ServerPlayer p, DamageSource n, float st) { thay[1] = st; }
		});
		DlTran.danh(s, CUA_NGUOI, 20);
		Kiem.dung("cách phá nhận 20 máu thật, phá bộ phận nhận 30 sát thương", thay[0] == 20 && Math.abs(thay[1] - 30) < 1e-4, thay[0] + " " + thay[1]);
		so.clear();
		SoTran.dang.clear();
	}

	private static Object moi(String lop, Class<?>[] kieu, Object... so) throws Exception {
		var tao = Class.forName(lop).getDeclaredConstructor(kieu);
		tao.setAccessible(true);
		return tao.newInstance(so);
	}

	private static Object truong(Object o, String ten) throws Exception {
		Field f = o.getClass().getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(o);
	}

	private static Object goi(Object o, Class<?> lop, String ten, Class<?>[] kieu, Object... so) throws Exception {
		Method m = lop.getDeclaredMethod(ten, kieu);
		m.setAccessible(true);
		return m.invoke(o, so);
	}

	private static LuotChieu chieu(String ma) {
		return new LuotChieu(Kho2.mot("modun", ma), JsonParser.parseString("{\"ten\":\"thu\",\"st\":13}").getAsJsonObject(), He.cua("trieu"));
	}

	/** Ba chiêu tự hồi theo máu tối đa chạy mã thật trên boss còn nửa máu: boss S chỉ nhận phần hồi đã chia, boss A nhận đủ. */
	@SuppressWarnings("unchecked")
	private static void tuHoi() throws Exception {
		for (boolean hangS : new boolean[] {false, true}) {
			String ten = hangS ? "boss S" : "boss A";
			double he = hangS ? DlBen.HANG_S : 1;

			Tran t = tran(loai("thu_mam_" + hangS, 1000, hangS), 1000);
			t.boss.setHealth(500);
			Than mam = rong(Than.class);
			mam.ma = UUID.randomUUID();
			t.linh.put(mam.ma, null);
			var nuoi = (Chieu.Dien) goi(null, MdMamHoiMau.class, "nuoi", new Class<?>[] {Tran.class, int.class, List.class, double.class, int.class},
				t, 0, new ArrayList<>(List.of(mam)), 0.01, 400);
			nuoi.tick(19);
			Kiem.gan("một mầm hồi một giây, " + ten, t.boss.getHealth() - 500, 10 / he, 1e-3);

			t = tran(loai("thu_re_" + hangS, 1000, hangS), 1000);
			t.boss.setHealth(500);
			LuotChieu l = chieu("ky_rung_dam_chua_re_ngap");
			Class<?>[] dung = {Tran.class, LuotChieu.class, int.class};
			Object bai = moi(MdKyRungDamChuaReNgap.class.getName() + "$Bai", dung, t, l, 40);
			Object[] o = (Object[]) truong(bai, "o");
			for (int k = 0; k < o.length; k++) o[k] = moi(MdKyRungDamChuaReNgap.class.getName() + "$O", new Class<?>[] {double.class}, k * Math.PI / 2);
			goi(bai, bai.getClass(), "thit", new Class<?>[] {int.class, int.class}, 0, 0);
			Kiem.gan("rễ thít ở bốn góc còn rễ, " + ten, t.boss.getHealth() - 500, 1000 * l.p.so("hoi") * 4 / he, 1e-3);

			t = tran(loai("thu_mach_" + hangS, 1000, hangS), 1000);
			t.boss.setHealth(500);
			l = chieu("ky_long_dat_to_mach");
			Object tim = moi(MdKyLongDatToMach.class.getName() + "$Tim", dung, t, l, 40);
			((List<Object>) truong(tim, "mach")).add(moi(MdKyLongDatToMach.class.getName() + "$Mach", new Class<?>[] {int.class, Vec3.class, double.class}, 0, Vec3.ZERO, 3.0));
			((boolean[]) truong(tim, "dangDo"))[0] = true;
			goi(tim, tim.getClass(), "phun", new Class<?>[] {boolean.class}, false);
			Kiem.gan("một mạch đỏ phun trọn nhịp, " + ten, t.boss.getHealth() - 500, 1000 * l.p.so("hoi") / he, 1e-3);
		}
		SoTran.dang.clear();
	}

	/**
	 * Khế Xác Nuôi Trùm (TangSau.nuoi thật) trên trùm qua lớp bền: tầng dưới và trên trần máu của game phải lấy lại cùng một phần bể máu hiệu dụng
	 * (sát thương người chơi cần để hạ). Phép này đạt vì hồi theo máu tối đa thật rồi lớp bền nhân lên; bọc thêm DlBen.hoi thì tầng sâu hồi ít đi.
	 */
	private static void xacNuoiTrum() throws Exception {
		Class<?> cuoc = Class.forName("dq2raid.TangSau$Cuoc");
		var tao = cuoc.getDeclaredConstructor(int.class);
		tao.setAccessible(true);
		Method nuoi = Class.forName("dq2raid.TangSau").getDeclaredMethod("nuoi", cuoc, ServerLevel.class, net.minecraft.world.entity.LivingEntity.class);
		nuoi.setAccessible(true);
		Field khe = cuoc.getDeclaredField("khe"), bb = Entity.class.getDeclaredField("bb");
		khe.setAccessible(true);
		bb.setAccessible(true);
		Object c = tao.newInstance(0);
		@SuppressWarnings("unchecked")
		Map<String, com.google.gson.JsonObject> ds = (Map<String, com.google.gson.JsonObject>) khe.get(c);
		ds.put("khe_xac_nuoi_trum", Kho2.mot("raid", "khe_xac_nuoi_trum"));
		double phanKhe = Kho2.mot("raid", "khe_xac_nuoi_trum").getAsJsonObject("so").get("trum").getAsDouble();

		double tranMau = Attributes.MAX_HEALTH.value().sanitizeValue(1e9);
		for (boolean hangS : new boolean[] {false, true}) for (double mong : new double[] {800, tranMau * 2}) {
			Tran t = tran(loai("thu_khe_" + hangS, 1000, hangS), mong);
			Than trum = (Than) t.boss, xac = rong(Than.class);
			trum.the = Set.of("dqboss");
			bb.set(xac, new AABB(0, 0, 0, 1, 2, 1));
			dat(xac, "position", Vec3.ZERO);
			xac.ma = UUID.randomUUID();
			QUANH.clear();
			QUANH.add(trum);
			double satThuongMoiMau = 1000 / LopDon.ap(trum, CUA_NGUOI, 1000), be = trum.getMaxHealth() * satThuongMoiMau;
			trum.mau = trum.getMaxHealth() / 2;
			float cu = trum.mau;
			nuoi.invoke(null, c, THE_GIOI, xac);
			double lay = (trum.mau - cu) * satThuongMoiMau;
			String ten = (hangS ? "S" : "A") + ", máu gốc " + Math.round(mong);
			Kiem.gan("bể hiệu dụng của trùm " + ten + " (máu thật " + Math.round(trum.getMaxHealth()) + ")", be, mong * (hangS ? DlBen.HANG_S : 1), 0.1);
			Kiem.gan("một xác nuôi trùm " + ten + " lấy lại " + Math.round(lay * 100) / 100.0 + "/" + Math.round(be) + " bể hiệu dụng", lay / be, phanKhe, 1e-5);
			double neuBoc = (DlBen.hoi(t, cu, trum.mau) - cu) * satThuongMoiMau / be;
			Kiem.gan("nếu bọc DlBen.hoi thì trùm " + ten + " chỉ còn lấy lại", neuBoc, phanKhe / DlBen.he(t), 1e-5);
			SoTran.dang.clear();
			QUANH.clear();
		}
	}

	/** Câu hỏi mà bốn cơ chế thả quái ngoài trời dùng: thấy trận boss dữ liệu và raid cũ đang đánh, trong 96 khối. */
	private static void coTranGan() throws Exception {
		tran(loai("thu_gan", 1000, false), 500);
		Kiem.dung("trận boss trong 96 khối thì có trận", dqraid.RaidApi.coTranGan(THE_GIOI, new BlockPos(95, 0, 0)), "");
		Kiem.dung("xa quá 96 khối thì không", !dqraid.RaidApi.coTranGan(THE_GIOI, new BlockPos(97, 0, 0)), "");
		SoTran.dang.clear();
		Kiem.dung("hết trận thì không", !dqraid.RaidApi.coTranGan(THE_GIOI, BlockPos.ZERO), "");

		Class<?> raid = Class.forName("dqraid.Raid"), phien = Class.forName("dqraid.Raid$Phien");
		Field so = raid.getDeclaredField("so");
		so.setAccessible(true);
		Object so0 = so.get(null);
		Field hienTai = so0.getClass().getDeclaredField("phien");
		hienTai.setAccessible(true);
		var tao = phien.getDeclaredConstructor();
		tao.setAccessible(true);
		Object p = tao.newInstance();
		Field gd = phien.getDeclaredField("gd"), x = phien.getDeclaredField("x");
		gd.setAccessible(true);
		x.setAccessible(true);
		gd.set(p, "DANH");
		x.setDouble(p, 1000);
		hienTai.set(so0, p);
		boolean trong = dqraid.RaidApi.coTranGan(THE_GIOI, new BlockPos(1090, 64, 0)), ngoai = dqraid.RaidApi.coTranGan(THE_GIOI, new BlockPos(1100, 64, 0));
		gd.set(p, "BAO");
		Kiem.dung("raid cũ đang đánh (không boss) trong 96 khối cũng là có trận; đang đếm ngược thì chưa", trong && !ngoai && !dqraid.RaidApi.coTranGan(THE_GIOI, new BlockPos(1090, 64, 0)), trong + " " + ngoai);
		hienTai.set(so0, null);
	}

	private static void duLieu() {
		int s = 0, khac = 0;
		for (var o : Kho2.tatCa("boss").values()) {
			boolean laS = o.get("hang").getAsString().equals("S");
			if (DlNap.dung(o, m -> (t, l) -> null).cuoiRieng != laS) khac++;
			if (laS) s++;
		}
		Kiem.dung("cờ dùng để chia đúng là hạng S trong dữ liệu", s == 29 && khac == 0, s + " con S, " + khac + " con lệch");
	}
}
