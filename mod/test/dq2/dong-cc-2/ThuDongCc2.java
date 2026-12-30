package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Sáu dòng công cụ: tệp khai trỏ đúng lớp, móc nào được cài, và phần tính thuần của từng dòng. */
public class ThuDongCc2 {
	private static final List<String> MA = List.of("do_quang", "doc_ke", "gat_trong", "goi_ban", "hut_do", "la_ban");

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		doQuang();
		docKe();
		gatTrong();
		goiBan();
		hutDo();
		laBan();
		Kiem.xong();
	}

	private static void khai() throws ReflectiveOperationException {
		Set<String> bam = Set.of("do_quang", "doc_ke", "gat_trong", "goi_ban", "la_ban"), phaDuoc = Set.of("gat_trong", "hut_do");
		for (String ma : MA) {
			JsonObject k = Kho2.mot("dong", ma);
			Object d = Khoi2.dung(Json2.chu(k, "lop", ""));
			Kiem.dung(ma + ": lop dung duoc va la Dong", d instanceof Dong, d);
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			boolean chuot = p.co("hoi") && ChayDong.coDung((Dong) d);
			Kiem.dung(ma + ": chuot phai dung nhu khai", chuot == bam.contains(ma), chuot);
			boolean pha = d.getClass().getMethod("phaKhoi", Dong.Dung.class, BlockPos.class, BlockState.class).getDeclaringClass() != Dong.class;
			Kiem.dung(ma + ": moc pha khoi dung voi loai dong", pha == phaDuoc.contains(ma), pha);
		}
		int so = 0;
		for (Map.Entry<String, JsonObject> m : Kho2.tatCa("congcu").entrySet()) for (JsonObject x : Json2.ds(m.getValue(), "dong")) {
			String ma = Json2.chu(x, "ma", "");
			if (!MA.contains(ma)) continue;
			ThamSo p = new ThamSo(Kho2.mot("dong", ma), x.has("so") ? x.getAsJsonObject("so") : new JsonObject(), 0);
			so++;
			// vệt chỉ quặng phải tắt trước khi hồi xong
			if (ma.equals("do_quang") && p.nguyen("lau") >= p.nguyen("hoi")) Kiem.dung(m.getKey() + ": lau ngan hon hoi", false, p.nguyen("lau") + " / " + p.nguyen("hoi"));
		}
		Kiem.dung("tham so cua moi cong cu dung sau dong nay doc duoc", so > 0, so);
	}

	private static void doQuang() {
		Kiem.dung("quang: thoi sat tim hai khoi quang sat", DongDoQuang.loai("iron_ingot").khoi().equals(Set.of("iron_ore", "deepslate_iron_ore")), DongDoQuang.loai("iron_ingot").khoi());
		Kiem.dung("quang: vang tim ca quang Dia Nguc", DongDoQuang.loai("raw_gold").khoi().contains("nether_gold_ore"), "");
		Kiem.dung("quang: cam chinh khoi quang cung duoc", DongDoQuang.loai("deepslate_diamond_ore") == DongDoQuang.loai("diamond"), "");
		Kiem.dung("quang: phe lieu netherite chi toi manh vun", DongDoQuang.loai("netherite_scrap").khoi().equals(Set.of("ancient_debris")), "");
		Kiem.dung("quang: tay trong hay do la thi khong do", DongDoQuang.loai("air") == null && DongDoQuang.loai("bread") == null, "");
		int sai = 0;
		for (DongDoQuang.Quang q : DongDoQuang.QUANG) {
			for (String ma : q.khoi()) if (!BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(ma))) sai++;
			for (String ma : q.doCam()) if (!BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(ma))) sai++;
		}
		Kiem.dung("quang: moi ma khoi va mon deu co that trong game", sai == 0, sai);
		Kiem.dung("huong: bon phia chinh", DongDoQuang.huong(1, 0).equals("đông") && DongDoQuang.huong(0, 1).equals("nam") && DongDoQuang.huong(-1, 0).equals("tây") && DongDoQuang.huong(0, -1).equals("bắc"), "");
		Kiem.dung("huong: cheo", DongDoQuang.huong(3, -3).equals("đông bắc") && DongDoQuang.huong(-3, 3).equals("tây nam"), "");
		Kiem.dung("chi duong: xa va thap", DongDoQuang.chiDuong(0, -3, -7).equals("cách 7 khối về phía bắc, thấp hơn 3 khối"), DongDoQuang.chiDuong(0, -3, -7));
		Kiem.dung("chi duong: ngay duoi chan", DongDoQuang.chiDuong(1, -2, 0).equals("ngay phía dưới, thấp hơn 2 khối"), DongDoQuang.chiDuong(1, -2, 0));
		Kiem.dung("chi duong: sat ben", DongDoQuang.chiDuong(0, 0, 1).equals("ngay sát bên"), DongDoQuang.chiDuong(0, 0, 1));
		List<double[]> xa = DongDoQuang.vet(0, 0, 0, 20, 0, 0), sat = DongDoQuang.vet(0, 0, 0, 2, 0, 0);
		Kiem.dung("vet: bat dau cach 1 khoi, dai nhat 6 khoi", xa.get(0)[0] == 1 && xa.get(xa.size() - 1)[0] == 6, xa.size());
		Kiem.dung("vet: khong qua dich", sat.get(sat.size() - 1)[0] == 2, sat.size());
		Kiem.dung("vet: dich trung cho dung thi khong ve", DongDoQuang.vet(1, 2, 3, 1, 2, 3).isEmpty(), "");
	}

	private static void docKe() {
		JsonObject muc = Kho2.mot("bang", "he").getAsJsonObject("muc");
		String gai = DongDocKe.noiHe(muc, "gai");
		Kiem.dung("doc ke: he khac va he bi yeu di", gai.equals("Hệ Gai. Đánh bằng hệ Tro thì đau hơn. Đánh bằng hệ Lôi thì yếu đi."), gai);
		Kiem.dung("doc ke: khong co he thi khong noi", DongDocKe.noiHe(muc, "") == null, "");
		Kiem.dung("doc ke: xac song so Trung Phat", DongDocKe.yeuGiong(true, false, false).contains("Trừng Phạt"), "");
		Kiem.dung("doc ke: chan dot", DongDocKe.yeuGiong(false, true, false).contains("Chân Đốt"), "");
		Kiem.dung("doc ke: duoi nuoc", DongDocKe.yeuGiong(false, false, true).contains("Đâm Xuyên"), "");
		Kiem.dung("doc ke: quai thuong van co loi khuyen", DongDocKe.yeuGiong(false, false, false).contains("Không có điểm yếu theo loài"), "");
	}

	private static void gatTrong() {
		CropBlock lua = (CropBlock) Blocks.WHEAT;
		Kiem.dung("gat: lua chin thi gat", DongGatTrong.chin(lua.getStateForAge(lua.getMaxAge())), lua.getMaxAge());
		Kiem.dung("gat: lua non thi de yen", !DongGatTrong.chin(lua.getStateForAge(lua.getMaxAge() - 1)), "");
		BlockState nam = Blocks.NETHER_WART.defaultBlockState(), caCao = Blocks.COCOA.defaultBlockState();
		Kiem.dung("gat: nam Dia Nguc", DongGatTrong.chin(nam.setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE)) && !DongGatTrong.chin(nam), "");
		Kiem.dung("gat: ca cao", DongGatTrong.chin(caCao.setValue(CocoaBlock.AGE, CocoaBlock.MAX_AGE)) && !DongGatTrong.chin(caCao), "");
		Kiem.dung("gat: khoi thuong khong phai cay", !DongGatTrong.chin(Blocks.STONE.defaultBlockState()) && !DongGatTrong.chin(Blocks.AIR.defaultBlockState()), "");
		// server gắn thành phần vào món lúc mở thế giới; chưa làm thì chưa dựng được chồng hạt
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(x -> x.apply());
		// gặt chỉ chạm tới cây nào có món trồng lại đúng cây ấy; sáu loại cây của game phải qua được
		for (Block cay : List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS, Blocks.NETHER_WART, Blocks.COCOA)) {
			BlockItem hat = DongGatTrong.hatGiong(null, BlockPos.ZERO, cay.defaultBlockState());
			Kiem.dung("gat: co hat de trong lai " + BuiltInRegistries.BLOCK.getKey(cay).getPath(), hat != null && hat.getBlock() == cay, hat);
		}
		Kiem.dung("gat: khoi khong trong lai bang chinh no thi khong dung toi", DongGatTrong.hatGiong(null, BlockPos.ZERO, Blocks.WATER.defaultBlockState()) == null, "");
		Kiem.dung("gat: dung khi con 1 do ben", DongGatTrong.conBen(true, 100, 98) && !DongGatTrong.conBen(true, 100, 99), "");
		Kiem.dung("gat: mon khong mon thi luon duoc", DongGatTrong.conBen(false, 0, 0), "");
	}

	private static void goiBan() throws IOException {
		// đội gắn chữ cạnh tên của hệ khác không được tính là đội chơi chung; đọc đúng tiền tố hệ ấy đang dùng
		// mã nguồn hệ ấy không nằm trong lớp nền của bài thử nên đọc thẳng tiền tố trong tệp
		Path nguon = Path.of(System.getProperty("dq2.res"), "..", "..", "src", "dq2coche").normalize();
		for (String lop : List.of("CcDanhHieuDeoDuoc", "CcCanhDepGhiVaoSo")) {
			Matcher m = Pattern.compile("String DOI = \"([^\"]+)\"").matcher(Files.readString(nguon.resolve(lop + ".java")));
			String tienTo = m.find() ? m.group(1) : null;
			Kiem.dung("goi: doi trang tri cua " + lop + " khong tinh la doi", tienTo != null && DongGoiBan.doiTrangTri(tienTo + "x"), tienTo);
		}
		Kiem.dung("goi: doi nguoi choi tu lap van la doi", !DongGoiBan.doiTrangTri("do") && !DongGoiBan.doiTrangTri(""), "");
		Object a = new Object(), b = new Object();
		Kiem.dung("goi: khong co doi thi bao moi nguoi", DongGoiBan.cungDoi(null, null) && DongGoiBan.cungDoi(null, a), "");
		Kiem.dung("goi: co doi thi chi bao dong doi", DongGoiBan.cungDoi(a, a) && !DongGoiBan.cungDoi(a, b) && !DongGoiBan.cungDoi(a, null), "");
		Kiem.dung("goi: ten chieu doc duoc", DongGoiBan.tenChieu("thapdem:mien").equals("Miền Thắp Đêm") && DongGoiBan.tenChieu("minecraft:the_nether").equals("Địa Ngục"), "");
		Kiem.dung("goi: chieu la khong lo ma", DongGoiBan.tenChieu("mcendgame:abc").equals("một nơi khác"), "");
	}

	private static void hutDo() {
		Kiem.dung("hut: do vua roi trong tam", DongHutDo.moiRoi(1, false, 9) && DongHutDo.duocHut(35, 6), "");
		Kiem.dung("hut: do nam san thi de yen", !DongHutDo.moiRoi(3, false, 7), "");
		Kiem.dung("hut: do nguoi khac nem thi de yen", !DongHutDo.moiRoi(0, true, 10), "");
		Kiem.dung("hut: do cua nguoi vua chet (khong ghi ten chu, cho nhat 40 tick) thi de yen", !DongHutDo.moiRoi(0, false, 40) && !DongHutDo.moiRoi(2, false, 38), "");
		Kiem.dung("hut: ba lo roi ngay cho nguoi chet (cho nhat 10 tick) nhan ra nho xac", DongHutDo.cuaXac(0, 0, 0) && DongHutDo.cuaXac(0.2, 0.4, -0.2), "");
		Kiem.dung("hut: khoi vo canh xac mot o thi van la do cua khoi", !DongHutDo.cuaXac(0.75, 0.5, 0) && !DongHutDo.cuaXac(0, 0.5, -1) && !DongHutDo.cuaXac(0, -2, 0), "");
		Kiem.dung("hut: ngoai ban kinh thi thoi", !DongHutDo.duocHut(37, 6), "");
	}

	private static void laBan() {
		JsonObject that = new JsonObject(), nhap = new JsonObject();
		nhap.addProperty("nhap", true);
		List<String> con = DongLaBan.conLai(Map.of("x1", that, "x2", that, "x3", nhap), ma -> ma.equals("x1") ? 1 : 0);
		Kiem.dung("la ban: bo noi da tim va tep nhap", con.equals(List.of("x2")), con);
		Kiem.dung("la ban: tim het thi rong", DongLaBan.conLai(Map.of("x1", that), ma -> 1).isEmpty(), "");
		Kiem.dung("la ban: huong va quang lam tron", DongLaBan.chiXa(303, -297).equals("công trình chưa tìm ra ở phía đông bắc, cách chừng 420 khối"), DongLaBan.chiXa(303, -297));
		Kiem.dung("la ban: sat ben thi noi quanh day", DongLaBan.chiXa(5, 5).equals("công trình chưa tìm ra ở ngay quanh đây"), DongLaBan.chiXa(5, 5));
	}
}
