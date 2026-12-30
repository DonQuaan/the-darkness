package dqboss;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.NguyenLieu;
import dq2nen.Qua2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import dqchung.SuKien;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Phần thưởng và hồ sơ khi một boss dữ liệu bị hạ. Người đủ công đang thoát hoặc đang chờ hồi sinh thì ghi vào sổ thế giới "boss_goi",
 * trả khi họ có mặt và còn sống: hồ sơ chỉ ghi được cho người đang chơi, còn đồ đưa cho người đã chết thì mất khi hồi sinh.
 */
final class DlThuong {
	private static final String SO = "boss_goi";
	private static final double TI_LE_DOC_BAN = 0.25;
	private static final int CHAC_DOC_BAN = 6;

	private DlThuong() {}

	static void dangKy() {
		Nhip2.moi(100, DlThuong::traNo);
	}

	/** Boss ma vừa ngã ở cho trong thế giới w. trongRaid: ghi hồ sơ, phát sự kiện và trao Vật Chứng lần đầu; phần thưởng khác do bên gọi lo. */
	static void baoHa(String ma, Set<UUID> duCong, boolean trongRaid, ServerLevel w, Vec3 cho) {
		MinecraftServer s = w.getServer();
		JsonObject tep = Kho2.mot("boss", ma);
		if (tep == null) return;
		Set<UUID> lanDau = new LinkedHashSet<>();
		for (UUID u : duCong) {
			ServerPlayer p = s.getPlayerList().getPlayer(u);
			if (p == null || !p.isAlive()) {
				ghiNo(u, ma, !trongRaid);
				continue;
			}
			try {
				if (nhan(p, ma, tep, !trongRaid)) lanDau.add(u);
			} catch (RuntimeException | LinkageError e) {
				Khoi2.LOG.error("[2.0] khong trao duoc thuong boss {} cho {}", ma, u, e);
			}
		}
		SuKien.bossHa(ma, Set.copyOf(duCong), lanDau, trongRaid, w, cho);
	}

	/**
	 * Ghi hồ sơ và trao quà cho một người đang chơi; trả true khi đây là lần đầu người ấy hạ con này. Không coThuong (trận của raid, cơ chế, thử lửa)
	 * thì chỉ còn Vật Chứng của lần đầu: hồ sơ đã ghi là hạ rồi, không trao ở đây thì người ấy mất hẳn Vật Chứng của con này.
	 */
	private static boolean nhan(ServerPlayer p, String ma, JsonObject tep, boolean coThuong) {
		String khoa = Mon2.khoa("boss2." + ma);
		boolean lanDau = HoSo.docSo(p, khoa) == 0;
		HoSo.congSo(p, khoa, 1);
		HoSo.congSo(p, "boss2.hang." + hang(Json2.chu(tep, "hang", "B")), 1);
		String ten = Json2.chu(tep, "ten", ma);
		chia(thuongCua(tep, coThuong), NguyenLieu.heSo(p), lanDau, p.getRandom()::nextDouble)
			.forEach((nl, so) -> Qua2.trao(p.level().getServer(), p.getUUID(), "nl:" + nl, 1, (int) Math.min(Integer.MAX_VALUE, so), ten));
		if (coThuong) Mon2.thuTrao(p, "boss", ma, TI_LE_DOC_BAN, CHAC_DOC_BAN, ten);
		return lanDau;
	}

	/** Hạng boss thành đuôi khoá hồ sơ: b, a hoặc s; chữ lạ tính là b. */
	static String hang(String hang) {
		String h = hang == null ? "" : hang.toLowerCase(Locale.ROOT);
		return h.equals("a") || h.equals("s") ? h : "b";
	}

	/** Nguyên liệu gốc của một lần hạ: trận không trao quà thì không có gì ngoài Vật Chứng mà chia() tự thêm. */
	static Map<String, Double> thuongCua(JsonObject tep, boolean coThuong) {
		return coThuong ? docThuong(tep) : Map.of();
	}

	/** Mục "thuong" của tệp boss: mã nguyên liệu và số gốc. Mục không phải số dương thì bỏ. */
	static Map<String, Double> docThuong(JsonObject tep) {
		Map<String, Double> ra = new LinkedHashMap<>();
		if (!(tep.get("thuong") instanceof JsonObject t)) return ra;
		for (Map.Entry<String, JsonElement> e : t.entrySet()) {
			if (!e.getValue().isJsonPrimitive() || !e.getValue().getAsJsonPrimitive().isNumber()) continue;
			double so = e.getValue().getAsDouble();
			if (so > 0) ra.put(e.getKey(), so);
		}
		return ra;
	}

	/** Số thực nhận: số gốc nhân hệ số, phần lẻ thành xác suất; lần đầu thêm một Vật Chứng (không nhân). rut cho số trong [0, 1). */
	static Map<String, Long> chia(Map<String, Double> thuong, double heSo, boolean lanDau, DoubleSupplier rut) {
		Map<String, Long> ra = new LinkedHashMap<>();
		thuong.forEach((ma, so) -> {
			long n = NguyenLieu.lamTron(so * heSo, rut.getAsDouble());
			if (n > 0) ra.put(ma, n);
		});
		if (lanDau) ra.merge("vat_chung", 1L, Long::sum);
		return ra;
	}

	// ---------- Nợ ----------
	private static void ghiNo(UUID ai, String ma, boolean coThuong) {
		JsonObject so = SoTG.so(SO);
		if (!so.has(ai.toString())) so.add(ai.toString(), new JsonArray());
		JsonObject o = new JsonObject();
		o.addProperty("ma", ma);
		o.addProperty("thuong", coThuong);
		so.getAsJsonArray(ai.toString()).add(o);
		SoTG.ghi(SO);
	}

	private static void traNo(MinecraftServer s) {
		JsonObject so = SoTG.so(SO);
		if (so.isEmpty()) return;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (!p.isAlive()) continue;
			// gỡ khỏi sổ trước khi trả: lỗi giữa chừng thì mất một phần, không bao giờ trả hai lần
			if (!(so.remove(p.getUUID().toString()) instanceof JsonArray no)) continue;
			SoTG.ghi(SO);
			for (JsonElement e : no) {
				try {
					JsonObject o = e.getAsJsonObject();
					String ma = o.get("ma").getAsString();
					JsonObject tep = Kho2.mot("boss", ma);
					if (tep != null) nhan(p, ma, tep, o.get("thuong").getAsBoolean());
				} catch (RuntimeException | LinkageError x) {
					Khoi2.LOG.error("[2.0] khong tra duoc no thuong boss cho {}: {}", p.getUUID(), e, x);
				}
			}
		}
	}
}
