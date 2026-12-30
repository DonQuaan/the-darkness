package dq2congtrinh;

import chung.Kiem;
import dq2nen.Kho2;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Phần thuần của bài the-gioi-2 và số đo tick mà ChiMuc dùng để hoãn lần tìm. */
public class ThuThuan {
	public static void main(String[] a) throws ReflectiveOperationException {
		Kiem.moKho();
		Kiem.moGame();
		chiaThuong();
		ngoaiCua();
		doTick();
		truongNoiBo();
		Kiem.xong();
	}

	private static void chiaThuong() {
		Kiem.dung("9 x 1 dung", Thu2B.phanDung(9, 9, 1) && !Thu2B.phanDung(8, 9, 1) && !Thu2B.phanDung(10, 9, 1), "");
		Kiem.dung("3 x 1.2 = 3 hoac 4", Thu2B.phanDung(3, 3, 1.2) && Thu2B.phanDung(4, 3, 1.2) && !Thu2B.phanDung(5, 3, 1.2) && !Thu2B.phanDung(2, 3, 1.2), "");
	}

	private static void ngoaiCua() {
		BoundingBox h = new BoundingBox(100, 60, 200, 134, 92, 234);
		for (Vec3 c : List.of(new Vec3(117.5, 61, 234.5), new Vec3(117.5, 61, 200.5), new Vec3(100.5, 61, 217.5), new Vec3(134.5, 61, 217.5))) {
			Vec3 v = Thu2B.ngoaiCua(h, c, 10);
			Kiem.dung("ra dung 10 khoi", Math.abs(ViecCT.xa(h, v) - 10) < 1e-6, v + " xa " + ViecCT.xa(h, v));
		}
		Kiem.gan("sang 0", Thu2B.doSang(0, 0.25), 0.25, 1e-9);
		Kiem.gan("sang 15", Thu2B.doSang(15, 0.25), 1, 1e-9);
		Kiem.gan("sang 12 nen 0", Thu2B.doSang(12, 0), 0.5, 1e-9);
		Kiem.dung("gio", Thu2B.gio(-1).equals("ngay -1 tick 23999"), Thu2B.gio(-1));
	}

	private static double chay(double tu, int daDo, int them, double ms) {
		double x = tu;
		for (int i = 1; i <= them; i++) x = ChiMuc.trungBinh(x, daDo + i, ms);
		return x;
	}

	private static void doTick() {
		Kiem.gan("so do dau tien la chinh no", ChiMuc.trungBinh(0, 1, 12), 12, 1e-9);
		Kiem.gan("chua du cua so thi la trung binh cong", ChiMuc.trungBinh(ChiMuc.trungBinh(0, 1, 10), 2, 20), 15, 1e-9);
		double deu = chay(0, 0, 500, 20);
		Kiem.gan("tick deu 20 ms", deu, 20, 1e-9);
		double nang = chay(deu, 500, 200, 60);
		Kiem.dung("nang 60 ms trong 10 giay thi hoan tim", !ChiMuc.duocTim(null, 5, nang), nang);
		double nhe = chay(nang, 700, 200, 20);
		Kiem.dung("nhe lai 10 giay thi tim duoc", ChiMuc.duocTim(null, 5, nhe), nhe);
		double giat = ChiMuc.trungBinh(deu, 501, 500);
		Kiem.dung("mot tick giat nua giay khong chan viec tim", ChiMuc.duocTim(null, 5, giat), giat);
	}

	/** Bài trong game đọc các bảng này bằng tên. */
	private static void truongNoiBo() throws ReflectiveOperationException {
		for (String[] x : new String[][] {{"ViecCT", "PHIEN"}, {"ChiMuc", "TIM_LUC"}, {"ChiMuc", "VUA_TIM"}, {"ChiMuc", "TRONG"}, {"TrangMien", "XONG"}})
			Kiem.dung("truong " + x[1], Map.class.isAssignableFrom(Class.forName("dq2congtrinh." + x[0], false, ThuThuan.class.getClassLoader()).getDeclaredField(x[1]).getType()), x[0]);
		for (String ma : List.of("o01_3", "o01_4", "o01_5", "o01_6")) Kiem.dung("co " + ma, Kho2.mot("congtrinh", ma) != null, ma);
		Kiem.dung("giuong co phan dau va chan", Blocks.BED.pick(DyeColor.RED).defaultBlockState().hasProperty(AbstractBedBlock.PART), "");
	}
}
