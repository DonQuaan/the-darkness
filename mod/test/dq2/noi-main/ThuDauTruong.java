package dq2raid;

import chung.Kiem;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Raid 2.0 nhận ra người đang đứng trong đấu trường của raid cũ: cùng một vùng với dqraid.DauTruong.trongVung. */
public class ThuDauTruong {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		BlockPos tam = new BlockPos(1000, 70, -2000);
		Vec3 giua = new Vec3(1000.5, 71, -1999.5);
		Kiem.dung("giua san, be cua, khan dai deu la trong dau truong", MoiVao.trongDauTruong(giua, tam) && MoiVao.trongDauTruong(giua.add(26, 0, 0), tam) && MoiVao.trongDauTruong(giua.add(0, 6, -34), tam), "0, 26, 34 khoi");
		Kiem.dung("ngoai cong nam va ngoai goc cheo thi khong", !MoiVao.trongDauTruong(giua.add(0, 3, 37), tam) && !MoiVao.trongDauTruong(giua.add(30, 0, 30), tam), "37 khoi, goc 30 x 30");
		Kiem.dung("ham duoi san, bay tren cao thi khong", !MoiVao.trongDauTruong(giua.add(0, -5, 0), tam) && !MoiVao.trongDauTruong(giua.add(0, 60, 0), tam), "-5, +60");
		khopRaidCu(tam);
		Kiem.xong();
	}

	/** Hai số chép sang MoiVao phải theo bản vẽ thật; đấu trường đổi cỡ thì bài này báo. */
	private static void khopRaidCu(BlockPos tam) throws Exception {
		Class<?> v = Class.forName("dqraid.BanVe");
		int r = so(v, "R"), cao = so(v, "CAO");
		Kiem.gan("ban kinh khop ban ve", MoiVao.RONG_DAU_TRUONG, r + 0.5, 0);
		Kiem.gan("chieu cao khop ban ve", MoiVao.CAO_DAU_TRUONG, cao + 4, 0);
		Method cach = v.getDeclaredMethod("cach", double.class, double.class);
		cach.setAccessible(true);
		int lech = 0;
		for (double x = -40; x <= 40; x += 0.75) for (double z = -40; z <= 40; z += 0.75) {
			boolean cu = (double) cach.invoke(null, x, z) <= r + 0.5;
			if (cu != MoiVao.trongDauTruong(new Vec3(tam.getX() + 0.5 + x, tam.getY() + 1, tam.getZ() + 0.5 + z), tam)) lech++;
		}
		Kiem.dung("moi diem quanh san deu cung cau tra loi voi raid cu", lech == 0, lech + " diem lech");
	}

	private static int so(Class<?> c, String ten) throws Exception {
		Field f = c.getDeclaredField(ten);
		f.setAccessible(true);
		return f.getInt(null);
	}
}
