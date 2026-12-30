package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.LenhChoi;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Hộp thư và gửi đồ: gửi món đang cầm kèm lời cho người đang vắng; thư nằm trong sổ thế giới tới khi người nhận về gần giường lấy. */
public final class CcHopThuVaGuiDo implements CoChe {
	/** Lời kèm thư: bỏ mã màu và ký tự điều khiển, gọn khoảng trắng, cắt còn tối đa dai ký tự. */
	static String loiGon(String tho, int dai) {
		String s = tho.replaceAll("§.?", "").replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").strip();
		if (s.length() <= dai) return s;
		return s.substring(0, dai > 0 && Character.isHighSurrogate(s.charAt(dai - 1)) ? dai - 1 : Math.max(0, dai));
	}

	/** Lý do không gửi được, rỗng là gửi được. */
	static String chan(boolean tuGui, boolean coGi, int dangCho, int toiDa) {
		if (tuGui) return "Không gửi thư cho chính mình được.";
		if (!coGi) return "Cầm món muốn gửi, hoặc gõ thêm lời nhắn.";
		return dangCho >= toiDa ? "Hộp thư của người ấy đã đầy, đợi họ lấy bớt." : "";
	}

	/** Đứng đủ gần giường: cùng chiều và cách không quá gan khối. */
	static boolean ganNha(boolean cungChieu, double cachBinhPhuong, double gan) {
		return cungChieu && cachBinhPhuong <= gan * gan;
	}

	/** Mã người mang tên này trong sổ tên; trùng tên thì lấy người gặp gần đây nhất; rỗng khi chưa gặp. */
	static String maTheoTen(JsonObject nguoi, String ten) {
		String ra = "";
		for (var e : nguoi.entrySet()) if (e.getValue().getAsString().equalsIgnoreCase(ten)) ra = e.getKey();
		return ra;
	}

	static String moTa(JsonObject thu, ItemStack s) {
		String loi = thu.get("loi").getAsString();
		return "Từ " + thu.get("tu").getAsString() + (s.isEmpty() ? "" : ": " + s.getCount() + " " + Mon2.ten(s)) + (loi.isEmpty() ? "" : ". Lời nhắn: “" + loi + "”");
	}

	@Override
	public void mo(KhungCoChe k) {
		k.vao(p -> {
			SoThu.ghiTen(k, p);
			int n = SoThu.hop(k, p.getStringUUID()).size();
			if (n > 0) Chu.chat(p, "Bạn có " + n + " thư đang chờ. Về gần giường rồi gõ /guithu để lấy.", ChatFormatting.GOLD);
		});
		LenhChoi.dang("guithu", (p, a) -> {
			SoThu.ghiTen(k, p);
			if (a.length == 0) k.moTrang(p);
			else SoThu.gui(k, p, SoThu.timId(k, p, a[0]), String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
		}, k::bat);
		k.trang("minecraft:chest", (p, man) -> {
			SoThu.ghiTen(k, p);
			JsonArray hop = SoThu.hop(k, p.getStringUUID());
			man.them(Khoi.dong("Gửi món đang cầm cho bạn bè, kể cả khi họ vắng. Muốn kèm lời thì gõ /guithu Tên lời nhắn, tay trống thì chỉ gửi lời. Thư để bao lâu cũng không mất."));
			man.them(Khoi.dong("Hộp thư của bạn: " + hop.size() + " thư đang chờ.").mau("gold"));
			for (int i = 0; i < Math.min(8, hop.size()); i++) man.them(Khoi.muc(moTa(hop.get(i).getAsJsonObject(), SoThu.doc(p, hop.get(i).getAsJsonObject()))));
			if (!hop.isEmpty() && SoThu.oNha(k, p)) man.nut("nhan", "Nhận thư");
			else if (!hop.isEmpty()) man.them(Khoi.dong("Về cách giường của bạn không quá " + k.nguyen("gan", 16) + " khối để nhận. Chưa có giường thì tới điểm hồi sinh chung.").mau("gray"));
			JsonObject nguoi = SoThu.muc(k, "nguoi");
			List<String> ai = new ArrayList<>(nguoi.keySet());
			ai.remove(p.getStringUUID());
			for (String id : ai.reversed().subList(0, Math.min(10, ai.size()))) man.them(Khoi.muc(nguoi.get(id).getAsString()).nut("gui:" + id, "Gửi đồ đang cầm"));
		}, (p, nut) -> {
			if (nut.equals("nhan")) SoThu.nhan(k, p);
			else if (nut.startsWith("gui:") && SoThu.muc(k, "nguoi").has(nut.substring(4))) SoThu.gui(k, p, nut.substring(4), "");
			k.moTrang(p);
		});
	}
}

/** Gửi, nhận và sổ thư của Hộp thư: sổ thế giới giữ "nguoi" (mã người, tên) và "thu" (mã người nhận, danh sách thư). */
final class SoThu {
	/** Đang gục, đã chết hay đang xem: không gửi không nhận. Nút của trang đi thẳng tới đây, không qua cửa lệnh. */
	private static boolean ban(ServerPlayer p) {
		if (p.isAlive() && !p.isSpectator() && !Guc.dangGuc(p)) return false;
		Chu.chat(p, "Lúc này bạn chưa dùng được hộp thư.", ChatFormatting.YELLOW);
		return true;
	}

	static void gui(KhungCoChe k, ServerPlayer p, String den, String loiTho) {
		if (ban(p)) return;
		ItemStack tay = p.getMainHandItem();
		String loi = CcHopThuVaGuiDo.loiGon(loiTho, k.nguyen("dai_loi", 80));
		String chan = den.isEmpty() ? "Chưa gặp ai tên như vậy ở thế giới này." : CcHopThuVaGuiDo.chan(den.equals(p.getStringUUID()), !tay.isEmpty() || !loi.isEmpty(), hop(k, den).size(), k.nguyen("toi_da_thu", 20));
		var dau = Mon2.dau(tay);
		String chu = dau == null ? "" : dau.getStringOr("chu", "");
		if (chan.isEmpty() && !chu.isEmpty() && !chu.equals(den)) chan = "Món này đã gắn với chủ, không gửi cho người khác được.";
		var mon = tay.isEmpty() ? null : ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), tay).result().orElse(null);
		// mở thử ngay: món đóng được mà mở không ra thì người nhận mất luôn
		if (chan.isEmpty() && !tay.isEmpty() && (mon == null || moMon(p, mon).getCount() != tay.getCount())) chan = "Món này không đóng gói gửi được.";
		if (chan.isEmpty() && k.tranGio(p, "gui", 1, k.nguyen("tran_gio", 10)) <= 0) chan = "Giờ chơi này bạn đã gửi đủ số thư, lát nữa gửi tiếp.";
		if (!chan.isEmpty()) {
			Chu.chat(p, chan, ChatFormatting.YELLOW);
			return;
		}
		JsonObject thu = new JsonObject();
		thu.addProperty("tu", p.getScoreboardName());
		thu.addProperty("loi", loi);
		if (mon != null) thu.add("mon", mon);
		hop(k, den).add(thu);
		k.ghi();
		if (mon != null) p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		Chu.chat(p, "Đã gửi thư.", ChatFormatting.GREEN);
		for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers())
			if (q.getStringUUID().equals(den)) Chu.chat(q, p.getScoreboardName() + " vừa gửi thư cho bạn. Về gần giường rồi gõ /guithu để lấy.", ChatFormatting.GOLD);
	}

	/** Lấy mọi thư còn chỗ chứa; thư chưa lấy được vẫn nằm nguyên trong sổ. */
	static void nhan(KhungCoChe k, ServerPlayer p) {
		if (ban(p) || !oNha(k, p)) return;
		List<String> bao = new ArrayList<>();
		JsonArray hop = hop(k, p.getStringUUID());
		for (var it = hop.iterator(); it.hasNext();) {
			JsonObject thu = it.next().getAsJsonObject();
			ItemStack s = doc(p, thu);
			if (thu.has("mon") && (s.isEmpty() || p.getInventory().getFreeSlot() < 0)) continue;
			bao.add(CcHopThuVaGuiDo.moTa(thu, s));
			if (!s.isEmpty()) p.getInventory().placeItemBackInInventory(s, Prediction.SERVER_ONLY);
			it.remove();
		}
		k.ghi();
		bao.forEach(d -> Chu.chat(p, d, ChatFormatting.GREEN));
		if (!hop.isEmpty()) Chu.chat(p, p.getInventory().getFreeSlot() < 0 ? "Còn " + hop.size() + " thư chưa lấy được, dọn thêm ô trong túi rồi nhận tiếp." : "Có " + hop.size() + " thư chứa món chưa mở được, thư vẫn được giữ. Hãy báo quản trị.", ChatFormatting.YELLOW);
	}

	static boolean oNha(KhungCoChe k, ServerPlayer p) {
		var c = p.getRespawnConfig();
		var d = c != null ? c.respawnData() : p.level().getServer().overworld().getRespawnData();
		return CcHopThuVaGuiDo.ganNha(d.dimension() == p.level().dimension(), d.pos().distSqr(p.blockPosition()), k.so("gan", 16));
	}

	static ItemStack doc(ServerPlayer p, JsonObject thu) { return thu.has("mon") ? moMon(p, thu.get("mon")) : ItemStack.EMPTY; }

	private static ItemStack moMon(ServerPlayer p, JsonElement mon) { return ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), mon).result().orElse(ItemStack.EMPTY); }

	/** Mã người theo tên: người đang chơi trước, rồi tới sổ tên; rỗng khi chưa gặp. */
	static String timId(KhungCoChe k, ServerPlayer p, String ten) {
		ServerPlayer q = p.level().getServer().getPlayerList().getPlayerByName(ten);
		return q != null ? q.getStringUUID() : CcHopThuVaGuiDo.maTheoTen(muc(k, "nguoi"), ten);
	}

	/** Sổ tên người đã gặp, người mới thấy nằm cuối; giữ tối đa 200. */
	static void ghiTen(KhungCoChe k, ServerPlayer p) {
		JsonObject ds = muc(k, "nguoi");
		ds.remove(p.getStringUUID());
		ds.addProperty(p.getStringUUID(), p.getScoreboardName());
		if (ds.size() > 200) ds.remove(ds.keySet().iterator().next());
		k.ghi();
	}

	static JsonObject muc(KhungCoChe k, String ten) {
		if (!k.soTheGioi().has(ten)) k.soTheGioi().add(ten, new JsonObject());
		return k.soTheGioi().getAsJsonObject(ten);
	}

	static JsonArray hop(KhungCoChe k, String id) {
		if (!muc(k, "thu").has(id)) muc(k, "thu").add(id, new JsonArray());
		return muc(k, "thu").getAsJsonArray(id);
	}
}
