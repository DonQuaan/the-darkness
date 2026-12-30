package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Sân đổi giữa trận (CC-074): boss dữ liệu hạng S sang giai đoạn cuối thì sân bỏ luật thứ nhất, chạy luật thứ hai trong danh sách "luat_san".
 * Báo trước 3 giây bằng chuông, vòng sáng, dòng chat và đếm ngược. Chỉ nghe qua DlNghe; số chỉnh trong dq2/coche/san_doi_giua_tran.json.
 */
final class DlSanDoi implements Goi2 {
	/** Trận đang đếm ngược: tuổi trận lúc sân đổi. */
	private static final Map<Tran, Integer> HAN = new HashMap<>();

	@Override
	public void dangKy() {
		DlNghe.them(new DlNghe.NgheTran() {
			@Override
			public void batDau(Tran t) {
				DlSanDoi.sangGd(t, t.gd); // server mở lại giữa giai đoạn cuối: trận dựng lại với luật thứ nhất nên đổi lại
			}

			@Override
			public void sangGd(Tran t, int gd) {
				DlSanDoi.sangGd(t, gd);
			}

			@Override
			public void nhip(Tran t, int tuoi) {
				DlSanDoi.nhip(t, tuoi);
			}

			@Override
			public void xong(Tran t) {
				HAN.remove(t);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> HAN.clear());
	}

	// ---------- Tính toán thuần ----------
	/** Chỉ hạng S, vừa tới giai đoạn cuối, và danh sách có luật thứ hai để đổi sang. */
	static boolean nenDoi(String hang, int gd, int soGd, int soLuat) {
		return "S".equals(hang) && soGd > 1 && gd >= soGd && soLuat > 1;
	}

	/** 0: tới lúc đổi. Số dương: còn đúng chừng ấy giây, báo một lần. -1: chưa có gì để làm. */
	static int demNguoc(int tuoi, int han) {
		int con = han - tuoi;
		if (con <= 0) return 0;
		return con % 20 == 0 ? con / 20 : -1;
	}

	// ---------- Trận ----------
	private static int soTick() {
		JsonObject o = Kho2.mot("coche", "san_doi_giua_tran");
		int bao = o != null && o.get("so") instanceof JsonObject s ? Json2.nguyen(s, "bao", 60) : 60;
		return Math.clamp(bao, 60, 200); // không bao giờ báo trước ngắn hơn 3 giây
	}

	private static void sangGd(Tran t, int gd) {
		if (!Bat.co("nd.boss") || HAN.containsKey(t)) return;
		JsonObject o = Kho2.mot("boss", t.loai.ma);
		if (o == null) return;
		List<JsonObject> luat = Json2.ds(o, "luat_san");
		if (!nenDoi(Json2.chu(o, "hang", "B"), gd, t.loai.soGd, luat.size())) return;
		int bao = soTick();
		HAN.put(t, t.tuoi + bao);
		String ma = Json2.chu(luat.get(1), "ma", "");
		JsonObject moi = Kho2.mot("luatsan", ma);
		String loi = "Sân của " + t.loai.ten + " sắp đổi sau " + bao / 20 + " giây!"
			+ (moi == null ? "" : " Sắp tới là " + Json2.chu(moi, "ten", ma) + ": " + Json2.chu(moi, "mo_ta", ""));
		for (ServerPlayer p : t.gan) Chu.chat(p, loi, ChatFormatting.YELLOW);
		baoHieu(t, "Sân sắp đổi!", 0.7);
	}

	private static void nhip(Tran t, int tuoi) {
		Integer han = HAN.get(t);
		if (han == null) return;
		if (!Bat.co("nd.boss")) {
			HAN.remove(t);
			return;
		}
		int con = demNguoc(tuoi, han);
		if (con > 0) baoHieu(t, "Sân đổi sau " + con + " giây", 1.0);
		if (con != 0) return;
		HAN.remove(t);
		DlTran.doiLuatSan(t, 1);
		baoHieu(t, "Sân đã đổi!", 1.6);
	}

	private static void baoHieu(Tran t, String chu, double cao) {
		for (ServerPlayer p : t.gan) Chu.nhanh(p, chu, ChatFormatting.YELLOW);
		Ve.am(t.w, t.nha, SoundEvents.BELL_BLOCK, 3, cao);
		for (int i = 1; i <= 3; i++) Ve.vong(t.w, Ve.bui(t.loai.rgb, 2), t.nha, i * 3);
	}
}
