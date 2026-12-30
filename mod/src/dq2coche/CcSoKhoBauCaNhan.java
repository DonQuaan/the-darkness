package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Sổ kho báu cá nhân: ngọc và thỏi rèn nằm trong hồ sơ thay vì trong túi; chuyển cho người đang chơi thì hai bên có biên nhận. */
public final class CcSoKhoBauCaNhan implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		k.trang("minecraft:emerald", (p, man) -> ve(k, p, man), (p, nut) -> {
			String[] x = nut.split(":"), den = den(k, p);
			boolean mon = x.length > 1 && KhoBau.chiSo(x[1]) >= 0;
			if (x.length == 2 && x[0].equals("cho")) den[0] = x[1];
			else if (nut.equals("ve")) den[0] = "";
			else if (!p.isAlive() || Guc.dangGuc(p)) Chu.nhanh(p, Guc.CHUA_DUNG, ChatFormatting.YELLOW); // đồ rút vào túi người đã chết là mất
			else if (mon && x.length == 2 && x[0].equals("gui") && k.hoi(p, "kho", 10)) gui(k, p, x[1]);
			else if (mon && x.length == 2 && x[0].equals("rut") && k.hoi(p, "kho", 10)) rutRa(k, p, x[1]);
			else if (mon && x.length == 3 && x[0].equals("c") && (x[2].equals("1") || x[2].equals("64")) && k.hoi(p, "kho", 10)) chuyen(k, p, GhiSo.nguoi(p, den[0]), x[1], Integer.parseInt(x[2]));
			k.moTrang(p);
		});
	}

	private static String[] den(KhungCoChe k, ServerPlayer p) { return k.nho(p, "den", () -> new String[] {""}); }

	private static void ve(KhungCoChe k, ServerPlayer p, Man man) {
		ServerPlayer chon = GhiSo.nguoi(p, den(k, p)[0]), den = chon == p ? null : chon;
		man.them(Khoi.dong(den == null ? "Gửi ngọc và thỏi rèn vào sổ cho đỡ chật túi, cần lúc nào rút lúc ấy. Món đã đổi tên hay có dấu riêng thì sổ không nhận."
			: "Đang chuyển cho " + den.getScoreboardName() + ". Cả hai cùng có biên nhận."));
		for (String[] m : KhoBau.MON) {
			long co = HoSo.docSo(p, k.khoa("sl." + m[0]));
			Khoi muc = Khoi.muc(m[1] + ": " + co).mon("minecraft:" + m[0]);
			if (den == null) man.them(muc.nut("gui:" + m[0], "Gửi hết").nut("rut:" + m[0], "Rút 64"));
			else if (co > 0) man.them(muc.nut("c:" + m[0] + ":1", "Chuyển 1").nut("c:" + m[0] + ":64", "Chuyển 64"));
		}
		if (den != null) man.nut("ve", "Thôi chuyển");
		else {
			Khoi ai = Khoi.the("Đưa đồ cho bạn đang chơi"); // 20 nút món và 1 nút quay về, còn chỗ cho 11 người
			var ds = p.level().getServer().getPlayerList().getPlayers().stream().filter(q -> q != p).limit(11).toList();
			for (ServerPlayer q : ds) ai.nut("cho:" + q.getUUID(), "Chuyển cho " + q.getScoreboardName());
			if (!ds.isEmpty()) man.them(ai);
		}
		for (JsonObject b : KhoBau.cuaToi(GhiSo.mang(k, "bien_nhan"), p.getUUID().toString(), 8)) man.them(Khoi.dong(KhoBau.dong(b)).mau("gray"));
	}

	private static void gui(KhungCoChe k, ServerPlayer p, String ma) {
		ItemStack mau = mau(ma);
		long co = HoSo.docSo(p, k.khoa("sl." + ma)), them = 0, toiDa = k.nguyen("toi_da", 6400);
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, mau)) continue;
			int lay = (int) KhoBau.rut(s.getCount(), s.getCount(), toiDa - co - them);
			s.shrink(lay);
			them += lay;
		}
		HoSo.ghiSo(p, k.khoa("sl." + ma), co + them);
		Chu.nhanh(p, them > 0 ? "Đã gửi " + them + " vào sổ." : "Trong túi không có món này, hoặc sổ đã đầy.", ChatFormatting.GREEN);
	}

	private static void rutRa(KhungCoChe k, ServerPlayer p, String ma) {
		ItemStack mau = mau(ma);
		long co = HoSo.docSo(p, k.khoa("sl." + ma)), trong = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.isEmpty()) trong += mau.getMaxStackSize();
			else if (ItemStack.isSameItemSameComponents(s, mau)) trong += s.getMaxStackSize() - s.getCount();
		}
		int lay = (int) KhoBau.rut(co, mau.getMaxStackSize(), trong);
		if (lay == 0) {
			Chu.nhanh(p, co == 0 ? "Sổ không còn món này." : "Túi đầy, dọn một ô rồi rút.", ChatFormatting.YELLOW);
			return;
		}
		ItemStack ra = mau.copyWithCount(lay);
		p.getInventory().add(ra);
		HoSo.ghiSo(p, k.khoa("sl." + ma), co - (lay - ra.getCount()));
	}

	/** Trừ bên gửi và cộng bên nhận trong cùng một tick, ghi sổ thế giới rồi mới báo. */
	private static void chuyen(KhungCoChe k, ServerPlayer p, ServerPlayer den, String ma, int sl) {
		if (den == null || den == p) return;
		String kh = k.khoa("sl." + ma);
		long x = KhoBau.rut(HoSo.docSo(p, kh), sl, k.nguyen("toi_da", 6400) - HoSo.docSo(den, kh));
		if (x == 0 || k.tranGio(p, "chuyen", 1, k.nguyen("tran_gio", 20)) == 0) {
			Chu.nhanh(p, x == 0 ? "Sổ của bạn hết món này, hoặc sổ người nhận đã đầy." : "Giờ chơi này bạn đã chuyển đủ số lần.", ChatFormatting.YELLOW);
			return;
		}
		HoSo.ghiSo(p, kh, HoSo.docSo(p, kh) - x);
		HoSo.ghiSo(den, kh, HoSo.docSo(den, kh) + x);
		JsonObject b = GhiSo.doi("id", GhiSo.soMoi(k), "tu", p.getUUID(), "tuTen", p.getScoreboardName(), "den", den.getUUID(), "denTen", den.getScoreboardName(), "mon", ma, "sl", x);
		KhoBau.ghiBien(GhiSo.mang(k, "bien_nhan"), b, k.nguyen("giu_bien_nhan", 200));
		k.ghi();
		Chu.chat(p, KhoBau.dong(b), ChatFormatting.GREEN);
		Chu.chat(den, KhoBau.dong(b), ChatFormatting.GREEN);
	}

	private static ItemStack mau(String ma) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(ma))); }
}

/** Phần tính của sổ kho báu, không đụng game. */
final class KhoBau {
	static final String[][] MON = {{"emerald", "Ngọc lục bảo"}, {"diamond", "Kim cương"}, {"lapis_lazuli", "Ngọc lưu ly"}, {"amethyst_shard", "Mảnh thạch anh tím"}, {"quartz", "Thạch anh Nether"},
		{"copper_ingot", "Thỏi đồng"}, {"iron_ingot", "Thỏi sắt"}, {"gold_ingot", "Thỏi vàng"}, {"netherite_scrap", "Mảnh vụn Netherite"}, {"netherite_ingot", "Thỏi Netherite"}};

	static int chiSo(String ma) {
		for (int i = 0; i < MON.length; i++) if (MON[i][0].equals(ma)) return i;
		return -1;
	}

	/** Lấy được bao nhiêu: không quá số đang có, số muốn và chỗ còn trống; không âm. */
	static long rut(long co, long muon, long cho) { return Math.max(0, Math.min(co, Math.min(muon, cho))); }

	static void ghiBien(JsonArray ds, JsonObject moi, int toiDa) {
		while (ds.size() >= toiDa && !ds.isEmpty()) ds.remove(0);
		ds.add(moi);
	}

	/** n biên nhận mới nhất có người này ở một trong hai đầu, mới trước. */
	static List<JsonObject> cuaToi(JsonArray ds, String id, int n) {
		List<JsonObject> ra = new ArrayList<>();
		for (int i = ds.size() - 1; i >= 0 && ra.size() < n; i--) {
			JsonObject b = ds.get(i).getAsJsonObject();
			if (b.get("tu").getAsString().equals(id) || b.get("den").getAsString().equals(id)) ra.add(b);
		}
		return ra;
	}

	static String dong(JsonObject b) {
		int i = chiSo(b.get("mon").getAsString());
		String ten = i < 0 ? b.get("mon").getAsString() : Character.toLowerCase(MON[i][1].charAt(0)) + MON[i][1].substring(1);
		return "Biên nhận số " + b.get("id").getAsLong() + ": " + b.get("tuTen").getAsString() + " chuyển " + b.get("sl").getAsLong() + " " + ten + " cho " + b.get("denTen").getAsString() + ".";
	}
}
