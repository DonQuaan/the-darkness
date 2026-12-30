package dq2coche;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/** Huy hội: hội có tên, màu, cờ và kho nguyên liệu chung; hội lên cấp nhờ hạ quái, hạ boss, thắng raid cùng nhau. */
public final class CcHuyHoi implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		k.haQuai((p, e, s) -> {
			JsonObject g = SoHoi.cua(k.soTheGioi(), p.getStringUUID());
			if (g == null || !CcXuongGiaCongTheoGio.laDich(e)) return;
			boolean cung = p.level().players().stream().anyMatch(q -> q != p && g.getAsJsonObject("tv").has(q.getStringUUID()) && q.distanceToSqr(p) <= 256);
			cong(k, p, g, cung ? 2 : 1, "ha", k.nguyen("tran_ha", 120));
		});
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> chung(k, s, duCong, k.nguyen("diem_boss", 20)));
		k.raidThang((s, ai) -> chung(k, s, ai, k.nguyen("diem_raid", 40)));
		LenhChoi.dang("huyhoi", (p, a) -> datTen(k, p, String.join(" ", a)), k::bat);
		k.trang("minecraft:white_banner", (p, man) -> TrangHoi.ve(k, p, man), (p, nut) -> { TrangHoi.bam(k, p, nut); k.moTrang(p); });
	}

	private static void chung(KhungCoChe k, MinecraftServer s, Set<UUID> ai, int moi) {
		Map<String, List<ServerPlayer>> theo = new HashMap<>();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (ai.contains(p.getUUID())) theo.computeIfAbsent(SoHoi.hoiCua(k.soTheGioi(), p.getStringUUID()), x -> new ArrayList<>()).add(p);
		// mỗi người góp mặt mang về phần mình và tính vào trần của chính mình, không dồn cả hội vào trần một người
		theo.forEach((id, ds) -> {
			if (!id.isEmpty()) for (ServerPlayer p : ds) cong(k, p, SoHoi.ds(k.soTheGioi()).getAsJsonObject(id), SoHoi.diemChung(moi, ds.size()) / ds.size(), "boss", k.nguyen("tran_boss", 200));
		});
	}

	private static void cong(KhungCoChe k, ServerPlayer p, JsonObject g, int diem, String loai, int tran) {
		long moi = g.get("diem").getAsLong() + k.tranGio(p, loai, diem, tran);
		int cu = g.get("cap").getAsInt(), cap = Math.max(cu, SoHoi.cap(moi, k.nguyen("moc", 100), k.nguyen("cap_toi_da", 8)));
		g.addProperty("diem", moi);
		g.addProperty("cap", cap);
		k.ghi();
		if (cap > cu) for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) if (g.getAsJsonObject("tv").has(q.getStringUUID()))
			Chu.chat(q, "Hội " + SoHoi.khongHoi(g.get("ten").getAsString()) + " lên cấp " + cap + ": kho chung chứa được nhiều hơn.", ChatFormatting.GOLD);
	}

	/** /huyhoi và nút lập hội: chưa có hội thì lập, hội trưởng thì đổi tên. */
	static void datTen(KhungCoChe k, ServerPlayer p, String chu) {
		JsonObject so = k.soTheGioi(), g = SoHoi.cua(so, p.getStringUUID());
		String ten = SoHoi.tenHopLe(chu);
		if (g != null && !g.get("chu").getAsString().equals(p.getStringUUID())) Chu.chat(p, "Chỉ hội trưởng đổi được tên hội.", ChatFormatting.YELLOW);
		else if (ten.isEmpty() || SoHoi.trungTen(so, ten)) Chu.chat(p, "Gõ /huyhoi <tên hội>: dài 3 tới 24 chữ hoặc số, chưa hội nào dùng.", ChatFormatting.YELLOW);
		else {
			if (g == null) SoHoi.lap(so, ten, p.getStringUUID(), p.getScoreboardName()); else g.addProperty("ten", ten);
			k.ghi();
			Chu.chat(p, "Hội của bạn mang tên " + ten + ". Mời bạn bè trong trang Huy hội.", ChatFormatting.GREEN);
		}
	}
}

/** Trang Huy hội trong Sổ Thắp Đêm: xem, mời, gửi rút kho, chọn màu và cờ. Không tin mã nút: mọi điều kiện kiểm lại. */
final class TrangHoi {
	private static final String[] MAU = {"gold", "red", "green", "aqua", "blue", "light_purple", "yellow", "white"}, TEN_MAU = {"Vàng cam", "Đỏ", "Xanh lá", "Xanh trời", "Xanh dương", "Tím", "Vàng", "Trắng"};

	static void ve(KhungCoChe k, ServerPlayer p, Man man) {
		JsonObject so = k.soTheGioi(), g = SoHoi.cua(so, p.getStringUUID());
		if (g == null) {
			JsonObject loiMoi = SoHoi.ds(so).getAsJsonObject(moi(k, p)[0]);
			man.them(Khoi.dong("Bạn chưa vào hội. Lập hội mới (tự đặt tên bằng /huyhoi <tên hội>) hoặc nhờ một hội trưởng mời.")).nut("lap", "Lập hội mới");
			if (loiMoi != null) man.them(Khoi.the("Lời mời vào hội " + SoHoi.khongHoi(loiMoi.get("ten").getAsString())).nut("nhan", "Vào hội"));
			return;
		}
		JsonObject kho = g.getAsJsonObject("kho");
		int cap = g.get("cap").getAsInt(), suc = k.nguyen("suc_chua", 100) * cap, lo = k.nguyen("moi_lan", 10);
		long diem = g.get("diem").getAsLong(), dich = (long) k.nguyen("moc", 100) * cap * (cap + 1) / 2;
		man.them(Khoi.the("Hội " + SoHoi.khongHoi(g.get("ten").getAsString())).mau(MAU[g.get("mau").getAsInt()]).mon("minecraft:white_banner"));
		man.them(cap >= k.nguyen("cap_toi_da", 8) ? Khoi.dong("Cấp " + cap + " (cao nhất), " + diem + " điểm.") : Khoi.thanh("Cấp " + cap + ", " + diem + "/" + dich + " điểm", (double) diem / dich));
		man.them(Khoi.dong("Hạ quái được 1 điểm, đứng gần đồng hội được 2; cùng nhau hạ boss hay thắng raid được nhiều hơn."));
		man.them(Khoi.dong("Thành viên: " + String.join(", ", g.getAsJsonObject("tv").entrySet().stream().map(e -> e.getValue().getAsString()).toList())));
		for (String v : SoHoi.VAT) {
			long trong = kho.has(v) ? kho.get(v).getAsLong() : 0, co = NguyenLieu.co(p, v);
			if (trong + co > 0) man.them(Khoi.muc(NguyenLieu.ten(v) + ": kho " + trong + "/" + suc + ", bạn có " + co).nut("gui:" + v, "Gửi " + lo).nut("rut:" + v, "Rút " + lo));
		}
		if (g.get("chu").getAsString().equals(p.getStringUUID())) {
			// người đứng gần nhất lên đầu, để đông người vẫn mời được đúng người
			List<ServerPlayer> ranh = p.level().getServer().getPlayerList().getPlayers().stream().filter(q -> SoHoi.hoiCua(so, q.getStringUUID()).isEmpty())
				.sorted(Comparator.comparingDouble(q -> q.level() == p.level() ? q.distanceToSqr(p) : Double.MAX_VALUE)).limit(4).toList();
			Khoi mau = Khoi.the("Màu hội (đổi tên: /huyhoi <tên mới>)"), ban = Khoi.the(ranh.isEmpty() ? "Mời vào hội: chưa có ai đang chơi mà chưa vào hội." : "Mời vào hội (đứng gần người muốn mời)");
			for (int i = 0; i < MAU.length; i++) mau.nut("mau:" + i, TEN_MAU[i]);
			for (ServerPlayer q : ranh) ban.nut("moi:" + q.getStringUUID(), q.getScoreboardName());
			man.them(mau).them(ban).nut("co", "Lấy cờ đang cầm làm cờ hội");
			Khoi ra = Khoi.the("Mời ra khỏi hội (bấm hai lần)");
			g.getAsJsonObject("tv").entrySet().stream().filter(e -> !e.getKey().equals(p.getStringUUID())).forEach(e -> ra.nut("ra:" + e.getKey(), e.getValue().getAsString()));
			if (g.getAsJsonObject("tv").size() > 1) man.them(ra);
		}
		if (g.has("co")) man.nut("in", "In cờ hội lên cờ trơn đang cầm");
		man.nut("roi", "Rời hội");
	}

	static void bam(KhungCoChe k, ServerPlayer p, String nut) {
		String toi = p.getStringUUID(), sau = nut.substring(nut.indexOf(':') + 1);
		JsonObject so = k.soTheGioi(), g = SoHoi.cua(so, toi);
		if (g == null) {
			JsonObject h = SoHoi.ds(so).getAsJsonObject(moi(k, p)[0]);
			if (nut.equals("lap")) CcHuyHoi.datTen(k, p, p.getScoreboardName());
			else if (nut.equals("nhan") && h != null && h.getAsJsonObject("tv").size() < k.nguyen("toi_da", 12)) {
				h.getAsJsonObject("tv").addProperty(toi, p.getScoreboardName());
				moi(k, p)[0] = "";
			}
			else if (nut.equals("nhan")) Chu.chat(p, "Hội đã đủ người hoặc lời mời không còn.", ChatFormatting.YELLOW);
			k.ghi();
			return;
		}
		boolean truong = g.get("chu").getAsString().equals(toi), vat = List.of(SoHoi.VAT).contains(sau);
		JsonObject kho = g.getAsJsonObject("kho");
		long trong = vat && kho.has(sau) ? kho.get(sau).getAsLong() : 0, lo = k.nguyen("moi_lan", 10);
		if (nut.startsWith("gui:") && vat) {
			long n = SoHoi.chuyen(lo, NguyenLieu.co(p, sau), (long) k.nguyen("suc_chua", 100) * g.get("cap").getAsInt() - trong);
			if (n > 0 && NguyenLieu.tru(p, Map.of(sau, n))) kho.addProperty(sau, trong + n);
		} else if (nut.startsWith("rut:") && trong > 0) {
			int n = k.tranGio(p, "rut", (int) Math.min(lo, trong), k.nguyen("tran_rut", 50));
			kho.addProperty(sau, trong - n);
			NguyenLieu.cong(p, sau, n);
			if (n == 0) Chu.chat(p, "Giờ chơi này bạn đã rút đủ mức.", ChatFormatting.YELLOW);
		} else if (truong && nut.matches("mau:[0-7]")) g.addProperty("mau", Integer.parseInt(sau));
		else if (truong && nut.startsWith("moi:")) for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) {
			if (!q.getStringUUID().equals(sau) || !SoHoi.hoiCua(so, sau).isEmpty() || !k.hoi(p, "moi", 100)) continue;
			moi(k, q)[0] = SoHoi.hoiCua(so, toi);
			Chu.chat(q, p.getScoreboardName() + " mời bạn vào hội " + SoHoi.khongHoi(g.get("ten").getAsString()) + ". Mở trang Huy hội trong Sổ Thắp Đêm để nhận.", ChatFormatting.GOLD);
			Chu.chat(p, "Đã gửi lời mời tới " + q.getScoreboardName() + ".", ChatFormatting.GREEN);
		} else if (truong && nut.startsWith("ra:") && !sau.equals(toi) && g.getAsJsonObject("tv").has(sau)) {
			String ten = g.getAsJsonObject("tv").get(sau).getAsString();
			String[] cho = k.nho(p, "ra", () -> new String[] {""});
			boolean chac = !k.hoi(p, "ra", 200) && cho[0].equals(sau);
			cho[0] = chac ? "" : sau;
			if (!chac) Chu.chat(p, "Bấm tên " + ten + " lần nữa trong mười giây để mời ra khỏi hội.", ChatFormatting.YELLOW);
			else {
				SoHoi.roi(so, SoHoi.hoiCua(so, toi), sau);
				Chu.chat(p, ten + " không còn trong hội.", ChatFormatting.YELLOW);
				for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) if (q.getStringUUID().equals(sau)) Chu.chat(q, "Hội trưởng đã mời bạn ra khỏi hội.", ChatFormatting.YELLOW);
			}
		} else if (truong && nut.equals("co") || nut.equals("in") && g.has("co")) co(p, g, nut.equals("co"));
		else if (nut.equals("roi") && k.hoi(p, "roi", 200)) Chu.chat(p, "Bấm Rời hội lần nữa trong mười giây để rời thật. Người cuối cùng rời thì hội giải tán.", ChatFormatting.YELLOW);
		else if (nut.equals("roi")) {
			boolean tan = SoHoi.roi(so, SoHoi.hoiCua(so, toi), toi);
			if (tan) kho.entrySet().forEach(e -> NguyenLieu.cong(p, e.getKey(), e.getValue().getAsLong()));
			Chu.chat(p, tan ? "Hội đã giải tán, đồ trong kho chung về lại với bạn." : "Bạn đã rời hội.", ChatFormatting.YELLOW);
		}
		k.ghi();
	}

	/** Lời mời đang chờ của người này (mã hội), nhớ tạm tới khi thoát. */
	private static String[] moi(KhungCoChe k, ServerPlayer p) { return k.nho(p, "moi", () -> new String[] {""}); }

	private static void co(ServerPlayer p, JsonObject g, boolean lay) {
		ItemStack s = p.getMainHandItem();
		var ops = p.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		ItemStack mau = lay ? s : ItemStack.CODEC.parse(ops, g.get("co")).result().orElse(ItemStack.EMPTY);
		// in chỉ lên cờ trơn cùng màu nền, khác nền thì ra một lá cờ khác hẳn cờ hội
		boolean duoc = s.getItem() instanceof BannerItem && !mau.isEmpty() && (lay || s.getItem() == mau.getItem() && s.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty());
		if (duoc && lay) ItemStack.CODEC.encodeStart(ops, s.copyWithCount(1)).result().ifPresent(j -> g.add("co", j));
		else if (duoc) s.set(DataComponents.BANNER_PATTERNS, mau.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY));
		Chu.chat(p, duoc ? "Xong, cờ hội đã " + (lay ? "được chọn." : "in lên lá cờ.") : lay ? "Cầm lá cờ muốn chọn trên tay chính." : "Cầm trên tay chính một lá cờ trơn cùng màu nền với cờ hội rồi bấm lại.", duoc ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
	}
}

/** Sổ hội, phần thuần: {"dem": n, "hoi": {"h1": {ten, chu, mau, diem, cap, tv: {uuid: tên}, kho: {mã: số}, co?}}}. */
final class SoHoi {
	static final String[] VAT = {"tro_canh", "dong_an", "than_hon", "trang_su", "manh_thien_dang", "sap_rang_dong", "dau_dia_chi"};

	static JsonObject ds(JsonObject so) { if (!so.has("hoi")) so.add("hoi", new JsonObject()); return so.getAsJsonObject("hoi"); }
	static String hoiCua(JsonObject so, String ai) { return ds(so).entrySet().stream().filter(e -> e.getValue().getAsJsonObject().getAsJsonObject("tv").has(ai)).map(Map.Entry::getKey).findFirst().orElse(""); }
	static JsonObject cua(JsonObject so, String ai) { return ds(so).getAsJsonObject(hoiCua(so, ai)); }
	static boolean trungTen(JsonObject so, String ten) { return ds(so).entrySet().stream().anyMatch(e -> e.getValue().getAsJsonObject().get("ten").getAsString().equalsIgnoreCase(ten)); }
	static String tenHopLe(String chu) { String t = chu.strip().replaceAll("\\s+", " "); return t.length() >= 3 && t.length() <= 24 && t.matches("[\\p{L}\\p{M}\\p{N} _]+") ? t : ""; }
	/** Tên để ghép sau chữ "hội": bỏ chữ "Hội" người chơi đã tự gõ ở đầu để khỏi thành "Hội Hội". */
	static String khongHoi(String ten) { return ten.regionMatches(true, 0, "hội ", 0, 4) ? ten.substring(4) : ten; }
	/** Cấp n+1 cần mocDau * n * (n + 1) / 2 điểm. */
	static int cap(long diem, int mocDau, int toiDa) { int c = 1; while (c < toiDa && diem >= (long) mocDau * c * (c + 1) / 2) c++; return c; }
	/** Trận chung: một người được moi điểm, từ hai người trở lên được gấp rưỡi tính theo đầu người. */
	static int diemChung(int moi, int nguoi) { return nguoi < 2 ? moi : moi * nguoi * 3 / 2; }
	static long chuyen(long motLan, long coSan, long conCho) { return Math.max(0, Math.min(motLan, Math.min(coSan, conCho))); }

	static void lap(JsonObject so, String ten, String ai, String tenNguoi) {
		long dem = so.has("dem") ? so.get("dem").getAsLong() + 1 : 1;
		so.addProperty("dem", dem);
		JsonObject g = new JsonObject(), tv = new JsonObject();
		tv.addProperty(ai, tenNguoi);
		g.addProperty("ten", ten);
		g.addProperty("chu", ai);
		g.addProperty("mau", 0);
		g.addProperty("diem", 0);
		g.addProperty("cap", 1);
		g.add("tv", tv);
		g.add("kho", new JsonObject());
		ds(so).add("h" + dem, g);
	}

	/** Rời hội: hội trưởng đi thì người kế tiếp thay; true khi hội không còn ai và đã giải tán. */
	static boolean roi(JsonObject so, String id, String ai) {
		JsonObject g = ds(so).getAsJsonObject(id), tv = g.getAsJsonObject("tv");
		tv.remove(ai);
		if (tv.isEmpty()) ds(so).remove(id);
		else if (g.get("chu").getAsString().equals(ai)) g.addProperty("chu", tv.keySet().iterator().next());
		return tv.isEmpty();
	}
}
