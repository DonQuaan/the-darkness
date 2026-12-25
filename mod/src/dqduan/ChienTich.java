package dqduan;

import dqchung.CongTac;
import dqchung.SoDo;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;

/** Thanh Chiến tích: một trận tính một lần, theo ô đầu tiên đúng: thắng raid, boss nhóm chưa hạ, dìu bạn. */
final class ChienTich {
	private ChienTich() {}

	static void raid(Set<UUID> ai) {
		if (CongTac.bat("g2")) them("raid", "", ai);
	}

	static void boss(String ma, Set<UUID> duCong, Set<UUID> lanDau, boolean trongRaid) {
		// ai đã hạ boss nào: luôn ghi, thẻ Cùng nhau và màn Của tôi cần
		Set<String> daHa = So.d.daHa.computeIfAbsent(ma, k -> new LinkedHashSet<>());
		duCong.forEach(u -> daHa.add(u.toString()));
		lanDau.forEach(u -> daHa.add(u.toString()));
		So.doi = true;
		// boss trong raid: trận đó tính bằng chiến tích thắng raid; không ai đủ công (vd /kill) thì không tính
		if (!CongTac.bat("g2") || trongRaid || duCong.isEmpty()) return;
		if (!So.d.bossNhom.contains(ma)) {
			if (day()) return; // thanh đầy thì chưa đánh dấu: lần hạ đầu để dành cho chương sau
			So.d.bossNhom.add(ma);
			them("boss", ma, duCong);
		} else if (duCong.size() >= 2 && duCong.stream().anyMatch(lanDau::contains) && !lanDau.containsAll(duCong)) them("diu", ma, duCong);
	}

	private static boolean day() {
		return So.d.chienTich.size() >= So.mucChienTich();
	}

	private static void them(String loai, String ma, Set<UUID> ai) {
		if (day()) return;
		So.ChienTich c = new So.ChienTich();
		c.loai = loai;
		c.ma = ma;
		c.luc = System.currentTimeMillis();
		c.ai = new ArrayList<>(ai.stream().map(UUID::toString).toList());
		So.d.chienTich.add(c);
		So.doi = true;
		String chu = switch (loai) {
			case "raid" -> "Thắng một trận raid";
			case "boss" -> "Hạ được " + Viec.tenBoss(ma) + " lần đầu";
			default -> "Dìu bạn hạ " + Viec.tenBoss(ma);
		};
		SoDo.ghi("chienTich", null, Map.of("loai", loai, "ma", ma));
		So.ghiNhatKy(chu + ".");
		DqDuan.noi("⚔ " + chu + "! Thanh Chiến tích: " + So.d.chienTich.size() + "/" + So.mucChienTich() + ".", ChatFormatting.GOLD);
		So.kiemDay();
		Bang.doiChu();
	}
}
