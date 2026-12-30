package dqchung;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dq2nen.Bat;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;

/** Đổi tên hiển thị: bảng thật, chữ có kiểu, quyển cẩm nang đã phát, và quyển trong datapack đang nằm trong kho. */
public class ThuTen {
	private static final Pattern CHU_CU = Pattern.compile("(?<![A-Za-z0-9_])DQ(?![A-Za-z0-9_])");

	/** Khung chữ một trang sách của game: rộng 114 điểm, 14 dòng. */
	private static final int RONG_TRANG = 114, DONG_TRANG = 14;

	/** Bề rộng chữ đậm tính dư: chữ hẹp (dấu cách, I, i) 5, còn lại 7. Máy chủ không có phông nên không đo thật được. */
	static int rongToiDa(String chu) {
		return chu.chars().map(c -> " Ii".indexOf(c) >= 0 ? 5 : 7).sum();
	}

	/** Khối "components" đầu tiên có chữ sách, dù nằm trong công thức hay bảng rơi đồ. */
	static JsonObject timThanhPhan(JsonElement e) {
		if (e instanceof JsonObject o && o.has("minecraft:written_book_content")) return o;
		List<JsonElement> con = e instanceof JsonObject o ? o.entrySet().stream().map(Map.Entry::getValue).toList()
			: e instanceof JsonArray a ? a.asList() : List.of();
		for (JsonElement x : con) {
			JsonObject thay = timThanhPhan(x);
			if (thay != null) return thay;
		}
		return null;
	}

	static WrittenBookContent quyen(String tua, String tacGia, Component trang) {
		return new WrittenBookContent(Filterable.passThrough(tua), tacGia, 1, List.of(Filterable.passThrough(trang)), true);
	}

	static ItemStack mon(WrittenBookContent noi, String dau) {
		ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
		if (noi != null) s.set(DataComponents.WRITTEN_BOOK_CONTENT, noi);
		if (dau != null) CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putBoolean(dau, true));
		return s;
	}

	static String chu(WrittenBookContent b) {
		StringBuilder s = new StringBuilder(b.title().raw()).append('\n').append(b.author());
		for (Component c : b.getPages(false)) s.append('\n').append(c.getString());
		return s.toString();
	}

	public static void main(String[] args) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		// thành phần mặc định của món chỉ được gắn khi mở thế giới; ngoài game phải tự gắn
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(x -> x.apply());
		List<Ten2.Cap> bang = Ten2.bang(Kho2.mot("bang", "ten"));

		// bảng thật: đúng bốn tên đã chốt
		String[][] chot = {
			{"Cẩm nang DQ", "Di Thư Người Thắp Đèn"}, {"CẨM NANG DQ", "DI THƯ"},
			{"Hành trình DQ", "Đường Xuyên Đêm"}, {"Phép của DQ", "Cổ Chú Thất Truyền"}, {"Máy chủ DQ", "Hội Canh Đêm"}};
		for (String[] c : chot) Kiem.dung("đổi " + c[0], Ten2.doi(c[0], bang).equals(c[1]), Ten2.doi(c[0], bang));
		String cau = "Bấm L làm theo cây \"Hành trình DQ\", sách Cẩm nang DQ của Máy chủ DQ.";
		Kiem.dung("đổi nhiều tên trong một câu", Ten2.doi(cau, bang).equals("Bấm L làm theo cây \"Đường Xuyên Đêm\", sách Di Thư Người Thắp Đèn của Hội Canh Đêm."), Ten2.doi(cau, bang));
		for (String ma : List.of("dq_cam_nang", "dqhd:cam_nang", "/dq sach", "example.com", "#dq:bac1", "Sổ Tay Săn Boss"))
			Kiem.dung("mã giữ nguyên " + ma, Ten2.doi(ma, bang).equals(ma), Ten2.doi(ma, bang));
		Set<String> moi = new HashSet<>();
		for (Ten2.Cap c : bang) {
			Kiem.dung("tên mới không còn chữ cũ, không trùng: " + c.moi(), !CHU_CU.matcher(c.moi()).find() && moi.add(c.moi()), c);
			// tên sách dài quá 32 ký tự thì game không nạp được món
			if (c.cu().startsWith("Cẩm nang")) Kiem.dung("tên sách vừa khung", c.moi().length() <= WrittenBookContent.TITLE_MAX_LENGTH, c.moi().length());
		}
		Kiem.dung("bảng rỗng hay thiếu thì không đổi gì", Ten2.bang(null).isEmpty() && Ten2.bang(new JsonObject()).isEmpty()
			&& Ten2.bang(JsonParser.parseString("{\"muc\":{\"a\":{\"cu\":\"\",\"moi\":\"x\"},\"b\":{\"cu\":\"y\"},\"c\":3}}").getAsJsonObject()).isEmpty(), "0 cap");
		List<Ten2.Cap> long2 = Ten2.bang(JsonParser.parseString("{\"muc\":{\"a\":{\"cu\":\"ab\",\"moi\":\"1\"},\"b\":{\"cu\":\"abc\",\"moi\":\"2\"}}}").getAsJsonObject());
		Kiem.dung("tên cũ dài xét trước", Ten2.doi("abc ab", long2).equals("2 1"), Ten2.doi("abc ab", long2));

		// chữ có kiểu: giữ chỗ bấm, chỗ rê, chữ đậm
		ClickEvent bam = new ClickEvent.ChangePage(4);
		HoverEvent re = new HoverEvent.ShowText(Component.literal("Sang trang 4"));
		Component trang = Component.literal("").append(Component.literal("CẨM NANG DQ\n").withStyle(x -> x.withBold(true)))
			.append(Component.literal("Hành trình DQ\n").withStyle(x -> x.withClickEvent(bam).withHoverEvent(re)))
			.append(Component.literal("Ăn uống\n"));
		Component ra = Ten2.doi(trang, bang);
		Kiem.dung("trang: chữ mới", ra.getString().equals("DI THƯ\nĐường Xuyên Đêm\nĂn uống\n"), ra.getString());
		Kiem.dung("trang: giữ kiểu", ra.getSiblings().size() == 3 && ra.getSiblings().get(0).getStyle().isBold()
			&& bam.equals(ra.getSiblings().get(1).getStyle().getClickEvent()) && re.equals(ra.getSiblings().get(1).getStyle().getHoverEvent()), ra);
		Kiem.dung("trang không có gì để đổi thì là đúng đối tượng cũ", Ten2.doi(ra, bang) == ra, "cung doi tuong");

		// quyển đã phát
		WrittenBookContent cu = quyen("Cẩm nang DQ", "Máy chủ DQ", trang);
		// hỏi công tắc thật: khoá không khai trong tệp dangky nào thì Bat.co luôn sai và /congtac không có nhánh ten2
		for (JsonObject o : Kho2.tatCa("dangky").values()) CongTac.khai(Json2.dsChu(o, "khoa"));
		ItemStack moLen = mon(cu, "dq_cam_nang");
		Kiem.dung("ten2 được khai và mặc định tắt, quyển giữ chữ cũ", CongTac.coKhoa("ten2") && !Ten2.doiKhiMo(moLen, Bat::co)
			&& moLen.get(DataComponents.WRITTEN_BOOK_CONTENT) == cu, "tat");
		CongTac.dat("ten2", true);
		Kiem.dung("bật ten2 thì mở ra là chữ mới", Ten2.doiKhiMo(moLen, Bat::co)
			&& moLen.get(DataComponents.WRITTEN_BOOK_CONTENT).author().equals("Hội Canh Đêm"), "bat");
		CongTac.dat("ten2", false);
		ItemStack s = mon(cu, "dq_cam_nang");
		CompoundTag dauTruoc = s.get(DataComponents.CUSTOM_DATA).copyTag();
		Kiem.dung("quyển cũ được đổi", Ten2.nangCap(s, bang), "true");
		WrittenBookContent sau = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
		Kiem.dung("tên sách, tác giả mới", sau.title().raw().equals("Di Thư Người Thắp Đèn") && sau.author().equals("Hội Canh Đêm"), sau.title().raw() + " / " + sau.author());
		Kiem.dung("không còn chữ cũ trong quyển", !CHU_CU.matcher(chu(sau)).find(), chu(sau));
		Kiem.dung("giữ đời sách và dấu đã phân giải", sau.generation() == 1 && sau.resolved(), sau.generation() + " " + sau.resolved());
		Kiem.dung("mã nhận diện giữ nguyên", s.get(DataComponents.CUSTOM_DATA).copyTag().equals(dauTruoc), dauTruoc);
		Kiem.dung("mở lần hai không sửa gì", !Ten2.nangCap(s, bang) && s.get(DataComponents.WRITTEN_BOOK_CONTENT) == sau, "false");
		ItemStack cuaNguoi = mon(cu, null), soBoss = mon(cu, "dq_sach");
		Kiem.dung("sách người chơi tự viết không bị đụng", !Ten2.nangCap(cuaNguoi, bang) && cuaNguoi.get(DataComponents.WRITTEN_BOOK_CONTENT) == cu, "khong dau");
		Kiem.dung("sổ mang dấu khác không bị đụng", !Ten2.nangCap(soBoss, bang) && soBoss.get(DataComponents.WRITTEN_BOOK_CONTENT) == cu, "dau dq_sach");
		Kiem.dung("có dấu mà chưa có chữ thì bỏ qua", !Ten2.nangCap(mon(null, "dq_cam_nang"), bang), "false");

		// quyển thật trong kho (quyển ghép và quyển phát lúc vào), trước hay sau khi sinh lại datapack đều phải sạch và vừa trang
		Path goc = Path.of(System.getProperty("dq2.res")).getParent().getParent().getParent();
		Path dqhd = goc.resolve("datapacks/huongdan/data/dqhd");
		for (String tep : List.of("recipe/cam_nang.json", "loot_table/thuong/root.json")) {
			JsonObject thanhPhan = timThanhPhan(JsonParser.parseString(Files.readString(dqhd.resolve(tep), StandardCharsets.UTF_8)));
			Kiem.dung(tep + ": có quyển mang chữ", thanhPhan != null, tep);
			if (thanhPhan == null) continue;
			WrittenBookContent that = WrittenBookContent.CODEC.parse(JsonOps.INSTANCE, thanhPhan.get("minecraft:written_book_content")).getOrThrow();
			ItemStack quyen = new ItemStack(Items.WRITTEN_BOOK);
			quyen.set(DataComponents.WRITTEN_BOOK_CONTENT, that);
			quyen.set(DataComponents.CUSTOM_DATA, CustomData.CODEC.parse(JsonOps.INSTANCE, thanhPhan.get("minecraft:custom_data")).getOrThrow());
			Kiem.dung(tep + ": mang đúng dấu nhận diện", quyen.get(DataComponents.CUSTOM_DATA).copyTag().getBooleanOr("dq_cam_nang", false), quyen.get(DataComponents.CUSTOM_DATA));
			Ten2.nangCap(quyen, bang);
			WrittenBookContent thatMoi = quyen.get(DataComponents.WRITTEN_BOOK_CONTENT);
			Kiem.dung(tep + ": đủ trang sau khi đổi", thatMoi.pages().size() == that.pages().size() && !that.pages().isEmpty(), thatMoi.pages().size());
			Kiem.dung(tep + ": không còn chữ cũ", !CHU_CU.matcher(chu(thatMoi)).find(), thatMoi.title().raw() + " / " + thatMoi.author());
			// trang mục lục đầu: mỗi mục một dòng, không được có mục nào bị đẩy khỏi trang
			String[] dong = thatMoi.getPages(false).get(0).getString().split("\n");
			Kiem.dung(tep + ": dòng đầu mục lục không xuống dòng", rongToiDa(dong[0]) <= RONG_TRANG, dong[0] + " " + rongToiDa(dong[0]));
			Kiem.dung(tep + ": mục lục vừa một trang", dong.length <= DONG_TRANG, dong.length);
		}

		Kiem.xong();
	}
}
