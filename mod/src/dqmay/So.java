package dqmay;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.LevelResource;

/** Sổ máy đã đặt: world/quantri/may/so.json. */
final class So {
	static final class May {
		String id, ten, chieu, trangThai;
		int x, y, z, dx, dy, dz;
		int[] congTac;
		double msptThem;
		boolean ngatLag;
		/** Cần gạt lần cuối nhìn thấy: chunk chưa nạp thì không đọc được, mà máy chạy xa cần biết để nạp (xem LongQuai). */
		boolean bat;
		/** Máy này dời từ máy nào sang, và đồ trong kho máy cũ đã chuyển xong chưa (xem Doi). */
		String tuMay;
		boolean daChuyen;
		/** Đồ đã xếp vào máy này trong lần chạy server hiện tại nhưng chưa ghi được đĩa: gõ lại lệnh thì không xếp lần nữa. */
		transient boolean daXep;
		/** Máy đang bị dời đi: rương của đất cũ đã trả; làm tiếp thì không nạp đồ lần hai. */
		boolean daTraDat;
		/** Thú của đất cũ đã trả trong lần chạy này; và đã đọc lại thấy trên đĩa. Chưa thấy trên đĩa mà server bật lại thì phải trả lại. */
		transient boolean daTraThu;
		boolean thuTrenDia;
		/** Máy đang bị dời đi lúc bắt đầu gỡ còn nguyên hay đã bị xây đè; null = chưa gỡ ô nào (đặt ngay trước ô đầu tiên). */
		Boolean conNguyen;
		/** Số lần bộ canh ngắt trong tối toiNgat (xem Canh.toi). */
		int soNgat;
		long toiNgat;
		/** Toạ độ thật, null nếu mẫu không khai: chỗ đứng, hộp bảo vệ phụ {x1 y1 z1 x2 y2 z2}, ba dòng biển. */
		int[] cho, hop2;
		/** Chân cột dịch chuyển và mã của nó trong mod Waystones. */
		int[] cot;
		String cotId;
		String[] bien;
		/** Chỉ máy trong daGo: tick của lần lưu thế giới sau khi gỡ (0 = chưa lưu), và còn phải gỡ tiếp sau khi sập. */
		transient long luuLuc;
		transient boolean choGoTiep;

		BlockPos goc() {
			return new BlockPos(x, y, z);
		}

		BlockPos cong() {
			return congTac == null ? null : new BlockPos(congTac[0], congTac[1], congTac[2]);
		}

		boolean chua(BlockPos p, int le) {
			return p.getX() >= x - le && p.getX() < x + dx + le && p.getY() >= y - le && p.getY() < y + dy + le && p.getZ() >= z - le && p.getZ() < z + dz + le
				|| hop2 != null && p.getX() >= hop2[0] - le && p.getX() <= hop2[3] + le && p.getY() >= hop2[1] - le && p.getY() <= hop2[4] + le && p.getZ() >= hop2[2] - le && p.getZ() <= hop2[5] + le;
		}

		boolean de(String c, BlockPos g, Khoi k) {
			return chieu.equals(c) && (g.getX() < x + dx && g.getX() + k.dx > x && g.getY() < y + dy && g.getY() + k.dy > y && g.getZ() < z + dz && g.getZ() + k.dz > z
				|| hop2 != null && g.getX() <= hop2[3] && g.getX() + k.dx > hop2[0] && g.getY() <= hop2[4] && g.getY() + k.dy > hop2[1] && g.getZ() <= hop2[5] && g.getZ() + k.dz > hop2[2]);
		}
	}

	static final Map<String, May> may = new LinkedHashMap<>();
	/**
	 * Máy đã gỡ nhưng đĩa có thể chưa ghi kịp: khối, dân làng, cột chờ lần lưu thế giới, còn sổ ghi ngay. Sập trong khoảng đó thì
	 * máy hiện lại, nên giữ mục "da-go" tới khi thế giới lưu xong để mở lại còn gỡ tiếp. Không tính vào ds, bảo vệ hay đè máy.
	 */
	static final Map<String, May> daGo = new LinkedHashMap<>();
	/** Sau lần lưu thế giới chừng này tick thì coi như đĩa đã ghi xong (autosave không chờ ổ đĩa). */
	private static final int CHO_GHI = 600;
	private static boolean daMo;
	/** Không đọc được sổ thì không đặt thêm, kẻo đè mất bản chụp cũ. */
	static boolean hong;
	private static int sau;
	private static Path thuMuc;

	private So() {}

	static Path banChup(String id) {
		return thuMuc.resolve(id + ".nbt");
	}

	static String idMoi() {
		return "m" + ++sau;
	}

	static void mo(MinecraftServer s) {
		thuMuc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/may");
		may.clear();
		daGo.clear();
		sau = 0;
		hong = false;
		daMo = true;
		Path f = thuMuc.resolve("so.json");
		if (!Files.exists(f)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			sau = o.get("sau").getAsInt();
			for (var e : o.getAsJsonArray("may")) {
				May m = new Gson().fromJson(e, May.class);
				// tắt server lúc đang chụp: chưa sửa gì và chưa có bản chụp, bỏ
				if ("da-go".equals(m.trangThai)) {
					m.choGoTiep = true;
					daGo.put(m.id, m);
				} else if (!"dang-chup".equals(m.trangThai)) may.put(m.id, m);
			}
		} catch (Exception e) {
			hong = true;
			DqMay.LOG.error("[May] khong doc duoc {}, khoa lenh dat", f, e);
		}
	}

	/** Gỡ xong trong game. */
	static void xoaXong(May m) {
		may.remove(m.id);
		m.trangThai = "da-go";
		m.choGoTiep = false;
		m.luuLuc = 0;
		daGo.put(m.id, m);
		luu();
	}

	/** Máy đầu tiên còn phải gỡ tiếp, null nếu không có. */
	static May choGoTiep() {
		for (May m : daGo.values()) if (m.choGoTiep) return m;
		return null;
	}

	/** Thế giới vừa lưu. Chiều đang tắt lưu (lúc sao lưu, /save-off) thì lần này chưa ghi gì. */
	static void daLuu(MinecraftServer s) {
		for (May m : daGo.values()) {
			var w = Canh.chieu(s, m.chieu);
			if (!m.choGoTiep && m.luuLuc == 0 && w != null && !w.noSave) m.luuLuc = Math.max(1, s.getTickCount());
		}
	}

	static void quen(long tick) {
		if (daGo.values().removeIf(m -> m.luuLuc > 0 && tick - m.luuLuc >= CHO_GHI)) luu();
	}

	/** Server tắt hẳn hoi, mọi thứ đã xuống đĩa: khỏi gỡ lại, kẻo đè lên thứ người chơi mới xây ở đó. */
	static void tatEm() {
		if (daGo.values().removeIf(m -> !m.choGoTiep && m.luuLuc != Long.MAX_VALUE)) luu();
	}

	/** Thực thể mang dấu của máy đã gỡ: lúc gỡ nó ở chunk chưa nạp nên còn sót. Chỉ tính mã sổ này từng cấp. */
	static boolean sotLai(Entity e) {
		if (!daMo || hong) return false;
		for (String t : e.entityTags()) {
			if (!t.startsWith("dqmay.m")) continue;
			String id = t.substring(6);
			try {
				if (!may.containsKey(id) && Integer.parseInt(id.substring(1)) <= sau) return true;
			} catch (NumberFormatException x) {
				// dấu người khác đặt tên trùng, bỏ qua
			}
		}
		return false;
	}

	static boolean luu() {
		if (hong) return false;
		JsonObject o = new JsonObject();
		o.addProperty("sau", sau);
		var tatCa = new ArrayList<>(may.values());
		tatCa.addAll(daGo.values());
		o.add("may", new Gson().toJsonTree(tatCa));
		try {
			Files.createDirectories(thuMuc);
			Path tam = thuMuc.resolve("so.json.tmp");
			Files.writeString(tam, o.toString());
			Files.move(tam, thuMuc.resolve("so.json"), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			return true;
		} catch (IOException e) {
			DqMay.LOG.error("[May] khong luu duoc so", e);
			return false;
		}
	}
}
