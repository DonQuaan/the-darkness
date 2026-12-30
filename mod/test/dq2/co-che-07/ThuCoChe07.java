package dq2coche;

import chung.Kiem;
// Hai dòng dưới để javac nạp sớm hai tệp nguồn: LichSan và DuongDiTru nằm chung tệp với lớp cơ chế của chúng.
import dq2coche.CcDoanQuaiDiTru;
import dq2coche.CcQuaiTheoGioVaTrang;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;

public class ThuCoChe07 {
	/** Thế giới và người rỗng: chỉ trả lời những câu hai cơ chế hỏi trước khi thả quái. */
	private static class TheGioi extends ServerLevel {
		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public long getOverworldClockTime() { return 18000; }
		@Override public ResourceKey<Level> dimension() { return Level.OVERWORLD; }
		@Override public Difficulty getDifficulty() { hoiDoKho++; return doKho; }
		@Override public GameRules getGameRules() { return LUAT; }
		@Override public List<ServerPlayer> players() { return NGUOI; }
		@Override public boolean canSeeSky(BlockPos o) { return true; }
	}

	private static class Nguoi extends ServerPlayer {
		BlockPos o;

		private Nguoi() {
			super(null, null, null, null);
		}

		@Override public ServerLevel level() { return THE_GIOI; }
		@Override public BlockPos blockPosition() { return o; }
		@Override public boolean isAlive() { return true; }
		@Override public boolean isSpectator() { return false; }
	}

	private static final List<ServerPlayer> NGUOI = new ArrayList<>();
	private static ServerLevel THE_GIOI;
	private static GameRules LUAT;
	private static Difficulty doKho;
	private static int hoiDoKho;

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	/** Gọi goi() thật tới chỗ hỏi trận; "đi tiếp" là nó đọc tới hồ sơ (ở đây không có khung nên ném NullPointerException). */
	private static boolean goiDiTiep(Method goi, Nguoi p) throws Exception {
		try {
			goi.invoke(new CcQuaiTheoGioVaTrang(), null, p, null, 36.0);
			return false;
		} catch (InvocationTargetException e) {
			if (e.getCause() instanceof NullPointerException) return true;
			throw e;
		}
	}

	private static void dungKhiCoTran() throws Exception {
		THE_GIOI = rong(TheGioi.class);
		LUAT = new GameRules(FeatureFlags.DEFAULT_FLAGS);
		Nguoi gan = rong(Nguoi.class), xa = rong(Nguoi.class);
		gan.o = new BlockPos(10, 70, 0);
		xa.o = new BlockPos(900, 70, 0);
		var cu = CcKheNutBongToi.coTran;
		List<BlockPos> hoi = new ArrayList<>();
		CcKheNutBongToi.coTran = (w, o) -> {
			hoi.add(o);
			return o.getX() < 100;
		};

		Method goi = null;
		for (Method m : CcQuaiTheoGioVaTrang.class.getDeclaredMethods()) if (m.getName().equals("goi")) goi = m;
		goi.setAccessible(true);
		doKho = Difficulty.NORMAL;
		Kiem.dung("quai theo gio: nguoi dang danh boss thi khong tha", !goiDiTiep(goi, gan) && hoi.equals(List.of(gan.o)), hoi);
		Kiem.dung("quai theo gio: khong co tran thi di tiep", goiDiTiep(goi, xa), "");

		Method bao = null;
		for (Method m : CcDoanQuaiDiTru.class.getDeclaredMethods()) if (m.getName().equals("bao")) bao = m;
		bao.setAccessible(true);
		doKho = Difficulty.PEACEFUL; // có người làm mốc thì bao() hỏi độ khó rồi dừng ở đó
		NGUOI.add(gan);
		hoiDoKho = 0;
		bao.invoke(new CcDoanQuaiDiTru(), null, THE_GIOI);
		Kiem.dung("doan di tru: chi con nguoi dang danh boss thi khong lay lam moc", hoiDoKho == 0, hoiDoKho);
		NGUOI.add(xa);
		hoi.clear();
		bao.invoke(new CcDoanQuaiDiTru(), null, THE_GIOI);
		Kiem.dung("doan di tru: nguoi khong co tran van lam moc duoc", hoiDoKho == 1 && hoi.equals(List.of(gan.o, xa.o)), hoiDoKho + " " + hoi);
		NGUOI.clear();

		// lúc lên đường: hỏi quanh giữa đường đi; có trận thì đoàn rẽ đi, không thì đi tiếp tới bước đếm số con (ở đây không có khung nên ném lỗi)
		Method len = null;
		for (Method m : CcDoanQuaiDiTru.class.getDeclaredMethods()) if (m.getName().equals("len")) len = m;
		len.setAccessible(true);
		Field duong = CcDoanQuaiDiTru.class.getDeclaredField("duong"), cao = CcDoanQuaiDiTru.class.getDeclaredField("cao");
		duong.setAccessible(true);
		cao.setAccessible(true);
		doKho = Difficulty.NORMAL;
		for (Nguoi p : new Nguoi[] {gan, xa}) {
			CcDoanQuaiDiTru d = new CcDoanQuaiDiTru();
			duong.set(d, DuongDiTru.qua(p.o.getX(), p.o.getZ(), 0, 24, 48));
			cao.setInt(d, 70);
			hoi.clear();
			boolean tiep = false;
			try {
				len.invoke(d, null, THE_GIOI);
			} catch (InvocationTargetException e) {
				if (!(e.getCause() instanceof NullPointerException)) throw e;
				tiep = true;
			}
			boolean coTran = p == gan;
			Kiem.dung(coTran ? "doan di tru: tran mo trong luc bao truoc thi doan re di" : "doan di tru: khong co tran thi len duong",
				tiep != coTran && (duong.get(d) == null) == coTran && hoi.equals(List.of(p.o.offset(0, 0, 24))), tiep + " " + hoi);
		}
		CcKheNutBongToi.coTran = cu;
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		dungKhiCoTran();
		chuoiSanMoi();
		gioVaTrang();
		diTru();
		tanHon();
		Kiem.xong();
	}

	private static void chuoiSanMoi() {
		int xac = CcChuoiSanMoi.bay("husk"), nhen = CcChuoiSanMoi.bay("cave_spider"), xuong = CcChuoiSanMoi.bay("stray"), thu = CcChuoiSanMoi.bay("wolf");
		Kiem.dung("vòng săn khép kín", CcChuoiSanMoi.san(xac, nhen) && CcChuoiSanMoi.san(nhen, xuong) && CcChuoiSanMoi.san(xuong, thu) && CcChuoiSanMoi.san(thu, xac), "");
		Kiem.dung("không săn ngược, creeper và bò đứng ngoài", !CcChuoiSanMoi.san(nhen, xac) && CcChuoiSanMoi.bay("creeper") < 0 && !CcChuoiSanMoi.san(CcChuoiSanMoi.bay("cow"), xac), "");
		int[] bay = {xac, nhen, nhen};
		double[][] o = {{0, 64, 0}, {4, 64, 0}, {30, 64, 0}};
		List<int[]> c = CcChuoiSanMoi.ghep(bay, o, new boolean[] {true, false, false}, 10, 3);
		Kiem.dung("đang đuổi người và đủ gần thì xác sống quay sang nhện", c.size() == 1 && c.get(0)[0] == 0 && c.get(0)[1] == 1, c.size());
		Kiem.dung("không ai đuổi người chơi thì để yên", CcChuoiSanMoi.ghep(bay, o, new boolean[3], 10, 3).isEmpty(), "");
		Kiem.dung("con mồi đang đuổi người cũng kéo được kẻ săn tới", CcChuoiSanMoi.ghep(bay, o, new boolean[] {false, true, false}, 10, 3).size() == 1, "");
		Kiem.dung("xa quá tầm thì không ghép", CcChuoiSanMoi.ghep(bay, o, new boolean[] {true, true, true}, 3, 3).isEmpty(), "");
		double[][] sat = {{0, 0, 0}, {1, 0, 0}, {2, 0, 0}, {3, 0, 0}};
		int[] doi = {xac, nhen, xac, nhen};
		boolean[] duoi = {true, true, true, true};
		Kiem.dung("mỗi con một cặp, có trần số cặp mỗi lượt", CcChuoiSanMoi.ghep(doi, sat, duoi, 10, 3).size() == 2 && CcChuoiSanMoi.ghep(doi, sat, duoi, 10, 1).size() == 1, "");
		Kiem.dung("quái của trận boss và máy farm không bị kéo", !CcChuoiSanMoi.tuDo(Set.of("dqboss.linh")) && !CcChuoiSanMoi.tuDo(Set.of("dqmay.farm")) && CcChuoiSanMoi.tuDo(Set.of("dq2.quai.x")), "");
		Kiem.dung("quái raid 2.0 cũng không bị kéo", !CcChuoiSanMoi.duocKeo(Set.of("dq2.quai.x", "dq2raid")) && !CcChuoiSanMoi.duocKeo(Set.of("dqraid.boss")), "");
		Kiem.dung("hồn thú và lính canh không bị kéo, quái thường thì được", !CcChuoiSanMoi.duocKeo(Set.of("dq2.giu.honthu")) && !CcChuoiSanMoi.duocKeo(Set.of("dq2.giu.ct")) && CcChuoiSanMoi.duocKeo(Set.of()), "");
		Kiem.dung("không có con nào thì không ghép, trần 0 thì không ghép", CcChuoiSanMoi.ghep(new int[0], new double[0][], new boolean[0], 10, 3).isEmpty()
			&& CcChuoiSanMoi.ghep(doi, sat, duoi, 10, 0).isEmpty(), "");
	}

	private static void gioVaTrang() {
		Kiem.dung("bình minh vắt qua mốc ngày, cùng một đợt", LichSan.gio(23500) == 0 && LichSan.gio(24500) == 0 && LichSan.dot(23500) == LichSan.dot(24500), LichSan.dot(23500));
		Kiem.dung("giữa đêm và giữa trưa", LichSan.gio(18000) == 1 && LichSan.gio(6000) == -1, LichSan.gio(18000));
		Kiem.dung("đêm lưỡi liềm là ngày pha 3 và 5", LichSan.gio(3 * 24000 + 14000) == 2 && LichSan.gio(5 * 24000 + 20000) == 2 && LichSan.gio(14000) == -1, LichSan.pha(3 * 24000 + 14000));
		Kiem.dung("pha trăng quay vòng sau 8 ngày", LichSan.pha(8 * 24000 + 5) == 0 && LichSan.pha(11 * 24000) == 3, LichSan.pha(11 * 24000));
		boolean dung = true;
		for (long d = 0; d < 192000; d += 500) for (int g = 0; g < 3; g++) {
			long con = LichSan.conLai(d, g);
			dung &= con >= 0 && con <= 8 * 24000 && LichSan.gio(d + con) == g;
		}
		Kiem.dung("đếm ngược của cả ba giờ săn đều tới đúng giờ", dung, "");
		Kiem.dung("từ trưa ngày đầu tới đêm lưỡi liềm gần nhất", LichSan.conLai(6000, 2) == 3 * 24000 + 13000 - 6000, LichSan.conLai(6000, 2));
	}

	private static void diTru() {
		boolean dung = true;
		for (int h = 0; h < 8; h++) {
			DuongDiTru d = DuongDiTru.qua(100, -50, h, 24, 48);
			dung &= Math.abs(d.cach(100, -50) - 24) < 1e-6 && Math.abs(d.dai() - 96) < 1e-6;
		}
		Kiem.dung("tám hướng đều lọt ngang cách người 24 khối, dài 96", dung, "");
		DuongDiTru d = DuongDiTru.qua(0, 0, 0, 24, 48);
		Kiem.dung("hướng Đông đi từ tây sang đông", d.huong().equals("Đông") && d.x1() > d.x0() && d.z0() == d.z1(), d.dau() + " " + d.cuoi());
		Kiem.gan("giữa đường", d.moc(48)[0], 0, 1e-9);
		Kiem.gan("quá đích thì đứng ở đích", d.moc(500)[0], 48, 1e-9);
		Kiem.gan("số âm thì đứng ở đầu đường", d.moc(-9)[0], -48, 1e-9);
		Kiem.dung("thưởng con dẫn đoàn: người hạ luôn được, người cạnh phải còn đứng và trong 16 khối", ThuongDiTru.duocNhan(true, false, 1e9)
			&& ThuongDiTru.duocNhan(false, true, 256) && !ThuongDiTru.duocNhan(false, true, 257) && !ThuongDiTru.duocNhan(false, false, 1), "");
		Kiem.gan("ở quá đầu đường thì đo tới đầu mút", d.cach(-58, 24), 10, 1e-9);
	}

	private static void tanHon() {
		boolean dung = true;
		for (int bam = -9; bam < 9; bam++) {
			dung &= CcThuPhucTanHon.yeu(bam, true, false, true) != 1 && CcThuPhucTanHon.yeu(bam, true, true, false) != 2 && CcThuPhucTanHon.yeu(bam, true, false, false) == 0;
			dung &= CcThuPhucTanHon.yeu(bam, false, true, false) == 1;
		}
		Kiem.dung("con né đạn không đòi bắn, con chịu lửa không đòi đốt, con dưới nước chỉ đòi ném", dung, "");
		Kiem.dung("đủ cả ba kiểu điểm yếu", CcThuPhucTanHon.yeu(0, true, true, true) == 0 && CcThuPhucTanHon.yeu(1, true, true, true) == 1 && CcThuPhucTanHon.yeu(-1, true, true, true) == 2, "");
		Kiem.dung("không cách nào làm được thì còn chém", CcThuPhucTanHon.yeu(Integer.MIN_VALUE, false, false, false) == 0, "");
		Kiem.dung("quái raid 2.0 không cho hồn", !CcThuPhucTanHon.tinhNhue(Set.of("dq2raid"), 500, 30), "");
		Kiem.dung("phải đúng điểm yếu mới được", CcThuPhucTanHon.dung(0, true, false, false) && !CcThuPhucTanHon.dung(0, false, true, true)
			&& CcThuPhucTanHon.dung(1, false, true, false) && !CcThuPhucTanHon.dung(2, true, true, false), "");
		Kiem.dung("quái đủ máu hoặc mang thẻ tinh nhuệ", CcThuPhucTanHon.tinhNhue(Set.of(), 40, 30) && CcThuPhucTanHon.tinhNhue(Set.of("dqquai.hang.tinhnhue"), 20, 30)
			&& !CcThuPhucTanHon.tinhNhue(Set.of(), 20, 30), "");
		Kiem.dung("boss và máy farm không cho hồn", !CcThuPhucTanHon.tinhNhue(Set.of("dqboss.x"), 500, 30) && !CcThuPhucTanHon.tinhNhue(Set.of("dqmay.x"), 500, 30), "");
		Kiem.dung("đổi: đủ thì trừ đúng giá, thiếu thì thôi", CcThuPhucTanHon.conLai(7, 3) == 4 && CcThuPhucTanHon.conLai(2, 3) == -1 && CcThuPhucTanHon.conLai(5, 0) == -1, "");
	}
}
