package dq2congtrinh;

import chung.Kiem;
import dq2nen.Mon2;
import dq2nen.Vung;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.Blocks;

/** Chọn chỗ đáp trên lưới giả, hướng la bàn, dò vùng, nhớ chỗ, phân loại khối của game. */
public class ThuMienCong {
	/** Đất phẳng: sàn đặc tới y 63, trên trống; ô nào đặt riêng thì theo ô đó. */
	private static final class Gia implements CongMien.Luoi {
		final Map<List<Integer>, Integer> rieng = new HashMap<>();
		int san = CongMien.SAN;

		void dat(int x, int y, int z, int loai) {
			rieng.put(List.of(x, y, z), loai);
		}

		@Override
		public int o(int x, int y, int z) {
			Integer r = rieng.get(List.of(x, y, z));
			return r != null ? r : y <= 63 ? san : CongMien.TRONG;
		}

		@Override
		public int dinh(int x, int z) {
			return 90;
		}
	}

	private static int[] chon(CongMien.Luoi l) {
		return CongMien.chonCho(l, 0, 0, 16, 0);
	}

	private static int xaTam(int[] a) {
		return a == null ? -1 : Math.max(Math.abs(a[0]), Math.abs(a[2]));
	}

	public static void main(String[] args) {
		choDap();
		choVe();
		laBan();
		soNho();
		khoi();
		donSan();
		Kiem.xong();
	}

	private static void choDap() {
		int[] a = chon(new Gia());
		Kiem.dung("dat phang: dung ngay tam, chan o 64", a != null && a[0] == 0 && a[1] == 64 && a[2] == 0, Arrays.toString(a));

		Gia ho = new Gia();
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) ho.dat(x, 63, z, CongMien.NUOC);
		a = chon(ho);
		Kiem.dung("ho nuoc: ra bo, khong lan xuong day ho", xaTam(a) == 6 && a[1] == 64, Arrays.toString(a));

		Gia nham = new Gia();
		nham.dat(0, 63, 0, CongMien.NGUY);
		a = chon(nham);
		Kiem.dung("dung nham: cach it nhat mot o", xaTam(a) == 2, Arrays.toString(a));

		Gia lua = new Gia();
		lua.dat(1, 64, 0, CongMien.NGUY);
		Kiem.dung("lua ben canh thi khong dap", !CongMien.dapDuoc(lua, 0, 64, 0) && CongMien.dapDuoc(lua, -1, 64, 0), "");

		Gia tuong = new Gia();
		tuong.dat(0, 65, 0, CongMien.SAN);
		Kiem.dung("dau trong tuong thi khong dap", !CongMien.dapDuoc(tuong, 0, 64, 0), "");
		Kiem.dung("chan trong tuong thi khong dap", !CongMien.dapDuoc(tuong, 0, 65, 0), "");
		Kiem.dung("lo lung thi khong dap", !CongMien.dapDuoc(tuong, 3, 70, 3), "");

		Gia cay = new Gia();
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) cay.dat(x, 70, z, CongMien.LA);
		a = chon(cay);
		Kiem.dung("duoi tan cay: dung tren dat, khong dung tren la", a != null && a[1] == 64 && xaTam(a) == 0, Arrays.toString(a));
		cay.dat(0, 65, 0, CongMien.LA);
		a = chon(cay);
		Kiem.dung("la ngang dau thi sang o ben", xaTam(a) == 1 && a[1] == 64, Arrays.toString(a));

		Gia bien = new Gia();
		bien.san = CongMien.NUOC;
		Kiem.dung("toan bien: khong co cho", chon(bien) == null, "");
		Gia rong = new Gia();
		rong.san = CongMien.TRONG;
		Kiem.dung("khong co san: khong co cho", chon(rong) == null, "");

		List<int[]> thu = CongMien.diemThu(100, -200);
		Kiem.dung("cho thu: tam truoc, 17 cho khac nhau", thu.get(0)[0] == 100 && thu.get(0)[1] == -200 && thu.size() == 17
			&& thu.stream().map(Arrays::toString).distinct().count() == 17, thu.size());
		for (int r = 0; r <= 3; r++) {
			int k = r;
			List<int[]> v = CongMien.vong(r);
			var khac = new HashSet<String>();
			v.forEach(d -> khac.add(Arrays.toString(d)));
			Kiem.dung("vien vuong r=" + r, v.size() == (r == 0 ? 1 : 8 * r) && khac.size() == v.size()
				&& v.stream().allMatch(d -> Math.max(Math.abs(d[0]), Math.abs(d[1])) == k), v.size());
		}
	}

	/** Sàn và chỗ nguy ở độ sâu cho trước dưới chân; 0 là không có. Hộp dò càng sâu càng gồm cả các tầng trên. */
	private static boolean rot(int san, int nguy) {
		return CongMien.rotAnToan(d -> san > 0 && d >= san, d -> nguy > 0 && d >= nguy);
	}

	private static void choVe() {
		Kiem.dung("co san ngay duoi", rot(1, 0), "");
		Kiem.dung("san cach 3 khoi van nhan", rot(3, 0), "");
		Kiem.dung("san cach 4 khoi thi khong", !rot(4, 0) && !rot(0, 0), "");
		Kiem.dung("dung nham chan truoc san thi khong", !rot(3, 2), "");
		Kiem.dung("dung nham duoi san thi khong sao", rot(1, 2) && rot(2, 3), "");
	}

	private static void laBan() {
		String[] can = {"Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc"};
		int[][] d = {{0, -10}, {10, -10}, {10, 0}, {10, 10}, {0, 10}, {-10, 10}, {-10, 0}, {-10, -10}};
		for (int i = 0; i < 8; i++) Kiem.dung("huong " + i, TrangMien.huong(d[i][0], d[i][1]).equals(can[i]), TrangMien.huong(d[i][0], d[i][1]));
		Kiem.dung("lech nho van la Bac", TrangMien.huong(-20, -100).equals("Bắc") && TrangMien.huong(20, -100).equals("Bắc"), "");
		Kiem.dung("gan thi khong ghi huong", TrangMien.ta(10, 10).equals("ngay quanh đây"), TrangMien.ta(10, 10));
		Kiem.dung("xa thi ghi huong va khoang cach tron", TrangMien.ta(317, 0).equals("hướng Đông, khoảng 320 khối"), TrangMien.ta(317, 0));

		Kiem.dung("13 vung nhan dung", Vung.TAT.stream().allMatch(v -> TrangMien.vungCua("thapdem:" + v) == Vung.TAT.indexOf(v)) && Vung.TAT.size() == 13, Vung.TAT.size());
		Kiem.dung("quan xa goc khong tinh", TrangMien.vungCua("minecraft:desert") < 0 && TrangMien.vungCua("thapdem:khac") < 0, "");
		double[] xa2 = {100 * 100, 640 * 640};
		Kiem.dung("con vung xa hon vong thi do tiep", !TrangMien.du(xa2, 9, 64, 3000), "");
		Kiem.dung("moi vung trong tam vong thi dung", TrangMien.du(xa2, 10, 64, 3000), "");
		double[] thieu = {Double.POSITIVE_INFINITY};
		Kiem.dung("thieu vung: do toi het tam", !TrangMien.du(thieu, 46, 64, 3000) && TrangMien.du(thieu, 47, 64, 3000), "");
	}

	/** Trả sân: đồ và thú của người chơi được đưa ra, đồ của trận thì xoá, người thì không đụng. */
	private static void donSan() {
		Kiem.dung("don san: nguoi de yen", DanSan.di(true, false, false, false) == DanSan.Di.YEN && DanSan.di(true, true, true, true) == DanSan.Di.YEN, "");
		Kiem.dung("don san: do cua nguoi khong bao gio bi xoa", DanSan.di(false, false, true, true) == DanSan.Di.VE_CHU && DanSan.di(false, false, true, false) == DanSan.Di.VE_SINH, "");
		Kiem.dung("don san: quai va do cua quai thi xoa", DanSan.di(false, true, true, true) == DanSan.Di.XOA && DanSan.di(false, false, false, true) == DanSan.Di.XOA, "");
		Kiem.dung("don san: nhan the cua tran", java.util.stream.Stream.of("dq2raid", "dqboss.thuy_than", "dq2.cd.vat", DanSan.DO_QUAI).allMatch(t -> DanSan.cuaTran(java.util.Set.of("khac", t))), "");
		Kiem.dung("don san: the khac khong phai cua tran", !DanSan.cuaTran(java.util.Set.of()) && !DanSan.cuaTran(java.util.Set.of("dq2.doan", "thu_cung")), "");
	}

	private static void soNho() {
		var c = new CongMien.Cho("minecraft:the_nether", -12.5, 71.0625, 3000000.5, -179.5f, 12f);
		Kiem.dung("nho cho: ghi roi doc lai y nguyen", c.equals(CongMien.Cho.doc(c.ma())), c.ma());
		Kiem.dung("chuoi trong hay hong thi bo", CongMien.Cho.doc("") == null && CongMien.Cho.doc("a;b;c;d;e;f") == null && CongMien.Cho.doc("a;1;2;3") == null, "");
		Kiem.dung("so khong huu han thi bo", CongMien.Cho.doc("a;NaN;2;3;4;5") == null && CongMien.Cho.doc("a;1;Infinity;3;4;5") == null, "");
		Kiem.dung("chieu tam", CongMien.tamThoi("mcendgame:x") && CongMien.tamThoi("thapdem:san") && !CongMien.tamThoi("thapdem:mien")
			&& !CongMien.tamThoi("minecraft:overworld"), "");
		String ma = "a".repeat(60);
		String dai = CongMien.khoaBoss(ma);
		Kiem.dung("khoa boss dai: giong ben ghi, khong qua 48 ky tu", dai.length() <= 48 && dai.equals(Mon2.khoa("boss2." + ma))
			&& !dai.equals(CongMien.khoaBoss(ma + "b")), dai);
		Kiem.dung("khoa boss ngan giu nguyen", CongMien.khoaBoss("thuy_than").equals("boss2.thuy_than"), CongMien.khoaBoss("thuy_than"));
		Kiem.dung("tam mien khong nham bien hay bai trieu", !CongMien.datLien("thapdem:bien_sau") && !CongMien.datLien("thapdem:bai_trieu")
			&& Vung.TAT.stream().filter(v -> CongMien.datLien("thapdem:" + v)).count() == 11, "");
	}

	private static void khoi() {
		Kiem.moGame();
		Object[][] ds = {{Blocks.AIR, CongMien.TRONG}, {Blocks.SHORT_GRASS, CongMien.TRONG}, {Blocks.SNOW, CongMien.TRONG}, {Blocks.STONE, CongMien.SAN},
			{Blocks.OAK_SLAB, CongMien.SAN}, {Blocks.WATER, CongMien.NUOC}, {Blocks.KELP, CongMien.NUOC}, {Blocks.LAVA, CongMien.NGUY}, {Blocks.FIRE, CongMien.NGUY},
			{Blocks.MAGMA_BLOCK, CongMien.NGUY}, {Blocks.CACTUS, CongMien.NGUY}, {Blocks.POWDER_SNOW, CongMien.NGUY}, {Blocks.OAK_LEAVES, CongMien.LA}};
		for (Object[] o : ds) {
			var k = ((net.minecraft.world.level.block.Block) o[0]).defaultBlockState();
			Kiem.dung("loai khoi " + o[0], CongMien.loai(k) == (int) o[1], CongMien.loai(k));
		}
	}
}
