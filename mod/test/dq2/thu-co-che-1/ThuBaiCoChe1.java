package dq2coche;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Phần của bài co-che-1 tính được ngoài game: ba phép hỏng ở jar 2 và cách đọc lại sổ từ đĩa. */
public class ThuBaiCoChe1 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		var tra = VanillaRegistries.createWorldLookup();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(tra).forEach(x -> x.apply()); // món mới có thành phần mặc định
		var ops = tra.createSerializationContext(JsonOps.INSTANCE);

		// 6A-7: chồng đã bị rút cạn thì codec từ chối đúng bằng câu trong log, và phải trả lỗi chứ không trả món
		ItemStack ten = new ItemStack(Items.EMERALD, 5);
		ten.set(DataComponents.CUSTOM_NAME, Component.literal("Ngọc riêng"));
		ItemStack giu = ten.copy();
		ten.setCount(0);
		var loi = ItemStack.CODEC.encodeStart(ops, ten);
		String cau = loi.error().map(e -> e.message()).orElse("");
		Kiem.dung("chong rut can khong ma hoa duoc, dung cau trong log", cau.contains("[1;99]: 0") && cau.contains("must not be minecraft:air"), cau);
		Kiem.dung("ban sao giu truoc khi dua vao tui thi con nguyen", ItemStack.CODEC.encodeStart(ops, giu).result().isPresent() && giu.getCount() == 5, giu);

		// 6A-3: món đi qua chữ trên đĩa (số đọc lại chưa định kiểu) phải ra đúng món cũ
		ItemStack mon = new ItemStack(Items.DIAMOND_SWORD);
		mon.setDamageValue(500);
		mon.set(DataComponents.CUSTOM_NAME, Component.literal("Kiếm thử"));
		CompoundTag dau = new CompoundTag(), dq = new CompoundTag();
		dq.putInt("bac", 12);
		dq.putInt("seri", 123456);
		dq.putDouble("he", 1.25);
		dq.putString("ma", "cay_hiep_si_12");
		dau.put("dq2", dq);
		mon.set(DataComponents.CUSTOM_DATA, CustomData.of(dau));
		JsonElement truoc = ItemStack.CODEC.encodeStart(ops, mon).getOrThrow();
		ItemStack sau = ItemStack.CODEC.parse(ops, JsonParser.parseString(truoc.toString())).getOrThrow();
		CompoundTag dq2 = sau.get(DataComponents.CUSTOM_DATA).copyTag().getCompoundOrEmpty("dq2");
		Kiem.dung("mon qua chu tren dia: ma hoa lai y nhu cu", ItemStack.CODEC.encodeStart(ops, sau).getOrThrow().equals(truoc), sau);
		Kiem.dung("nhan rieng doc lai dung so", dq2.getIntOr("bac", 0) == 12 && dq2.getIntOr("seri", 0) == 123456 && dq2.getDoubleOr("he", 0) == 1.25 && dq2.getStringOr("ma", "").equals("cay_hiep_si_12"), dq2);

		// thay ruột sổ: giữ đối tượng, bỏ khoá cũ, nhận khoá mới
		JsonObject so = JsonParser.parseString("{\"cu\":1,\"treo\":{\"1\":{\"gia\":4}}}").getAsJsonObject(), cam = so;
		Thu2A.thayRuot(so, JsonParser.parseString("{\"treo\":{\"2\":{\"gia\":4}},\"du\":{\"a\":16}}").getAsJsonObject());
		Kiem.dung("thay ruot so: cung doi tuong, dung khoa moi", cam == so && so.keySet().equals(Set.of("treo", "du")) && so.getAsJsonObject("treo").has("2"), so);
		JsonObject ban = so.deepCopy();
		Thu2A.thayRuot(so, ban);
		Kiem.dung("thay bang ban sao thi khong doi gi", so.equals(ban), so);

		// 6A-4, 6A-5, 6A-14: chỗ của trạm goòng, cổng, tượng là số dài hơn 53 bit; qua chữ trên đĩa phải ra đúng khối ấy, không phải khối kề
		BlockPos xa = new BlockPos(29_999_983, 231, -29_999_977);
		JsonObject cho = new JsonObject();
		cho.addProperty("o", xa.asLong());
		long docLai = JsonParser.parseString(cho.toString()).getAsJsonObject().get("o").getAsLong();
		Kiem.dung("cho khoi o ria the gioi doc lai dung tung khoi", Math.abs(xa.asLong()) > 1L << 53 && BlockPos.of(docLai).equals(xa), BlockPos.of(docLai));

		// 6A-2: con số «trả 3» là giá thật trừ quà của mốc «Tới làng»; đổi quà hay đổi giá thì câu giải thích ở bài thử phải xem lại
		var hang = CcThuongNhanLangThangCo.banDuoc(Json2.ds(Kho2.mot("coche", "thuong_nhan_lang_thang_co").getAsJsonObject("so"), "hang"), 0);
		int gia = Json2.nguyen(hang.getFirst(), "gia", 0);
		Path goi = Path.of(System.getProperty("dq2.res")).resolve("../../../datapacks/huongdan/data/dqhd").normalize();
		JsonObject moc = JsonParser.parseString(Files.readString(goi.resolve("advancement/lang.json"))).getAsJsonObject();
		boolean doiHang = moc.getAsJsonObject("criteria").entrySet().stream().anyMatch(e -> Json2.chu(e.getValue().getAsJsonObject(), "trigger", "").equals("minecraft:villager_trade"));
		String bang = moc.getAsJsonObject("rewards").getAsJsonArray("loot").get(0).getAsString();
		JsonObject vao = JsonParser.parseString(Files.readString(goi.resolve("loot_table/" + bang.substring(bang.indexOf(':') + 1) + ".json"))).getAsJsonObject()
			.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
		int qua = Json2.nguyen(vao.getAsJsonArray("modifier").get(0).getAsJsonObject(), "count", 0);
		Kiem.dung("lan doi hang dau cho 5 ngoc: gia 8 tru qua 5 con 3 nhu log", doiHang && Json2.chu(vao, "name", "").equals("minecraft:emerald") && gia - qua == 3, gia + " tru " + qua);

		// phần thuần còn lại của bài
		Kiem.dung("dong ho bi dat lai giua chung", Thu2A.them(100, 130) == 30 && Thu2A.them(100, 7) == 7, "");
		Kiem.dung("nut ke: bo nut quay ve va nut da bam", "a".equals(Thu2A.nutKe(Set.of("so2.ve", "b", "a"), Set.of())) && "b".equals(Thu2A.nutKe(Set.of("so2.ve", "b", "a"), Set.of("a"))) && Thu2A.nutKe(Set.of("so2.ve", "a"), Set.of("a")) == null, "");
		Kiem.dung("phan thua", Thu2A.thua(new TreeSet<>(List.of("a")), new TreeSet<>(List.of("a", "b"))).equals(Set.of("b")), "");
		JsonArray no = JsonParser.parseString("[{\"ma\":\"x\",\"so\":9},{\"ma\":\"x\",\"so\":2},{\"ma\":\"y\",\"so\":5},{\"ma\":\"x\",\"so\":4}]").getAsJsonArray();
		Kiem.dung("tong no chi dem cac muc cuoi con no", Thu2A.tongNo(no, 3, "x") == 6, Thu2A.tongNo(no, 3, "x"));
		Kiem.xong();
	}
}
