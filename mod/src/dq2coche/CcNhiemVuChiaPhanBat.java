package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Nhiệm vụ chia phần: thắp hai ngọn đèn ở hai nơi cách xa. Có bạn thì mỗi người buộc lo một ngọn và nhanh gấp ba; một mình thì làm lần lượt. */
public final class CcNhiemVuChiaPhanBat implements CoChe {
	@Override public void mo(KhungCoChe k) {
		k.moiNguoi(20, p -> nhip(k, p));
		k.trang("minecraft:lantern", (p, man) -> TrangChiaPhan.ve(k, p, man), (p, nut) -> { TrangChiaPhan.bam(k, p, nut); k.moTrang(p); });
	}

	static String chieu(ServerPlayer p) { return p.level().dimension().identifier().toString(); }

	private static boolean oDo(MinecraftServer s, String ai, String noi) {
		ServerPlayer q = s.getPlayerList().getPlayer(UUID.fromString(ai));
		return q != null && chieu(q).equals(noi);
	}

	private static void nhip(KhungCoChe k, ServerPlayer p) {
		JsonObject so = k.soTheGioi();
		String chu = LuatChiaPhan.viecCua(so, p.getStringUUID());
		if (chu.isEmpty() || Guc.dangGuc(p)) return;
		JsonObject v = so.getAsJsonObject(chu);
		String noi = v.get("chieu").getAsString();
		if (!noi.equals(chieu(p))) return;
		MinecraftServer s = p.level().getServer();
		// chỉ chia phần khi cả hai đang ở đúng chiều; bạn vắng hay đi chiều khác thì người còn lại thắp được cả hai
		boolean doi = v.has("ban") && oDo(s, chu, noi) && oDo(s, v.get("ban").getAsString(), noi);
		int can = k.nguyen("giay", 60), cach = k.nguyen("cach", 48);
		String chiDuong = "";
		double gan = Double.MAX_VALUE;
		for (int i = 0; i < 2; i++) {
			int[] d = LuatChiaPhan.diem(v.get("x").getAsInt(), v.get("z").getAsInt(), v.get("huong").getAsInt(), cach, i);
			double dx = d[0] + 0.5 - p.getX(), dz = d[1] + 0.5 - p.getZ(), xa = Math.sqrt(dx * dx + dz * dz);
			int da = v.get(LuatChiaPhan.NUA[i]).getAsInt();
			// gửi riêng cho người làm việc, bản ép xa để thấy cột sáng từ quá 32 khối
			if (xa <= 64) p.level().sendParticles(p, ParticleTypes.END_ROD, true, false, d[0] + 0.5, p.getY() + 1.5, d[1] + 0.5, 8, 0.15, 1.2, 0.15, 0.01);
			if (da >= can) continue;
			int toc = LuatChiaPhan.toc(doi, v, i, p.getStringUUID());
			if (xa > k.so("tam", 5)) {
				if (toc > 0 && xa < gan) {
					gan = xa;
					chiDuong = "Đèn " + LuatChiaPhan.TEN[i] + " ở x " + d[0] + ", z " + d[1] + ", còn " + (int) xa + " khối.";
				}
				continue;
			}
			if (toc == 0) {
				int[] kia = LuatChiaPhan.diem(v.get("x").getAsInt(), v.get("z").getAsInt(), v.get("huong").getAsInt(), cach, 1 - i);
				k.nhanh(p, v.get(LuatChiaPhan.NUA[1 - i]).getAsInt() >= can ? "Phần của bạn đã xong, ngọn này chờ bạn đồng hành thắp."
					: "Ngọn này phần của bạn đồng hành, bạn lo ngọn ở x " + kia[0] + ", z " + kia[1] + ".", ChatFormatting.YELLOW);
				return;
			}
			if (doi) v.addProperty("ai_" + LuatChiaPhan.NUA[i], p.getStringUUID());
			if (!chu.equals(p.getStringUUID())) v.addProperty("ban_gop", true);
			v.addProperty(LuatChiaPhan.NUA[i], Math.min(can, da + toc));
			k.ghi();
			k.nhanh(p, "Đang thắp đèn " + LuatChiaPhan.TEN[i] + ": " + Math.min(can, da + toc) * 100 / can + "%", ChatFormatting.GOLD);
			if (v.get("a").getAsInt() >= can && v.get("b").getAsInt() >= can) xong(k, s, so, chu);
			return;
		}
		if (!chiDuong.isEmpty()) k.nhanh(p, chiDuong, ChatFormatting.AQUA);
	}

	private static void xong(KhungCoChe k, MinecraftServer s, JsonObject so, String chu) {
		JsonObject v = so.remove(chu).getAsJsonObject();
		k.ghi();
		for (String u : LuatChiaPhan.duocThuong(chu, v)) {
			ServerPlayer q = s.getPlayerList().getPlayer(UUID.fromString(u));
			if (q != null) HoSo.congSo(q, k.khoa("xong"), 1);
			if (q != null && k.tranGio(q, "thuong", 1, k.nguyen("tran_gio", 3)) == 0) Chu.chat(q, "Hai ngọn đèn đã sáng. Giờ chơi này bạn đã nhận đủ thưởng.", ChatFormatting.YELLOW);
			else {
				Qua2.trao(s, UUID.fromString(u), "nl:dong_an", 1, k.nguyen("thuong_dong_an", 3), k.ten());
				Qua2.trao(s, UUID.fromString(u), "nl:tro_canh", 1, k.nguyen("thuong_tro_canh", 20), k.ten());
			}
		}
	}

}

/** Trang nhiệm vụ trong Sổ Thắp Đêm: nhận, vào làm cùng, chuyển sang làm một mình, bỏ. */
final class TrangChiaPhan {
	static void ve(KhungCoChe k, ServerPlayer p, Man man) {
		JsonObject so = k.soTheGioi();
		String chu = LuatChiaPhan.viecCua(so, p.getStringUUID());
		man.them(Khoi.dong("Thắp hai ngọn đèn ở hai nơi cách xa nhau bằng cách đứng cạnh từng cột sáng. Có bạn làm cùng thì mỗi người lo một ngọn, nhanh gấp ba. Làm một mình thì đi lần lượt. Bạn đã xong " + HoSo.docSo(p, k.khoa("xong")) + " việc."));
		if (chu.isEmpty()) {
			man.nut("nhan", "Nhận việc ở đây");
			p.level().getServer().getPlayerList().getPlayers().stream().filter(q -> q != p && so.has(q.getStringUUID()) && !so.getAsJsonObject(q.getStringUUID()).has("ban")).limit(6)
				.forEach(q -> man.them(Khoi.muc(q.getScoreboardName() + " đang cần người thắp nửa còn lại.").nut("vao:" + q.getStringUUID(), "Làm cùng")));
			return;
		}
		JsonObject v = so.getAsJsonObject(chu);
		int can = k.nguyen("giay", 60);
		if (!v.get("chieu").getAsString().equals(CcNhiemVuChiaPhanBat.chieu(p))) man.them(Khoi.dong("Hai ngọn đèn ở chiều khác. Quay về chiều đã nhận việc mới thắp được.").mau("yellow"));
		for (int i = 0; i < 2; i++) {
			int[] d = LuatChiaPhan.diem(v.get("x").getAsInt(), v.get("z").getAsInt(), v.get("huong").getAsInt(), k.nguyen("cach", 48), i);
			man.them(Khoi.thanh("Đèn " + LuatChiaPhan.TEN[i] + " (x " + d[0] + ", z " + d[1] + ")", (double) v.get(LuatChiaPhan.NUA[i]).getAsInt() / can));
		}
		man.them(Khoi.dong(v.has("ban") ? "Đang làm hai người." : "Đang làm một mình, bạn bè có thể vào làm cùng từ trang này.").mau("gray"));
		if (v.has("ban") && chu.equals(p.getStringUUID())) man.nut("tach", "Làm tiếp một mình");
		man.nut("thoi", chu.equals(p.getStringUUID()) ? "Bỏ việc" : "Thôi làm cùng");
	}

	static void bam(KhungCoChe k, ServerPlayer p, String nut) {
		JsonObject so = k.soTheGioi();
		String toi = p.getStringUUID(), chu = LuatChiaPhan.viecCua(so, toi);
		if (nut.equals("nhan") && chu.isEmpty()) so.add(toi, LuatChiaPhan.moi(p.getBlockX(), p.getBlockZ(), p.getRandom().nextInt(2), CcNhiemVuChiaPhanBat.chieu(p)));
		else if (nut.startsWith("vao:") && chu.isEmpty() && so.has(nut.substring(4)) && !so.getAsJsonObject(nut.substring(4)).has("ban")) {
			LuatChiaPhan.vao(so.getAsJsonObject(nut.substring(4)), toi);
			ServerPlayer c = p.level().getServer().getPlayerList().getPlayer(UUID.fromString(nut.substring(4)));
			if (c != null) Chu.chat(c, p.getScoreboardName() + " vào thắp đèn cùng bạn, mỗi người lo một ngọn. Muốn đi riêng thì mở trang nhiệm vụ.", ChatFormatting.GREEN);
		} else if (nut.equals("tach") && chu.equals(toi)) LuatChiaPhan.tach(so.getAsJsonObject(toi));
		else if (nut.equals("thoi") && chu.equals(toi)) so.remove(toi);
		else if (nut.equals("thoi") && !chu.isEmpty()) LuatChiaPhan.roi(so.getAsJsonObject(chu));
		else return;
		k.ghi();
	}
}

/** Phần tính: {uuid chủ việc: {x, z, huong, chieu, a, b, ban?, ban_gop?, ai_a?, ai_b?, cu?}}. a, b là tiến độ hai ngọn đèn. */
final class LuatChiaPhan {
	static final String[] NUA = {"a", "b"}, TEN = {"thứ nhất", "thứ hai"};

	/** Việc người này đang làm: việc của mình trước, rồi việc đang làm cùng; rỗng khi không có. */
	static String viecCua(JsonObject so, String ai) {
		return so.has(ai) ? ai : so.entrySet().stream().filter(e -> e.getValue().getAsJsonObject().has("ban") && e.getValue().getAsJsonObject().get("ban").getAsString().equals(ai)).map(Map.Entry::getKey).findFirst().orElse("");
	}

	/** Hai ngọn nằm đối nhau qua chỗ nhận việc, mỗi ngọn cách cach khối; huong 0 theo trục x, 1 theo trục z. */
	static int[] diem(int x, int z, int huong, int cach, int nua) {
		int d = nua == 0 ? cach : -cach;
		return huong == 0 ? new int[] {x + d, z} : new int[] {x, z + d};
	}

	/** Một mình: 1 nhịp mỗi giây, ngọn nào cũng được. Hai người: 3 nhịp, nhưng mỗi người chỉ được một ngọn (0 = ngọn của người kia). */
	static int toc(boolean doi, JsonObject v, int nua, String toi) {
		if (!doi) return 1;
		String nay = "ai_" + NUA[nua], kia = "ai_" + NUA[1 - nua];
		return v.has(nay) && !v.get(nay).getAsString().equals(toi) || v.has(kia) && v.get(kia).getAsString().equals(toi) ? 0 : 3;
	}

	static JsonObject moi(int x, int z, int huong, String chieu) {
		JsonObject v = new JsonObject();
		v.addProperty("x", x);
		v.addProperty("z", z);
		v.addProperty("huong", huong);
		v.addProperty("chieu", chieu);
		v.addProperty("a", 0);
		v.addProperty("b", 0);
		return v;
	}

	/** Vào làm cùng: chia phần lại từ đầu, tiến độ đã có giữ nguyên. */
	static void vao(JsonObject v, String ban) {
		roi(v);
		v.addProperty("ban", ban);
	}

	/** Chủ việc đi riêng: bạn đã góp công vẫn giữ phần thưởng (ghi ở "cu"). */
	static void tach(JsonObject v) {
		String cu = v.has("ban") && v.has("ban_gop") ? v.get("ban").getAsString() : "";
		roi(v);
		if (!cu.isEmpty()) v.addProperty("cu", cu);
	}

	/** Chủ việc, bạn làm cùng đã góp công, và người đã góp trước khi bị tách; mỗi người một lần. */
	static Set<String> duocThuong(String chu, JsonObject v) {
		Set<String> ra = new LinkedHashSet<>(List.of(chu));
		if (v.has("ban") && v.has("ban_gop")) ra.add(v.get("ban").getAsString());
		if (v.has("cu")) ra.add(v.get("cu").getAsString());
		return ra;
	}

	static void roi(JsonObject v) {
		for (String x : new String[] {"ban", "ban_gop", "ai_a", "ai_b"}) v.remove(x);
	}
}
