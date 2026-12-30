package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.TuiRut;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class ThuThuLua {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		Map<String, JsonObject> boss = Kho2.tatCa("boss");
		for (String he : He.TAM_HE) {
			List<String> ds = ThuLua.chonBoss(boss, he);
			boolean dung = !ds.isEmpty();
			for (String ma : ds) {
				JsonObject o = boss.get(ma);
				dung &= Json2.chu(o, "hang", "").equals("A") && He.cua(Json2.chu(o, "he", "")).khac().equals(he);
			}
			Kiem.dung("món hệ " + he + " có boss hạng A khắc nó", dung, ds.size());
		}
		Kho2.tatCa("vukhi").forEach((ma, o) -> {
			if (Json2.chu(o, "loai", "").equals("cay")) Kiem.dung("cây " + ma + " gọi được boss", !ThuLua.chonBoss(boss, Json2.chu(o, "he", "")).isEmpty(), Json2.chu(o, "he", ""));
		});
		Kiem.dung("món không có hệ thì không chọn bừa", ThuLua.chonBoss(boss, "").isEmpty(), "");
		Map<String, JsonObject> gia = new LinkedHashMap<>();
		gia.put("nhap", bossGia("A", "trieu", true));
		gia.put("hang_b", bossGia("B", "trieu", false));
		Kiem.dung("chưa con nào xong thì dùng con còn nháp", ThuLua.chonBoss(gia, "tro").equals(List.of("nhap")), ThuLua.chonBoss(gia, "tro"));
		gia.put("xong", bossGia("A", "trieu", false));
		Kiem.dung("có con làm xong thì bỏ con nháp", ThuLua.chonBoss(gia, "tro").equals(List.of("xong")), ThuLua.chonBoss(gia, "tro"));
		Kiem.dung("boss không khắc hệ món thì không lấy", ThuLua.chonBoss(gia, "gai").isEmpty(), ThuLua.chonBoss(gia, "gai"));
		List<String> ds = ThuLua.chonBoss(boss, "trieu");
		TuiRut<String> tui = new TuiRut<>(ds);
		Random r = new Random(1);
		String truoc = tui.rut(r);
		boolean lap = false;
		for (int i = 0; i < 40; i++) {
			String sau = tui.rut(r);
			lap |= ds.size() > 1 && sau.equals(truoc);
			truoc = sau;
		}
		Kiem.dung("thử lại không trùng boss vừa rồi", !lap, ds.size());

		UUID toi = new UUID(1, 1), ban = new UUID(2, 2);
		Map<UUID, Double> phan = new HashMap<>();
		ThuLua.chia(phan, Map.of(toi, 30d, ban, 10d), 0.2);
		Kiem.gan("chia theo sức trong tick: mình", phan.get(toi), 0.15, 1e-9);
		Kiem.gan("chia theo sức trong tick: bạn", phan.get(ban), 0.05, 1e-9);
		ThuLua.chia(phan, Map.of(toi, 500d), -0.1);
		ThuLua.chia(phan, Map.of(toi, 500d), 0);
		Kiem.gan("đòn bị khiên chặn hay boss hồi máu không tính", phan.get(toi), 0.15, 1e-9);

		Kiem.gan("một mình cần 60 %", ThuLua.can(Map.of(toi, 0.5), toi), 0.60, 0);
		Kiem.gan("bạn đánh đáng kể thì cần 25 %", ThuLua.can(Map.of(toi, 0.3, ban, 0.4), toi), 0.25, 0);
		Kiem.gan("bạn chỉ quệt 1 % thì vẫn tính một mình", ThuLua.can(Map.of(toi, 0.3, ban, 0.01), toi), 0.60, 0);
		Kiem.gan("thú nuôi không làm thành đi đông", ThuLua.can(Map.of(toi, 0.3, ThuLua.NGOAI, 0.7), toi), 0.60, 0);
		Kiem.dung("đủ 60 % cộng dồn từ nhiều đòn thì qua", ThuLua.datThu(true, Map.of(toi, 0.1 + 0.2 + 0.3), toi), "");
		Kiem.dung("59 % một mình chưa qua", !ThuLua.datThu(true, Map.of(toi, 0.59), toi), "");
		Kiem.dung("26 % khi đi đông thì qua", ThuLua.datThu(true, Map.of(toi, 0.26, ban, 0.74), toi), "");
		Kiem.dung("boss chưa gục thì chưa qua", !ThuLua.datThu(false, Map.of(toi, 0.9), toi), "");
		Kiem.dung("không đánh nhát nào thì chưa qua", !ThuLua.datThu(true, Map.of(ban, 1d), toi), "");

		Kiem.dung("vừa thua còn chờ đủ 10 phút chơi", ThuLua.conCho(5000 + ThuLua.CHO, 5000) == 12000, "");
		Kiem.dung("chơi đủ thì thử lại được", ThuLua.conCho(17000, 17000) == 0 && ThuLua.conCho(0, 99999) == 0, "");
		Kiem.dung("số chơi bị đặt lại cũng không chờ quá 10 phút", ThuLua.conCho(900000, 0) == ThuLua.CHO, "");
		Kiem.xong();
	}

	private static JsonObject bossGia(String hang, String he, boolean nhap) {
		JsonObject o = new JsonObject();
		o.addProperty("hang", hang);
		o.addProperty("he", he);
		if (nhap) o.addProperty("nhap", true);
		return o;
	}
}
