package dq2nen;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.loi.LuatDon;
import dqchung.SuKien;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Vòng sửa theo ghi chú: luật lọc hạ quái, khoá công tắc, trạng thái giao chiến, chặn nổ, nơi boss ngã, tên món. */
public class ThuNen4 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kho2.nap(Path.of(System.getProperty("dq2.res")));
		haQuai();
		khoa();
		linhTinh();
		tenMon();
		Kiem.xong();
	}

	private static void haQuai() {
		Kiem.dung("quai thu dich thi tinh", Nhip2.duocTinh(true, false, false, Set.of()), "");
		Kiem.dung("bo, ga, gia treo giap thi khong", !Nhip2.duocTinh(false, false, false, Set.of("dq2.lua")), "");
		Kiem.dung("loai 2.0 tren than thu hien thi tinh", Nhip2.duocTinh(false, false, false, Set.of("dq2.quai.q_rung_dam_soi")), "");
		Kiem.dung("boss tren than thu hien thi tinh", Nhip2.duocTinh(false, false, false, Set.of("dqboss", "dqboss.x")) && Nhip2.duocTinh(false, false, false, Set.of("dqraid.boss")), "");
		Kiem.dung("thu nuoi, hon thu thi khong", !Nhip2.duocTinh(false, true, false, Set.of("dq2.quai.q_soi")) && !Nhip2.duocTinh(true, true, false, Set.of()), "");
		Kiem.dung("con cua long sinh quai thi khong", !Nhip2.duocTinh(true, false, false, Set.of("quantri.spawner")), "");
		Kiem.dung("con duoc goi, tach ngoai raid thi khong", !Nhip2.duocTinh(true, false, false, Set.of("dq2.goibay", "quantri.spawner", "dq2.quai.x")), "");
		Kiem.dung("con trong raid 2.0 thi luon tinh", Nhip2.duocTinh(true, false, true, Set.of("quantri.spawner", "dq2raid")) && Nhip2.duocTinh(false, false, true, Set.of("dq2raid")), "");
		Kiem.dung("bay do net goi ra ngoai san van khong tinh, du mang the giu suat dq2raid", !Nhip2.duocTinh(true, false, false, Set.of("dq2raid", "dq2.goibay", "quantri.spawner", "dq2.quai.x")), "");
		Kiem.dung("quai cong trinh, to quai mang dq2raid thi tinh", Nhip2.duocTinh(false, false, false, Set.of("dq2raid", "dq2.quai.x")), "");
		Kiem.dung("con cua may farm thi khong", !Nhip2.duocTinh(true, false, false, Set.of("dqmay.m1")), "");
	}

	private static void khoa() {
		Map<String, JsonObject> ds = new LinkedHashMap<>();
		ds.put("rieng", o("{\"lop\":\"x.Y\"}"));
		ds.put("trong_he", o("{\"trong_he\":\"vai\"}"));
		ds.put("nhap", o("{\"lop\":\"x.Y\",\"nhap\":true}"));
		Kiem.dung("chi khai khoa cho co che co lop rieng", Khoi2.khoaCoChe(ds).equals(List.of("cc.rieng")), Khoi2.khoaCoChe(ds));
		List<String> that = Khoi2.khoaCoChe(Kho2.tatCa("coche"));
		Kiem.dung("du lieu that: co khoa cua co che rieng, khong co khoa chet", that.contains("cc.huy_hoi") && !that.contains("cc.vai_phu") && !that.contains("cc.so_san_loai"), that.size());
		List<String> thieu = new ArrayList<>();
		Kho2.tatCa("coche").forEach((ma, x) -> {
			if (!x.has("lop") && !x.has("trong_he")) thieu.add(ma);
		});
		Kiem.dung("tep khong co lop thi phai ghi trong_he", thieu.isEmpty(), thieu);
	}

	private static void linhTinh() {
		Map<UUID, Integer> luc = new HashMap<>();
		UUID cu = UUID.randomUUID(), vua = UUID.randomUUID();
		luc.put(cu, 100);
		luc.put(vua, 400);
		Nhip2.boCu(luc, 700);
		Kiem.dung("dung 600 tick thi con giu", luc.size() == 2, luc);
		Nhip2.boCu(luc, 701);
		Kiem.dung("qua 600 tick thi bo", !luc.containsKey(cu) && luc.containsKey(vua), luc);

		BlockPos o = new BlockPos(1, 2, 3);
		Kiem.dung("chua ai chan no", !Noi.chanNo(null, o), "");
		Noi.CHAN_NO.add((w, x) -> { throw new IllegalStateException("co y"); });
		Noi.CHAN_NO.add((w, x) -> x.equals(o));
		Kiem.dung("mot ben hong khong can ben khac", Noi.chanNo(null, o) && !Noi.chanNo(null, o.above()), "");
		Noi.CHAN_NO.clear();

		List<Object> thay = new ArrayList<>();
		SuKien.ngheBossHa((ma, cong, dau, raid) -> thay.add(ma + (SuKien.noiHa() == null ? "" : "@" + SuKien.noiHa().cho().x)));
		SuKien.bossHa("a", Set.of(), Set.of(), false, null, new Vec3(5, 0, 0));
		SuKien.bossHa("b", Set.of(), Set.of(), false);
		Kiem.dung("noi boss nga chi co trong luc phat tin", thay.equals(List.of("a@5.0", "b")) && SuKien.noiHa() == null, thay);

		LuatDon l = new LuatDon(true, 10, 20);
		for (int i = 0; i < 3; i++) l.nhan(LuatDon.VAI, 1e200);
		l.nhan(LuatDon.VAI, Double.NaN);
		l.nhan(LuatDon.VAI, -3);
		Kiem.dung("cac lop tran so thi tra so goc", l.xong() == 10, l.xong());
		LuatDon k = new LuatDon(true, 10, 20);
		for (int i = 0; i < 3; i++) k.nhan(LuatDon.VAI, 1e200);
		k.nhan(LuatDon.VAI, 0);
		Kiem.dung("vo cuc nhan khong cung khong ra NaN", k.xong() == 10, k.xong());
		LuatDon f = new LuatDon(true, 10, 20);
		f.nhan(LuatDon.VAI, 1e60);
		Kiem.dung("vuot co float cung tra so goc", Float.isFinite((float) f.xong()) && f.xong() == 10, f.xong());

		Kiem.dung("san dau la vung San Chuong", Vung.theo("thapdem:san", "thapdem:san", 64, true, false).equals("san_chuong")
			&& Vung.theo("thapdem:san", "thapdem:san", 30, false, true).equals("san_chuong"), "");
	}

	private static void tenMon() {
		Kiem.dung("kim cuong co ten tieng Viet", "Kim cương".equals(Mon2.tenViet("item.minecraft.diamond")), Mon2.tenViet("item.minecraft.diamond"));
		Kiem.dung("khoi va phu phep cung co", Mon2.tenViet("block.minecraft.stone") != null && Mon2.tenViet("enchantment.minecraft.mending") != null, "");
		Kiem.dung("khoa la thi null", Mon2.tenViet("item.khac.la") == null, "");
		Kiem.dung("ten cua mon goc: tra bang", Mon2.ten(Component.translatable("item.minecraft.gold_nugget"), "").equals("Hạt vàng"), "");
		Kiem.dung("thuoc giu dung loai", Mon2.ten(Component.translatable("item.minecraft.potion.effect.swiftness"), "item.minecraft.potion").equals(Mon2.tenViet("item.minecraft.potion.effect.swiftness")), "");
		Kiem.dung("khoa con khong co thi lay ten mon", Mon2.ten(Component.translatable("item.minecraft.potion.effect.khong_co"), "item.minecraft.potion").equals(Mon2.tenViet("item.minecraft.potion")), "");
		Kiem.dung("datapack doi ten bang khoa rieng thi giu ten ay", Mon2.ten(Component.translatableWithFallback("goi.khac.gay_phep", "Gậy phép"), "item.minecraft.stick").equals("Gậy phép"), "");
		Kiem.dung("dau nguoi choi giu ten nguoi", Mon2.ten(Component.translatable("block.minecraft.player_head.named", "Don"), "").equals("Đầu của Don"), Mon2.ten(Component.translatable("block.minecraft.player_head.named", "Don"), ""));
		Kiem.dung("mon 2.0, mon da dat ten giu nguyen", Mon2.ten(Component.literal("Thiết Côn Gác Đêm"), "item.minecraft.stick").equals("Thiết Côn Gác Đêm"), "");
	}

	private static JsonObject o(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}
}
