package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.ThamSo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;

/** Tuyết Phủ, Xác Lính: nấc tuyết, ô sưởi được, sổ lính chết, túi mảnh sáng và phần máu mảnh lấy đi. */
public class ThuLuatSanBon {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		tuyet();
		lua();
		linh();
		manh();
		goiLinh();
		Kiem.xong();
	}

	private static double muc(String ma, String ten, String muc) {
		return Kho2.mot("luatsan", ma).getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void khai() throws Exception {
		String[][] can = {{"tuyet_phu", "day"}, {"xac_linh", "st"}};
		for (String[] c : can) {
			JsonObject k = Kho2.mot("luatsan", c[0]);
			Kiem.dung(c[0] + ": dung duoc lop", Khoi2.dung(k.get("lop").getAsString()) instanceof LuatSan, k.get("lop"));
			Kiem.dung(c[0] + ": du tham so", new ThamSo(k, new JsonObject(), 0).co(c[1]), c[1]);
		}
		Kiem.dung("co khoi tuyet", BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace("snow")), "snow");
		Kiem.dung("co mon manh tim", BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace("amethyst_shard")), "amethyst_shard");
	}

	private static void tuyet() {
		for (String m : new String[] {"tu", "mac", "den"}) {
			int day = (int) muc("tuyet_phu", "day", m);
			Kiem.dung("day " + day + ": 99 tick chua co nac, 100 tick nac 1", LsTuyetPhu.nac(99, day) == 0 && LsTuyetPhu.nac(100, day) == 1, LsTuyetPhu.nac(100, day));
			int t = 0, nhip = 0;
			while (LsTuyetPhu.nac(t, day) < day) {
				t = LsTuyetPhu.tich(t, LsTuyetPhu.NHIP, day);
				nhip++;
			}
			Kiem.dung("day " + day + ": moi nac dung 100 tick", nhip * LsTuyetPhu.NHIP == day * 100, nhip * LsTuyetPhu.NHIP);
			Kiem.dung("day " + day + ": khong tich qua muc day", LsTuyetPhu.tich(t, 1000, day) == day * 100, LsTuyetPhu.tich(t, 1000, day));
			Kiem.dung("day " + day + ": het co du 24 mang, khong tuyet thi khong mang", LsTuyetPhu.soMang(day, day) == 24 && LsTuyetPhu.soMang(0, day) == 0, LsTuyetPhu.soMang(day, day));
			boolean tang = true;
			for (int n = 1; n <= day; n++) tang &= LsTuyetPhu.soMang(n, day) > LsTuyetPhu.soMang(n - 1, day);
			Kiem.dung("day " + day + ": nac nao cung thay them tuyet", tang, "");
			Kiem.dung("day " + day + ": cham nhat van con chay duoc", 1 + LsTuyetPhu.cham(day) >= 0.6, 1 + LsTuyetPhu.cham(day));
		}
		Kiem.gan("moi nac cham 6 phan tram", LsTuyetPhu.cham(3), -0.18, 1e-9);
		Kiem.dung("nac ngoai khoang van giu so mang trong 0..24", LsTuyetPhu.soMang(9, 2) == 24 && LsTuyetPhu.soMang(-1, 2) == 0, LsTuyetPhu.soMang(9, 2));
		String hat = Kho2.mot("bang", "he").getAsJsonObject("muc").getAsJsonObject("tro").get("hat").getAsString();
		Kiem.dung("he tro la he lua", LsTuyetPhu.heLua("tro") && hat.equals("flame"), hat);
		Kiem.dung("he khac khong phai lua", !LsTuyetPhu.heLua("suong") && !LsTuyetPhu.heLua("") && !LsTuyetPhu.heLua("loi"), "");
	}

	private static void lua() {
		Kiem.dung("lua, lua hon, dung nham suoi duoc", LsTuyetPhu.lua(Blocks.FIRE.defaultBlockState()) && LsTuyetPhu.lua(Blocks.SOUL_FIRE.defaultBlockState())
			&& LsTuyetPhu.lua(Blocks.LAVA.defaultBlockState()), "");
		var bep = Blocks.CAMPFIRE.defaultBlockState();
		Kiem.dung("lua trai dang chay thi suoi, tat thi khong", LsTuyetPhu.lua(bep.setValue(CampfireBlock.LIT, true)) && !LsTuyetPhu.lua(bep.setValue(CampfireBlock.LIT, false)), "");
		Kiem.dung("tuyet, da, nuoc khong suoi", !LsTuyetPhu.lua(Blocks.SNOW.defaultBlockState()) && !LsTuyetPhu.lua(Blocks.STONE.defaultBlockState())
			&& !LsTuyetPhu.lua(Blocks.WATER.defaultBlockState()), "");
		Kiem.dung("trong 3 khoi", LsTuyetPhu.trongTam(3, 0, 0) && LsTuyetPhu.trongTam(0, 2, -3) && LsTuyetPhu.trongTam(2, -1, 2), "");
		Kiem.dung("ngoai 3 khoi", !LsTuyetPhu.trongTam(4, 0, 0) && !LsTuyetPhu.trongTam(3, 0, 1) && !LsTuyetPhu.trongTam(0, 3, 0), "");
	}

	private static void linh() {
		UUID a = new UUID(0, 1), b = new UUID(0, 2);
		Map<UUID, String> theo = new HashMap<>();
		java.util.Set<String> ha = new java.util.HashSet<>();
		Map<UUID, String> nay = new HashMap<>(Map.of(a, "a", b, "b"));
		Kiem.dung("linh moi chi ghi so", LsXacLinh.vuaHa(theo, nay, ha::contains).isEmpty() && theo.size() == 2, theo.size());
		ha.add("a");
		Kiem.dung("con trong tran thi chua xet", LsXacLinh.vuaHa(theo, nay, ha::contains).isEmpty(), "");
		nay.remove(a);
		List<String> ra = LsXacLinh.vuaHa(theo, nay, ha::contains);
		Kiem.dung("linh bi ha thi roi manh", ra.equals(List.of("a")), ra);
		Kiem.dung("moi con chi mot lan", LsXacLinh.vuaHa(theo, nay, ha::contains).isEmpty(), "");
		nay.remove(b);
		Kiem.dung("roi tran ma khong bi ha thi khong roi manh", LsXacLinh.vuaHa(theo, nay, ha::contains).isEmpty() && theo.isEmpty(), theo.size());
		Kiem.dung("don ket lieu de lai 1 mau", LsXacLinh.biHa(300, 1, 24) && LsXacLinh.biHa(10, 0, 24), "");
		Kiem.dung("het gio, du con 1 mau, khong tinh", !LsXacLinh.biHa(0, 1, 24) && !LsXacLinh.biHa(-5, 1, 24), "");
		Kiem.dung("bi don luc con khoe khong tinh", !LsXacLinh.biHa(300, 24, 24), "");
		Kiem.dung("bong phan than khong tinh", !LsXacLinh.biHa(300, 1, 1), "");
	}

	private static void manh() {
		LsXacLinh.Tui tui = new LsXacLinh.Tui();
		UUID a = new UUID(0, 1), b = new UUID(0, 2);
		Kiem.dung("tay khong thi khong dung duoc", !tui.dung(a) && tui.con(a) == 0, tui.con(a));
		Kiem.dung("giu toi da 3 manh", tui.nhat(a) && tui.nhat(a) && tui.nhat(a) && !tui.nhat(a) && tui.con(a) == 3, tui.con(a));
		Kiem.dung("tui rieng tung nguoi", tui.nhat(b) && tui.con(b) == 1, tui.con(b));
		Kiem.dung("moi don ton mot manh", tui.dung(a) && tui.con(a) == 2, tui.con(a));
		tui.giuLai(b::equals);
		Kiem.dung("nguoi thoat thi bo so", tui.con(a) == 0 && tui.con(b) == 1, tui.con(a));

		for (String m : new String[] {"tu", "mac", "den"}) {
			double st = muc("xac_linh", "st", m);
			Kiem.gan("st " + st + ": lay dung phan mau toi da", LsXacLinh.sauManh(800, 1000, st, 0), 800 - 1000 * st, 1e-3);
		}
		Kiem.gan("khong qua vach doi giai doan", LsXacLinh.sauManh(505, 1000, 0.02, 0.5f), 500, 1e-3);
		Kiem.gan("dung ngay vach thi khong tru", LsXacLinh.sauManh(500, 1000, 0.02, 0.5f), 500, 1e-3);
		Kiem.gan("duoi vach khong bom mau len", LsXacLinh.sauManh(480, 1000, 0.02, 0.5f), 480, 1e-3);
		Kiem.gan("khong ket lieu boss", LsXacLinh.sauManh(5, 1000, 0.02, 0), 1, 1e-6);
		Kiem.gan("mau duoi 1 thi giu nguyen", LsXacLinh.sauManh(0.5f, 1000, 0.02, 0), 0.5, 1e-6);
		Kiem.dung("buoc qua thi nhat", LsXacLinh.chamToi(1, 0, 0.5) && !LsXacLinh.chamToi(1.5, 0, 0) && !LsXacLinh.chamToi(0, 3, 0), "");
		Kiem.dung("manh nam 10 giay, tu roi moi 40 giay", LsXacLinh.SONG == 200 && LsXacLinh.TU_ROI == 800, LsXacLinh.TU_ROI);
	}

	private static JsonObject boss(String chieu) {
		return JsonParser.parseString("{\"chieu\":[" + chieu + "]}").getAsJsonObject();
	}

	private static void goiLinh() {
		Kiem.dung("chieu goi linh", LsXacLinh.coGoiLinh(boss("{\"modun\":\"song\"},{\"modun\":\"goi_linh\"}"), 1), "");
		Kiem.dung("goi linh trong chieu ghep", LsXacLinh.coGoiLinh(boss("{\"ghep\":[\"lao\",\"goi_linh\"]}"), 1), "");
		for (String c : new String[] {"{\"gd\":2,\"modun\":\"goi_linh\"}", "{\"gd\":2,\"ghep\":[\"lao\",\"goi_linh\"]}"}) {
			JsonObject o = boss("{\"modun\":\"song\"}," + c);
			Kiem.dung("goi linh mo o giai doan 2 thi giai doan 1 phai tu roi", !LsXacLinh.coGoiLinh(o, 1) && LsXacLinh.coGoiLinh(o, 2) && LsXacLinh.coGoiLinh(o, 3), c);
		}
		for (String m : new String[] {"goi_linh", "he_khien", "mam_hoi_mau"})
			Kiem.dung(m + ": khuon co that va tinh la goi linh", Kho2.mot("modun", m) != null && LsXacLinh.coGoiLinh(boss("{\"modun\":\"" + m + "\"}"), 1), m);
		Kiem.dung("boss chi co don danh", !LsXacLinh.coGoiLinh(boss("{\"modun\":\"song\"},{\"ghep\":[\"lao\",\"loc_duoi\"]}"), 3), "");
		Kiem.dung("khong co du lieu thi tu roi", !LsXacLinh.coGoiLinh(null, 3) && !LsXacLinh.coGoiLinh(new JsonObject(), 3), "");
		int co = 0, khong = 0;
		for (JsonObject o : Kho2.tatCa("boss").values()) {
			if (LsXacLinh.coGoiLinh(o, 9)) co++;
			else khong++;
		}
		Kiem.dung("doc duoc bang boss that, co ca hai loai", co > 0 && khong > 0, co + " goi linh, " + khong + " khong");
		for (String ma : new String[] {"bien_sau_do_doc", "long_dat_ba_det", "nether_co_nguc_vuong", "nui_bang_lang_chua", "phe_tich_hoa_hon", "phe_tich_vua_vo_tang"}) {
			JsonObject o = Kho2.mot("boss", ma);
			Kiem.dung(ma + ": giai doan 1 tu roi, giai doan 2 cho linh guc", o != null && !LsXacLinh.coGoiLinh(o, 1) && LsXacLinh.coGoiLinh(o, 2), ma);
		}
	}
}
