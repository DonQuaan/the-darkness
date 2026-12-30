package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Sáu dòng công cụ: phần tính toán và dữ liệu thật. Phần đụng người chơi, thế giới chỉ thử được trong game. */
public class ThuDongCongCu {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(x -> x.apply());
		khuon();
		cauCa();
		duCa();
		quaCauCa();
		cauTam();
		chatCay();
		daoRong();
		daoRongChoi();
		demRoi();
		denTam();
		Kiem.xong();
	}

	static void khuon() throws ReflectiveOperationException {
		String[][] ds = {{"cau_ca", "false"}, {"cau_tam", "true"}, {"chat_cay", "false"}, {"dao_rong", "false"}, {"dem_roi", "false"}, {"den_tam", "true"}};
		for (String[] x : ds) {
			JsonObject khai = Kho2.mot("dong", x[0]);
			Dong dong = (Dong) Khoi2.dung(Json2.chu(khai, "lop", ""));
			ChayDong.DongCam c = new ChayDong.DongCam(khai, new JsonObject(), dong, 0);
			Kiem.dung(x[0] + ": dựng được, chuột phải " + x[1], c.bam == Boolean.parseBoolean(x[1]) && c.ma.equals(x[0]), c.bam);
		}
	}

	static void cauCa() {
		for (String ten : new String[] {"timeUntilLured", "nibble"}) {
			Field f = DongCauCa.truong(ten);
			Kiem.dung("lưỡi câu của bản game này có số " + ten, f != null && f.getType() == int.class, f);
		}
		// một lượt chờ 400 tick: rút một lần lúc gieo, rồi để game đếm lùi
		int truoc = 0, cho = 400, tick = 0;
		while (cho > 0 && tick < 1000) {
			cho = DongCauCa.rutNgan(truoc, cho, 0.3);
			truoc = cho;
			cho--;
			tick++;
		}
		Kiem.dung("nhanh 0,3 thì 400 tick còn 280", tick == 280, tick);
		Kiem.dung("cá bỏ đi, game gieo lượt mới thì rút tiếp", DongCauCa.rutNgan(0, 100, 0.5) == 50, "");
		Kiem.dung("không bao giờ rút về 0", DongCauCa.rutNgan(0, 1, 0.5) == 1, "");
		Kiem.dung("số 0 (chưa chờ, cá đang tới) giữ nguyên", DongCauCa.rutNgan(5, 0, 0.5) == 0, "");
	}

	/** Cần Dụ Cá III làm game gieo được số chờ âm hay bằng 0: để nguyên cho game gieo lại, không ép thành "cắn ngay". */
	static void duCa() {
		Kiem.dung("lượt gieo âm sau lượt âm hơn: giữ nguyên", DongCauCa.rutNgan(-150, -100, 0.5) == -100, DongCauCa.rutNgan(-150, -100, 0.5));
		Kiem.dung("lượt gieo 0 sau số âm: giữ nguyên", DongCauCa.rutNgan(-50, 0, 0.5) == 0, DongCauCa.rutNgan(-50, 0, 0.5));
		Kiem.dung("lượt gieo dương sau số âm: vẫn rút", DongCauCa.rutNgan(-50, 200, 0.5) == 100, DongCauCa.rutNgan(-50, 200, 0.5));
	}

	static void quaCauCa() {
		JsonObject qua = Kho2.mot("dong", "cau_ca").getAsJsonObject("qua");
		double tiLe = Json2.so(qua, "ti_le", 0);
		int chac = Json2.nguyen(qua, "chac", 0);
		List<JsonObject> muc = Json2.ds(qua, "muc");
		Kiem.dung("có tỉ lệ, có trần xui, có món", tiLe > 0 && tiLe < 1 && chac > 1 && !muc.isEmpty(), tiLe + " " + chac + " " + muc.size());
		JsonObject nguyenLieu = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc");
		StringBuilder sai = new StringBuilder();
		for (JsonObject m : muc) {
			String ma = Json2.chu(m, "ma", "");
			boolean co = ma.startsWith("nl:") ? nguyenLieu.has(ma.substring(3)) : BuiltInRegistries.ITEM.containsKey(Identifier.parse(ma));
			if (!co || Json2.nguyen(m, "so", 0) < 1 || Json2.so(m, "nang", 0) <= 0) sai.append(' ').append(ma);
		}
		Kiem.dung("mọi món quà có thật, số và trọng số dương", sai.isEmpty(), sai);
		Random r = new Random(7);
		int truot = 0, dai = 0, ra = 0;
		for (int i = 0; i < 100000; i++) {
			if (DongCauCa.ra(truot, tiLe, chac, r.nextDouble())) {
				ra++;
				truot = 0;
			} else dai = Math.max(dai, ++truot);
		}
		Kiem.dung("trượt liền nhau tối đa chac - 1 lần", dai == chac - 1, dai);
		Kiem.dung("tỉ lệ thật không dưới tỉ lệ ghi và không quá gấp đôi", ra >= 100000 * tiLe && ra <= 200000 * tiLe, ra);
		Set<Integer> thay = new HashSet<>();
		for (int i = 0; i < 1000; i++) thay.add(DongCauCa.chon(muc, i / 1000.0));
		Kiem.dung("món nào cũng ra được", thay.size() == muc.size() && DongCauCa.chon(muc, 0) == 0 && DongCauCa.chon(muc, 0.999999) == muc.size() - 1, thay);
	}

	static void cauTam() {
		Kiem.dung("đứng trên khối đầy thì cầu ngang mặt đất", DongCauTam.tang(64, true) == 63, DongCauTam.tang(64, true));
		Kiem.dung("đứng trên ruộng cày vẫn ngang mặt đất", DongCauTam.tang(63.9375, true) == 63, DongCauTam.tang(63.9375, true));
		boolean duoiChan = true;
		for (int i = 0; i < 100; i++) duoiChan &= DongCauTam.tang(70 + i / 100.0, false) + 1 <= 70 + i / 100.0;
		Kiem.dung("trên không thì mặt cầu không bao giờ cao hơn chân", duoiChan, DongCauTam.tang(70.85, false));
		List<BlockPos> d = DongCauTam.duong(10, 63, -5, 0, -1, 8);
		Kiem.dung("ô dưới chân cộng 8 ô thẳng về trước", d.size() == 9 && d.getFirst().equals(new BlockPos(10, 63, -5)) && d.getLast().equals(new BlockPos(10, 63, -13)), d.getLast());
	}

	static void chatCay() {
		BlockPos goc = new BlockPos(0, 64, 0);
		Set<BlockPos> go = new HashSet<>(), la = new HashSet<>();
		for (int y = 1; y <= 5; y++) go.add(goc.above(y));
		go.add(new BlockPos(1, 70, 1)); // cành chéo
		go.add(goc.below()); // khúc nằm dưới gốc không được đụng
		go.add(new BlockPos(20, 66, 0)); // cây khác ở xa
		for (BlockPos o : List.of(goc.above(4), goc.above(5))) for (BlockPos q : List.of(o.east(), o.west(), o.north())) la.add(q);
		List<BlockPos> than = DongChatCay.than(goc, go::contains, DongChatCay.XET);
		Kiem.dung("lấy đủ thân và cành, không lấy gốc, khúc dưới, cây xa", than.size() == 6 && !than.contains(goc) && !than.contains(goc.below()), than.size());
		Kiem.dung("khúc gần gốc đứng trước", than.getFirst().equals(goc.above()), than.getFirst());
		Kiem.dung("không quá số dò", DongChatCay.than(goc, go::contains, 3).size() == 3, "");
		List<BlockPos> vo = DongChatCay.than(goc, o -> true, 100000);
		boolean trongHop = vo.stream().allMatch(o -> o.getY() >= 64 && o.getY() <= 64 + DongChatCay.CAO && Math.abs(o.getX()) <= DongChatCay.NGANG && Math.abs(o.getZ()) <= DongChatCay.NGANG);
		Kiem.dung("khối gỗ vô tận cũng dừng trong hộp", trongHop && vo.size() == 17 * 17 * 33 - 1, vo.size());
		Kiem.dung("cây có tán là cây", DongChatCay.tuNhien(goc, than, la::contains), "");
		Kiem.dung("cột gỗ không lá thì thôi", !DongChatCay.tuNhien(goc, than, o -> false), "");
		List<BlockPos> tuong = new ArrayList<>();
		for (int x = 1; x <= 8; x++) for (int y = 0; y < 5; y++) tuong.add(goc.offset(x, y, 0));
		Set<BlockPos> it = Set.of(goc.offset(8, 5, 0), goc.offset(7, 5, 0), goc.offset(6, 5, 0));
		Kiem.dung("tường 40 khúc chạm ba lá không bị coi là cây", !DongChatCay.tuNhien(goc, tuong, it::contains), "");
	}

	static void daoRong() {
		BlockPos o = new BlockPos(3, 10, 3);
		Vec3 mat = new Vec3(3.5, 12.6, 3.5);
		Kiem.dung("nhìn thẳng xuống thì mặt trên", DongDaoRong.truc(mat, new Vec3(0, -1, 0), o) == 1, "");
		Kiem.dung("nhìn về đông thì mặt tây", DongDaoRong.truc(new Vec3(0.5, 10.5, 3.5), new Vec3(1, 0, 0), o) == 0, "");
		Kiem.dung("nhìn về nam thì mặt bắc", DongDaoRong.truc(new Vec3(3.5, 10.6, 0.5), new Vec3(0, -0.02, 0.9998).normalize(), o) == 2, "");
		Kiem.dung("nhìn chếch xuống sàn gần chân vẫn là mặt trên", DongDaoRong.truc(mat, new Vec3(0.3, -0.95, 0).normalize(), o) == 1, "");
		for (int canh = 3; canh <= 5; canh++) for (int truc = 0; truc < 3; truc++) {
			List<BlockPos> ds = DongDaoRong.matVuong(o, truc, canh);
			int t = truc, c = canh;
			boolean phang = ds.stream().allMatch(q -> (t == 0 ? q.getX() == 3 : t == 1 ? q.getY() == 10 : q.getZ() == 3) && q.distManhattan(o) <= c);
			Kiem.dung("mặt cạnh " + canh + " trục " + truc + ": đủ ô, phẳng, không lặp ô giữa", ds.size() == canh * canh - 1 && new HashSet<>(ds).size() == ds.size() && !ds.contains(o) && phang, ds.size());
		}
		Kiem.dung("đào đá thì lấy được quặng trong đá phiến", DongDaoRong.vua(4.5f, 1.5f, true, false), "");
		Kiem.dung("đào đá không ăn luôn hắc diện thạch, khối sắt", !DongDaoRong.vua(50, 1.5f, true, false) && !DongDaoRong.vua(5, 1.5f, true, false), "");
		Kiem.dung("bỏ khối không phá được, khối chứa đồ, khối sai đồ nghề", !DongDaoRong.vua(-1, 1.5f, true, false) && !DongDaoRong.vua(1, 1.5f, true, true) && !DongDaoRong.vua(1, 1.5f, false, false), "");
		Kiem.dung("còn 1 độ bền thì dừng", !DongDaoRong.conBen(100, 99) && DongDaoRong.conBen(100, 98) && DongDaoRong.conBen(0, 0), "");
	}

	/** Chổi không có thành phần đồ đào: vẫn đào được mặt vuông, nhưng chỉ trong đúng loại khối vừa quét. */
	static void daoRongChoi() {
		ItemStack choi = new ItemStack(Items.BRUSH);
		BlockState cat = Blocks.SAND.defaultBlockState(), dat = Blocks.DIRT.defaultBlockState(), da = Blocks.STONE.defaultBlockState();
		Kiem.dung("chổi quét cát thì lan sang cát", DongDaoRong.hopDo(choi, cat, cat), "");
		Kiem.dung("chổi quét cát không ăn sang đất", !DongDaoRong.hopDo(choi, dat, cat), "");
		Kiem.dung("chổi không lấy được đá cần cuốc", !DongDaoRong.hopDo(choi, da, da), "");
		Kiem.dung("ô trống không tính", !DongDaoRong.hopDo(choi, Blocks.AIR.defaultBlockState(), cat), "");
	}

	static void demRoi() {
		ChayDong.xoaHet();
		UUID ai = new UUID(1, 1), khac = new UUID(1, 2);
		Kiem.dung("nhảy thấp không tốn lượt", !DongDemRoi.dem(ai, "dem_roi", 2, 20, 400, 100), "");
		Kiem.dung("ngã đau thì đỡ", DongDemRoi.dem(ai, "dem_roi", 9, 20, 400, 100), "");
		Kiem.dung("đang hồi thì không đỡ", !DongDemRoi.dem(ai, "dem_roi", 9, 20, 400, 499), "");
		Kiem.dung("hết hồi thì đỡ lại", DongDemRoi.dem(ai, "dem_roi", 9, 20, 400, 500), "");
		Kiem.dung("hồi riêng từng người", DongDemRoi.dem(khac, "dem_roi", 9, 20, 400, 100), "");
		Kiem.dung("cú nhẹ mà đủ chết vẫn đỡ", DongDemRoi.dem(ai, "dem_roi", 2, 1, 400, 1000), "");
		Kiem.dung("không sát thương thì không đỡ", !DongDemRoi.dem(ai, "dem_roi", 0, 0, 400, 5000), "");
		ChayDong.xoaHet();
	}

	static void denTam() {
		double[] nho = new double[4];
		int dat = 0;
		for (int i = 0; i < 40; i++) if (DongDenTam.conSuat(nho, 100 + i * 20, 1200)) {
			nho[1]++;
			dat++;
		}
		Kiem.dung("một quãng chỉ được đúng số đốm trần", dat == DongDenTam.TOI_DA, dat);
		Kiem.dung("hết quãng thì có suất lại", DongDenTam.conSuat(nho, 100 + 1200, 1200) && nho[1] == 0, nho[1]);
		nho[0] = 5000;
		nho[1] = DongDenTam.TOI_DA;
		Kiem.dung("đồng hồ tick làm lại từ đầu thì không kẹt", DongDenTam.conSuat(nho, 10, 1200), nho[1]);
	}
}
