package dq2congtrinh;

import chung.Kiem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Chuyến vào miền trên đất giả: né công trình, bỏ chỗ nhớ cũ nằm trong công trình, thứ tự thử, chỗ dự phòng, địa thế, hai người đi cùng lúc. */
public class ThuChoDap {
	/** Độ cao đặt chân của một cột. */
	interface Cao {
		int o(int x, int z);
	}

	/** Đất theo hàm độ cao, dưới mực biển thì là nước. Chỉ 3 x 3 chunk quanh chỗ đang thử là đọc được, như chuyến đi thật. */
	private record Dat(Cao cao, int bien, int cx, int cz) implements CongMien.Luoi {
		boolean nap(int x, int z) {
			return Math.abs((x >> 4) - (cx >> 4)) <= 1 && Math.abs((z >> 4) - (cz >> 4)) <= 1;
		}

		@Override
		public int o(int x, int y, int z) {
			return !nap(x, z) ? CongMien.NGUY : y < cao.o(x, z) ? CongMien.SAN : y < bien ? CongMien.NUOC : CongMien.TRONG;
		}

		@Override
		public int dinh(int x, int z) {
			return nap(x, z) ? Math.max(cao.o(x, z), bien) : Integer.MIN_VALUE;
		}
	}

	/** Một thế giới giả: đất và những ô chunk có công trình. */
	private record The(Cao cao, int bien, CongMien.Loc coCongTrinh) {
		CongMien.Luoi luoi(int[] d) {
			return new Dat(cao, bien, d[0], d[1]);
		}

		int[] xet(CongMien.TimDap c, int[] d) {
			CongMien.Luoi l = luoi(d);
			return c.xet(l, l, d[0], d[1], 0, (x, y, z) -> !coCongTrinh.nhan(x >> 4, 0, z >> 4));
		}

		/** Đi hết một chuyến; các điểm đã thử ghi vào nhat. */
		int[] di(CongMien.TimDap c, List<int[]> nhat) {
			for (int[] d; (d = c.tiep()) != null;) {
				nhat.add(d);
				int[] a = xet(c, d);
				if (a != null) return a;
			}
			return null;
		}
	}

	private static final Cao PHANG = (x, z) -> 64;
	private static final CongMien.Loc KHONG = (x, y, z) -> false, KHAP = (x, y, z) -> true;
	private static final Supplier<List<int[]>> TAM = () -> CongMien.diemThu(5000, 5000);

	private static boolean la(int[] a, int... can) {
		return Arrays.equals(a, can);
	}

	public static void main(String[] args) {
		neCongTrinh();
		thuTu();
		duPhong();
		cungLuc();
		diaThe();
		cay();
		Kiem.xong();
	}

	private static void neCongTrinh() {
		// giếng 5 x 5 sâu 13 khối ở chính tâm chỗ thử, công trình phủ chunk (0, 0)
		Cao gieng = (x, z) -> x >= 5 && x <= 9 && z >= 5 && z <= 9 ? 51 : 64;
		int[] cu = CongMien.chonCho(new Dat(gieng, 0, 7, 7), 7, 7, 16, 0);
		Kiem.dung("luat khong xet cong trinh thi roi vao day gieng", la(cu, 7, 51, 7), Arrays.toString(cu));
		The w = new The(gieng, 0, (x, y, z) -> x == 0 && z == 0);
		List<int[]> nhat = new ArrayList<>();
		int[] a = w.di(new CongMien.TimDap(null, () -> List.of(new int[] {7, 7})), nhat);
		Kiem.dung("ne cong trinh: sang chunk ben canh, van trong mot lan nap", a != null && nhat.size() == 1 && (a[0] >> 4 != 0 || a[2] >> 4 != 0) && a[1] == 64, Arrays.toString(a));

		nhat.clear();
		a = w.di(new CongMien.TimDap(new int[] {7, 51, 7}, TAM), nhat);
		Kiem.dung("cho nho cu trong cong trinh: chon lai gan do", a != null && nhat.size() == 1 && !la(a, 7, 51, 7) && (a[0] >> 4 != 0 || a[2] >> 4 != 0), Arrays.toString(a));
		int[] sau = w.di(new CongMien.TimDap(a, TAM), new ArrayList<>());
		Kiem.dung("lan sau ve dung cho moi", la(sau, a), Arrays.toString(sau));

		// công trình rộng phủ hết 3 x 3 chunk: phải sang điểm thử kế
		The rong = new The(PHANG, 0, (x, y, z) -> Math.abs(x) <= 2 && Math.abs(z) <= 2);
		nhat.clear();
		a = rong.di(new CongMien.TimDap(new int[] {0, 64, 0}, TAM), nhat);
		Kiem.dung("cong trinh phu het cho da nap: sang diem cach 96 khoi", nhat.size() == 2 && a != null && Math.max(Math.abs(a[0]), Math.abs(a[2])) >= 48, nhat.size() + " diem, " + Arrays.toString(a));

		// người chơi đã xây quanh chỗ vào: chỗ nhớ ngoài công trình thì giữ, dù địa thế không còn thoáng
		Cao phong = (x, z) -> Math.max(Math.abs(x - 100), Math.abs(z - 100)) == 1 ? 68 : 64;
		a = new The(phong, 0, KHONG).di(new CongMien.TimDap(new int[] {100, 64, 100}, TAM), new ArrayList<>());
		Kiem.dung("cho nho cu ngoai cong trinh thi giu nguyen", la(a, 100, 64, 100), Arrays.toString(a));
		a = new The(PHANG, 0, KHONG).di(new CongMien.TimDap(new int[] {100, 80, 100}, TAM), new ArrayList<>());
		Kiem.dung("cho nho cu mat san thi lay mat dat ngay do", la(a, 100, 64, 100), Arrays.toString(a));
		// chunk chưa nạp xong (chưa có sổ công trình): không đọc được ô nào thì không nhận chỗ nào
		CongMien.Luoi chua = new Dat(PHANG, 0, 9000, 9000);
		var c = new CongMien.TimDap(new int[] {0, 64, 0}, () -> List.of());
		Kiem.dung("chunk chua nap: khong nhan", c.xet(chua, chua, 0, 0, 0, (x, y, z) -> false) == null, "");
	}

	private static void thuTu() {
		The bien = new The((x, z) -> 40, 63, KHONG);
		int[] hoi = {0};
		List<int[]> nhat = new ArrayList<>();
		int[] a = bien.di(new CongMien.TimDap(new int[] {0, 64, 0}, () -> {
			hoi[0]++;
			return TAM.get();
		}), nhat);
		Kiem.dung("toan bien: 17 diem quanh cho nho, roi 17 diem quanh tam, roi thoi", a == null && nhat.size() == 34 && la(nhat.get(0), 0, 0) && la(nhat.get(17), 5000, 5000) && hoi[0] == 1, nhat.size() + " diem, hoi tam " + hoi[0]);

		nhat.clear();
		hoi[0] = 0;
		a = new The(PHANG, 0, KHONG).di(new CongMien.TimDap(new int[] {0, 64, 0}, () -> {
			hoi[0]++;
			return TAM.get();
		}), nhat);
		Kiem.dung("cho nho con dung duoc thi khong hoi tam mien", la(a, 0, 64, 0) && nhat.size() == 1 && hoi[0] == 0, "hoi " + hoi[0]);

		// chỗ nhớ giữa biển rộng, đất liền chỉ có ở tâm
		a = new The((x, z) -> x > 4000 ? 70 : 40, 63, KHONG).di(new CongMien.TimDap(new int[] {0, 64, 0}, TAM), new ArrayList<>());
		Kiem.dung("quanh cho nho toan bien thi ve tam mien", la(a, 5000, 70, 5000), Arrays.toString(a));

		var ve = new CongMien.TimDap(-7, 9);
		Kiem.dung("chuyen ve: dung mot cho", la(ve.tiep(), -7, 9) && ve.tiep() == null && ve.tiep() == null, "");
	}

	private static void duPhong() {
		// đâu cũng là công trình
		List<int[]> nhat = new ArrayList<>();
		int[] a = new The(PHANG, 0, KHAP).di(new CongMien.TimDap(null, TAM), nhat);
		Kiem.dung("dau cung la cong trinh: thu het roi moi dung cho gap dau tien", la(a, 5000, 64, 5000) && nhat.size() == 18 && la(nhat.get(17), 5000, 5000), nhat.size() + " diem, " + Arrays.toString(a));
		nhat.clear();
		a = new The((x, z) -> x == 3 && z == 4 ? 70 : 40, 63, KHAP).di(new CongMien.TimDap(new int[] {3, 70, 4}, TAM), nhat);
		Kiem.dung("chi con cho nho cu trong cong trinh: van vao duoc, dung cho cu", la(a, 3, 70, 4) && nhat.size() == 35, nhat.size() + " diem, " + Arrays.toString(a));

		// điểm đầu là công trình, điểm khác là cột đá chênh vênh ngoài công trình: cột đá hơn công trình
		Cao cot = (x, z) -> Math.abs(x) < 40 && Math.abs(z) < 40 ? 64 : x == 96 && z == 0 ? 80 : 10;
		a = new The(cot, 63, (x, y, z) -> Math.abs(x) <= 3 && Math.abs(z) <= 3).di(new CongMien.TimDap(new int[] {0, 64, 0}, List::of), new ArrayList<>());
		Kiem.dung("dia the xau ngoai cong trinh van hon trong cong trinh", la(a, 96, 80, 0), Arrays.toString(a));

		// chỗ dự phòng bị lấp trong lúc thử chỗ khác thì lấy chỗ sát bên
		var c = new CongMien.TimDap(null, () -> List.of(new int[] {0, 0}));
		new The(PHANG, 0, KHAP).xet(c, c.tiep());
		int[] d = c.tiep();
		a = new The((x, z) -> x == 0 && z == 0 ? 67 : 64, 0, KHAP).xet(c, d);
		Kiem.dung("cho du phong doi giua chung: van co cho dap", a != null && (la(a, 0, 67, 0) || a[1] == 64), Arrays.toString(a));
		Kiem.dung("het cho du phong thi dung han", c.tiep() == null, "");
	}

	/** Hai chuyến xen kẽ từng bước phải ra đúng như đi riêng; bỏ giữa chừng thì chuyến sau không bị ảnh hưởng. */
	private static void cungLuc() {
		The w = new The((x, z) -> Math.floorMod(x + z, 160) < 90 ? 40 : 66, 63, (x, y, z) -> Math.floorMod(x, 9) < 4);
		int[] nho1 = {33, 66, 61}, nho2 = {-512, 40, 777};
		int[] rieng1 = w.di(new CongMien.TimDap(nho1, TAM), new ArrayList<>()), rieng2 = w.di(new CongMien.TimDap(nho2, TAM), new ArrayList<>());
		var c1 = new CongMien.TimDap(nho1, TAM);
		var c2 = new CongMien.TimDap(nho2, TAM);
		var bo = new CongMien.TimDap(nho1, TAM);
		w.xet(bo, bo.tiep()); // người này thoát sau một bước
		int[] a1 = null, a2 = null;
		for (int i = 0; i < 80; i++) {
			if (a1 == null) {
				int[] d = c1.tiep();
				if (d != null) a1 = w.xet(c1, d);
			}
			if (a2 == null) {
				int[] d = c2.tiep();
				if (d != null) a2 = w.xet(c2, d);
			}
		}
		Kiem.dung("hai nguoi di cung luc: moi nguoi dung cho cua minh", rieng1 != null && rieng2 != null && la(a1, rieng1) && la(a2, rieng2) && !la(a1, a2), Arrays.toString(a1) + " va " + Arrays.toString(a2));
		Kiem.dung("cho nho dua vao khong bi sua", la(nho1, 33, 66, 61) && la(nho2, -512, 40, 777), "");
		for (int[] a : List.of(a1, a2)) Kiem.dung("cho dap nam ngoai cong trinh", Math.floorMod(a[0] >> 4, 9) >= 4, Arrays.toString(a));
	}

	private static CongMien.Luoi dat(Cao cao, int bien) {
		return new Dat(cao, bien, 8, 8);
	}

	/** Đất có tán cây cao phủ kín, cách mặt đất 64 từ 13 tới 16 khối. */
	private static CongMien.Luoi rung(Cao cao) {
		CongMien.Luoi l = dat(cao, 0);
		return new CongMien.Luoi() {
			@Override
			public int o(int x, int y, int z) {
				int o = l.o(x, y, z);
				return o == CongMien.TRONG && y >= 77 && y <= 80 ? CongMien.LA : o;
			}

			@Override
			public int dinh(int x, int z) {
				return Math.max(l.dinh(x, z), 80);
			}
		};
	}

	private static void diaThe() {
		Kiem.dung("dat phang: tot", CongMien.diaTheTot(dat(PHANG, 0), 8, 64, 8), "");
		Kiem.dung("bac thang moi buoc mot khoi: tot", CongMien.diaTheTot(dat((x, z) -> 60 + x, 0), 8, 68, 8), "");
		CongMien.Luoi vuc4 = dat((x, z) -> x > 8 ? 60 : 64, 0), vuc3 = dat((x, z) -> x > 8 ? 61 : 64, 0);
		Kiem.dung("sat mep tut 4 khoi: khong", CongMien.matVuc(vuc4, 8, 64, 8) && !CongMien.matVuc(vuc4, 7, 64, 8), "");
		Kiem.dung("bac 3 khoi thi nhay xuong khong dau: duoc", !CongMien.matVuc(vuc3, 8, 64, 8), "");
		Kiem.dung("mep nuoc sau: khong tinh la vuc", !CongMien.matVuc(dat((x, z) -> x > 8 ? 40 : 64, 63), 8, 64, 8), "");
		CongMien.Luoi gieng = dat((x, z) -> Math.abs(x - 8) <= 2 && Math.abs(z - 8) <= 2 ? 58 : 64, 0);
		Kiem.dung("day gieng sau 6 khoi: khong co loi ra", !CongMien.coLoiRa(gieng, 8, 58, 8), "");
		Kiem.dung("ho nong mot khoi: ra duoc", CongMien.coLoiRa(dat((x, z) -> Math.abs(x - 8) <= 2 ? 63 : 64, 0), 8, 63, 8), "");
		Kiem.dung("ngon cot: khong co loi ra", !CongMien.coLoiRa(dat((x, z) -> Math.abs(x - 8) <= 2 && Math.abs(z - 8) <= 2 ? 80 : 64, 0), 8, 80, 8), "");
		Kiem.dung("dao nho giua bien: boi ra duoc", CongMien.coLoiRa(dat((x, z) -> Math.abs(x - 8) <= 2 && Math.abs(z - 8) <= 2 ? 64 : 40, 63), 8, 64, 8), "");
		CongMien.Luoi khe = dat((x, z) -> Math.abs(x - 8) <= 3 ? 40 : 64, 0);
		Kiem.dung("day khe vuc dai: di doc duoc nhung van bo", CongMien.coLoiRa(khe, 8, 40, 8) && CongMien.dayKhe(khe, 8, 40, 8) && !CongMien.diaTheTot(khe, 8, 40, 8), "");
		Kiem.dung("suon nui mot ben cao: khong phai khe", !CongMien.dayKhe(dat((x, z) -> x > 12 ? 90 : 64, 0), 8, 64, 8), "");

		// rừng cao: tán ở 13 tới 16 khối trên mặt đất phủ kín bốn bề
		Kiem.dung("duoi tan rung cao: khong phai day khe", CongMien.diaTheTot(rung(PHANG), 8, 64, 8), "");
		int[] a = new CongMien.TimDap(8, 8).xet(rung(PHANG), rung(PHANG), 8, 8, 0, KHAP);
		Kiem.dung("rung cao phu kin: dap ngay duoi dat o diem dau", la(a, 8, 64, 8), Arrays.toString(a));
		Kiem.dung("khe vuc co tan cay phu: van la khe", CongMien.dayKhe(rung((x, z) -> Math.abs(x - 8) <= 3 ? 40 : 64), 8, 40, 8), "");

		// ca đọc nhiều nhất: cả vùng bị nhốt trong các ô 8 x 8, nên không cột nào ra xa được 8 khối
		long[] doc = {0};
		CongMien.Luoi o = dat((x, z) -> Math.floorMod(x, 9) == 0 || Math.floorMod(z, 9) == 0 ? 70 : 64, 0);
		CongMien.Luoi dem = new CongMien.Luoi() {
			@Override
			public int o(int x, int y, int z) {
				doc[0]++;
				return o.o(x, y, z);
			}

			@Override
			public int dinh(int x, int z) {
				return o.dinh(x, z);
			}
		};
		long luc = System.nanoTime();
		int[] het = new CongMien.TimDap(8, 8).xet(dem, dem, 8, 8, 0, KHAP);
		long ms = (System.nanoTime() - luc) / 1_000_000;
		Kiem.dung("dat xau nhat van khong giu server lau", het == null && doc[0] < 6_000_000 && ms < 1000, doc[0] + " lan doc, " + ms + " ms khi may chua nong");
	}

	private static void cay() {
		Kiem.moGame();
		for (Block b : List.of(Blocks.RED_MUSHROOM_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM, Blocks.NETHER_WART_BLOCK, Blocks.WARPED_WART_BLOCK, Blocks.SHROOMLIGHT, Blocks.BAMBOO, Blocks.CHORUS_PLANT,
			Blocks.CHORUS_FLOWER, Blocks.LILY_PAD, Blocks.MANGROVE_ROOTS, Blocks.OAK_LEAVES)) Kiem.dung("khong phai dat: " + b, CongMien.loaiDat(b.defaultBlockState()) == CongMien.LA, CongMien.loaiDat(b.defaultBlockState()));
		for (Block b : List.of(Blocks.STONE, Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.MUD, Blocks.OAK_PLANKS, Blocks.PACKED_ICE)) Kiem.dung("la dat: " + b, CongMien.loaiDat(b.defaultBlockState()) == CongMien.SAN, "");
		Kiem.dung("nuoc, dung nham, o trong giu nguyen", CongMien.loaiDat(Blocks.WATER.defaultBlockState()) == CongMien.NUOC && CongMien.loaiDat(Blocks.LAVA.defaultBlockState()) == CongMien.NGUY
			&& CongMien.loaiDat(Blocks.AIR.defaultBlockState()) == CongMien.TRONG, "");
		Kiem.dung("cho ve va cho nho cu van coi mu nam la san", CongMien.loai(Blocks.RED_MUSHROOM_BLOCK.defaultBlockState()) == CongMien.SAN, "");
	}
}
