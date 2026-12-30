package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Phần tính của bốn cơ chế boss và dữ liệu thật của chúng. */
public class ThuCoCheBoss {
	public static void main(String[] a) {
		// CC-073
		Kiem.dung("ma boss doc tu the", CcCapBossCongSinh.maBoss(Set.of("dqboss", "dqboss.khongqua", "dqboss.moc_tinh")).equals("moc_tinh"), "");
		Kiem.dung("quai phu, boss thu khong tinh", CcCapBossCongSinh.maBoss(Set.of("dqboss.linh")).isEmpty() && CcCapBossCongSinh.maBoss(Set.of("dqboss.thu")).isEmpty(), "");
		Kiem.dung("noi o 10, dut sau 12", CcCapBossCongSinh.lienKet(false, 10, 10) && !CcCapBossCongSinh.lienKet(false, 11, 10) && CcCapBossCongSinh.lienKet(true, 11.9, 10) && !CcCapBossCongSinh.lienKet(true, 12.1, 10), "");
		Kiem.gan("hoi moi nhip", CcCapBossCongSinh.hoiDuoc(500, 1000, 0, 0.01, 0.2), 10, 1e-9);
		Kiem.gan("cham tran ca tran", CcCapBossCongSinh.hoiDuoc(500, 1000, 196, 0.01, 0.2), 4, 1e-9);
		Kiem.gan("day mau thi khong hoi", CcCapBossCongSinh.hoiDuoc(1000, 1000, 0, 0.01, 0.2), 0, 1e-9);
		// CC-075
		Kiem.dung("nac theo giay", CcDongHoCuongNoMem.nac(239, 240, 420, 600) == 0 && CcDongHoCuongNoMem.nac(240, 240, 420, 600) == 1
			&& CcDongHoCuongNoMem.nac(420, 240, 420, 600) == 2 && CcDongHoCuongNoMem.nac(9999, 240, 420, 600) == 3, "");
		Kiem.dung("nac 3 don nhip, con du thoi gian buoc ra", CcDongHoCuongNoMem.cach(2, 160) == 160 && CcDongHoCuongNoMem.cach(3, 160) == 80 && CcDongHoCuongNoMem.cach(3, 80) == 60, "");
		Kiem.dung("trong vong, ngoai vong", CcDongHoCuongNoMem.trong(1.5, 1.9, 2.5) && !CcDongHoCuongNoMem.trong(2, 2, 2.5), "");
		// CC-076
		double[] tong = {1000, 40, 20, 2};
		int dam = CcThuongTheoVaiDongGop.thuong(new double[] {1000, 0, 0, 0}, tong, 0.1, 4, 8);
		int do_ = CcThuongTheoVaiDongGop.thuong(new double[] {0, 40, 0, 0}, tong, 0.1, 4, 8);
		Kiem.dung("do don duoc bang danh", dam == 12 && do_ == 12, dam + " " + do_);
		Kiem.dung("duoi san khong co gi", CcThuongTheoVaiDongGop.thuong(new double[] {50, 1, 0, 0}, tong, 0.1, 4, 8) == 0, "");
		Kiem.dung("tran khong co so lieu", CcThuongTheoVaiDongGop.thuong(new double[4], new double[4], 0.1, 4, 8) == 0, "");
		Kiem.dung("muc noi nhat la chua", CcThuongTheoVaiDongGop.noiNhat(new double[] {100, 0, 15, 0}, tong) == 2, "");
		Set<String> dangBi = new HashSet<>();
		List<String> xet = List.of("cham", "yeu");
		int lan1 = CcThuongTheoVaiDongGop.moiBi(dangBi, xet, "cham"::equals), lan2 = CcThuongTheoVaiDongGop.moiBi(dangBi, xet, "cham"::equals),
			tat = CcThuongTheoVaiDongGop.moiBi(dangBi, xet, h -> false), lai = CcThuongTheoVaiDongGop.moiBi(dangBi, xet, h -> true);
		Kiem.dung("khong che dem moi lan bam, tat roi bam lai tinh tiep", lan1 == 1 && lan2 == 0 && tat == 0 && lai == 2, lan1 + " " + lan2 + " " + tat + " " + lai);
		// CC-077
		List<String> ba = CcLuotChonChienLoi.baMon("a;b;c;d", 3);
		Kiem.dung("ba mon xoay theo luot", ba.equals(List.of("d", "a", "b")) && CcLuotChonChienLoi.baMon("", 1).isEmpty(), ba);
		List<String> mon = List.of("minecraft:shield*A*1", "nl:tro_canh*B*2", "minecraft:arrow*C*3");
		String nut = CcLuotChonChienLoi.maNut(3, 2, mon.get(2));
		Kiem.dung("nut cu hay la bi bo", nut.equals("chon:3:2:minecraft:arrow") && CcLuotChonChienLoi.chiSo(nut, 3, mon) == 2
			&& CcLuotChonChienLoi.chiSo(nut, 4, mon) == -1 && CcLuotChonChienLoi.chiSo("chon:3:3:minecraft:arrow", 3, mon) == -1
			&& CcLuotChonChienLoi.chiSo(nut, 3, List.of()) == -1, nut);
		Kiem.dung("doi vai thi nut cua man cu khong an", CcLuotChonChienLoi.chiSo(CcLuotChonChienLoi.maNut(3, 0, mon.get(0)), 3, List.of("minecraft:bone*D*1")) == -1, "");
		// du lieu that
		Kiem.moGame();
		Kiem.moKho();
		for (String ma : List.of("dong_ho_cuong_no_mem", "thuong_theo_vai_dong_gop", "luot_chon_chien_loi")) {
			JsonObject o = Kho2.mot("coche", ma);
			boolean co = false;
			try {
				co = o != null && !o.has("nhap") && Class.forName(o.get("lop").getAsString()).getDeclaredConstructor().newInstance() instanceof dq2nen.CoChe;
			} catch (ReflectiveOperationException e) {
				co = false;
			}
			Kiem.dung("lop dung duoc: " + ma, co, "");
		}
		JsonObject so = Kho2.mot("coche", "luot_chon_chien_loi").getAsJsonObject("so");
		int vai = 0;
		StringBuilder hong = new StringBuilder();
		for (var e : so.entrySet()) {
			if (!e.getValue().getAsJsonPrimitive().isString()) continue;
			vai++;
			String[] ds = e.getValue().getAsString().split(";");
			if (ds.length < 3) hong.append(e.getKey()).append(" thieu mon; ");
			for (String muc : ds) {
				String[] m = muc.split("\\*");
				boolean dung = m.length == 3 && Integer.parseInt(m[2]) > 0 && (m[0].equals("nl:tro_canh") || BuiltInRegistries.ITEM.containsKey(Identifier.parse(m[0])))
					&& CcLuotChonChienLoi.maNut(9999, 2, muc).matches("[A-Za-z0-9_.:|-]{1,100}"); // luật mã nút của màn
				if (!dung) hong.append(e.getKey()).append(": ").append(muc).append("; ");
			}
		}
		Kiem.dung("du 12 vai va mot danh sach chung, mon co that", vai == 13 && hong.isEmpty(), vai + " " + hong);
		Kiem.xong();
	}
}
