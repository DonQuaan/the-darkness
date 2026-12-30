package dq2coche;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Bài thử phần tính thuần của cổng sập, tuyến goòng, trạm sửa đồ và dây chế tạo. */
public final class ThuCoChe21 {
	public static void main(String[] args) {
		thuNutXaGoc();
		thuChoHang();
		Kiem.dung("hai goc trung nhau la mot o", CcCongVaCauSapDongMo.soO(0, 0, 0) == 1, CcCongVaCauSapDongMo.soO(0, 0, 0));
		Kiem.dung("goc lay theo chieu nao cung cung so o", CcCongVaCauSapDongMo.soO(-2, 3, 0) == 12, CcCongVaCauSapDongMo.soO(-2, 3, 0));
		Kiem.dung("cong qua to hay qua dai bi tu choi", CcCongVaCauSapDongMo.hopLe(4, 5, 0, 30) && !CcCongVaCauSapDongMo.hopLe(4, 6, 0, 30) && !CcCongVaCauSapDongMo.hopLe(16, 0, 0, 30), "");
		Kiem.dung("cao thi ha xuong, phang thi truot theo canh dai", CcCongVaCauSapDongMo.truc(3, 3, 1) == 1 && CcCongVaCauSapDongMo.truc(5, 1, 2) == 0 && CcCongVaCauSapDongMo.truc(2, 1, 6) == 2, "");
		Kiem.gan("dong: bat dau lech ca chieu dai", CcCongVaCauSapDongMo.lech(4, 0, 16, true), 4, 1e-9);
		Kiem.gan("dong: ket thuc khop cho", CcCongVaCauSapDongMo.lech(4, 16, 16, true), 0, 1e-9);
		Kiem.gan("mo: nua duong lech mot nua", CcCongVaCauSapDongMo.lech(4, 8, 16, false), 2, 1e-9);

		Kiem.dung("tram gan van cho toi thieu", CcTuyenGoongChoHangGiua.thoiGian(10, 4, 200, 12000) == 200, CcTuyenGoongChoHangGiua.thoiGian(10, 4, 200, 12000));
		Kiem.dung("thoi gian theo quang duong", CcTuyenGoongChoHangGiua.thoiGian(1000, 4, 200, 12000) == 4000, CcTuyenGoongChoHangGiua.thoiGian(1000, 4, 200, 12000));
		Kiem.dung("duong rat xa co tran cho", CcTuyenGoongChoHangGiua.thoiGian(9000, 4, 200, 12000) == 12000, "");
		Kiem.dung("giay con lai lam tron len va khong am", CcTuyenGoongChoHangGiua.conGiay(0, 21) == 2 && CcTuyenGoongChoHangGiua.conGiay(500, 100) == 0, CcTuyenGoongChoHangGiua.conGiay(0, 21));

		Kiem.dung("sua dan theo phut choi", CcTramSuaDo.daSua(1200, 80, 500) == 80 && CcTramSuaDo.daSua(600, 80, 500) == 40, CcTramSuaDo.daSua(600, 80, 500));
		Kiem.dung("khong sua qua phan mon", CcTramSuaDo.daSua(72000, 80, 500) == 500 && CcTramSuaDo.daSua(-5, 80, 500) == 0, "");
		Kiem.dung("gia diem theo do mon, it nhat 1", CcTramSuaDo.giaXp(1000, 0.5) == 500 && CcTramSuaDo.giaXp(1, 0.5) == 1, CcTramSuaDo.giaXp(1000, 0.5));
		Kiem.dung("moi vat lieu lo mot phan tu", CcTramSuaDo.donVi(1561, 1561) == 4 && CcTramSuaDo.donVi(10, 1561) == 1 && CcTramSuaDo.donVi(400, 1561) == 2, CcTramSuaDo.donVi(400, 1561));
		Kiem.dung("lay som duoc tra lai phan chua lam", CcTramSuaDo.hoanLai(100, 500, 0) == 100 && CcTramSuaDo.hoanLai(100, 500, 250) == 50 && CcTramSuaDo.hoanLai(100, 500, 500) == 0, "");

		Kiem.dung("don cong don va co tran", CcDayCheTaoLienHoan.themDon(0, 16, 256) == 16 && CcDayCheTaoLienHoan.themDon(250, 16, 256) == 256, CcDayCheTaoLienHoan.themDon(250, 16, 256));
		var can = CcDayCheTaoLienHoan.canMoi(List.of("minecraft:stick", "", "minecraft:coal", "minecraft:stick", "", "", "", "", ""));
		Kiem.dung("dem nguyen lieu moi me, bo o trong", can.size() == 2 && can.get("minecraft:stick") == 2 && can.get("minecraft:coal") == 1, can);

		Kiem.moKho();
		var soCong = Kho2.mot("coche", "cong_va_cau_sap_dong_mo").getAsJsonObject("so");
		int het = soCong.get("cong_toi_da").getAsInt() * soCong.get("o_toi_da").getAsInt();
		Kiem.dung("moi cong cung dong van chua hon nua so khoi tam cho boss va raid", het * 2 < dq2nen.KhoiTam.TRAN, het);
		for (String ma : List.of("cong_va_cau_sap_dong_mo", "tuyen_goong_cho_hang_giua", "tram_sua_do", "day_che_tao_lien_hoan")) {
			var o = Kho2.mot("coche", ma);
			boolean du = o != null && !o.has("nhap") && !o.getAsJsonObject("so").entrySet().isEmpty() && o.get("cach_choi").getAsString().length() >= 40;
			Kiem.dung("du lieu " + ma, du, o == null ? "thieu tep" : o.get("lop").getAsString());
		}
		Kiem.xong();
	}

	/** Sổ đọc lại từ đĩa: hai khối kề nhau ở xa gốc toạ độ không được coi là một nút. */
	private static void thuNutXaGoc() {
		long nut = BlockPos.asLong(1_000_000, 64, 5), ke = BlockPos.asLong(1_000_000, 65, 5);
		JsonArray bam = JsonParser.parseString("[" + nut + "]").getAsJsonArray();
		Kiem.dung("nut da gan van nhan ra sau khi doc lai so", CcCongVaCauSapDongMo.coNut(bam, nut), nut);
		Kiem.dung("khoi ke ben o xa goc khong bi nhan nham", !CcCongVaCauSapDongMo.coNut(bam, ke), ke);
		Kiem.dung("chua gan cai nao", !CcCongVaCauSapDongMo.coNut(new JsonArray(), nut), "");
	}

	/** Chất hàng rồi dỡ hàng trên rương thật: không món nào mất hay nhân đôi. */
	private static void thuChoHang() {
		Kiem.moGame();
		for (var m : List.of(Items.IRON_INGOT, Items.STICK)) m.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
		var ops = JsonOps.INSTANCE;
		SimpleContainer gui = new SimpleContainer(30);
		for (int i = 0; i < 29; i++) gui.setItem(i, new ItemStack(Items.IRON_INGOT, 10));
		JsonArray hang = CcTuyenGoongChoHangGiua.chat(gui, ops);
		Kiem.dung("goong cho toi da 27 chong, phan du o lai ruong", hang.size() == 27 && dem(gui) == 20, hang.size() + " chong, ruong con " + dem(gui));
		Kiem.dung("ruong rong thi khong co gi de cho", CcTuyenGoongChoHangGiua.chat(new SimpleContainer(3), ops).isEmpty(), "");
		SimpleContainer nho = new SimpleContainer(2);
		nho.setItem(0, new ItemStack(Items.IRON_INGOT, 60));
		JsonArray con = CcTuyenGoongChoHangGiua.xuong(nho, hang, ops);
		int conLai = 0;
		for (var x : con) conLai += ItemStack.CODEC.parse(ops, x).getOrThrow().getCount();
		Kiem.dung("ruong nhan thieu cho: tong do khong doi", dem(nho) == 128 && dem(nho) - 60 + conLai == 270, dem(nho) + " trong ruong, " + conLai + " tren goong");
		Kiem.dung("ruong day thi goong giu nguyen, khong ghi lai so", CcTuyenGoongChoHangGiua.xuong(nho, con, ops).equals(con), con.size());
		JsonArray la = JsonParser.parseString("[{\"id\":\"minecraft:khong_co_mon_nay\",\"count\":1}]").getAsJsonArray();
		Kiem.dung("mon khong doc duoc thi nam lai tren goong", CcTuyenGoongChoHangGiua.xuong(new SimpleContainer(3), la, ops).equals(la), la);
		SimpleContainer qua = new SimpleContainer(2);
		qua.setItem(0, new ItemStack(Items.STICK, 1));
		qua.getItem(0).setCount(100); // chồng quá 99 không ghi được; setItem sẽ cắt bớt nên đặt số sau
		qua.setItem(1, new ItemStack(Items.STICK, 5));
		JsonArray di = CcTuyenGoongChoHangGiua.chat(qua, ops);
		Kiem.dung("chong khong ghi duoc o lai ruong, chong sau van di", di.size() == 1 && dem(qua) == 100, di.size() + " di, ruong con " + dem(qua));
	}

	private static int dem(SimpleContainer c) {
		int n = 0;
		for (int i = 0; i < c.getContainerSize(); i++) n += c.getItem(i).getCount();
		return n;
	}
}
