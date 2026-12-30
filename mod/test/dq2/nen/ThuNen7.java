package dq2nen;

import chung.Kiem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Trả khối tạm trong lúc có lệnh cấm đặt khối: boss chết là đúng lúc ấy. Phần thuần của sổ khối tạm. */
public class ThuNen7 {
	/** Gán trong main: sổ khối phải mở trước. */
	private static BlockState TRONG, DA;
	/** Ô đang thử, và lệnh cấm của trò chơi giả: như ba LevelMixin, chỉ cho qua khi sổ đang tự trả. */
	private static BlockState o;
	private static boolean cam;

	private static boolean dat(BlockState s) {
		if (cam && !KhoiTam.dangTra()) return false;
		if (o == s) return false; // game cũng báo false khi ô không đổi
		o = s;
		return true;
	}

	private static KhoiTam.Ket tra(BlockState moi, BlockState cu, Predicate<BlockState> dat) {
		return KhoiTam.traO(moi, cu, () -> o, dat);
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		TRONG = Blocks.AIR.defaultBlockState();
		DA = Blocks.STONE_BRICKS.defaultBlockState();
		o = DA;
		cam = true;
		Kiem.dung("lenh cam van chan moi lan dat khac", !dat(TRONG) && o == DA, o);
		Kiem.dung("boss chet giua luc cam: o ve nhu cu", tra(DA, TRONG, ThuNen7::dat) == KhoiTam.Ket.XONG && o == TRONG, o);
		Kiem.dung("tra xong thi lenh cam lai co hieu luc", !KhoiTam.dangTra() && !dat(DA), KhoiTam.dangTra());

		o = DA;
		Kiem.dung("bi chan that thi giu o de thu lai", tra(DA, TRONG, s -> false) == KhoiTam.Ket.LAI && o == DA, o);
		Kiem.dung("lan sau het bi chan thi tra duoc", tra(DA, TRONG, ThuNen7::dat) == KhoiTam.Ket.XONG && o == TRONG, o);

		o = Blocks.CHEST.defaultBlockState();
		boolean[] goi = {false};
		Kiem.dung("nguoi choi da doi o: de nguyen, khong dat gi", tra(DA, TRONG, s -> goi[0] = true) == KhoiTam.Ket.BO && !goi[0] && o.is(Blocks.CHEST), o);

		BlockState tuyet = Blocks.SNOW.defaultBlockState();
		o = tuyet;
		Kiem.dung("o von da la khoi cu: game bao false van la xong", tra(tuyet.setValue(SnowLayerBlock.LAYERS, 3), tuyet, ThuNen7::dat) == KhoiTam.Ket.XONG, o);

		o = DA;
		Kiem.nem("dat khoi nem loi thi bao ra", () -> tra(DA, TRONG, s -> { throw new IllegalStateException("chunk hong"); }));
		Kiem.dung("nem loi giua chung van tat co", !KhoiTam.dangTra() && !dat(TRONG), KhoiTam.dangTra());

		boolean[] khac = {true}, minh = {false};
		tra(DA, TRONG, s -> {
			minh[0] = KhoiTam.dangTra();
			Thread t = new Thread(() -> khac[0] = KhoiTam.dangTra());
			t.start();
			try {
				t.join();
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
			return true;
		});
		Kiem.dung("co chi bat voi luong dang tra", minh[0] && !khac[0], khac[0]);
		boolean[] long_ = {false};
		tra(DA, TRONG, s -> {
			KhoiTam.traO(DA, TRONG, () -> DA, x -> true);
			return long_[0] = KhoiTam.dangTra();
		});
		Kiem.dung("tra long trong tra: xong lan trong thi co cua lan ngoai con", long_[0] && !KhoiTam.dangTra(), long_[0]);

		int tong = 0, truoc = 0;
		boolean tang = true;
		for (int i = 1; i < KhoiTam.THU_TRA; i++) {
			tang &= KhoiTam.choLai(i) >= truoc && KhoiTam.choLai(i) >= 10 && KhoiTam.choLai(i) <= 600;
			tong += truoc = KhoiTam.choLai(i);
		}
		Kiem.dung("cac lan thu lai gian dan", tang && KhoiTam.choLai(1) == 10 && KhoiTam.choLai(2) == 20, truoc);
		Kiem.dung("het tran lan thu sau mot toi ba phut", tong >= 1200 && tong <= 3600, tong + " tick");
		Kiem.dung("so lan lon khong tran so", KhoiTam.choLai(1000) == 600, KhoiTam.choLai(1000));

		Path src = Path.of(System.getProperty("dq2.res")).resolve("../../src").normalize();
		for (String f : List.of("dqraid/mixin/LevelMixin.java", "dqmay/mixin/LevelMixin.java", "quantri/mixin/VungBaoVeLevelMixin.java")) {
			String s = Files.readString(src.resolve(f)).replaceAll("\\s+", " ");
			Kiem.dung(f + ": cho khoi tam qua ngay dau ham dat, ham pha giu nguyen", s.matches(".*\\$dat\\([^{]*\\{ if \\(KhoiTam\\.dangTra\\(\\)\\) return;.*") && s.split("dangTra", -1).length == 2, f);
		}
		Kiem.xong();
	}
}
