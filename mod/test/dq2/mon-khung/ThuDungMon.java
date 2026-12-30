package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.loi.Json2;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Dựng mọi món trong dữ liệu thật, mã hoá ra JSON rồi đọc lại bằng bộ đọc của game; chỉ số ra đúng số trong tệp. */
public class ThuDungMon {
	private static HolderLookup.Provider tra;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		tra = VanillaRegistries.createWorldLookup();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(tra).forEach(x -> x.apply());
		var ops = tra.createSerializationContext(JsonOps.INSTANCE);
		Set<Long> seri = new HashSet<>();
		int so = 0;
		for (String loai : List.of("vukhi", "congcu")) for (var m : Kho2.tatCa(loai).entrySet()) {
			String ma = m.getKey();
			JsonObject o = m.getValue();
			ItemStack s = DungMon2.tao(ma, 0, tra);
			so++;
			if (s.isEmpty()) {
				Kiem.dung(ma + ": dung duoc", false, "rong");
				continue;
			}
			JsonElement json = ItemStack.CODEC.encodeStart(ops, s).getOrThrow();
			ItemStack lai = ItemStack.CODEC.parse(ops, JsonParser.parseString(json.toString())).getOrThrow();
			boolean giong = ItemStack.CODEC.encodeStart(ops, lai).getOrThrow().equals(json);
			Kiem.dung(ma + ": ghi ra JSON roi doc lai van la mon ay", giong && Mon2.ma(lai).equals(ma) && Mon2.bac(lai) == Json2.nguyen(o, "bac", 0), Mon2.dau(lai));
			var d = Mon2.dau(s);
			Kiem.dung(ma + ": dau du va seri rieng", d.getIntOr("v", 0) == 1 && d.getString("chu").orElse("?").isEmpty() && seri.add(d.getLongOr("sr", 0)) && d.getLongOr("sr", 0) != 0, d.getLongOr("sr", 0));
			Kiem.dung(ma + ": mot o mot mon, co ten, co mo ta", s.getMaxStackSize() == 1 && s.getHoverName().getString().equals(Json2.chu(o, "ten", "")) && s.get(DataComponents.LORE).lines().size() >= 3, s.getHoverName().getString());
			var tt = s.get(DataComponents.ATTRIBUTE_MODIFIERS);
			if (loai.equals("vukhi")) {
				Kiem.gan(ma + ": sat thuong", tt.compute(Attributes.ATTACK_DAMAGE, 1, EquipmentSlot.MAINHAND), Json2.so(o, "danh", 0), 0.006);
				Kiem.gan(ma + ": toc danh", tt.compute(Attributes.ATTACK_SPEED, 4, EquipmentSlot.MAINHAND), Json2.so(o, "toc", 0), 0.006);
				Kiem.gan(ma + ": tam voi", tt.compute(Attributes.ENTITY_INTERACTION_RANGE, 3, EquipmentSlot.MAINHAND), 3 + Json2.so(o, "tam", 0), 0.006);
				Kiem.gan(ma + ": giap", tt.compute(Attributes.ARMOR, 0, EquipmentSlot.MAINHAND), Json2.so(o, "giap", 0), 0.006);
				Kiem.dung(ma + ": khong hong", s.has(DataComponents.UNBREAKABLE) && !s.isDamageableItem(), s.isDamageableItem());
			} else Kiem.dung(ma + ": do ben", !o.has("ben") || s.getMaxDamage() == Json2.nguyen(o, "ben", 0) && s.isDamageableItem(), s.getMaxDamage());
		}
		Kiem.dung("co mon de thu", so >= 3, so);
		rieng();
		hong();
		Kiem.xong();
	}

	/** Dữ liệu dựng tay: tệp hỏng thì rỗng chứ không ném lỗi vào nhịp game; số biên; giáo có tầm riêng. */
	private static void hong() throws Exception {
		Path goc = Files.createTempDirectory(Path.of("."), "kho"), vk = Files.createDirectories(goc.resolve("vukhi"));
		String[][] ds = {
			{"nen_la", "'nen':'khong_co_nen_nay','danh':5,'toc':1"}, {"nen_rong", "'nen':'','danh':5,'toc':1"}, {"nen_khi", "'nen':'air','danh':5,'toc':1"},
			{"so_sai", "'nen':'mace','danh':'nam','toc':1"}, {"dong_sai", "'nen':'mace','danh':5,'toc':1,'dong':['x']"},
			{"bien", "'nen':'feather','danh':1,'toc':4,'tam':-1,'giap':0,'bac':99,'hinh':'mod_la:kiem'"}, {"giao", "'nen':'netherite_spear','danh':9,'toc':1.1,'tam':1.5,'bac':3"}};
		try {
			for (String[] x : ds) Files.writeString(vk.resolve(x[0] + ".json"), ("{'ma':'" + x[0] + "','ten':'Thử'," + x[1] + "}").replace('\'', '"'));
			Kho2.nap(goc);
			for (int i = 0; i < 5; i++) Kiem.dung("tep hong " + ds[i][0] + " thi rong", Mon2.duLieu(ds[i][0]) != null && DungMon2.tao(ds[i][0], 0, tra).isEmpty(), "");
			ItemStack b = DungMon2.tao("bien", 0, tra), g = DungMon2.tao("giao", -3, tra);
			var tb = b.get(DataComponents.ATTRIBUTE_MODIFIERS);
			Kiem.dung("bac qua 12 ep ve 12, nen chong duoc con mot mon mot o, hinh la bi bo", Mon2.bac(b) == 12 && b.getMaxStackSize() == 1 && b.get(DataComponents.ITEM_MODEL).equals(new ItemStack(b.getItem()).get(DataComponents.ITEM_MODEL)), Mon2.dau(b));
			Kiem.gan("sat thuong 1 la bang tay khong", tb.compute(Attributes.ATTACK_DAMAGE, 1, EquipmentSlot.MAINHAND), 1, 1e-9);
			Kiem.gan("tam am thi ngan lai", tb.compute(Attributes.ENTITY_INTERACTION_RANGE, 3, EquipmentSlot.MAINHAND), 2, 1e-9);
			var tg = g.get(DataComponents.ATTACK_RANGE);
			var tn = new ItemStack(g.getItem()).get(DataComponents.ATTACK_RANGE);
			Kiem.dung("bac am thi lay bac trong tep", Mon2.bac(g) == 3, Mon2.bac(g));
			Kiem.gan("giao: tam rieng cua giao cung xa them, tam toi thieu giu nguyen", tg.maxReach() - tn.maxReach() + tg.minReach() - tn.minReach(), 1.5, 1e-5);
		} finally {
			Kiem.moKho();
			for (String[] x : ds) Files.deleteIfExists(vk.resolve(x[0] + ".json"));
			Files.delete(vk);
			Files.delete(goc);
		}
	}

	/** Các dòng chỉ số người chơi thấy trên món. */
	private static List<String> chuHien(ItemAttributeModifiers m) {
		List<String> ra = new ArrayList<>();
		for (var e : m.modifiers()) e.display().apply(c -> ra.add(c.getString()), null, e.attribute(), e.modifier());
		return ra;
	}

	private static void rieng() {
		var cung = DungMon2.tao("cay_tien_thu_01", 0, tra).get(DataComponents.ATTRIBUTE_MODIFIERS);
		Kiem.dung("cung ghi sat thuong moi phat, khong hien nhat moi giay", chuHien(cung).equals(List.of(" " + DungMon2.chuSo(Json2.so(Kho2.mot("vukhi", "cay_tien_thu_01"), "danh", 0)) + " sát thương mỗi phát căng đủ")), chuHien(cung));
		Kiem.dung("kiem van ghi moi nhat va nhat moi giay", chuHien(DungMon2.tao("cay_hiep_si_04", 0, tra).get(DataComponents.ATTRIBUTE_MODIFIERS)).stream().filter(x -> x.endsWith("sát thương mỗi nhát") || x.endsWith("nhát mỗi giây")).count() == 2, "");
		Kiem.dung("ma la thi rong", DungMon2.tao("khong_co_mon_nay", 0, tra).isEmpty() && DungMon2.tao("", 3, tra).isEmpty() && DungMon2.tao(null, 0, tra).isEmpty(), "");
		ItemStack kiem = DungMon2.tao("cay_hiep_si_04", 9, tra), goc = DungMon2.tao("cay_hiep_si_04", 0, tra);
		Kiem.dung("bac truyen vao duoc dung, sat thuong khong nhan them", Mon2.bac(kiem) == 9 && Mon2.bac(goc) == 4 && kiem.get(DataComponents.ATTRIBUTE_MODIFIERS).equals(goc.get(DataComponents.ATTRIBUTE_MODIFIERS)), Mon2.bac(kiem));
		Kiem.dung("hai lan dung hai seri", Mon2.dau(kiem).getLongOr("sr", 0) != Mon2.dau(goc).getLongOr("sr", 0), "");
		ItemStack cuoc = DungMon2.tao("cuoc_nghe_mach", 0, tra);
		var t = cuoc.get(DataComponents.TOOL);
		var goc0 = new ItemStack(cuoc.getItem()).get(DataComponents.TOOL);
		double toc = Json2.so(Kho2.mot("congcu", "cuoc_nghe_mach"), "toc_dao", 0);
		boolean dungToc = t.rules().size() == goc0.rules().size() && t.rules().stream().anyMatch(r -> r.speed().isPresent());
		for (int i = 0; i < Math.min(t.rules().size(), goc0.rules().size()); i++) {
			var r = t.rules().get(i);
			var g = goc0.rules().get(i);
			dungToc &= r.blocks().equals(g.blocks()) && r.correctForDrops().equals(g.correctForDrops()) && r.speed().isPresent() == g.speed().isPresent() && (r.speed().isEmpty() || r.speed().get() == (float) toc);
		}
		Kiem.dung("cuoc: moi luat dao co toc nhan toc trong tep, luat khoi nao dao duoc giu nhu nen", dungToc, t.rules());
		Kiem.dung("cuoc giu sat thuong cua nen", cuoc.get(DataComponents.ATTRIBUTE_MODIFIERS).compute(Attributes.ATTACK_DAMAGE, 1, EquipmentSlot.MAINHAND) > 1, "");
		Kiem.dung("hinh cua mod vang mat thi bo, hinh co that thi dung", DungMon2.hinh("mod_khong_co:kiem") == null && DungMon2.hinh("") == null && DungMon2.hinh("Sai Ma") == null && DungMon2.hinh("minecraft:golden_sword") != null, "");
		String cau = "Móc một con ở xa lại gần, rồi cứ năm nhát thì nhấc bổng nó lên.";
		List<String> d = DungMon2.ngat(cau, 30);
		Kiem.dung("ngat dong khong mat chu", d.size() > 1 && d.stream().allMatch(x -> x.length() <= 30) && String.join(" ", d).equals(cau) && DungMon2.ngat("", 30).isEmpty(), d);
		Kiem.dung("so kieu Viet", DungMon2.chuSo(10.2).equals("10,2") && DungMon2.chuSo(22).equals("22") && DungMon2.chuSo(-0.5).equals("-0,5"), DungMon2.chuSo(10.2));
		Kiem.dung("so La Ma ep vao khoang", DungMon2.laMa(4).equals("IV") && DungMon2.laMa(12).equals("XII") && DungMon2.laMa(0).equals("I") && DungMon2.laMa(99).equals("XII"), "");
		Kiem.dung("doc bac cua lenh", DqVuKhi.docBac(new String[] {"x"}) == 0 && DqVuKhi.docBac(new String[] {"x", "12"}) == 12 && DqVuKhi.docBac(new String[] {"x", "13"}) == -1 && DqVuKhi.docBac(new String[] {"x", "0"}) == -1 && DqVuKhi.docBac(new String[] {"x", "ba"}) == -1, "");
		Kiem.dung("nho bac 10 tick, nhip lui thi doc lai", DqVuKhi.conNho(100, 109) && !DqVuKhi.conNho(100, 110) && !DqVuKhi.conNho(100, 5), "");
		for (var x : kiem.get(DataComponents.LORE).lines()) Kiem.dung("dong mo ta mang dau rieng, khong qua dai", DungMon2.DAU_LORE.equals(x.getStyle().getInsertion()) && x.getString().length() <= 50, x.getString());
	}
}
