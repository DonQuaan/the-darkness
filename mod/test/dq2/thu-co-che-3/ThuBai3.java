package dq2coche;

import chung.Kiem;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Những điều bài trong game co-che-3 dựa vào ở game và mod khác, soát được mà không mở game. */
public class ThuBai3 {
	public static void main(String[] a) throws Exception {
		Kiem.dung("Lootr goi ruong la lootr:chest", doc("assets/lootr/blockstates/chest.json") != null && doc("assets/lootr/blockstates/lootr_chest.json") == null, "");
		Class<?> ruong = lop("noobanidus.mods.lootr.common.block.entity.LootrChestBlockEntity"), goc = lop("net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity");
		Kiem.dung("ruong Lootr la loai ruong ma co che cong thuc ren nhan ra", goc.isAssignableFrom(ruong), ruong.getSuperclass());

		String guc = doc("data/hardcorerevival/tags/damage_type/bypasses_knockout.json"), game = doc("data/minecraft/tags/damage_type/bypasses_invulnerability.json");
		Kiem.dung("out_of_world giet duoc nguoi chua guc", guc != null && guc.contains("\"minecraft:out_of_world\""), guc);
		Kiem.dung("out_of_world giet duoc nguoi dang guc", game != null && game.contains("\"minecraft:out_of_world\""), game);

		// ba số lệch của lượt jar 2: mốc đo ở bậc 0, bảy ngày sau /dokho lên bậc 1 (đòn của quái x 1,04, đòn của người x 0,975)
		double quai = 1.04, nguoi = 0.975;
		Kiem.dung("ba so lech cua jar 2 khop voi mot bac kho theo ngay",
			gan(CcDaiNanTheoTuan.he(0, false, 1.08, 0.9) * quai, 0.936) && gan(CcDaiNanTheoTuan.he(1, true, 1.08, 0.9) * nguoi, 1.053) && gan(CcDaiNanTheoTuan.he(-1, true, 1.08, 0.9) * nguoi, 0.975), "0,936 1,053 0,975");
		Kiem.xong();
	}

	private static Class<?> lop(String ten) throws ClassNotFoundException {
		return Class.forName(ten, false, ThuBai3.class.getClassLoader());
	}

	/** Gộp mọi bản của một tệp dữ liệu: game và mod cùng góp vào một thẻ, thứ tự jar không được làm đổi kết quả. */
	private static String doc(String duong) throws Exception {
		StringBuilder ra = new StringBuilder();
		for (var u : List.copyOf(java.util.Collections.list(ThuBai3.class.getClassLoader().getResources(duong)))) {
			try (InputStream v = u.openStream()) {
				ra.append(new String(v.readAllBytes(), StandardCharsets.UTF_8)).append('\n');
			}
		}
		return ra.isEmpty() ? null : ra.toString();
	}

	private static boolean gan(double x, double y) {
		return Math.abs(x - y) < 0.0005;
	}
}
