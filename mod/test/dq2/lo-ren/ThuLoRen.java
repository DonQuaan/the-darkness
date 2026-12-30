package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Lò rèn ngoài game: mã bậc kế, giá, giữ dữ liệu khi lên bậc, và không mất gì khi việc không thành. */
public class ThuLoRen {
	/** Sổ giả: cùng luật "đủ cả bảng mới trừ" như NguyenLieu.tru. */
	static final class SoGia implements LoRen.Vi {
		final Map<String, Long> so = new HashMap<>();
		int lanTru;

		SoGia co(String k, long n) {
			so.put(k, n);
			return this;
		}

		@Override
		public long so(String k) {
			return so.getOrDefault(k, 0L);
		}

		@Override
		public boolean tru(Map<String, Long> gia) {
			for (var e : gia.entrySet()) if (so("nl." + e.getKey()) < e.getValue()) return false;
			gia.forEach((k, n) -> so.merge("nl." + k, -n, Long::sum));
			lanTru++;
			return true;
		}
	}

	static final JsonObject B07 = doc("{'ma':'b07','so':7,'gia':{'tro_canh':900,'dong_an':40,'than_hon':24},'dieu_kien':{'vat_chung':10,'boss_hang':'A'}}");
	static final JsonObject B12 = doc("{'ma':'b12','so':12,'gia':{'sap_rang_dong':30,'tro_canh':5}}");
	static HolderLookup.Provider so;
	static int seri = 100;

	static JsonObject doc(String s) {
		return JsonParser.parseString(s.replace('\'', '"')).getAsJsonObject();
	}

	/** Thay cho DungMon2: món có tên, mô tả riêng của mã và dấu dq2 với seri mới mỗi lần dựng. */
	static ItemStack tao(String ma, int bac, HolderLookup.Provider x) {
		if (LoRen.bacCay(ma) == 0) return ItemStack.EMPTY;
		ItemStack s = new ItemStack(bac < 7 ? Items.DIAMOND_SWORD : Items.NETHERITE_SWORD);
		s.set(DataComponents.CUSTOM_NAME, Component.literal("Tên gốc " + ma));
		s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Mô tả " + ma))));
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> {
			CompoundTag d = new CompoundTag();
			d.putString("m", ma);
			d.putInt("v", 1);
			d.putInt("bac", bac);
			d.putInt("sr", ++seri);
			d.putString("chu", "");
			t.put("dq2", d);
		});
		return s;
	}

	static ItemStack monCu(String ma) {
		ItemStack s = tao(ma, LoRen.bacCay(ma), so);
		Holder<Enchantment> sac = so.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
		var phep = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		phep.set(sac, 5);
		s.set(DataComponents.ENCHANTMENTS, phep.toImmutable());
		s.set(DataComponents.CUSTOM_NAME, Component.literal("Con Dao Của Bà"));
		s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Cường hoá +7").withStyle(x -> x.withInsertion("qt:giap")), Component.literal("Mô tả " + ma))));
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> {
			t.putInt("giap_vk", 7);
			CompoundTag d = t.getCompoundOrEmpty("dq2").copy();
			d.putInt("sr", 42);
			d.putString("chu", "chu-cu");
			CompoundTag lo = new CompoundTag();
			lo.putInt("lan", 6);
			d.put("lo", lo);
			t.put("dq2", d);
		});
		return s;
	}

	static SoGia du() {
		return new SoGia().co("nl.tro_canh", 1000).co("nl.dong_an", 40).co("nl.than_hon", 25).co("nl.vat_chung", 10).co("boss2.hang.a", 3).co("nl.sap_rang_dong", 30);
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		so = VanillaRegistries.createWorldLookup();
		// thành phần mặc định của món chỉ được gắn khi mở thế giới; ngoài game phải tự gắn
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(so).forEach(x -> x.apply());
		Noi.mon = ThuLoRen::tao;
		ma();
		gia();
		hangBoss();
		giuDuLieu();
		khongMat();
		doiNhanhVaHopNhanh();
		trang();
		duLieuThat();
		nhanLai();
		dungThat();
		trangDoNghe();
		Kiem.xong();
	}

	static void ma() {
		Kiem.dung("I lên II", LoRen.maKe("cay_hiep_si_01", "").equals("cay_hiep_si_02"), LoRen.maKe("cay_hiep_si_01", ""));
		Kiem.dung("V lên VI chưa rẽ nhánh", LoRen.maKe("cay_hiep_si_05", "a").equals("cay_hiep_si_06"), LoRen.maKe("cay_hiep_si_05", "a"));
		Kiem.dung("VI lên VII theo nhánh chọn", LoRen.maKe("cay_phong_an_su_06", "a").equals("cay_phong_an_su_07_a") && LoRen.maKe("cay_phong_an_su_06", "b").equals("cay_phong_an_su_07_b"), LoRen.maKe("cay_phong_an_su_06", "b"));
		Kiem.dung("VI chưa chọn nhánh thì chưa có đích", LoRen.maKe("cay_hiep_si_06", "").isEmpty(), "");
		Kiem.dung("VII giữ nhánh đang theo, không nghe nhánh khác", LoRen.maKe("cay_hiep_si_07_b", "a").equals("cay_hiep_si_08_b"), LoRen.maKe("cay_hiep_si_07_b", "a"));
		Kiem.dung("X lên XI", LoRen.maKe("cay_hiep_si_10_a", "").equals("cay_hiep_si_11_a"), LoRen.maKe("cay_hiep_si_10_a", ""));
		Kiem.dung("XI lên XII hợp nhánh", LoRen.maKe("cay_hiep_si_11_a", "").equals("cay_hiep_si_12") && LoRen.maKe("cay_hiep_si_11_b", "").equals("cay_hiep_si_12"), LoRen.maKe("cay_hiep_si_11_b", ""));
		Kiem.dung("XII là đỉnh, món độc bản không lên", LoRen.maKe("cay_hiep_si_12", "a").isEmpty() && LoRen.maKe("doc_bai_trieu_mo_neo", "a").isEmpty() && LoRen.maKe("", "a").isEmpty(), "");
		Kiem.dung("đổi nhánh giữ bậc", LoRen.maDoiNhanh("cay_hiep_si_09_a").equals("cay_hiep_si_09_b") && LoRen.maDoiNhanh("cay_hiep_si_06").isEmpty() && LoRen.maDoiNhanh("cay_hiep_si_12").isEmpty(), LoRen.maDoiNhanh("cay_hiep_si_09_a"));
	}

	static void gia() {
		Kiem.dung("đồ nghề bằng 0,6 giá bậc, tròn lên", LoRen.gia(B07, 0.6).equals(Map.of("tro_canh", 540L, "dong_an", 24L, "than_hon", 15L)), LoRen.gia(B07, 0.6));
		Kiem.dung("0,6 x 5 đúng bằng 3", LoRen.gia(B12, 0.6).get("tro_canh") == 3, LoRen.gia(B12, 0.6));
		Kiem.dung("chưa điền giá thì rỗng", LoRen.gia(doc("{'gia':{}}"), 1).isEmpty() && LoRen.gia(null, 1).isEmpty(), "");
		Kiem.dung("Vật Chứng không bao giờ nằm trong phần phải trừ", !LoRen.gia(doc("{'gia':{'vat_chung':3,'tro_canh':1}}"), 1).containsKey("vat_chung"), "");
		Kiem.gan("bậc thu 1,25 thì chịu 0,8", LoRen.chiu(doc("{'thu':1.25}")), 0.8, 1e-9);
		Kiem.dung("không cầm gì thì chịu như thường", LoRen.chiu(LoRen.bac(0)) == 1 && LoRen.chiu(doc("{'thu':0}")) == 1, "");
	}

	/** Hạ boss hạng cao hơn thì tính luôn cho hạng thấp, không tính ngược lại; đọc ở ba bậc thật trong dữ liệu. */
	static void hangBoss() {
		String[][] ds = {{"4", "B", "bas"}, {"7", "A", "as"}, {"10", "S", "s"}};
		for (String[] d : ds) for (String ha : List.of("b", "a", "s")) {
			LoRen.Can c = LoRen.can(LoRen.bac(Integer.parseInt(d[0])), "hiep_si", false, new SoGia().co("boss2.hang." + ha, 2)::so).getLast();
			Kiem.dung("bậc " + d[0] + " đòi hạng " + d[1] + ", đã hạ hạng " + ha, c.ten().startsWith("Hạ một boss hạng " + d[1]) && c.can() == 1 && c.du() == d[2].contains(ha), c);
		}
		Kiem.dung("chưa hạ con nào thì chưa đủ", LoRen.daHa("B", k -> 0) == 0, "");
		Kiem.dung("chữ nói rõ hạng cao hơn cũng được", LoRen.can(LoRen.bac(4), "hiep_si", false, k -> 0).getLast().ten().equals("Hạ một boss hạng B trở lên")
			&& LoRen.can(LoRen.bac(10), "hiep_si", false, k -> 0).getLast().ten().equals("Hạ một boss hạng S"), "");
		ItemStack cu = monCu("cay_hiep_si_06");
		Kiem.dung("chỉ hạ hạng S vẫn lên được bậc đòi hạng A", LoRen.nang(cu, "cay_hiep_si_07_a", B07, false, so, du().co("boss2.hang.a", 0).co("boss2.hang.s", 1)).xong(), "");
	}

	static void giuDuLieu() {
		ItemStack cu = monCu("cay_hiep_si_06"), truoc = cu.copy();
		SoGia v = du();
		LoRen.KetQua k = LoRen.nang(cu, "cay_hiep_si_07_a", B07, false, so, v);
		Kiem.dung("đủ thì lên bậc", k.xong(), k.loi());
		CompoundTag d = Mon2.dau(k.mon());
		Kiem.dung("mã và bậc mới", d != null && d.getStringOr("m", "").equals("cay_hiep_si_07_a") && d.getIntOr("bac", 0) == 7, d);
		if (d == null) return;
		Kiem.dung("giữ seri, chủ, sổ lò", d.getIntOr("sr", 0) == 42 && d.getStringOr("chu", "").equals("chu-cu") && d.getCompoundOrEmpty("lo").getIntOr("lan", 0) == 6, d);
		Kiem.dung("giữ cấp Cường Hoá", k.mon().get(DataComponents.CUSTOM_DATA).copyTag().getIntOr("giap_vk", 0) == 7, "");
		Kiem.dung("giữ tên người chơi đặt", k.mon().getHoverName().getString().equals("Con Dao Của Bà"), k.mon().getHoverName().getString());
		Kiem.dung("giữ phép", k.mon().getEnchantments().equals(cu.getEnchantments()) && !k.mon().getEnchantments().isEmpty(), k.mon().getEnchantments());
		List<String> dong = k.mon().get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		Kiem.dung("giữ dòng Cường Hoá, mô tả theo món mới", dong.equals(List.of("Cường hoá +7", "Mô tả cay_hiep_si_07_a")), dong);
		Kiem.dung("hình nền theo món mới", k.mon().is(Items.NETHERITE_SWORD), BuiltInRegistries.ITEM.getKey(k.mon().getItem()));
		Kiem.dung("trừ đúng giá, Vật Chứng còn nguyên", v.so("nl.tro_canh") == 100 && v.so("nl.dong_an") == 0 && v.so("nl.than_hon") == 1 && v.so("nl.vat_chung") == 10 && v.lanTru == 1, v.so);
		Kiem.dung("món đưa vào không bị sửa", ItemStack.matches(cu, truoc), "");
		ItemStack tron = tao("cay_hiep_si_01", 1, so);
		LoRen.KetQua k2 = LoRen.nang(tron, "cay_hiep_si_02", doc("{'gia':{'tro_canh':30}}"), false, so, du());
		Kiem.dung("chưa đặt tên thì lấy tên của bậc mới", k2.xong() && k2.mon().getHoverName().getString().equals("Tên gốc cay_hiep_si_02"), k2.mon().getHoverName().getString());
	}

	static void khongMat() {
		ItemStack cu = monCu("cay_hiep_si_06");
		thuHong("thiếu một thứ", cu, "cay_hiep_si_07_a", B07, false, du().co("nl.than_hon", 23));
		thuHong("thiếu Vật Chứng", cu, "cay_hiep_si_07_a", B07, false, du().co("nl.vat_chung", 9));
		thuHong("chưa hạ boss đúng hạng", cu, "cay_hiep_si_07_a", B07, false, du().co("boss2.hang.a", 0).co("boss2.hang.b", 9));
		thuHong("bậc chưa mở", cu, "cay_hiep_si_07_a", doc("{'gia':{}}"), false, du());
		thuHong("không có dữ liệu bậc", cu, "cay_hiep_si_07_a", null, false, du());
		thuHong("nhảy cóc hai bậc", cu, "cay_hiep_si_08_a", B07, false, du());
		thuHong("sang vai khác", cu, "cay_te_tu_07_a", B07, false, du());
		thuHong("tụt bậc", cu, "cay_hiep_si_05", B07, false, du());
		thuHong("tay không", ItemStack.EMPTY, "cay_hiep_si_07_a", B07, false, du());
		thuHong("đồ thường", new ItemStack(Items.STONE), "", B07, false, du());
		thuHong("món nhiều hơn một cái", cu.copyWithCount(2), "cay_hiep_si_07_a", B07, false, du());
		Noi.mon = (ma, bac, x) -> ItemStack.EMPTY;
		thuHong("lò không dựng được món", cu, "cay_hiep_si_07_a", B07, false, du());
		Noi.mon = (ma, bac, x) -> {
			throw new IllegalStateException("thử lỗi khi dựng");
		};
		thuHong("lỗi giữa lúc dựng món", cu, "cay_hiep_si_07_a", B07, false, du());
		Noi.mon = ThuLoRen::tao;
	}

	static void thuHong(String y, ItemStack cu, String den, JsonObject bac, boolean lua, SoGia v) {
		Map<String, Long> soTruoc = Map.copyOf(v.so);
		ItemStack truoc = cu.copy();
		LoRen.KetQua k = LoRen.nang(cu, den, bac, lua, so, v);
		Kiem.dung(y + ": không lên, không mất gì, có nói lý do", !k.xong() && !k.loi().isEmpty() && v.so.equals(soTruoc) && v.lanTru == 0 && ItemStack.matches(cu, truoc), k.loi());
	}

	static void doiNhanhVaHopNhanh() {
		ItemStack cu = monCu("cay_hiep_si_11_a");
		SoGia v = du();
		LoRen.KetQua k = LoRen.doiNhanh(cu, so, v);
		Kiem.dung("đổi nhánh tốn đúng 1 sáp, giữ seri và bậc", k.xong() && Mon2.ma(k.mon()).equals("cay_hiep_si_11_b") && Mon2.bac(k.mon()) == 11 && Mon2.dau(k.mon()).getIntOr("sr", 0) == 42 && v.so("nl.sap_rang_dong") == 29, v.so);
		SoGia het = new SoGia();
		Kiem.dung("hết sáp thì không đổi được", !LoRen.doiNhanh(cu, so, het).xong() && het.lanTru == 0, "");
		Kiem.dung("món chưa rẽ nhánh thì không có gì để đổi", !LoRen.doiNhanh(monCu("cay_hiep_si_06"), so, du()).xong(), "");
		thuHong("XII khi chưa qua thử lửa", cu, "cay_hiep_si_12", B12, true, du().co("bac.thulua.te_tu", 1));
		LoRen.KetQua k12 = LoRen.nang(cu, "cay_hiep_si_12", B12, true, so, du().co("bac.thulua.hiep_si", 1));
		Kiem.dung("XII khi đã qua thử lửa của đúng vai", k12.xong() && Mon2.bac(k12.mon()) == 12, k12.loi());
		LoRen.KetQua kt = LoRen.nang(cu, "cay_hiep_si_12", B12, false, so, du());
		Kiem.dung("thử lửa đang tắt thì không đòi", kt.xong(), kt.loi());
	}

	static void trang() {
		Kiem.dung("số kiểu Việt", TrangLo.so(10.2).equals("10,2") && TrangLo.so(22).equals("22") && TrangLo.so(100).equals("100") && TrangLo.so(-0.5).equals("-0,5"), TrangLo.so(100));
		String cs = TrangLo.chiSo(doc("{'danh':10.2,'toc':1.6}"), doc("{'danh':12.4,'toc':1.6,'giap':2}"));
		Kiem.dung("chỉ số trước và sau", cs.equals("Sát thương 10,2 → 12,4 · Tốc đánh 1,6 · Giáp thêm 0 → 2"), cs);
		String cung = TrangLo.chiSo(doc("{'nen':'bow','danh':9.3,'toc':1}"), doc("{'nen':'bow','danh':12.1,'toc':1}"));
		Kiem.dung("cung không ghi tốc đánh", cung.equals("Sát thương 9,3 → 12,1"), cung);
		ItemStack x = monCu("cay_hiep_si_04");
		String t = TrangLo.dauTay(x), nut = "nang:cay_cuong_chien_07_b:" + TrangLo.dauTay(monCu("cay_cuong_chien_06")).replace(".2a", "." + Long.toHexString(-1L));
		Kiem.dung("mã nút dài nhất vẫn hợp lệ", new dqchung.Nut(nut, "Rèn").id().split(":").length == 3, nut);
		Kiem.dung("dấu tay của món không đổi khi chép, đổi khi lên bậc", t.equals(TrangLo.dauTay(x.copy())) && !t.equals(TrangLo.dauTay(monCu("cay_hiep_si_05"))) && TrangLo.dauTay(ItemStack.EMPTY).equals("0"), t);
		// vẽ thật với dữ liệu thật, mọi trạng thái của món đang cầm: khối, nút trong trần của màn hình
		List<ItemStack> ds = new ArrayList<>(List.of(ItemStack.EMPTY, new ItemStack(Items.STICK)));
		Kho2.tatCa("vukhi").keySet().stream().filter(m -> LoRen.bacCay(m) > 0).forEach(m -> ds.add(monCu(m)));
		int lon = 0;
		for (ItemStack s : ds) {
			var m = new dqchung.Man("so2.bac", "Lò rèn");
			TrangLo.veMon(m, s, true, k -> 5);
			JsonObject o = JsonParser.parseString(m.json()).getAsJsonObject();
			lon = Math.max(lon, m.json().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
			if (o.getAsJsonArray("khoi").isEmpty() || o.getAsJsonArray("khoi").size() > 200) lon = Integer.MAX_VALUE;
		}
		Kiem.dung("vẽ được mọi món cây đang có trong dữ liệu", lon < 30_000, ds.size() + " trạng thái, màn lớn nhất " + lon + " byte");
	}

	/** Món bậc I: lượt đầu không lấy gì, nhận lại thì trả 0,6 giá lên bậc II (đọc từ dữ liệu), thiếu thì không mất gì. */
	static void nhanLai() {
		long gia = (long) Math.ceil(Json2.so(Kho2.mot("bac", "b02").getAsJsonObject("gia"), "tro_canh", 0) * 0.6 - 1e-9), thieuMot = gia - 1;
		SoGia v = new SoGia().co("nl.tro_canh", thieuMot);
		LoRen.KetQua dau = LoRen.bacMot("cay_hiep_si_01", false, so, v);
		Kiem.dung("lượt đầu không lấy gì", dau.xong() && v.so("nl.tro_canh") == thieuMot, v.so);
		Kiem.dung("giá nhận lại là " + gia + " Tro Canh", gia > 0 && LoRen.giaBacMot(true).equals(Map.of("tro_canh", gia)), LoRen.giaBacMot(true));
		LoRen.KetQua thieu = LoRen.bacMot("cay_hiep_si_01", true, so, v);
		Kiem.dung("nhận lại mà thiếu thì không được món, không mất gì", !thieu.xong() && !thieu.loi().isEmpty() && v.so("nl.tro_canh") == thieuMot, thieu.loi());
		v.co("nl.tro_canh", gia + 15);
		Kiem.dung("đủ thì trừ đúng giá", LoRen.bacMot("cay_hiep_si_01", true, so, v).xong() && v.so("nl.tro_canh") == 15, v.so);
		Kiem.dung("phân giải bậc I vẫn không trả gì nên không sinh lời", LoPhu.hoan(LoPhu.Loai.CAY, 1, LoPhu::gia).isEmpty(), "");
		long du = 2 * gia + 7, con = du - gia; // trả xong một lần vẫn còn đủ cho lần nữa, giá nào cũng vậy
		String moi = manNhan(false, du), lai = manNhan(true, du), lai2 = manNhan(true, con), thieuMan = manNhan(true, thieuMot);
		Kiem.dung("trang nói rõ giá nhận lại", moi.contains(gia + " Tro Canh") && !moi.contains("chỉ một lần"), "");
		Kiem.dung("nút nhận lần đầu khác nút nhận lại", moi.contains("\"nhan:hiep_si:dau\"") && lai.contains("\"nhan:hiep_si:" + du + "\"") && lai.contains("Nhận lại"), "");
		Kiem.dung("nhận lại xong thì mã nút đổi, bấm đúp không trừ hai lần", lai2.contains("\"nhan:hiep_si:" + con + "\"") && !lai2.contains("\"nhan:hiep_si:" + du + "\""), "");
		Kiem.dung("thiếu thì không có nút nhận lại", !thieuMan.contains("Nhận lại") && thieuMan.contains("Kiếm ở đâu"), "");
	}

	static String manNhan(boolean daPhat, long tro) {
		var m = new dqchung.Man("so2.bac", "Lò rèn");
		TrangLo.veNhan(m, vai -> daPhat, k -> k.equals("nl.tro_canh") ? tro : 0);
		return m.json();
	}

	static void duLieuThat() {
		boolean du = true, tang = true;
		double truoc = 0;
		for (int i = 1; i <= 12; i++) {
			JsonObject b = LoRen.bac(i);
			du &= b != null && !TrangLo.tenBac(i).isEmpty();
			double thu = b == null ? 0 : Json2.so(b, "thu", 0);
			tang &= thu >= truoc && thu >= 1;
			truoc = thu;
			if (b != null) for (LoRen.Can c : LoRen.can(b, "hiep_si", i == 12, k -> 0)) du &= !c.ten().isEmpty() && !c.oDau().isEmpty() && c.can() > 0;
		}
		Kiem.dung("đủ 12 bậc, thứ nào thiếu cũng chỉ được chỗ kiếm", du, "");
		Kiem.dung("bậc cao không chịu đòn nặng hơn bậc thấp", tang, truoc);
		List<String> sai = new ArrayList<>();
		int dem = 0;
		for (var e : Kho2.tatCa("vukhi").entrySet()) {
			if (!Json2.chu(e.getValue(), "loai", "").equals("cay")) continue;
			dem++;
			String ma = e.getKey(), tu = Json2.chu(e.getValue().getAsJsonObject("nguon"), "lo_ren", "");
			boolean dung = LoRen.vaiCay(ma).equals(Json2.chu(e.getValue(), "vai", "?")) && LoRen.bacCay(ma) == Json2.nguyen(e.getValue(), "bac", 0);
			if (!tu.isEmpty()) dung &= LoRen.maKe(tu, LoRen.nhanhCay(ma)).equals(ma);
			if (!dung) sai.add(ma);
		}
		Kiem.dung("mã món cây trong dữ liệu khớp luật đặt mã của lò", dem > 0 && sai.isEmpty(), dem + " món, sai " + sai);
		Kiem.dung("món cây không lẫn vào đồ nghề", LoRen.doNghe().stream().allMatch(m -> LoRen.bacCay(m) == 0 && LoRen.bacCua(m) > 0), LoRen.doNghe());
	}

	/** Dựng bằng DungMon2 thật: chữ, chỉ số lấy theo tệp; thứ của người chơi và hệ khác đi theo. */
	static void dungThat() {
		Noi.mon = DungMon2::tao;
		String ma = "cay_hiep_si_04";
		ItemStack goc = DungMon2.tao(ma, 4, so), cu = goc.copy();
		List<Component> dong = new ArrayList<>(goc.get(DataComponents.LORE).lines());
		dong.addFirst(Component.literal("Cường hoá +7").withStyle(x -> x.withInsertion("qt:giap")));
		dong.add(Component.literal("Sổ lò: đã qua mốc 100 quái").withStyle(x -> x.withInsertion("dq2:lo")));
		cu.set(DataComponents.LORE, new ItemLore(dong));
		cu.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		CustomData.update(DataComponents.CUSTOM_DATA, cu, t -> t.putString("dq2an", "lua"));
		ItemStack moi = LoRen.dung(cu, ma, so);
		List<String> chu = moi.get(DataComponents.LORE).lines().stream().map(Component::getString).toList(), can = new ArrayList<>(List.of("Cường hoá +7"));
		goc.get(DataComponents.LORE).lines().forEach(c -> can.add(c.getString()));
		Kiem.dung("món thật: dòng Cường Hoá ở đầu, mô tả của khung viết lại đúng một lần", chu.equals(can), chu);
		Kiem.dung("món thật: seri cũ, ấn khảm và ánh lấp lánh đi theo", Mon2.dau(moi).getLongOr("sr", 0) == Mon2.dau(cu).getLongOr("sr", -1)
			&& moi.get(DataComponents.CUSTOM_DATA).copyTag().getStringOr("dq2an", "").equals("lua") && Boolean.TRUE.equals(moi.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)), Mon2.dau(moi));
		Kiem.dung("món thật: không tự thành món người chơi đặt tên, chỉ số theo tệp", !moi.has(DataComponents.CUSTOM_NAME) && moi.getHoverName().getString().equals("Trường Kiếm Đuốc Canh")
			&& moi.get(DataComponents.ATTRIBUTE_MODIFIERS).equals(goc.get(DataComponents.ATTRIBUTE_MODIFIERS)), moi.getHoverName().getString());
		Kiem.dung("món chưa có tệp thì không dựng ra gì", LoRen.dung(cu, "cay_khong_co_05", so).isEmpty(), "");

		Noi.mon = (m, bac, x) -> {
			ItemStack s = tao(m, bac, x);
			return s.isEmpty() ? s : s.transmuteCopy(Items.CROSSBOW);
		};
		ItemStack no = Noi.mon.tao("cay_tien_thu_07_b", 7, so);
		ItemStack ten = new ItemStack(Items.ARROW);
		no.set(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.ofNonEmpty(List.of(ten)));
		Kiem.dung("nỏ đã lên tên thì lên bậc vẫn còn tên", no.get(DataComponents.CHARGED_PROJECTILES).equals(LoRen.dung(no, "cay_tien_thu_08_b", so).get(DataComponents.CHARGED_PROJECTILES)), "");
		Noi.mon = ThuLoRen::tao;
	}

	/** Mọi trang đồ nghề với dữ liệu thật: đủ nguyên liệu thì món nào cũng rèn được, tay trắng thì không nút nào bấm được. */
	static void trangDoNghe() {
		dqchung.CongTac.khai(List.of("nd", "nd.vukhi", "nd.congcu"));
		Kiem.dung("công tắc tắt thì trang đồ nghề trống", nutRen(veDoNghe(0, 1_000_000)).isEmpty(), "");
		dqchung.CongTac.dat("nd", true);
		dqchung.CongTac.dat("nd.congcu", true);
		List<String> ds = LoRen.doNghe(), thay = new ArrayList<>();
		boolean gon = true, khoa = true;
		for (int i = 0; i <= (ds.size() - 1) / 10; i++) {
			JsonObject day = veDoNghe(i, 1_000_000), het = veDoNghe(i, 0);
			gon &= het.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 30_000 && het.getAsJsonArray("khoi").size() <= 200;
			for (JsonObject n : nutRen(day)) if (!n.has("tat")) thay.add(n.get("id").getAsString().split(":")[1]);
			for (JsonObject n : nutRen(het)) khoa &= n.has("tat");
		}
		Kiem.dung("đủ nguyên liệu thì đồ nghề nào cũng rèn được, kể cả bậc I", !ds.isEmpty() && thay.equals(ds), thay.size() + "/" + ds.size());
		Kiem.dung("tay trắng thì mọi nút rèn đều mờ, trang vẫn trong trần", khoa && gon, "");
		Kiem.dung("trang quá số thì về trang cuối", nutRen(veDoNghe(99, 0)).equals(nutRen(veDoNghe((ds.size() - 1) / 10, 0))), "");
		Kiem.dung("rèn xong thì mã nút cũ hết hiệu lực", !nutRen(veDoNghe(0, 1000)).getFirst().get("id").equals(nutRen(veDoNghe(0, 970)).getFirst().get("id")), "");
		Kiem.dung("đồ nghề bậc I có giá, phân giải không sinh lời", !LoRen.giaDoNghe(1).isEmpty() && LoPhu.hoan(LoPhu.Loai.DO_NGHE, 1, LoPhu::gia).isEmpty(), LoRen.giaDoNghe(1));
		boolean loi = true;
		for (int i = 1; i <= 12; i++) {
			Map<String, Long> gia = LoRen.giaDoNghe(i);
			loi &= !gia.isEmpty();
			for (var e : LoPhu.hoan(LoPhu.Loai.DO_NGHE, i, LoPhu::gia).entrySet()) loi &= e.getValue() < gia.getOrDefault(e.getKey(), 0L);
		}
		Kiem.dung("rèn rồi phân giải luôn lỗ ở cả 12 bậc", loi, "");
		dqchung.CongTac.dat("nd.congcu", false);
		dqchung.CongTac.dat("nd", false);
	}

	static JsonObject veDoNghe(int trang, long co) {
		var m = new dqchung.Man("so2.bac", "Lò rèn");
		TrangLo.veDoNghe(m, trang, k -> co);
		return JsonParser.parseString(m.json()).getAsJsonObject();
	}

	static List<JsonObject> nutRen(JsonObject man) {
		List<JsonObject> ra = new ArrayList<>();
		for (var k : man.getAsJsonArray("khoi")) if (k.getAsJsonObject().has("nut")) k.getAsJsonObject().getAsJsonArray("nut").forEach(n -> ra.add(n.getAsJsonObject()));
		return ra;
	}
}
