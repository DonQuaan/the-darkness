package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;

/** Nạp mọi tệp boss thật (từ 150 trở lên; phần mở rộng thêm boss thì số này tăng). Khuôn nào đã khai mà chưa có lớp thì thay bằng khuôn rỗng để soát hết dữ liệu; khuôn chưa khai thì chiêu bị bỏ như lúc chạy. */
public class ThuBossNap {
	private static final MoDun RONG = (t, l) -> i -> false;
	private static final Function<String, MoDun> DU = m -> Kho2.mot("modun", m) == null ? null : RONG;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		Map<String, JsonObject> tep = Kho2.tatCa("boss");
		Kiem.dung("tu 150 tep boss tro len, khong tep nao hong", tep.size() >= 150 && hong().isEmpty(), tep.size() + " " + hong());
		tungCon(tep);
		doMac(tep);
		napThat(tep);
		duLieuSai(tep.get("long_dat_ngui_quang"));
		Kiem.xong();
	}

	/** Chỉ tính tệp boss: tệp loại khác đang viết dở là việc của gói khác. */
	private static Map<String, String> hong() {
		Map<String, String> ra = new TreeMap<>(Khoi2.HONG);
		ra.keySet().removeIf(k -> !k.startsWith("boss/"));
		return ra;
	}

	private static void tungCon(Map<String, JsonObject> tep) {
		List<String> hong = new ArrayList<>();
		int nap = 0;
		int ghep = 0;
		int phep = 0;
		for (var e : tep.entrySet()) {
			JsonObject o = e.getValue();
			LoaiBoss l;
			try {
				l = DlNap.dung(o, DU);
			} catch (RuntimeException x) {
				hong.add(e.getKey() + ": " + x);
				continue;
			}
			nap++;
			JsonObject cs = o.getAsJsonObject("chi_so");
			int gd = cs.get("so_gd").getAsInt();
			if (l.soGd != gd || l.nguongGd.length != gd - 1 || l.loi.size() != gd + 1) hong.add(l.ma + ": sai so giai doan");
			if (l.mau != cs.get("mau").getAsDouble() || l.nghi != cs.get("nghi").getAsInt() || l.cuoiRieng != Json2.chu(o, "hang", "").equals("S") || !l.laDuLieu()) hong.add(l.ma + ": sai chi so");
			if (l.loi.getFirst().isEmpty() || l.loi.getLast().isEmpty()) hong.add(l.ma + ": thieu loi ra mat hoac loi thua");
			if (l.trangSuc.size() != Json2.ds(o, "trang_suc").size()) hong.add(l.ma + ": thieu khoi deo");
			if (l.kieu == LoaiBoss.Kieu.BAY && !l.chieu.get(1).ten().equals(tenNhao(o))) hong.add(l.ma + ": chieu thu hai khong phai bo nhao");
			if (l.chieu.stream().filter(c -> c.gd() == 1).count() < 2) hong.add(l.ma + ": giai doan 1 duoi hai chieu");
			if (DlNap.chemPhep(l)) phep++;
			if (DlNap.chemPhep(l) != cs.get("chem_phep").getAsBoolean()) hong.add(l.ma + ": chem_phep trong tep khong khop than");
			List<String> can = new ArrayList<>();
			for (JsonObject c : Json2.ds(o, "chieu")) {
				List<String> md = c.has("ghep") ? Json2.dsChu(c, "ghep") : List.of(c.get("modun").getAsString());
				if (md.stream().allMatch(m -> DU.apply(m) != null)) can.add(c.get("ten").getAsString());
				if (c.has("ghep")) ghep++;
			}
			if (!new TreeSet<>(can).equals(new TreeSet<>(l.chieu.stream().map(Chieu::ten).toList())) || can.size() != l.chieu.size()) hong.add(l.ma + ": chieu ra " + l.chieu.stream().map(Chieu::ten).toList() + ", can " + can);
		}
		Kiem.dung("nap du moi tep boss (tu 150 tro len), dung giai doan, chi so, ten chieu", nap >= 150 && nap == Kho2.tatCa("boss").size() && hong.isEmpty(), nap + " " + hong);
		Kiem.dung("co boss mang chieu ghep va boss danh bang phep de thu", ghep > 0 && phep > 0, ghep + " ghep, " + phep + " phep");
	}

	/** Dựng thật đồ mặc của cả 150 con: mã viền sai thì lúc chạy chỉ mất viền trong im lặng, nên phải lộ ở đây. */
	private static void doMac(Map<String, JsonObject> tep) {
		var so = VanillaRegistries.createWorldLookup();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(so).forEach(x -> x.apply());
		List<String> hong = new ArrayList<>();
		int mon = 0;
		int vien = 0;
		for (var e : tep.entrySet()) for (DlMac.Mon x : DlMac.doc(e.getValue().getAsJsonObject("mac"))) {
			ItemStack s = DlMac.dung(x, so);
			mon++;
			if (x.vien() != null) vien++;
			if (s.isEmpty() || x.vien() != null && !s.has(DataComponents.TRIM) || x.nhuom() >= 0 && !s.has(DataComponents.DYED_COLOR)) hong.add(e.getKey() + ": " + x);
		}
		Kiem.dung("do mac cua moi boss dung duoc, du mau va vien", hong.isEmpty() && mon > 0 && vien > 0, mon + " mon, " + vien + " vien " + hong);
	}

	private static String tenNhao(JsonObject o) {
		return Json2.ds(o, "chieu").get(1).get("ten").getAsString();
	}

	/** Đường thật: khuôn nào chưa có lớp thì chỉ được mất chiêu, và con không nạp phải có lý do trong HONG. */
	private static void napThat(Map<String, JsonObject> tep) {
		new DlNap().dangKy();
		int dat = LoaiBoss.duLieu().size();
		Map<String, String> hong = hong();
		Kiem.dung("moi tep hoac vao so loai hoac vao HONG", dat + hong.size() == tep.size(), dat + " + " + hong.size());
		List<String> la = hong.entrySet().stream().filter(e -> !e.getValue().contains("chieu co khuon") && !e.getValue().contains("thieu bo_nhao")).map(Object::toString).toList();
		Kiem.dung("chi hong vi thieu khuon chieu", la.isEmpty(), la);
		TreeSet<String> thieu = new TreeSet<>();
		int du = 0;
		for (JsonObject o : tep.values()) {
			int co = 0;
			boolean nhao = !"BAY".equals(Json2.chu(o, "kieu", ""));
			for (JsonObject c : Json2.ds(o, "chieu")) {
				List<String> md = c.has("ghep") ? Json2.dsChu(c, "ghep") : List.of(c.get("modun").getAsString());
				boolean x = true;
				for (String m : md) if (DlChieu.khuon(m) == null) {
					thieu.add(m);
					x = false;
				}
				if (x) co++;
				if (x && md.equals(List.of("bo_nhao"))) nhao = true;
			}
			if (co >= DlChieu.IT_NHAT && nhao) du++;
		}
		Kiem.dung("so boss vao so dung bang so con du khuon", du == dat, dat + ", khuon con thieu " + thieu.size() + " " + thieu);
		if (thieu.isEmpty()) Kiem.dung("khuon da du thi khong con nao duoc vang", dat == tep.size(), dat + " " + hong);
		Kiem.dung("12 boss goc van nguyen", LoaiBoss.values().length == 12 && LoaiBoss.theoMa("moc_tinh") == LoaiBoss.MOC_TINH, LoaiBoss.values().length);
	}

	private static void duLieuSai(JsonObject mau) {
		Kiem.nem("duoi 3 chieu co khuon thi khong nap", () -> DlNap.dung(mau, m -> m.equals("hut") || m.equals("song") ? RONG : null));
		Kiem.dung("dung 3 chieu co khuon thi nap", DlNap.dung(mau, m -> List.of("hut", "tia_xoay", "do_khien").contains(m) ? RONG : null).chieu.size() == 3, "");
		sai("than khong phai quai", mau, "\"than\":\"armor_stand\"");
		sai("than khong co", mau, "\"than\":\"khong_co\"");
		sai("mon mac khong co", mau, "\"mac\":{\"HEAD\":{\"mon\":\"khong_co\"}}");
		sai("cho mac khong co", mau, "\"mac\":{\"DAU\":{\"mon\":\"iron_helmet\"}}");
		sai("khoi deo khong co", mau, "\"trang_suc\":[{\"khoi\":\"khong_co\"}]");
		sai("thieu chi so mau", mau, "\"chi_so\":{\"giap\":1}");
		sai("chieu co tham so la", mau, "\"chieu\":[{\"ten\":\"x\",\"modun\":\"hut\",\"so\":{\"khong_co\":1}}]");
		Kiem.dung("than khong co don goc duoc nhan ra", !DlNap.coDon(EntityTypes.SNIFFER) && DlNap.coDon(EntityTypes.ZOMBIE), "");
		Kiem.dung("boss goc khong bao gio chem bang phep", java.util.Arrays.stream(LoaiBoss.values()).noneMatch(DlNap::chemPhep), "");
		Kiem.dung("he cua tieng gam", DlNap.dung(mau, DU).tiengGam == He.cua("huyet").tieng(), "");
	}

	private static void sai(String y, JsonObject mau, String de) {
		JsonObject o = mau.deepCopy();
		JsonParser.parseString("{" + de + "}").getAsJsonObject().entrySet().forEach(e -> o.add(e.getKey(), e.getValue()));
		Kiem.nem(y + " thi bi tu choi", () -> DlNap.dung(o, DU));
	}
}
