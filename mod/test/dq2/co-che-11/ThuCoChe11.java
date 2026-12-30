package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Phần tính thuần của bốn cơ chế thời tiết và thế giới, và bốn tệp dữ liệu của chúng. */
public class ThuCoChe11 {
	/** Thế giới phẳng (đá dưới y 64) với một người đứng ở gốc; dem đếm số lần còn được hỏi chỗ đứng sau khi đã hỏi trận. */
	private static class TheGioi extends ServerLevel {
		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public List<ServerPlayer> players() { return List.of(NGUOI); }
		@Override public Difficulty getDifficulty() { return Difficulty.NORMAL; }
		@Override public RandomSource getRandom() { return NGAU; }
		@Override public boolean isLoaded(BlockPos o) {
			if (!daHoi) return true;
			dem++;
			return false;
		}
		@Override public BlockState getBlockState(BlockPos o) { return (o.getY() < 64 ? Blocks.STONE : Blocks.AIR).defaultBlockState(); }
		@Override public FluidState getFluidState(BlockPos o) { return Fluids.EMPTY.defaultFluidState(); }
		@Override public <T extends ParticleOptions> int sendParticles(T h, double x, double y, double z, int n, double dx, double dy, double dz, double toc) { return 0; }
	}

	private static class Nguoi extends ServerPlayer {
		private Nguoi() {
			super(null, null, null, null);
		}

		@Override public BlockPos blockPosition() { return new BlockPos(0, 64, 0); }
		@Override public boolean isAlive() { return true; }
		@Override public boolean isSpectator() { return false; }
	}

	private static final RandomSource NGAU = RandomSource.create(7);
	private static ServerPlayer NGUOI;
	private static boolean daHoi;
	private static int dem;

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	/** moKhe() thật: có trận quanh chỗ định mở thì trả false mà không thả con nào; không có thì đi tiếp tới bước thả quái. */
	private static void kheNutDungKhiCoTran() throws Exception {
		NGUOI = rong(Nguoi.class);
		Field cho = Entity.class.getDeclaredField("blockPosition"); // getBlockX đọc thẳng trường
		cho.setAccessible(true);
		cho.set(NGUOI, new BlockPos(0, 64, 0));
		ServerLevel w = rong(TheGioi.class);
		Method mo = CcKheNutBongToi.class.getDeclaredMethod("moKhe", ServerLevel.class, int.class, int.class);
		mo.setAccessible(true);
		var cu = CcKheNutBongToi.coTran;
		List<BlockPos> hoi = new ArrayList<>();
		for (boolean coTran : new boolean[] {true, false}) {
			daHoi = false;
			dem = 0;
			hoi.clear();
			CcKheNutBongToi.coTran = (the, o) -> {
				hoi.add(o);
				daHoi = true;
				return coTran;
			};
			boolean moDuoc = (boolean) mo.invoke(new CcKheNutBongToi(), w, 2400, 4);
			Kiem.dung(coTran ? "khe nut: quanh cho dinh mo dang danh boss thi khong mo, khong tha" : "khe nut: khong co tran thi di toi buoc tha quai",
				!moDuoc && hoi.size() == 1 && (coTran ? dem == 0 : dem > 0), hoi + ", hoi cho dung " + dem);
		}
		CcKheNutBongToi.coTran = cu;
	}

	/** nhip() thật của một khe đang mở, còn nợ một con phải thả bù và đã tới hạn lan: trận mở cạnh nó thì đứng yên, hết trận thì thả bù lại. */
	private static void kheDangMoDungKhiCoTran() throws Exception {
		MinecraftServer may = rong(DedicatedServer.class);
		Field ds = MinecraftServer.class.getDeclaredField("levels"); // overworld() là final, đọc bảng này
		ds.setAccessible(true);
		ds.set(may, Map.of(Level.OVERWORLD, rong(TheGioi.class)));
		Method nhip = null;
		for (Method m : CcKheNutBongToi.class.getDeclaredMethods()) if (m.getName().equals("nhip")) nhip = m;
		nhip.setAccessible(true);
		Class<?> lop = Class.forName("dq2coche.CcKheNutBongToi$Khe");
		var tao = lop.getDeclaredConstructor();
		tao.setAccessible(true);
		Field khe = CcKheNutBongToi.class.getDeclaredField("khe"), o = lop.getDeclaredField("o"), han = lop.getDeclaredField("han"), no = lop.getDeclaredField("no"), muc = lop.getDeclaredField("muc");
		for (Field f : new Field[] {khe, o, han, no, muc}) f.setAccessible(true);
		var cu = CcKheNutBongToi.coTran;
		int nay = dq2nen.Nhip2.tick();
		for (boolean coTran : new boolean[] {true, false}) {
			CcKheNutBongToi.coTran = (the, cho) -> coTran;
			daHoi = true;
			dem = 0;
			Object h = tao.newInstance();
			o.set(h, new BlockPos(5, 64, 0));
			han.setInt(h, coTran ? nay : nay + 1000);
			no.setInt(h, 1);
			int mucDau = muc.getInt(h);
			CcKheNutBongToi c = new CcKheNutBongToi();
			khe.set(c, h);
			nhip.invoke(c, null, may, 2400, 9, "");
			boolean yen = khe.get(c) == h && no.getInt(h) == 1 && muc.getInt(h) == mucDau;
			if (coTran) Kiem.dung("khe dang mo: co tran thi khong tha bu, khong lan, han lui theo", yen && dem == 0 && han.getInt(h) == nay + 20, dem + " " + han.getInt(h));
			else Kiem.dung("khe dang mo: khong co tran thi thu tha bu, han giu nguyen", yen && dem > 0 && han.getInt(h) == nay + 1000, dem + " " + han.getInt(h));
		}
		CcKheNutBongToi.coTran = cu;
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		kheNutDungKhiCoTran();
		kheDangMoDungKhiCoTran();
		// Nêu các lớp cơ chế trước: javac đọc tệp của chúng rồi mới thấy lớp phụ nằm cùng tệp.
		for (Class<?> lop : new Class<?>[] {CcThoiTietCoLuat.class, CcThienTaiTheoVung.class, CcKheNutBongToi.class, CcLanhNongTheoBiome.class})
			Kiem.dung("lop cai CoChe", dq2nen.CoChe.class.isAssignableFrom(lop), lop.getSimpleName());
		thoiTiet();
		thienTai();
		kheNut();
		lanhNong();
		for (String ma : new String[] {"thoi_tiet_co_luat", "thien_tai_theo_vung", "khe_nut_bong_toi", "lanh_nong_theo_biome"}) {
			JsonObject o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " het nhap, co lop va cach choi", o != null && !o.has("nhap") && o.has("lop") && o.get("cach_choi").getAsString().length() >= 40, ma);
		}
		Kiem.xong();
	}

	private static void thoiTiet() {
		Kiem.dung("troi tanh thi khong co luat", CcThoiTietCoLuat.loai(false, false, true, true, "rung_dam").isEmpty(), "");
		Kiem.dung("sa mac mua khong roi thi khong co luat", CcThoiTietCoLuat.loai(true, true, false, false, "sa_mac").isEmpty(), "");
		Kiem.dung("tuyet thang bao", CcThoiTietCoLuat.loai(true, true, true, true, "nui_bang").equals("tuyet_day"), "");
		Kiem.dung("co sam la bao set", CcThoiTietCoLuat.loai(true, true, true, false, "rung_dam").equals("bao_set"), "");
		Kiem.dung("mua o rung dam la suong doc", CcThoiTietCoLuat.loai(true, false, true, false, "rung_dam").equals("suong_doc"), "");
		Kiem.dung("mua thuong o dong co khong co luat", CcThoiTietCoLuat.loai(true, false, true, false, "phe_tich").isEmpty(), "");
		Kiem.dung("chua du thoi gian bao truoc", !CcThoiTietCoLuat.daHieuLuc(699, 100, 600) && CcThoiTietCoLuat.daHieuLuc(700, 100, 600), "");
		Kiem.gan("bao: don cua minh manh hon du mac ao da", CcThoiTietCoLuat.he("bao_set", true, 3, true, 1.15, 0.7, 8), 1.15, 1e-9);
		Kiem.gan("bao: ao da do dien", CcThoiTietCoLuat.he("bao_set", false, 3, true, 1.15, 0.7, 8), 1, 1e-9);
		Kiem.gan("bao: khong ao da thi chiu them", CcThoiTietCoLuat.he("bao_set", false, 3, false, 1.15, 0.7, 8), 1.15, 1e-9);
		Kiem.gan("suong: xa thi yeu", CcThoiTietCoLuat.he("suong_doc", true, 12, false, 1.15, 0.7, 8), 0.7, 1e-9);
		Kiem.gan("suong: gan thi nguyen", CcThoiTietCoLuat.he("suong_doc", false, 4, false, 1.15, 0.7, 8), 1, 1e-9);
	}

	private static void thienTai() {
		Kiem.dung("trong long dat chi dia chan", TroThienTai.kieuCua("long_dat", false).equals("dia_chan") && TroThienTai.kieuCua("nether", false).equals("dia_chan"), "");
		Kiem.dung("ngoai troi co ca hai kieu", TroThienTai.kieuCua("sa_mac", false).equals("mua_tro") && TroThienTai.kieuCua("sa_mac", true).equals("dia_chan"), "");
		int bao = 0, rung = 0;
		for (int i = 1; i <= 60; i++) {
			if (TroThienTai.pha(i) == 1) bao++;
			if (TroThienTai.pha(i) == 2) {
				rung++;
				Kiem.dung("rung " + i + " co bao truoc hai nhip", TroThienTai.pha(i - 2) == 1, i);
			}
		}
		Kiem.dung("moi chu ky mot lan bao, mot lan rung", bao == 10 && rung == 10, bao + "/" + rung);
		Kiem.dung("cu ba con duoc mot mon", !TroThienTai.duocMon(0, 3) && !TroThienTai.duocMon(2, 3) && TroThienTai.duocMon(3, 3) && TroThienTai.duocMon(6, 3), "");
		Kiem.dung("so lon va moi_mon bang 0 khong vang", TroThienTai.duocMon(3_000_000_000L, 3) && TroThienTai.duocMon(1, 0), "");
		Kiem.dung("thong bao moi kieu noi ro cach tranh", TroThienTai.cachTranh("dia_chan").contains("Shift") && TroThienTai.cachTranh("mua_tro").contains("mũ"), "");
	}

	private static void kheNut() {
		Kiem.dung("muc cao thi dot dong hon", TroKheNut.soQuai(1, 4) == 4 && TroKheNut.soQuai(3, 4) == 8, "");
		Kiem.dung("dong som duoc nhieu hon", TroKheNut.thuongTheoMuc(1) == 3 && TroKheNut.thuongTheoMuc(2) == 2 && TroKheNut.thuongTheoMuc(3) == 1, "");
		Kiem.dung("huong la ban", TroKheNut.huong(0, -5).equals("Bắc") && TroKheNut.huong(5, 0).equals("Đông") && TroKheNut.huong(0, 5).equals("Nam")
			&& TroKheNut.huong(-5, 0).equals("Tây") && TroKheNut.huong(-5, -5).equals("Tây Bắc"), "");
		Kiem.dung("do lech cot: 0 -1 1 -2 2", TroThaQuai.lech(0) == 0 && TroThaQuai.lech(1) == -1 && TroThaQuai.lech(2) == 1 && TroThaQuai.lech(3) == -2 && TroThaQuai.lech(4) == 2, "");
		Kiem.dung("do lech cot dung trong 8 khoi", TroThaQuai.lech(15) == -8 && TroThaQuai.lech(16) == 8, "");
		Kiem.dung("muc qua 3 van con thuong toi thieu", TroKheNut.thuongTheoMuc(9) == 1, "");
		Kiem.dung("quai chet hoac bi giet moi tinh la da diet", TroThaQuai.soPhan(true, null) == 1 && TroThaQuai.soPhan(false, Entity.RemovalReason.KILLED) == 1
			&& TroThaQuai.soPhan(true, Entity.RemovalReason.DISCARDED) == 1, "");
		Kiem.dung("quai con song hoac nam trong khuc chua nap thi cho", TroThaQuai.soPhan(false, null) == 0 && TroThaQuai.soPhan(false, Entity.RemovalReason.UNLOADED_TO_CHUNK) == 0, "");
		Kiem.dung("quai tu bien mat hay qua chieu khac thi tha bu", TroThaQuai.soPhan(false, Entity.RemovalReason.DISCARDED) == 2
			&& TroThaQuai.soPhan(false, Entity.RemovalReason.CHANGED_DIMENSION) == 2, "");
	}

	private static void lanhNong() {
		Kiem.dung("nui bang lanh ca dem", TroLanhNong.loaiKhi("nui_bang", 18000).equals("lanh"), "");
		Kiem.dung("sa mac chi gat luc trua", TroLanhNong.loaiKhi("sa_mac", 6000).equals("nong") && TroLanhNong.loaiKhi("sa_mac", 2999).isEmpty()
			&& TroLanhNong.loaiKhi("sa_mac", 9000).isEmpty(), "");
		Kiem.dung("trua sa mac tinh ca hai dau mut ben trong", TroLanhNong.loaiKhi("sa_mac", 3000).equals("nong") && TroLanhNong.loaiKhi("sa_mac", 8999).equals("nong"), "");
		Kiem.dung("vung khac khong khac nghiet", TroLanhNong.loaiKhi("rung_dam", 6000).isEmpty(), "");
		Kiem.dung("lanh: hai mon da hoac sup", !TroLanhNong.duDo("lanh", 1, true, false, true) && TroLanhNong.duDo("lanh", 2, false, false, false)
			&& TroLanhNong.duDo("lanh", 0, false, true, false), "");
		Kiem.dung("nong: mu, mon mat hoac nuoc", !TroLanhNong.duDo("nong", 4, false, false, false) && TroLanhNong.duDo("nong", 0, true, false, false)
			&& TroLanhNong.duDo("nong", 0, false, true, false) && TroLanhNong.duDo("nong", 0, false, false, true), "");
	}
}
