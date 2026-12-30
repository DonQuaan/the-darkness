package dq2nen;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Mười ba vùng của 2.0: ở thapdem:mien là mã quần xã, ở ba chiều gốc thì suy ra theo bảng KIEN-TRUC 6.3. Dùng chung cho quái, cơ chế, thiên tai. */
public final class Vung {
	/** Khối tag và mã quần xã gốc hỏi theo thứ tự; vùng đầu tiên khớp là vùng chính. */
	public static final List<String> TAT = List.of("bai_trieu", "bien_sau", "long_dat", "nether", "nui_bang", "phe_tich", "rung_dam", "sa_mac", "san_chuong",
		"the_end", "bau_troi", "co_may", "nghia_dia");

	private Vung() {}

	/** Vùng tại chỗ này, luôn trả một mã trong TAT. Rẻ (một lần đọc quần xã), gọi mỗi giây mỗi người được. */
	public static String cua(ServerLevel w, BlockPos o) {
		String bio = w.getBiome(o).unwrapKey().map(k -> k.identifier().toString()).orElse("");
		return theo(w.dimension().identifier().toString(), bio, o.getY(), w.canSeeSky(o), w.isDarkOutside());
	}

	public static String ten(String ma) {
		return switch (ma) {
			case "bai_trieu" -> "Bãi Triều";
			case "bien_sau" -> "Biển Sâu";
			case "long_dat" -> "Lòng Đất";
			case "nether" -> "Hoả Ngục";
			case "nui_bang" -> "Núi Băng";
			case "rung_dam" -> "Rừng Đầm";
			case "sa_mac" -> "Sa Mạc";
			case "san_chuong" -> "Sân Chuông";
			case "the_end" -> "Hư Vô";
			case "bau_troi" -> "Bầu Trời";
			case "co_may" -> "Cỗ Máy";
			case "nghia_dia" -> "Nghĩa Địa";
			default -> "Phế Tích";
		};
	}

	/** Phần thuần: chiều, mã quần xã ("minecraft:desert"), độ cao, có thấy trời, trời tối. */
	public static String theo(String chieu, String bio, int y, boolean thayTroi, boolean dem) {
		if (bio.startsWith("thapdem:")) {
			String v = bio.substring(8);
			if (TAT.contains(v)) return v;
		}
		if (chieu.equals("thapdem:san")) return "san_chuong"; // sân đấu dùng chung quần xã thapdem:san, không phải một vùng
		if (chieu.equals("minecraft:the_nether")) return "nether";
		if (chieu.equals("minecraft:the_end")) return "the_end";
		if (y < 40 && !thayTroi) return "long_dat";
		String b = bio.substring(bio.indexOf(':') + 1);
		if (thayTroi && y > 110 && co(b, "windswept", "peaks")) return "bau_troi";
		if (co(b, "ocean")) return "bien_sau";
		if (co(b, "beach", "shore", "river")) return "bai_trieu";
		if (co(b, "snowy", "frozen", "ice", "grove", "slopes", "peaks", "taiga") && !b.equals("mangrove_swamp")) return "nui_bang";
		if (co(b, "desert", "badlands")) return "sa_mac";
		if (co(b, "dark_forest", "pale_garden")) return dem ? "nghia_dia" : "rung_dam";
		if (co(b, "swamp", "jungle", "forest")) return "rung_dam";
		if (co(b, "plains") && dem) return "nghia_dia";
		return "phe_tich";
	}

	private static boolean co(String b, String... ds) {
		for (String d : ds) if (b.contains(d)) return true;
		return false;
	}
}
