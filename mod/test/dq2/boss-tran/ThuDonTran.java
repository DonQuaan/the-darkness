package dqboss;

import chung.Kiem;
import dqchung.CongTac;
import dqchung.SuatTai;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Đòn của boss đi đường nào, sát thương của sân, thẻ của nhát chém, cách phá, ngắt chiêu, ai giữ mặt boss, câu chỉ cách phá.
 * Người, boss và thế giới là lớp con rỗng chỉ trả lời những gì Tran hỏi; mọi hàm được thử là hàm thật.
 */
public class ThuDonTran {
	/** Mỗi đòn người chơi nhận: loại nguồn, sát thương, boss có thẻ nhát chém lúc ấy không. */
	private static final List<String> DON = new ArrayList<>();
	private static boolean nem;

	private static class TheGioi extends ServerLevel {
		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public DamageSources damageSources() { return NGUON; }
		@Override public List<ServerPlayer> players() { return List.of(); }
		@Override public void playSound(@Nullable Entity e, double x, double y, double z, SoundEvent s, SoundSource n, float to, float cao) {}
		@Override public <T extends ParticleOptions> int sendParticles(T h, boolean xa, boolean luon, double x, double y, double z, int n, double dx, double dy, double dz, double toc) { return 0; }
	}

	private static class Nguon extends DamageSources {
		private Nguon() {
			super(null);
		}

		@Override public DamageSource mobAttack(LivingEntity e) { return nguon("thuong", e); }
		@Override public DamageSource indirectMagic(Entity a, @Nullable Entity b) { return nguon("phep", a); }
		@Override public DamageSource magic() { return new DamageSource(Holder.direct(new DamageType("san", 0))); }
		@Override public DamageSource thorns(Entity e) { return nguon("gai", e); }
	}

	private static class Nguoi extends ServerPlayer {
		private Nguoi() {
			super(null, null, null, null);
		}

		@Override public UUID getUUID() { return MA; }
		@Override public boolean isAlive() { return true; }
		@Override public boolean isSpectator() { return false; }
		@Override public boolean isCreative() { return false; }
		@Override public ServerLevel level() { return THE_GIOI; }
		@Override public Vec3 position() { return new Vec3(2, 0, 0); }
		@Override public float distanceTo(Entity e) { return 2; }
		@Override public boolean isBlocking() { return false; }
		@Override public boolean hurtServer(ServerLevel w, DamageSource s, float st) {
			DON.add(s.getMsgId() + " " + st + (s.getEntity() instanceof Than x && x.the.contains(Tran.THE_CHEM) ? " chem" : ""));
			if (nem) throw new IllegalStateException("co y");
			return true;
		}
	}

	private static class Than extends Zombie {
		List<String> the;

		private Than() {
			super((net.minecraft.world.level.Level) null);
		}

		@Override public boolean addTag(String x) { return the.add(x); }
		@Override public boolean removeTag(String x) { return the.remove(x); }
		@Override public Vec3 position() { return Vec3.ZERO; }
		@Override public boolean hasLineOfSight(Entity e) { return false; }
		@Override public boolean isInWall() { return false; }
		@Override public boolean isUnderWater() { return false; }
		@Override public @Nullable AttributeInstance getAttribute(Holder<Attribute> a) { return null; }
		@Override public boolean swing(InteractionHand t, SwingAnimation a, boolean b) { return true; }
	}

	private static final UUID MA = UUID.randomUUID();
	private static ServerLevel THE_GIOI;
	private static DamageSources NGUON;

	private static DamageSource nguon(String ten, Entity e) {
		return new DamageSource(Holder.direct(new DamageType(ten, 0)), e);
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	private static LoaiBoss loai(String ma, EntityType<? extends Mob> than) {
		return new LoaiBoss(ma, "Thử", 400, 5, 8, 0.27, 1.5, LoaiBoss.Kieu.BO, 0x29B6F6, BossBarColor.BLUE, than, l -> l.soGd = 3);
	}

	private static Tran tran(LoaiBoss l) throws Exception {
		Tran t = new Tran(l, UUID.randomUUID(), THE_GIOI, Vec3.ZERO);
		Than m = rong(Than.class);
		m.the = new ArrayList<>();
		Field co = Entity.class.getDeclaredField("dimensions");
		co.setAccessible(true);
		co.set(m, EntityDimensions.scalable(0.6f, 2));
		t.boss = m;
		return t;
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		CauHinh.heSoSatThuong = 1;
		CauHinh.donManhTu = 18;
		CauHinh.banKinhSan = 48;
		CauHinh.choangItNhat = 80;
		CauHinh.choangNhieuNhat = 120;
		CauHinh.choangTho = 80;
		THE_GIOI = rong(TheGioi.class);
		NGUON = rong(Nguon.class);
		duongDon();
		chem();
		sanHai();
		cachPha();
		dungYen();
		ngat();
		giuMat();
		loiPha();
		suat();
		Kiem.xong();
	}

	private static String danh(Tran t, ServerPlayer p, double st, boolean phep) {
		DON.clear();
		t.danh(p, st, phep);
		return String.join(",", DON);
	}

	private static void duongDon() throws Exception {
		ServerPlayer p = rong(Nguoi.class);
		CongTac.dat("boss15", true);
		CongTac.dat("boss15.khung", true);
		LoaiBoss ngua = loai("thu_ngua", EntityTypes.SKELETON_HORSE), hit = loai("thu_sniffer", EntityTypes.SNIFFER), zombie = loai("thu_zombie", EntityTypes.ZOMBIE);
		Kiem.dung("hai thân mẫu đúng là không có đòn gốc", !DlNap.coDon(ngua.than) && !DlNap.coDon(hit.than) && DlNap.coDon(zombie.than), DlNap.coDon(ngua.than) + " " + DlNap.coDon(hit.than));
		for (LoaiBoss l : List.of(ngua, hit)) {
			Tran t = tran(l);
			Kiem.dung(l.ma + ": đòn mạnh, đòn nhẹ, đòn khai là thường đều đi đường phép", danh(t, p, 20, true).equals("phep 20.0") && danh(t, p, 6, true).equals("phep 6.0") && danh(t, p, 20, false).equals("phep 20.0"), DON);
		}
		for (LoaiBoss l : List.of(zombie, LoaiBoss.MOC_TINH)) {
			Tran t = tran(l);
			Kiem.dung(l.ma + ": đòn phép mạnh thành đòn thường, đòn phép nhẹ giữ nguyên", danh(t, p, 20, true).equals("thuong 20.0") && danh(t, p, 6, true).equals("phep 6.0"), DON);
		}
		CongTac.dat("boss15.khung", false);
		Tran t = tran(LoaiBoss.MOC_TINH);
		Kiem.dung("boss gốc, công tắc khung tắt: đòn phép mạnh vẫn là phép", danh(t, p, 20, true).equals("phep 20.0"), DON);
	}

	private static void chem() throws Exception {
		ServerPlayer p = rong(Nguoi.class);
		for (var x : List.of(List.of(loai("thu_ngua", EntityTypes.SKELETON_HORSE), "phep 8.0 chem"), List.of(loai("thu_zombie", EntityTypes.ZOMBIE), "thuong 8.0 chem"),
			List.of(LoaiBoss.MOC_TINH, "thuong " + (float) LoaiBoss.MOC_TINH.chem + " chem"))) {
			LoaiBoss l = (LoaiBoss) x.get(0);
			Tran t = tran(l);
			DON.clear();
			t.chemTrung(p);
			Kiem.dung(l.ma + ": nhát chém đúng đường, mang thẻ lúc trúng rồi gỡ", DON.equals(List.of(x.get(1))) && ((Than) t.boss).the.isEmpty(), DON);
			Kiem.dung(l.ma + ": đòn của chiêu không mang thẻ", !danh(t, p, 8, true).contains("chem"), DON);
		}
		Tran t = tran(LoaiBoss.MOC_TINH);
		nem = true;
		Kiem.nem("lỗi giữa nhát chém vẫn ném ra ngoài", () -> t.chemTrung(p));
		nem = false;
		Kiem.dung("lỗi giữa nhát chém thì thẻ vẫn được gỡ", ((Than) t.boss).the.isEmpty(), "");
	}

	private static void sanHai() throws Exception {
		ServerPlayer p = rong(Nguoi.class);
		Tran t = tran(loai("thu_san", EntityTypes.ZOMBIE));
		t.heSt = 0.5;
		DON.clear();
		boolean trung = t.danhNen(p, 1);
		Kiem.dung("sát thương của sân: nguồn không có kẻ đánh, hệ số trận 0,5 không nhân vào", trung && DON.equals(List.of("san 1.0")), DON);
		Kiem.dung("không tính là boss đánh trúng", t.soTrung == 0 && t.tTrung == -1, t.soTrung);
		danh(t, p, 4, true);
		Kiem.dung("đòn thật thì vẫn tính", t.soTrung == 1, t.soTrung);
		CauHinh.tamDanhXa = 36;
		DamageSource cuaNguoi = nguon("nguoi", p);
		t.phanDon(20);
		DON.clear();
		Kiem.dung("lúc phản đòn: đòn không ăn, dội lại, và đếm được một lần đánh vào gương", !t.choDanh(cuaNguoi, 10) && t.soDonPhan == 1 && DON.equals(List.of("gai 5.0")), t.soDonPhan + " " + DON);
	}

	private static void cachPha() throws Exception {
		CongTac.dat("boss15.pha", false);
		Tran moi = tran(loai("thu_pha", EntityTypes.ZOMBIE)), cu = tran(LoaiBoss.MOC_TINH);
		Kiem.dung("công tắc boss15.pha tắt: cách phá của boss dữ liệu vẫn làm nó choáng", moi.pha(80, "choáng", null) && moi.dangChoang(), moi.choang);
		Kiem.dung("công tắc boss15.pha tắt: boss gốc không choáng", !cu.pha(80, "choáng", null) && !cu.dangChoang(), cu.choang);
		CongTac.dat("boss15.pha", true);
		Kiem.dung("bật công tắc thì boss gốc choáng như cũ", cu.pha(80, "choáng", null) && cu.dangChoang(), cu.choang);
		CongTac.dat("boss15.pha", false);
	}

	private static int ket(Tran t, int lan) throws Exception {
		var m = Tran.class.getDeclaredMethod("kiemKet");
		m.setAccessible(true);
		for (int i = 0; i < lan; i++) m.invoke(t);
		Field f = Tran.class.getDeclaredField("ket");
		f.setAccessible(true);
		return f.getInt(t);
	}

	/** Boss đứng im không thấy ai: bình thường bị đếm là kẹt; đang nghe hay đang mở lõi thì không, và số đã đếm bị xoá. */
	private static void dungYen() throws Exception {
		Tran t = tran(loai("thu_yen", EntityTypes.ZOMBIE));
		t.muc = rong(Nguoi.class);
		Kiem.dung("đứng im không với tới ai thì đếm kẹt", ket(t, 2) == 2, ket(t, 0));
		t.khongChem = true;
		Kiem.dung("cờ khongChem của bộ tự kiểm không tắt luật chống mẹo", ket(tranYen(true), 2) == 2, "");
		t.dangNghe = true;
		Kiem.dung("Im Lặng đang nghe: xoá số đếm, nghe lâu mấy cũng không tính kẹt", ket(t, 10) == 0, ket(t, 0));
		t.dangNghe = false;
		Kiem.dung("nghe xong thì đếm lại từ đầu", ket(t, 1) == 1, ket(t, 0));
		Field f = CpLoLoi.class.getDeclaredField("MO");
		f.setAccessible(true);
		@SuppressWarnings("unchecked")
		java.util.Set<Object> mo = (java.util.Set<Object>) f.get(null);
		var tao = Class.forName("dqboss.CpLoLoi$Loi").getDeclaredConstructor(Tran.class, int.class, double.class, int.class);
		tao.setAccessible(true);
		mo.add(tao.newInstance(t, 100, 0.05, 80));
		Kiem.dung("lõi đang mở: không tính kẹt", CpLoLoi.dangMo(t) && ket(t, 10) == 0, ket(t, 0));
		Kiem.dung("lõi của trận này không che cho trận khác", ket(tranYen(false), 2) == 2, "");
		mo.clear();
	}

	private static Tran tranYen(boolean khongChem) throws Exception {
		Tran t = tran(loai("thu_yen", EntityTypes.ZOMBIE));
		t.muc = rong(Nguoi.class);
		t.khongChem = khongChem;
		return t;
	}

	private static void ngat() throws Exception {
		int[] dut = new int[1];
		Chieu.Dien dien = new Chieu.Dien() {
			@Override public boolean tick(int t) { return true; }
			@Override public void dut() { dut[0]++; }
		};
		Chieu co = new Chieu("Hút", 1, false, x -> dien, 24), khong = new Chieu("Lao", 1, false, x -> dien);
		Tran t = tran(loai("thu_ngat", EntityTypes.ZOMBIE));
		t.nghi = 0;
		Kiem.dung("không ra chiêu thì không có gì để ngắt", !t.ngatChieu(), "");
		t.dang = dien;
		t.chieuDang = khong;
		Kiem.dung("chiêu không cho ngắt thì thôi", !t.ngatChieu() && t.dang == dien && dut[0] == 0, dut[0]);
		t.chieuDang = co;
		t.tDang = 24;
		Kiem.dung("hết lúc báo trước thì không ngắt được nữa", !t.ngatChieu() && dut[0] == 0, dut[0]);
		t.tDang = 23;
		Kiem.dung("đang báo trước thì ngắt được, chiêu dọn một lần, boss nghỉ 2 giây", t.ngatChieu() && t.dang == null && dut[0] == 1 && t.nghi == 40, t.nghi);
		t.dang = dien;
		t.tDang = 0;
		t.tuoi += 159;
		Kiem.dung("chưa đủ 8 giây thì không ngắt được lần hai", !t.ngatChieu() && t.dang == dien, "");
		t.tuoi++;
		t.nghi = 70;
		Kiem.dung("đủ 8 giây thì được, không rút ngắn quãng nghỉ đang có", t.ngatChieu() && t.nghi == 70, t.nghi);
		t.tuoi += 200;
		t.dang = dien;
		SoTran.dang.put(t.id, t);
		Kiem.dung("DlGoi tìm đúng trận theo thân boss", !DlGoi.ngat(rong(Than.class)) && DlGoi.ngat(t.boss) && t.dang == null, "");
		SoTran.dang.clear();
		t.xong = true;
		t.tuoi += 200;
		t.dang = dien;
		Kiem.dung("trận xong rồi thì thôi", !t.ngatChieu(), "");
		Kiem.dung("chỉ Thương Kỵ thấy chữ ngắt được", Tran.tenBao("Hút", true, "thuong_ky").equals("Hút (ngắt được)") && Tran.tenBao("Hút", true, "thiet_ve").equals("Hút")
			&& Tran.tenBao("Hút", true, "").equals("Hút") && Tran.tenBao("Hút", false, "thuong_ky").equals("Hút"), "");
	}

	/** Trận thử lửa gọi lúc đang có raid: phải chiếm suất của mình như khi không có raid. */
	private static void suat() throws Exception {
		CongTac.dat("suattai", true);
		SuatTai.The raid = SuatTai.xin(SuatTai.Loai.RAID, "raid", () -> true);
		Tran t = tran(loai("thu_suat", EntityTypes.ZOMBIE));
		t.raid = true;
		SoTran.them(t);
		SuatTai.The dau = t.suat, vuc = SuatTai.xin(SuatTai.Loai.VUC, "vuc", () -> true);
		Kiem.dung("trùm của raid không chiếm suất", vuc != null, "");
		SuatTai.tra(vuc);
		t.suatRieng();
		Kiem.dung("trận riêng: thẻ cũ được trả, thẻ mới chiếm suất", !dau.conGiu() && t.suat.conGiu() && SuatTai.soDangGiu(SuatTai.Loai.TRAN_BOSS) == 1
			&& SuatTai.xin(SuatTai.Loai.VUC, "vuc", () -> true) == null, SuatTai.soDangGiu(SuatTai.Loai.TRAN_BOSS));
		SoTran.dang.clear();
		SuatTai.tra(t.suat);
		SuatTai.tra(raid);
		Kiem.dung("trả hết thì có chỗ cho việc khác", SuatTai.xin(SuatTai.Loai.VUC, "vuc", () -> true) instanceof SuatTai.The x && x.conGiu(), "");
	}

	private static void giuMat() {
		List<String> san = List.of("ve", "ban");
		Kiem.dung("Thiết Vệ đang giữ thì boss nhìn Thiết Vệ", "ve".equals(Tran.mucEp("ve", "ban", false, san)) && "ve".equals(Tran.mucEp("ve", null, false, san)), "");
		Kiem.dung("chiêu đã báo nhắm người khác thì đánh xong mới quay", Tran.mucEp("ve", "ban", true, san) == null, "");
		Kiem.dung("chiêu dài đang nhắm chính Thiết Vệ, hoặc người bị nhắm đã ngã, thì vẫn theo Thiết Vệ", "ve".equals(Tran.mucEp("ve", "ve", true, san)) && "ve".equals(Tran.mucEp("ve", null, true, san)), "");
		Kiem.dung("không ai giữ, hoặc người giữ đã rời sân thì chọn như cũ", Tran.mucEp(null, "ban", false, san) == null && Tran.mucEp("xa", "ban", false, san) == null && Tran.mucEp("xa", "xa", true, san) == null, "");
	}

	private static void loiPha() {
		UUID a = UUID.randomUUID(), b = UUID.randomUUID();
		DlTran.LoiPha l = new DlTran.LoiPha(67);
		l.them("Thử", "Chém đứt ba dây xích.");
		l.them("Thử", " ");
		l.them("Thử", "Chém đứt ba dây xích.");
		l.them("Thử", "Đứng vào hai ô cân.");
		Kiem.dung("chưa tới lúc thì im", l.cho(a, 66).isEmpty(), "");
		Kiem.dung("tới lúc thì nói mỗi câu một lần, bỏ câu trống", l.cho(a, 67).equals(List.of("Thử: Chém đứt ba dây xích.", "Thử: Đứng vào hai ô cân.")), l.cho(b, 0));
		Kiem.dung("người ấy không nghe lại, người vào muộn nghe một lần", l.cho(a, 68).isEmpty() && l.cho(b, 900).size() == 2 && l.cho(b, 901).isEmpty(), "");
		Kiem.dung("không cách phá nào có lời thì im", new DlTran.LoiPha(0).cho(a, 5).isEmpty(), "");
	}
}
