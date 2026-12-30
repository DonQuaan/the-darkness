package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.item.ItemStack;

/** Lớp bọc chiêu báo mở, đóng đúng một lần trong mọi ngả kết thúc; chiêu ghép; chia lời; đồ mặc. */
public class ThuChieuBoc {
	private static final List<String> SO = new ArrayList<>();
	private static final List<LuotChieu> LUOT = new ArrayList<>();

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		boc();
		ghep();
		xepChieu();
		ngat();
		loi();
		mac();
		Kiem.xong();
	}

	/** Khuôn giả sống n tick, ghi lại khi bị cắt. */
	private static Chieu.Dien gia(String ten, int n) {
		return new Chieu.Dien() {
			@Override
			public boolean tick(int t) {
				SO.add(ten + t);
				return t + 1 < n;
			}

			@Override
			public void dut() {
				SO.add(ten + " dut");
			}
		};
	}

	private static Chieu.Dien boc(Chieu.Dien d) {
		return DlChieu.boc("thu", () -> d, mo -> SO.add(mo ? "mo" : "dong"));
	}

	private static void doi(String y, String... can) {
		Kiem.dung(y, SO.equals(List.of(can)), SO);
		SO.clear();
	}

	private static void boc() {
		Chieu.Dien d = boc(gia("a", 2));
		boolean dau = d.tick(0), sau = d.tick(1);
		d.dut();
		Kiem.dung("tra dung con hay het", dau && !sau && !d.tick(2), dau + " " + sau);
		doi("chay het: mo mot lan, dong mot lan, khong cat lai khuon da xong", "mo", "a0", "a1", "dong");

		d = boc(gia("a", 5));
		d.tick(0);
		d.dut();
		d.dut();
		doi("bi cat: khuon duoc don truoc khi bao dong", "mo", "a0", "a dut", "dong");

		boc(gia("a", 5)).dut();
		doi("cat luc chua mo thi im lang");

		d = boc(t -> {
			throw new IllegalStateException("khuon hong co y");
		});
		Kiem.dung("khuon nem loi thi chieu het, loi khong ra ngoai", !d.tick(0) && !d.tick(1), "");
		doi("nem loi: van dong mot lan", "mo", "dong");

		d = DlChieu.boc("thu", () -> {
			throw new IllegalStateException("khong dung duoc co y");
		}, mo -> SO.add(mo ? "mo" : "dong"));
		Kiem.dung("khuon khong dung duoc thi chieu het", !d.tick(0), "");
		doi("khong dung duoc: van dong mot lan", "mo", "dong");

		Chieu.Dien[] tu = new Chieu.Dien[1];
		tu[0] = boc(t -> {
			tu[0].dut(); // đòn vừa đánh làm boss đổi giai đoạn, Tran cắt chiêu ngay trong tick của nó
			return true;
		});
		Kiem.dung("bi cat ngay trong tick cua minh thi het", !tu[0].tick(0), "");
		doi("cat trong tick: dong mot lan", "mo", "dong");

		tu[0] = DlChieu.boc("thu", () -> gia("a", 5), mo -> {
			SO.add(mo ? "mo" : "dong");
			if (mo) tu[0].dut(); // người nghe cho trận dừng ngay lúc chiêu vừa mở
		});
		Kiem.dung("bi cat luc dang bao mo thi het", !tu[0].tick(0) && !tu[0].tick(1), "");
		doi("cat luc dang bao mo: khong dung khuon nua", "mo", "dong");

		tu[0] = DlChieu.boc("thu", () -> {
			tu[0].dut();
			return gia("a", 5);
		}, mo -> SO.add(mo ? "mo" : "dong"));
		Kiem.dung("bi cat luc dang dung khuon thi het", !tu[0].tick(0) && !tu[0].tick(1), "");
		doi("cat luc dang dung: khuon vua dung van duoc don", "mo", "dong", "a dut");
	}

	private static JsonObject doc(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	private static List<Chieu> dung(LoaiBoss.Kieu kieu, boolean phep, Function<String, MoDun> khuon, String... ds) {
		List<JsonObject> o = new ArrayList<>();
		for (String s : ds) o.add(doc(s));
		return DlChieu.dung(o, He.cua("tro"), kieu, 2, phep, khuon);
	}

	private static MoDun khuon(String ma) {
		return (t, l) -> {
			LUOT.add(l);
			return gia(ma, 3);
		};
	}

	private static void ghep() {
		DlNghe.them(new DlNghe.NgheTran() {
			@Override
			public void chieu(Tran t, String modun, boolean mo) {
				SO.add((mo ? "mo " : "dong ") + modun);
			}
		});
		List<Chieu> ds = dung(LoaiBoss.Kieu.BO, false, ThuChieuBoc::khuon,
			"{\"ten\":\"Một\",\"modun\":\"song\",\"gd\":1,\"st\":6}", "{\"ten\":\"Hai\",\"modun\":\"ban_loat\",\"gd\":1,\"di\":true,\"st\":6}",
			"{\"ten\":\"Đôi\",\"ghep\":[\"song\",\"hut\"],\"cach_tick\":2,\"gd\":2,\"st\":10,\"so\":{}}");
		Kiem.dung("ten, giai doan, di duoc", ds.stream().map(c -> c.ten() + c.gd() + c.diDuoc()).toList().equals(List.of("Một1false", "Hai1true", "Đôi2false")), ds.stream().map(Chieu::ten).toList());
		Chieu.Dien d = ds.get(2).tao().apply(null);
		Kiem.dung("chua tick thi chua dung khuon nao", LUOT.isEmpty(), LUOT.size());
		d.tick(0);
		d.tick(1);
		Kiem.dung("nua sau dung luc toi luot no", LUOT.size() == 1, LUOT.size());
		int t = 2;
		while (t < 50 && d.tick(t)) t++;
		doi("ghep: moi khuon mo va dong mot lan, cach dung so tick", "mo song", "song0", "song1", "song2", "dong song", "mo hut", "hut0", "hut1", "hut2", "dong hut");
		Kiem.dung("ghep het dung luc", t == 4, t);
		Kiem.dung("moi nua con 0,8 sat thuong", LUOT.size() == 2 && LUOT.stream().allMatch(l -> Math.abs(l.st - 8) < 1e-9 && l.ten.equals("Đôi")), LUOT.stream().map(l -> l.st).toList());
		LUOT.clear();

		d = ds.get(2).tao().apply(null);
		d.tick(0);
		d.dut();
		doi("cat som: nua chua mo khong bao gi", "mo song", "song0", "song dut", "dong song");
		Chieu.Dien x = ds.get(0).tao().apply(null), y = ds.get(0).tao().apply(null);
		x.tick(0);
		y.tick(0);
		x.dut();
		Kiem.dung("hai luot cua mot chieu khong dung chung trang thai", y.tick(1), "");
		SO.clear();

		LUOT.clear();
		String nem = "{\"ten\":\"Bắn\",\"modun\":\"ban_loat\",\"st\":6}";
		dung(LoaiBoss.Kieu.BO, false, ThuChieuBoc::khuon, nem, nem, nem).getFirst().tao().apply(null).tick(0);
		dung(LoaiBoss.Kieu.BO, true, ThuChieuBoc::khuon, nem, nem, nem).getFirst().tao().apply(null).tick(0);
		Kiem.dung("than khong co don goc thi moi chieu thanh phep", !LUOT.get(0).phep && LUOT.get(1).phep, "");
	}

	private static String chieu(String modun, int gd) {
		return "{\"ten\":\"" + modun + "\",\"modun\":\"" + modun + "\",\"gd\":" + gd + "}";
	}

	private static List<String> ten(List<Chieu> ds) {
		return ds.stream().map(c -> c.ten() + c.gd()).toList();
	}

	private static void xepChieu() {
		Function<String, MoDun> thieuSong = m -> m.equals("song") ? null : khuon(m);
		List<String> ra = ten(dung(LoaiBoss.Kieu.BAY, false, thieuSong, chieu("song", 1), chieu("bo_nhao", 1), chieu("hut", 1), chieu("vung", 2)));
		Kiem.dung("boss bay mat chieu dau: bo nhao van o cho thu hai", ra.equals(List.of("hut1", "bo_nhao1", "vung2")), ra);
		Kiem.nem("boss bay khong co bo nhao", () -> dung(LoaiBoss.Kieu.BAY, false, ThuChieuBoc::khuon, chieu("song", 1), chieu("hut", 1), chieu("vung", 2)));
		ra = ten(dung(LoaiBoss.Kieu.BO, false, thieuSong, chieu("song", 1), chieu("hut", 1), chieu("vung", 2), chieu("lao", 2)));
		Kiem.dung("giai doan 1 con mot chieu thi mo som them mot", ra.equals(List.of("hut1", "vung1", "lao2")), ra);
	}

	/** Cờ "ngat" của khuôn thành số tick còn ngắt được của chiêu; chiêu ghép theo khuôn đầu. */
	private static void ngat() {
		Kiem.dung("khuon co co: ngat duoc trong luc bao truoc cua khuon", DlChieu.hanNgat(doc("{\"ngat\":true,\"bao\":30}")) == 30, "");
		Kiem.dung("khong co co, co la sai, khong khai: khong ngat duoc", DlChieu.hanNgat(doc("{\"bao\":30}")) == 0 && DlChieu.hanNgat(doc("{\"ngat\":false,\"bao\":30}")) == 0 && DlChieu.hanNgat(null) == 0, "");
		List<Chieu> ds = dung(LoaiBoss.Kieu.BO, false, ThuChieuBoc::khuon, chieu("song", 1), chieu("hut", 2), chieu("lao", 2), "{\"ten\":\"Đôi\",\"ghep\":[\"hut\",\"song\"],\"gd\":2}");
		int hut = DlChieu.hanNgat(Kho2.mot("modun", "hut")), song = DlChieu.hanNgat(Kho2.mot("modun", "song"));
		Kiem.dung("chieu mang dung han cua khuon trong kho, chieu ghep theo khuon dau", hut > 0 && song == 0 && ds.stream().map(Chieu::ngat).toList().equals(List.of(song, hut, 0, hut)), ds.stream().map(Chieu::ngat).toList());
		List<Chieu> mo = new ArrayList<>(List.of(new Chieu("a", 1, false, t -> gia("a", 1)), new Chieu("b", 2, true, t -> gia("b", 1), 26)));
		DlChieu.moDau(mo);
		Kiem.dung("mo som mot chieu khong lam mat han ngat", mo.get(1).gd() == 1 && mo.get(1).diDuoc() && mo.get(1).ngat() == 26, mo.get(1).ngat());
	}

	private static void loi() {
		Kiem.dung("chia deu, giu thu tu", DlLoi.chia(List.of(1, 2, 3, 4, 5), 2).equals(List.of(List.of(1, 2, 3), List.of(4, 5))), DlLoi.chia(List.of(1, 2, 3, 4, 5), 2));
		Kiem.dung("it cau hon giai doan thi nhom sau rong", DlLoi.chia(List.of(1), 3).equals(List.of(List.of(1), List.of(), List.of())), DlLoi.chia(List.of(1), 3));
		var kho = DlLoi.kho(doc("{\"ra_mat\":[\"a\"],\"doi_pha\":[\"b\",\"c\"],\"thua\":[\"d\"]}"), 3);
		Kiem.dung("ra mat, tung giai doan, thua dung cho", kho.stream().map(x -> x.getFirst().chu()).toList().equals(List.of("a", "b", "c", "d")), kho.size());
		Kiem.dung("mau nhan nhat hon mau loi, khong tran kenh", DlLoi.nhat(0) == 0x808080 && DlLoi.nhat(0xFFFFFF) == 0xFFFFFF && DlLoi.nhat(0xD32F2F) == 0xE99797, Integer.toHexString(DlLoi.nhat(0xD32F2F)));
	}

	private static void mac() {
		var ds = DlMac.doc(doc("{\"CHEST\":{\"mon\":\"leather_chestplate\",\"nhuom\":\"D32F2F\",\"vien\":[\"gold\",\"dune\"]},\"MAINHAND\":{\"mon\":\"mace\"},\"LEGS\":{\"mon\":\"leather_leggings\",\"nhuom\":\"102030\",\"vien\":[\"khong_co\",\"dune\"]}}"));
		var so = VanillaRegistries.createWorldLookup();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(so).forEach(x -> x.apply()); // server làm việc này lúc mở thế giới; chưa làm thì chưa dựng được món
		ItemStack ao = DlMac.dung(ds.get(0), so), bua = DlMac.dung(ds.get(1), so), quan = DlMac.dung(ds.get(2), so);
		Kiem.dung("ao nhuom dung mau, co vien", ao.get(DataComponents.DYED_COLOR).rgb() == 0xD32F2F && ao.has(DataComponents.TRIM), ao);
		Kiem.dung("vu khi khong nhuom, khong vien, khong chi so", !bua.has(DataComponents.DYED_COLOR) && !bua.has(DataComponents.TRIM) && !bua.has(DataComponents.ATTRIBUTE_MODIFIERS), bua);
		Kiem.dung("vien la khong lam mat mon", quan.has(DataComponents.DYED_COLOR) && !quan.has(DataComponents.TRIM), quan);
		Kiem.nem("vien thieu kieu", () -> DlMac.doc(doc("{\"HEAD\":{\"mon\":\"iron_helmet\",\"vien\":[\"gold\"]}}")));
	}
}
