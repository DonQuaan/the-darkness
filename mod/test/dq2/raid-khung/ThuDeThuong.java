package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Đợt đơn giản khi chưa có gói soạn đợt: mọi mã đều có thật trong dữ liệu, đúng vùng, trùm hạng B. */
public class ThuDeThuong {
	public static void main(String[] a) {
		Kiem.moKho();
		Random r = new Random(11);
		Set<String> vung = new HashSet<>();
		Kho2.tatCa("quai").values().forEach(o -> vung.add(o.get("vung").getAsString()));
		boolean du = true, dung = true, it = true, trum = true;
		String thieu = "";
		for (String v : vung) for (int i = 0; i < 30; i++) {
			List<String> ds = DqRaid2.bocQuai(v, 12 + i % 19, r);
			if (ds.size() != 12 + i % 19) {
				du = false;
				thieu = v;
			}
			it &= new HashSet<>(ds).size() <= 4;
			for (String ma : ds) {
				JsonObject o = Kho2.mot("quai", ma);
				dung &= o != null && o.get("vung").getAsString().equals(v) && o.get("loai").getAsString().equals("thu_dich");
			}
			JsonObject b = Kho2.mot("boss", DqRaid2.bocTrum(Kho2.tatCa("boss").keySet(), v, "", r));
			trum &= b != null && b.get("hang").getAsString().equals("B") && b.get("kieu").getAsString().equals("BO");
		}
		Kiem.dung("mọi vùng soạn đủ số quái", du && vung.size() == 13, vung.size() + " vùng " + thieu);
		Kiem.dung("quái có thật, đúng vùng, thù địch", dung, "");
		Kiem.dung("mỗi đợt nhiều nhất bốn loài", it, "");
		Kiem.dung("trùm có thật, hạng B, đi bộ", trum, "");
		Kiem.dung("vùng không có trùm thì lấy trùm vùng khác", !DqRaid2.bocTrum(Kho2.tatCa("boss").keySet(), "khong_co", "", r).isEmpty(), "");
		String mot = DqRaid2.bocTrum(Kho2.tatCa("boss").keySet(), "nether", "", r);
		Kiem.dung("con không gọi được thì bị loại khi bốc thay", DqRaid2.bocTrum(List.of(mot), "nether", mot, r).isEmpty(), mot);
		Kiem.dung("bộ máy boss chưa nhận con nào thì không bịa trùm", DqRaid2.bocTrum(List.of(), "nether", "", r).isEmpty(), "");
		JsonObject nhap = Kho2.mot("boss", mot);
		nhap.addProperty("nhap", true);
		Kiem.dung("trùm còn nháp thì không bốc", DqRaid2.bocTrum(List.of(mot), "nether", "", r).isEmpty(), mot);
		nhap.remove("nhap");
		boolean khac = true, du2 = true, cuoi = true;
		String truoc = "";
		for (int i = 0; i < 60; i++) {
			String v = DqRaid2.datDeThuong(Kho2.tatCa("boss").keySet(), r);
			khac &= vung.contains(v) && !v.equals(truoc);
			truoc = v;
			for (int dot = 1; dot <= 5; dot++) {
				MoRaid.Dot d = DqRaid2.dotThuong(dot, 5, i % 7, 1 + i, r);
				if (dot < 5) du2 &= d.boss().isEmpty() && d.quai().size() == MayTrang.soQuai(i % 7, dot, 1 + i);
				else cuoi &= d.quai().size() == 12 && Kho2.mot("boss", d.boss()) != null;
			}
		}
		Kiem.dung("hai trận liền không cùng vùng", khac, truoc);
		Kiem.dung("đợt thường đủ số quái, không có trùm", du2, "");
		Kiem.dung("đợt cuối có một trùm có thật và 12 lính", cuoi, "");
		Kiem.dung("lý do thiếu dấu chấm được thêm, có rồi thì giữ", TranRaid.cau("Hết giờ").equals("Hết giờ.") && TranRaid.cau("Chạy!").equals("Chạy!") && TranRaid.cau(null).isEmpty(), "");
		Kiem.xong();
	}
}
