package dq2coche;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.BaiThu2;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import dqchung.Dia;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Bốn bài "giu-do-1" tới "giu-do-4" (chỉ có trên máy thử): đồ người chơi gửi trong sổ của 17 cơ chế có còn đúng số sau khi tiến trình bị giết
 * (giữa bài 1 và 2, giữa bài 2 và 3) và sau khi tắt máy bình thường (giữa bài 3 và 4). Người vận hành chạy từng bài, làm đúng việc dòng cuối dặn rồi
 * chạy bài kế. Số phải có được ghi vào world/quantri/thu-giu-do.json để bài sau đối chiếu; để ngoài quantri/dq2 vì SoTG đọc mọi tệp ở đó làm sổ.
 */
public final class Thu2GiuDo implements Goi2 {
	static final int CHANG = 4;
	/** Đổi mỗi lần tiến trình mở: bài sau chạy trong cùng một tiến trình với bài trước thì chưa thử được gì. */
	static final String PHIEN = UUID.randomUUID().toString();
	/** Tệp bài trước vừa ghi trong tiến trình này; null khi chưa bài nào xong. */
	private static JsonObject vuaGhi;
	/** Số lần thế giới được lưu trong tiến trình này: lưu xen giữa lượt gửi (rút) và lúc giết thì túi với sổ khớp sẵn, bài không còn thử được gì. */
	static int lanLuu;

	@Override
	public void dangKy() {
		for (int i = 1; i <= CHANG; i++) {
			int chang = i;
			BaiThu2.dang("giu-do-" + i, b -> new Thu2GiuDoLuot(b, chang).soan());
		}
		if (!BaiThu2.MAY_THU) return;
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> lanLuu++);
		// tắt bình thường thì để lại dấu, để bài sau biết lần này máy bị giết thật hay chỉ được tắt
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (vuaGhi == null) return;
			vuaGhi.addProperty("tat_thuong", true);
			Dia.viet(tep(s), vuaGhi.toString());
			vuaGhi = null;
		});
	}

	static Path tep(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("quantri/thu-giu-do.json"); }

	/** Tệp của bài trước; null khi chưa có hoặc đọc không ra. */
	static JsonObject doc(MinecraftServer s) {
		if (!Files.exists(tep(s))) return null;
		try {
			return JsonParser.parseString(Files.readString(tep(s))).getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			Khoi2.LOG.error("[Thu] giu-do: khong doc duoc {}", tep(s), e);
			return null;
		}
	}

	static void ghi(MinecraftServer s, JsonObject o) {
		vuaGhi = o;
		Dia.viet(tep(s), o.toString());
	}

	static boolean daXuongDia(MinecraftServer s) {
		JsonObject dia = doc(s);
		return vuaGhi != null && dia != null && vuaGhi.toString().equals(dia.toString());
	}

	// ---------- phần tính, thử được ngoài game ----------
	/** Lý do bài chang không chạy được; rỗng là chạy được. */
	static String tuChoi(JsonObject truoc, int chang, String phien) {
		if (chang == 1) return "";
		String chay = "chay dq20-thu-giu-do-" + (chang - 1) + " truoc";
		if (truoc == null) return "khong thay tep ket qua cua bai " + (chang - 1) + ", " + chay;
		int co = Json2.nguyen(truoc, "chang", 0);
		if (co != chang - 1) return "tep ket qua dang la cua bai " + co + ", can bai " + (chang - 1) + ": " + chay;
		if (Json2.chu(truoc, "phien", "").equals(phien)) return "server chua mo lai tu luc bai " + (chang - 1) + " xong: " + viecNguoiLam(chang - 1);
		return "";
	}

	/** Lần dừng ngay trước bài chang phải là tắt bình thường (chỉ bài 4) hay bị giết. */
	static boolean dungKieuDung(int chang, boolean tatThuong) { return tatThuong == (chang == CHANG); }

	/** Việc người vận hành làm sau khi bài chang xong. */
	static String viecNguoiLam(int chang) {
		return chang == CHANG ? "xong ca bon bai" : (chang == CHANG - 1 ? "dung may binh thuong (stop)" : "giet tien trinh ngay (kill -9)") + ", mo lai, chay dq20-thu-giu-do-" + (chang + 1);
	}

	/**
	 * So tổng đang có với mốc, từng thứ một; trả các chỗ lệch. hao là phần cơ chế tiêu đúng luật lúc rút (công sửa đồ), chỉ trừ khi lượt rút ấy đã nằm trên
	 * đĩa, tức là sổ không còn giữ gì.
	 */
	static List<String> lech(JsonObject moc, JsonObject nay, JsonObject hao, boolean daRut) {
		List<String> ra = new ArrayList<>();
		for (Map.Entry<String, JsonElement> e : moc.entrySet()) {
			long phai = e.getValue().getAsLong() - (daRut && hao != null && hao.has(e.getKey()) ? hao.get(e.getKey()).getAsLong() : 0);
			if (!nay.has(e.getKey())) ra.add(e.getKey() + " khong dem duoc");
			else if (nay.get(e.getKey()).getAsLong() != phai) {
				long hieu = nay.get(e.getKey()).getAsLong() - phai;
				ra.add(e.getKey() + " phai " + phai + " ma co " + nay.get(e.getKey()).getAsLong() + (hieu < 0 ? ", MAT " + -hieu : ", THUA " + hieu));
			}
		}
		return ra;
	}
}
