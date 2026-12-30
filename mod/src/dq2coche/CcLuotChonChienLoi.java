package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.Khoi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/** Lượt chọn chiến lợi: mỗi lần góp công hạ boss được một lượt, tự chọn một trong ba món hợp vai, không quay may rủi. */
public final class CcLuotChonChienLoi implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int tran = k.nguyen("tran_gio", 4), toiDa = k.nguyen("cho_toi_da", 8);
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			for (UUID u : duCong) {
				JsonObject o = so(k, u);
				o.addProperty("cho", Math.min(toiDa, Json2.nguyen(o, "cho", 0) + 1));
				ServerPlayer p = s.getPlayerList().getPlayer(u);
				if (p != null) Chu.chat(p, "Bạn đang giữ " + Json2.nguyen(o, "cho", 0) + (Bat.co("so2")
					? " lượt chọn chiến lợi: gõ /so hoặc bấm G, mở Sổ Thắp Đêm, vào trang Lượt chọn chiến lợi."
					: " lượt chọn chiến lợi. Lượt được cất lại, đổi được khi máy chủ mở Sổ Thắp Đêm."), ChatFormatting.GOLD);
			}
			k.ghi();
		});
		k.trang("minecraft:chest", (p, man) -> {
			JsonObject o = so(k, p.getUUID());
			int cho = Json2.nguyen(o, "cho", 0), lan = Json2.nguyen(o, "lan", 0);
			man.them(Khoi.dong("Lượt đang giữ: " + cho + " (tối đa " + toiDa + "). Mỗi giờ chơi đổi được " + tran + " lượt.").mau("gold"));
			if (cho == 0) {
				man.them(Khoi.dong("Góp công hạ một con boss để có thêm lượt. Lượt không hết hạn."));
				return;
			}
			List<String> ds = baMon(danhSach(k, p), lan);
			for (int i = 0; i < ds.size(); i++) {
				String[] m = ds.get(i).split("\\*");
				man.them(Khoi.the(m[1] + " × " + m[2]).mon(m[0].startsWith("nl:") ? "minecraft:gunpowder" : m[0]).nut(maNut(lan, i, ds.get(i)), "Lấy món này"));
			}
		}, (p, nut) -> {
			JsonObject o = so(k, p.getUUID());
			int cho = Json2.nguyen(o, "cho", 0), lan = Json2.nguyen(o, "lan", 0);
			List<String> ds = baMon(danhSach(k, p), lan);
			int i = chiSo(nut, lan, ds);
			if (cho <= 0) return;
			if (i < 0) { // màn cũ, ví dụ vừa đổi vai: vẽ lại danh sách đúng
				k.moTrang(p);
				return;
			}
			if (k.tranGio(p, "chon", 1, tran) == 0) {
				k.nhanh(p, "Giờ này bạn đã đổi đủ " + tran + " lượt. Lượt còn lại vẫn giữ nguyên.", ChatFormatting.YELLOW);
				return;
			}
			o.addProperty("cho", cho - 1); // ghi sổ trước khi trao để không nhận được hai lần
			o.addProperty("lan", lan + 1);
			k.ghi();
			String[] m = ds.get(i).split("\\*");
			k.qua(p, m[0], Integer.parseInt(m[2]));
			k.moTrang(p);
		});
	}

	private static JsonObject so(KhungCoChe k, UUID u) {
		JsonObject tg = k.soTheGioi();
		if (!tg.has(u.toString())) tg.add(u.toString(), new JsonObject());
		return tg.getAsJsonObject(u.toString());
	}

	private static String danhSach(KhungCoChe k, ServerPlayer p) {
		return k.chu(Noi.vai.vai(p), k.chu("chung", ""));
	}

	/** Ba món kế tiếp trong danh sách của vai, xoay theo số lượt đã đổi: mở lại trang không đổi được món. Mỗi mục: mã*tên*số. */
	static List<String> baMon(String ds, int lan) {
		String[] a = ds.isEmpty() ? new String[0] : ds.split(";");
		List<String> ra = new ArrayList<>();
		for (int i = 0; i < Math.min(3, a.length); i++) ra.add(a[Math.floorMod(lan + i, a.length)]);
		return ra;
	}

	/** Nút "chon:lượt:vị trí:mã món": có mã món để màn của vai cũ không đổi ra món người chơi không bấm. */
	static String maNut(int lan, int i, String muc) {
		return "chon:" + lan + ":" + i + ":" + muc.split("\\*")[0];
	}

	/** Vị trí của món được bấm; -1 khi là nút lạ hoặc của màn đã cũ. */
	static int chiSo(String nut, int lan, List<String> ds) {
		for (int i = 0; i < ds.size(); i++) if (nut.equals(maNut(lan, i, ds.get(i)))) return i;
		return -1;
	}
}
