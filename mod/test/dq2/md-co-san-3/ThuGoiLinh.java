package dqboss;

import chung.Kiem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Gọi lính: số lính theo số người, và mọi boss dữ liệu dùng chiêu này đều có loài lính cùng vùng lấy từ dữ liệu quái thật. */
public class ThuGoiLinh {
	private static boolean dungLinh(JsonElement e) {
		if (e.isJsonArray()) {
			for (JsonElement x : e.getAsJsonArray()) if (dungLinh(x)) return true;
			return false;
		}
		if (e.isJsonPrimitive()) return "goi_linh".equals(e.getAsString());
		if (!e.isJsonObject()) return false;
		JsonObject o = e.getAsJsonObject();
		for (String k : new String[] {"chieu", "modun", "ghep"}) if (o.has(k) && dungLinh(o.get(k))) return true;
		return false;
	}

	private static JsonObject quai(String hiem, String than, String net) {
		return JsonParser.parseString("{\"vung\":\"v\",\"loai\":\"thu_dich\",\"do_hiem\":\"" + hiem + "\",\"than\":\"" + than + "\",\"net\":[{\"ma\":\"" + net + "\"}]}").getAsJsonObject();
	}

	public static void main(String[] a) {
		Kiem.moKho();
		JsonObject so = Kho2.mot("modun", "goi_linh").getAsJsonObject("so").getAsJsonObject("so");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int n = so.get(muc).getAsInt();
			int mot = MdGoiLinh.soLinh(n, 1);
			Kiem.dung(muc + ": mot minh thi bot linh nhung con it nhat mot", mot >= 1 && mot <= Math.max(1, n - 1), mot);
			boolean tang = true;
			for (int k = 2; k <= 20; k++) tang &= MdGoiLinh.soLinh(n, k) >= MdGoiLinh.soLinh(n, k - 1) && MdGoiLinh.soLinh(n, k) <= MdGoiLinh.TOI_DA;
			Kiem.dung(muc + ": dong nguoi thi khong it di va khong qua 8", tang, MdGoiLinh.soLinh(n, 20));
		}
		int boss = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) {
			if (!dungLinh(e.getValue())) continue;
			boss++;
			String vung = Json2.chu(e.getValue(), "vung", "");
			boolean boi = "BOI".equals(Json2.chu(e.getValue(), "kieu", "BO"));
			List<String> loai = MdGoiLinh.linhCua(e.getKey(), Kho2.tatCa("quai"), vung, boi);
			boolean dung = !loai.isEmpty();
			for (String m : loai) {
				JsonObject q = Kho2.mot("quai", m);
				dung &= vung.equals(Json2.chu(q, "vung", "")) && "thu_dich".equals(Json2.chu(q, "loai", "")) && !MdGoiLinh.BO_THAN.contains(Json2.chu(q, "than", ""));
				for (JsonObject n : Json2.ds(q, "net")) dung &= !MdGoiLinh.BO_NET.contains(Json2.chu(n, "ma", ""));
			}
			Kiem.dung(e.getKey() + ": co linh thu dich cung vung", dung, loai.size() + " loai, " + vung);
		}
		for (var e : MdGoiLinh.LINH_RIENG.entrySet()) {
			Kiem.dung(e.getKey() + ": goi dung loai linh rieng", dungLinh(Kho2.mot("boss", e.getKey())) && List.of(e.getValue()).equals(MdGoiLinh.linhCua(e.getKey(), Kho2.tatCa("quai"), "phe_tich", false)), e.getValue());
		}
		Kiem.dung("du lieu thieu loai rieng thi lay loai cung vung", MdGoiLinh.linhCua("phe_tich_bong_gieng", Map.of("q", quai("thuong", "husk", "lao_toi")), "v", false).equals(List.of("q")), "q");
		Kiem.dung("co boss dung goi_linh de kiem", boss > 0, boss);
		Kiem.dung("vung la thi khong co loai", MdGoiLinh.chon(Kho2.tatCa("quai"), "khong_co", false).isEmpty(), "rong");
		// dữ liệu dựng tay: ca không có lính hợp, ca chỉ còn loài ít gặp, ca chỉ còn loài không sống được dưới nước
		Kiem.dung("khong co quai thi khong co loai", MdGoiLinh.chon(Map.of(), "v", false).isEmpty(), "rong");
		Map<String, JsonObject> gia = new LinkedHashMap<>();
		gia.put("goi_them", quai("thuong", "zombie", "goi_bay"));
		gia.put("tach_doi", quai("thuong", "husk", "phan_than"));
		gia.put("no", quai("thuong", "creeper", "lao_toi"));
		Kiem.dung("con goi them, tach doi, no khong lam linh", MdGoiLinh.chon(gia, "v", false).isEmpty(), MdGoiLinh.chon(gia, "v", false));
		gia.put("hiem", quai("it", "husk", "lao_toi"));
		Kiem.dung("het loai thuong thi lay loai it gap", List.of("hiem").equals(MdGoiLinh.chon(gia, "v", false)), MdGoiLinh.chon(gia, "v", false));
		gia.put("nhen", quai("thuong", "spider", "lao_toi"));
		Kiem.dung("duoi nuoc khong co than hop thi van co linh", List.of("nhen").equals(MdGoiLinh.chon(gia, "v", true)), MdGoiLinh.chon(gia, "v", true));
		gia.put("chim", quai("thuong", "drowned", "lao_toi"));
		Kiem.dung("duoi nuoc uu tien than song duoc duoi nuoc", List.of("chim").equals(MdGoiLinh.chon(gia, "v", true)), MdGoiLinh.chon(gia, "v", true));
		Kiem.xong();
	}
}
