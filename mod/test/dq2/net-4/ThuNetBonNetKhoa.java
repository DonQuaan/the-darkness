package dq2quai;

import chung.Kiem;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** Con đang bị khoá không lấy đà lao vào người. */
public class ThuNetBonNetKhoa {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Net.Con khoa = con(true);
		new NetLaoToi().nhip(khoa, 100);
		Kiem.dung("lao tới: bị khoá thì không mở cú lao, không tính hồi", khoa.nho[0] == 0 && khoa.nho[1] == 0, khoa.nho[0] + " " + khoa.nho[1]);
		Net.Con thuong = con(false);
		Kiem.nem("đối chứng: không khoá thì đi tiếp tới chỗ đụng thế giới", () -> new NetLaoToi().nhip(thuong, 100));
		Kiem.xong();
	}

	/** Thân rỗng chỉ có bộ chọn mục tiêu: đụng tới thứ khác là lỗi. */
	private static Net.Con con(boolean khoa) throws Exception {
		var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		Zombie m = (Zombie) ((sun.misc.Unsafe) f.get(null)).allocateInstance(Zombie.class);
		SoQuai.CHON_MUC.set(m, new GoalSelector());
		if (khoa) SoQuai.khoaNham(m, true);
		return new Net.Con(m, "x", null, null);
	}
}
