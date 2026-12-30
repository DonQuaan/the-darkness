package dq2quai;

import chung.Kiem;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** Con đang bị khoá không nhảy giậm vào người, không lẻn hay đứng rình; đòn vồ tại chỗ vẫn giữ. */
public class ThuNetNhayNoKhoa {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		nhay();
		rinh();
		Kiem.xong();
	}

	private static void nhay() throws Exception {
		Net.Con khoa = con(true);
		new NetNhayCao().nhip(khoa, 100);
		Kiem.dung("nhảy cao: bị khoá thì không mở cú giậm, không tính hồi", khoa.nho[0] == 0, khoa.nho[0]);
		Net.Con thuong = con(false);
		Kiem.nem("đối chứng: không khoá thì đi tiếp tới chỗ đụng thế giới", () -> new NetNhayCao().nhip(thuong, 100));
	}

	private static void rinh() {
		double xa = NetRinhSau.TOI + 3, sat = NetRinhSau.VOI - 1;
		Kiem.dung("bị nhìn, còn xa thì đứng rình", NetRinhSau.viec(false, xa, false) == NetRinhSau.DUNG, "");
		Kiem.dung("bị nhìn mà áp mặt thì để thân đánh", NetRinhSau.viec(false, sat, false) == NetRinhSau.THOI, "");
		Kiem.dung("sau lưng, còn xa thì lẻn tới", NetRinhSau.viec(true, xa, false) == NetRinhSau.LEN, "");
		Kiem.dung("sau lưng, đủ gần thì vồ", NetRinhSau.viec(true, sat, false) == NetRinhSau.VO, "");
		boolean yen = true;
		for (double kc = 0; kc <= 24; kc += 0.25) for (boolean lung : new boolean[] {true, false}) {
			int v = NetRinhSau.viec(lung, kc, true);
			yen &= v == NetRinhSau.THOI || v == NetRinhSau.VO && lung && kc <= NetRinhSau.VOI;
		}
		Kiem.dung("bị khoá thì không đứng rình, không lẻn ở cự ly nào", yen, "");
		Kiem.dung("bị khoá mà người quay lưng ngay cạnh thì vẫn vồ", NetRinhSau.viec(true, sat, true) == NetRinhSau.VO, "");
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
