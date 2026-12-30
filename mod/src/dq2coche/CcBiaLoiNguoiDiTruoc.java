package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dq2nen.*;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

/** Bia lời người đi trước: trong công trình dựng được tấm bia ghép từ hai mảnh câu; người đến sau thấy đốm sáng và đọc được lời. */
public final class CcBiaLoiNguoiDiTruoc implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int tran = k.nguyen("tran_gio", 3);
		double doc = k.so("tam_doc", 6), thay = k.so("tam_thay", 24);
		k.moiNguoi(40, p -> {
			// đốm sáng thấy từ xa để còn biết đường lại gần, lời thì tới sát mới đọc; hạt chỉ gửi cho chính người này
			for (JsonObject b : LoiBia.quanh(GhiSo.mang(k, "bia"), chieu(p), p.getX(), p.getY(), p.getZ(), thay))
				p.level().sendParticles(p, ParticleTypes.END_ROD, false, false, b.get("x").getAsInt() + 0.5, b.get("y").getAsInt() + 1.2, b.get("z").getAsInt() + 0.5, 6, 0.1, 0.3, 0.1, 0.01);
			for (JsonObject b : LoiBia.quanh(GhiSo.mang(k, "bia"), chieu(p), p.getX(), p.getY(), p.getZ(), doc))
				if (k.<Set<Long>>nho(p, "thay", HashSet::new).add(b.get("id").getAsLong()))
					Chu.chat(p, LoiBia.loi(b) + (b.get("ai").getAsString().equals(p.getUUID().toString()) ? "" : " (Cảm ơn ở trang " + k.ten() + ".)"), ChatFormatting.AQUA);
		});
		k.trang("minecraft:oak_sign", (p, man) -> ve(k, p, man, tran), (p, nut) -> {
			int[] chon = k.nho(p, "chon", () -> new int[2]);
			if (nut.matches("[ab]:[0-7]")) chon[nut.charAt(0) - 'a'] = nut.charAt(2) - '0';
			else if (nut.equals("dung")) dung(k, p, LoiBia.cau(chon[0], chon[1]), tran);
			else if (nut.matches("cam:\\d{1,12}")) camOn(k, p, Long.parseLong(nut.substring(4)));
			k.moTrang(p);
		});
	}

	private static void ve(KhungCoChe k, ServerPlayer p, Man man, int tran) {
		String toi = p.getUUID().toString(), noi = noi(p);
		int duoc = 0;
		man.them(Khoi.dong("Đứng trong một công trình, chọn hai mảnh câu rồi dựng bia ngay chỗ bạn đứng. Ai đi ngang sẽ thấy đốm sáng và đọc được lời. Mỗi giờ chơi dựng tối đa " + tran + " bia."));
		for (JsonElement e : GhiSo.mang(k, "bia")) {
			JsonObject b = e.getAsJsonObject();
			boolean cuaToi = b.get("ai").getAsString().equals(toi);
			if (cuaToi) duoc += b.getAsJsonArray("camOn").size();
			if (!b.get("noi").getAsString().equals(noi)) continue;
			Khoi muc = Khoi.muc(LoiBia.loi(b));
			if (!cuaToi && !b.getAsJsonArray("camOn").contains(new JsonPrimitive(toi))) muc.nut("cam:" + b.get("id").getAsLong(), "Cảm ơn");
			man.them(muc);
		}
		man.them(Khoi.dong("Bia của bạn đã được cảm ơn " + duoc + " lần.").mau("gold"));
		if (noi == null) {
			man.them(Khoi.dong("Bạn chưa đứng trong công trình nào.").mau("gray"));
			return;
		}
		int[] chon = k.nho(p, "chon", () -> new int[2]);
		Khoi a = Khoi.the("Mở lời"), b = Khoi.the("Nói về");
		for (int i = 0; i < LoiBia.DAU.length; i++) a.nut("a:" + i, LoiBia.DAU[i]);
		for (int i = 0; i < LoiBia.DUOI.length; i++) b.nut("b:" + i, LoiBia.DUOI[i]);
		man.them(a).them(b).them(Khoi.dong("Lời đang soạn: " + LoiBia.cau(chon[0], chon[1])).mau("green")).nut("dung", "Dựng bia ở đây");
	}

	private static void dung(KhungCoChe k, ServerPlayer p, String cau, int tran) {
		String noi = noi(p);
		if (noi == null || cau.isEmpty() || Guc.dangGuc(p) || !k.hoi(p, "dung", 100)) return;
		if (k.tranGio(p, "bia", 1, tran) == 0) {
			Chu.chat(p, "Giờ chơi này bạn đã dựng đủ bia rồi.", ChatFormatting.YELLOW);
			return;
		}
		BlockPos o = p.blockPosition();
		JsonObject b = GhiSo.doi("id", GhiSo.soMoi(k), "noi", noi, "chieu", chieu(p), "x", o.getX(), "y", o.getY(), "z", o.getZ(), "ai", p.getUUID(), "ten", p.getScoreboardName(), "cau", cau, "camOn", new JsonArray());
		LoiBia.them(GhiSo.mang(k, "bia"), b, k.nguyen("moi_noi", 6), k.nguyen("tong", 300));
		k.ghi();
		k.<Set<Long>>nho(p, "thay", HashSet::new).add(b.get("id").getAsLong()); // người dựng vừa đọc rồi, khỏi đọc lại ngay
		Chu.chat(p, "Bia đã dựng. " + LoiBia.loi(b), ChatFormatting.GREEN);
	}

	private static void camOn(KhungCoChe k, ServerPlayer p, long id) {
		JsonPrimitive toi = new JsonPrimitive(p.getUUID().toString());
		for (JsonElement e : GhiSo.mang(k, "bia")) {
			JsonObject b = e.getAsJsonObject();
			if (b.get("id").getAsLong() != id || b.get("ai").getAsString().equals(toi.getAsString()) || b.getAsJsonArray("camOn").contains(toi)) continue;
			b.getAsJsonArray("camOn").add(toi);
			k.ghi();
			ServerPlayer chu = GhiSo.nguoi(p, b.get("ai").getAsString());
			if (chu != null) Chu.chat(chu, p.getScoreboardName() + " cảm ơn tấm bia bạn để lại.", ChatFormatting.GOLD);
		}
	}

	private static String chieu(ServerPlayer p) { return p.level().dimension().identifier().toString(); }

	/** Khoá riêng của công trình đang đứng trong (chỉ đọc chunk đã nạp), null khi đứng ngoài. */
	private static String noi(ServerPlayer p) {
		ServerLevel w = p.level();
		BlockPos o = p.blockPosition();
		if (!w.isLoaded(o)) return null;
		var sm = w.structureManager();
		for (var e : sm.getAllStructuresAt(o).entrySet()) for (long goc : e.getValue()) {
			var c = w.getChunkSource().getChunkNow(ChunkPos.getX(goc), ChunkPos.getZ(goc));
			var s = c == null ? null : c.getStartForStructure(e.getKey());
			if (s != null && sm.structureHasPieceAt(o, s)) return chieu(p) + "@" + goc;
		}
		return null;
	}
}

/** Phần tính của bia, không đụng game. */
final class LoiBia {
	static final String[] DAU = {"Coi chừng", "Phía trước có", "Hãy tìm", "Cẩn thận với", "Ở đây từng có", "Nhớ để ý"};
	static final String[] DUOI = {"quái núp trong góc tối", "rương giấu sau tường", "vực sâu và dung nham", "lối đi tắt bên hông", "bẫy nằm dưới sàn", "chỗ nghỉ chân an toàn", "cơ quan bí mật", "đồ đáng lấy"};

	static String loi(JsonObject b) { return "Bia của " + b.get("ten").getAsString() + ": " + b.get("cau").getAsString(); }

	/** Câu ghép từ mảnh đầu a và mảnh sau b; rỗng khi ngoài danh sách. */
	static String cau(int a, int b) { return a < 0 || b < 0 || a >= DAU.length || b >= DUOI.length ? "" : DAU[a] + " " + DUOI[b] + "."; }

	/** Thêm bia: thay tấm cũ của cùng người ở cùng nơi; nơi đã đủ moiNoi hay cả sổ đủ tong thì bỏ tấm cũ nhất. */
	static void them(JsonArray ds, JsonObject moi, int moiNoi, int tong) {
		String noi = moi.get("noi").getAsString();
		ds.asList().removeIf(e -> e.getAsJsonObject().get("noi").getAsString().equals(noi) && e.getAsJsonObject().get("ai").equals(moi.get("ai")));
		long du = ds.asList().stream().filter(e -> e.getAsJsonObject().get("noi").getAsString().equals(noi)).count() - moiNoi + 1;
		for (int i = 0; du > 0 && i < ds.size(); i++) if (ds.get(i).getAsJsonObject().get("noi").getAsString().equals(noi)) {
			ds.remove(i--);
			du--;
		}
		while (ds.size() >= tong && !ds.isEmpty()) ds.remove(0);
		ds.add(moi);
	}

	/** Mọi bia cùng chiều trong tầm. */
	static List<JsonObject> quanh(JsonArray ds, String chieu, double x, double y, double z, double tam) {
		return ds.asList().stream().map(JsonElement::getAsJsonObject).filter(b -> {
			double a = b.get("x").getAsInt() + 0.5 - x, c = b.get("y").getAsInt() - y, d = b.get("z").getAsInt() + 0.5 - z;
			return b.get("chieu").getAsString().equals(chieu) && a * a + c * c + d * d <= tam * tam;
		}).toList();
	}
}

/** Đồ ghi sổ thế giới dùng chung cho bốn cơ chế của gói này. */
final class GhiSo {
	static JsonArray mang(KhungCoChe k, String ten) {
		if (!k.soTheGioi().has(ten)) k.soTheGioi().add(ten, new JsonArray());
		return k.soTheGioi().getAsJsonArray(ten);
	}

	/** Số thứ tự tăng dần trong sổ của cơ chế. */
	static long soMoi(KhungCoChe k) {
		long n = k.soTheGioi().has("dem") ? k.soTheGioi().get("dem").getAsLong() + 1 : 1;
		k.soTheGioi().addProperty("dem", n);
		return n;
	}

	/** Đối tượng JSON từ các cặp tên, giá trị. */
	static JsonObject doi(Object... cap) {
		JsonObject o = new JsonObject();
		for (int i = 0; i + 1 < cap.length; i += 2) {
			String ten = (String) cap[i];
			if (cap[i + 1] instanceof Number n) o.addProperty(ten, n);
			else if (cap[i + 1] instanceof Boolean b) o.addProperty(ten, b);
			else if (cap[i + 1] instanceof JsonElement e) o.add(ten, e);
			else o.addProperty(ten, String.valueOf(cap[i + 1]));
		}
		return o;
	}

	/** Người đang chơi theo chuỗi mã; null khi mã hỏng hoặc đã thoát. */
	static ServerPlayer nguoi(ServerPlayer p, String id) {
		return id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}") ? p.level().getServer().getPlayerList().getPlayer(java.util.UUID.fromString(id)) : null;
	}
}
