package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dq2coche.CcCongTruongGopKhoiTheo.KhoCongTruong;
import dq2coche.CcHoTongXeHangCuaPhe.XeHang;
import dq2coche.CcKhoiPhucNhaSauTonHai.KhoiNha;
import dq2coche.CcLenhTruyNaGiuaBanBe.SoTruyNa;
import dq2nen.Kho2;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Phần tính của bốn cơ chế: hộ tống xe hàng, lệnh truy nã, công trường góp khối, khôi phục nhà. */
public class ThuCoChe20 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		xeHang();
		truyNa();
		congTruong();
		khoiPhuc();
		khongSinhThemDo();
		congGop();
		truyNaXa();
		for (String ma : List.of("ho_tong_xe_hang_cua_phe", "lenh_truy_na_giua_ban_be", "cong_truong_gop_khoi_theo", "khoi_phuc_nha_sau_ton_hai")) {
			var o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " het nhap va co so", o != null && !o.has("nhap") && o.getAsJsonObject("so").size() > 0, o == null ? "thieu" : o.get("so"));
		}
		Kiem.xong();
	}

	private static void xeHang() {
		int[] dong = XeHang.dich(10, 20, 0, 40), nam = XeHang.dich(10, 20, 450, 40);
		Kiem.dung("dich cach dung 40 khoi theo goc", dong[0] == 50 && dong[1] == 20 && nam[0] == 10 && nam[1] == 60, dong[0] + "," + dong[1] + " " + nam[0] + "," + nam[1]);
		double[] xa = XeHang.toiGan(0, 0, 30, 40, 8), gan = XeHang.toiGan(0, 0, 3, 4, 8);
		Kiem.dung("moi nhip chi di toi 8 khoi, gan thi toi thang", Math.abs(Math.hypot(xa[0], xa[1]) - 8) < 0.001 && gan[0] == 3 && gan[1] == 4, xa[0] + "," + xa[1]);
		Kiem.dung("hai lan phuc kich o mot phan ba va hai phan ba", !XeHang.denMoc(13, 40, 0, 2) && XeHang.denMoc(14, 40, 0, 2) && !XeHang.denMoc(20, 40, 1, 2) && XeHang.denMoc(27, 40, 1, 2) && !XeHang.denMoc(40, 40, 2, 2), "");
		Kiem.dung("bac uy tin co tran 3", XeHang.bacUyTin(4, 5) == 0 && XeHang.bacUyTin(5, 5) == 1 && XeHang.bacUyTin(500, 5) == 3, XeHang.bacUyTin(500, 5));
		for (String i : List.of("arrow", "cooked_beef", "iron_ingot", "lapis_lazuli", "experience_bottle", "bow", "anvil", "book", "lead"))
			Kiem.dung("co mon " + i, BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(i)).isPresent(), i);
	}

	private static void truyNa() {
		UUID ban = new UUID(1, 1), chu = new UUID(2, 2);
		Kiem.dung("ban ha ho thi ban nhan", SoTruyNa.nguoiNhan(ban, chu, true).equals(ban), "");
		Kiem.dung("het luot trong gio thi tra ve nguoi treo", SoTruyNa.nguoiNhan(ban, chu, false).equals(chu), "");
		Kiem.dung("tu ha thi luon duoc hoan", SoTruyNa.nguoiNhan(chu, chu, false).equals(chu), "");
		Kiem.dung("quai thuong thi treo duoc, trum va quai he khac thi khong", SoTruyNa.laKeThuong(Set.of("dq2.coche.kethu"), 30) && !SoTruyNa.laKeThuong(Set.of("dqboss"), 30)
			&& !SoTruyNa.laKeThuong(Set.of("dqraid.boss"), 30) && !SoTruyNa.laKeThuong(Set.of(), 300), "");
		String h = SoTruyNa.huong(10, 0) + "|" + SoTruyNa.huong(0, -10) + "|" + SoTruyNa.huong(-10, 10);
		Kiem.dung("huong theo la ban", h.equals("đông|bắc|tây nam"), h);
	}

	private static void congTruong() {
		JsonObject kho = JsonParser.parseString("{\"a\":{\"minecraft:stone\":5},\"b\":{\"minecraft:stone\":10,\"minecraft:dirt\":2}}").getAsJsonObject();
		Kiem.dung("tong kho cong ca hai nguoi", KhoCongTruong.trongKho(kho, "minecraft:stone") == 15, KhoCongTruong.trongKho(kho, "minecraft:stone"));
		Kiem.dung("rut lan luot, dung so", KhoCongTruong.rut(kho, "minecraft:stone", 8) == 8 && KhoiNha.so(kho.getAsJsonObject("a"), "minecraft:stone") == 0
			&& KhoiNha.so(kho.getAsJsonObject("b"), "minecraft:stone") == 7, kho);
		Kiem.dung("khong rut qua so co", KhoCongTruong.rut(kho, "minecraft:stone", 100) == 7 && KhoCongTruong.rut(kho, "minecraft:stone", 1) == 0 && KhoCongTruong.rut(kho, "minecraft:dirt", -3) == 0, kho);
		Kiem.dung("thuong theo phan gop, khong vuot so khoi va tran", KhoCongTruong.thuong(100, 80, 8, 32) == 10 && KhoCongTruong.thuong(900, 900, 8, 32) == 32 && KhoCongTruong.thuong(7, 80, 8, 32) == 0, "");
		Kiem.dung("chi nap phan con thieu", KhoiNha.canNap(10, 4) == 6 && KhoiNha.canNap(5, 7) == 0, "");
	}

	private static void khoiPhuc() {
		BlockState cua = Blocks.OAK_DOOR.defaultBlockState(), tam = Blocks.OAK_SLAB.defaultBlockState();
		Kiem.dung("cua tinh mot lan o nua duoi", KhoiNha.gia(cua) == 1 && KhoiNha.gia(cua.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER)) == 0, "");
		Kiem.dung("tam kep tinh hai", KhoiNha.gia(tam) == 1 && KhoiNha.gia(tam.setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE)) == 2, "");
		Kiem.dung("bon ngon nen tra bon", KhoiNha.gia(Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 4)) == 4, "");
		Kiem.dung("dau giuong khong tinh them", KhoiNha.gia(Map.of("part", "head")) == 0 && KhoiNha.gia(Map.of("part", "foot")) == 1, "");
		Kiem.dung("dat co tra bang dat", "minecraft:dirt".equals(vl(Blocks.GRASS_BLOCK)) && "minecraft:torch".equals(vl(Blocks.WALL_TORCH)), vl(Blocks.GRASS_BLOCK));
		Kiem.dung("khong giu cay trong, co, nuoc, khoi de sinh them do", vl(Blocks.WHEAT) == null && vl(Blocks.SHORT_GRASS) == null && vl(Blocks.WATER) == null
			&& vl(Blocks.LAVA_CAULDRON) == null && vl(Blocks.RESPAWN_ANCHOR) == null && vl(Blocks.BEEHIVE) == null && vl(Blocks.SPAWNER) == null, vl(Blocks.LAVA_CAULDRON));
		Kiem.dung("vac rong van giu", "minecraft:cauldron".equals(vl(Blocks.CAULDRON)), vl(Blocks.CAULDRON));
		BlockState bac = Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
		var ghi = BlockState.CODEC.encodeStart(JsonOps.INSTANCE, bac).getOrThrow();
		Kiem.dung("ghi vao so roi doc lai dung trang thai", BlockState.CODEC.parse(JsonOps.INSTANCE, ghi).getOrThrow() == bac, ghi);
	}

	private static void khongSinhThemDo() {
		Kiem.dung("khoi bam nhieu mat khong dung lai", vl(Blocks.SCULK_VEIN) == null, vl(Blocks.SCULK_VEIN));
		BlockState u = KhoiNha.sach(Blocks.COMPOSTER.defaultBlockState().setValue(BlockStateProperties.LEVEL_COMPOSTER, 8), false);
		Kiem.dung("thung u dung lai la thung rong", u.getValue(BlockStateProperties.LEVEL_COMPOSTER) == 0, u);
		BlockState ke = KhoiNha.sach(Blocks.LECTERN.defaultBlockState().setValue(BlockStateProperties.HAS_BOOK, true), false);
		Kiem.dung("buc sach khong bao co sach", !ke.getValue(BlockStateProperties.HAS_BOOK), ke);
		BlockState giuong = Blocks.BED.red().defaultBlockState().setValue(BlockStateProperties.BED_PART, BedPart.FOOT).setValue(BlockStateProperties.OCCUPIED, true)
			.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
		BlockState sach = KhoiNha.sach(giuong, false);
		Kiem.dung("giuong dung lai khong bi bao dang co nguoi nam, van giu huong va nua", !sach.getValue(BlockStateProperties.OCCUPIED)
			&& sach.getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST && sach.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT, sach);
		BlockState ngam = Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
		Kiem.dung("khoi ngam nuoc chi ngam lai khi con nguon nuoc", !KhoiNha.sach(ngam, false).getValue(BlockStateProperties.WATERLOGGED)
			&& KhoiNha.sach(ngam, true).getValue(BlockStateProperties.WATERLOGGED)
			&& !KhoiNha.sach(Blocks.OAK_STAIRS.defaultBlockState(), true).getValue(BlockStateProperties.WATERLOGGED), "");
		BlockState dau = giuong.setValue(BlockStateProperties.BED_PART, BedPart.HEAD);
		Kiem.dung("nua sau chi di voi dung nua truoc cung huong", KhoiNha.khopNua(dau, giuong) && KhoiNha.khopNua(giuong, dau)
			&& !KhoiNha.khopNua(dau, giuong.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH))
			&& !KhoiNha.khopNua(dau, dau) && !KhoiNha.khopNua(dau, Blocks.AIR.defaultBlockState()), "");
		BlockState cua = Blocks.OAK_DOOR.defaultBlockState(), tren = cua.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
		Kiem.dung("hai nua cua khop nhau, cua khac loai thi khong", KhoiNha.khopNua(tren, cua) && !KhoiNha.khopNua(tren, Blocks.SPRUCE_DOOR.defaultBlockState()) && !KhoiNha.khopNua(cua, cua), "");
	}

	private static void congGop() {
		var t = new LinkedHashMap<String, int[]>();
		t.put("minecraft:stone", new int[] {20, 12});
		t.put("minecraft:dirt", new int[] {5, 5});
		JsonObject can = KhoCongTruong.canXay(t), gop = new JsonObject();
		Kiem.dung("chi phan chua co san moi phai xay", can.size() == 1 && KhoiNha.so(can, "minecraft:stone") == 8, can);
		Kiem.dung("cho da du san thi khong con gi de xay", KhoCongTruong.canXay(Map.of("minecraft:dirt", new int[] {5, 5})).size() == 0, "");
		for (int i = 0; i < 5; i++) KhoCongTruong.ghiCong(gop, can, "a", "A", "minecraft:stone", 8);
		KhoCongTruong.ghiCong(gop, can, "b", "B", "minecraft:stone", 8);
		KhoCongTruong.ghiCong(gop, can, "b", "B", "minecraft:dirt", 8);
		Kiem.dung("nap di nap lai khong vuot so phai xay, khong tao muc rong", KhoiNha.so(gop.getAsJsonObject("a").getAsJsonObject("mon"), "minecraft:stone") == 8 && !gop.has("b"), gop);
		JsonObject mon = gop.getAsJsonObject("a").getAsJsonObject("mon");
		KhoCongTruong.bot(mon, "minecraft:stone", 3);
		boolean con5 = KhoiNha.so(mon, "minecraft:stone") == 5;
		KhoCongTruong.bot(mon, "minecraft:stone", 99);
		Kiem.dung("rut lai thi cong giam, khong am", con5 && !mon.has("minecraft:stone"), mon);
		JsonObject kho = JsonParser.parseString("{\"a\":{\"minecraft:stone\":5},\"b\":{\"minecraft:stone\":10}}").getAsJsonObject();
		int rut = KhoCongTruong.rut(KhoCongTruong.phanCua(kho, "b"), "minecraft:stone", 64);
		Kiem.dung("nguoi gop chi rut duoc phan cua minh", rut == 10 && KhoCongTruong.trongKho(kho, "minecraft:stone") == 5 && KhoCongTruong.rut(KhoCongTruong.phanCua(kho, "c"), "minecraft:stone", 64) == 0, kho);
	}

	private static void truyNaXa() {
		JsonObject lenh = JsonParser.parseString("{\"a\":{\"so\":48},\"x\":{\"so\":16}}").getAsJsonObject();
		Kiem.dung("con khong bi treo doi dang thi so giu nguyen", !SoTruyNa.theoMa(lenh, "z", "b") && lenh.size() == 2, lenh);
		Kiem.dung("ke bi treo doi dang: lenh theo ma moi, tien treo con nguyen", SoTruyNa.theoMa(lenh, "a", "b") && !lenh.has("a") && lenh.getAsJsonObject("b").get("so").getAsInt() == 48 && lenh.size() == 2, lenh);
		Kiem.dung("con song va dang nap thi treo duoc, da chet thi khong", SoTruyNa.conSan(true, true, true) && !SoTruyNa.conSan(true, false, true), "");
		Kiem.dung("khong thay: cho do chua nap thi tin la con, da nap thi la mat", SoTruyNa.conSan(false, false, false) && !SoTruyNa.conSan(false, false, true), "");
		Kiem.dung("quai raid, khu trum, quai he thong khac khong treo duoc", !SoTruyNa.laKeThuong(Set.of("dq2raid"), 30) && !SoTruyNa.laKeThuong(Set.of("dqkhu.quai"), 30)
			&& !SoTruyNa.laKeThuong(Set.of("dq2.giu.ct"), 30) && SoTruyNa.laKeThuong(Set.of("dq2.db", "dq2.quai.x"), 30), "");
		Kiem.dung("con tu long sinh hay duoc goi ra chet khong bao ha quai nen khong treo duoc", !SoTruyNa.laKeThuong(Set.of("quantri.spawner"), 20)
			&& !SoTruyNa.laKeThuong(Set.of("dq2.quai.x", "quantri.spawner"), 20) && SoTruyNa.laKeThuong(Set.of(), 20), "");
	}

	private static String vl(Block b) {
		return KhoiNha.vatLieu(b.defaultBlockState());
	}
}
