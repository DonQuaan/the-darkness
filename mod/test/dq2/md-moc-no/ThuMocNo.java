package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Mồi nổ: ra khỏi vòng hay kích mồi thì không ăn đòn, đứng trong vòng thì ăn; một mình một mồi, đánh kịp; ở mọi mức tham số. */
public class ThuMocNo {
	private static final String[] MUC = {"tu", "mac", "den"};
	/** Khối mỗi tick khi đi bộ, không chạy nước rút. */
	private static final double DI_BO = 0.215;
	/** Tầm với của tay. */
	private static final double VOI = 3;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "moc_no");
		Vec3 c = new Vec3(10.5, 64, -3.5);
		for (String mr : MUC) {
			double r = so(khai, "ban_kinh", mr);
			for (int g = 0; g < 360; g += 45) {
				Vec3 h = new Vec3(Math.cos(Math.toRadians(g)), 0, Math.sin(Math.toRadians(g)));
				for (boolean boi : new boolean[] {false, true}) {
					String y = "ban_kinh " + mr + ", goc " + g + (boi ? ", duoi nuoc" : ", tren can");
					Vec3 trong = c.add(h.scale(r * 0.6)), ngoai = c.add(h.scale(r + 0.5));
					Kiem.dung(y + ": trong vong thi trung", MdMocNo.dinh(trong, List.of(c), r, boi), trong);
					Kiem.dung(y + ": ngoai vong thi yen", !MdMocNo.dinh(ngoai, List.of(c), r, boi), ngoai);
					Kiem.dung(y + ": moi da kich thi yen", !MdMocNo.dinh(trong, List.of(), r, boi), trong);
				}
			}
			Kiem.dung("ban_kinh " + mr + ": khac tang thi yen", !MdMocNo.dinh(c.add(0, 5, 0), List.of(c), r, false) && !MdMocNo.dinh(c.add(0, -4, 0), List.of(c), r, false), r);
			Kiem.dung("ban_kinh " + mr + ": giua hai moi van la mot don", MdMocNo.dinh(c.add(MdMocNo.CACH / 2, 0, 0), List.of(c, c.add(MdMocNo.CACH, 0, 0)), r, false), r);
		}

		for (String mh : MUC) {
			int han = (int) so(khai, "han", mh);
			String y = "han " + mh;
			Kiem.dung(y + ": han dai hon muc bao", han >= 40, han);
			double toi = Math.max(0, MdMocNo.XA + 4 - VOI) / DI_BO;
			Kiem.dung(y + ": mot minh di bo toi moi va con nhip don day", toi + 25 < han, toi + " + 25 < " + han);
			for (String mr : MUC) Kiem.dung(y + ", ban_kinh " + mr + ": chay tu tam ra khoi vong kip", (so(khai, "ban_kinh", mr) + 0.5) / DI_BO < han, mr);
			boolean dan = true;
			int truoc = Integer.MAX_VALUE;
			for (int con = han; con >= 0; con--) {
				int n = MdMocNo.nhipTieng(con, han);
				if (n > truoc || n < 2) dan = false;
				truoc = n;
			}
			Kiem.dung(y + ": tieng tich nhanh dan", dan && MdMocNo.nhipTieng(han, han) > MdMocNo.nhipTieng(1, han), MdMocNo.nhipTieng(han, han) + " -> " + MdMocNo.nhipTieng(1, han));
			Kiem.gan(y + ": vong bat dau dung ban kinh", MdMocNo.banKinhKhep(4, 0, han), 4, 1e-9);
			Kiem.gan(y + ": vong khep het luc no", MdMocNo.banKinhKhep(4, han, han), 0, 1e-9);
		}

		for (String ms : MUC) {
			int so = (int) so(khai, "so", ms);
			Kiem.dung("so " + ms + ": mot minh chi mot moi", MdMocNo.soMoi(so, 1) == 1, MdMocNo.soMoi(so, 1));
			Kiem.dung("so " + ms + ": dong nguoi theo tham so", MdMocNo.soMoi(so, 2) == so && MdMocNo.soMoi(so, 8) == so && MdMocNo.soMoi(so, 0) == 0, so);
			Kiem.dung("so " + ms + ": duoi 40 vat mot chieu", so * 4 < 40, so * 4);
		}

		Kiem.dung("cach 4,9 khoi thi loai", !MdMocNo.duXa(c.add(4.9, 0, 0), List.of(c), MdMocNo.CACH), 4.9);
		Kiem.dung("cach 5 khoi thi nhan, chenh cao khong tinh", MdMocNo.duXa(c.add(3, 0, 4), List.of(c), MdMocNo.CACH) && !MdMocNo.duXa(c.add(3, 9, 0), List.of(c), MdMocNo.CACH), MdMocNo.CACH);
		Kiem.dung("chua co moi nao thi cho nao cung duoc", MdMocNo.duXa(c, List.of(), MdMocNo.CACH), "");

		Kiem.dung("mot nhat day la kich", MdMocNo.daKich(VatCham.nhat(1)) && MdMocNo.daKich(VatCham.nhat(0.9)), VatCham.nhat(1));
		double yeu = VatCham.nhat(0.3);
		Kiem.dung("bam lien tuc phai ba nhat", !MdMocNo.daKich(yeu) && !MdMocNo.daKich(yeu * 2) && MdMocNo.daKich(yeu * 3), yeu);

		Vec3 dich = c.add(8, 2, -6);
		Kiem.dung("bay du tick thi toi boss", MdMocNo.duongBay(c, dich, MdMocNo.BAY).distanceTo(dich) < 1e-9, MdMocNo.BAY);
		Kiem.dung("chua bay thi o cho cu", MdMocNo.duongBay(c, dich, 0).distanceTo(c) < 1e-9, c);
		Kiem.dung("giua duong vong len", MdMocNo.duongBay(c, dich, MdMocNo.BAY / 2).y > c.lerp(dich, 0.5).y + 1, MdMocNo.duongBay(c, dich, MdMocNo.BAY / 2));
		Kiem.dung("bay trong 12 tick", MdMocNo.BAY == 12, MdMocNo.BAY);

		Kiem.gan("boss mat 1 % mau toi da", MdMocNo.sauNo(500, 1000, 0), 490, 1e-3);
		Kiem.gan("khong ket lieu boss", MdMocNo.sauNo(5, 1000, 0), 1, 1e-6);
		Kiem.gan("boss duoi 1 mau khong duoc hoi", MdMocNo.sauNo(0.5f, 1000, 0), 0.5, 1e-6);
		Kiem.gan("khong nhay qua moc giai doan", MdMocNo.sauNo(505, 1000, 0.5f), 501, 1e-3);
		Kiem.gan("sat moc thi khong hoi mau", MdMocNo.sauNo(500.5f, 1000, 0.5f), 500.5, 1e-3);
		Kiem.gan("con xa moc thi tru du 1 %", MdMocNo.sauNo(800, 1000, 0.5f), 790, 1e-3);

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":12,\"so\":{}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung mac dinh", l.st == 12 && l.bao >= 24 && l.p.nguyen("so") == so(khai, "so", "mac")
			&& l.p.so("ban_kinh") == so(khai, "ban_kinh", "mac") && l.p.nguyen("han") == so(khai, "han", "mac"), l.bao);
		Kiem.dung("khuon tro dung lop", khai.get("lop").getAsString().equals(MdMocNo.class.getName()), khai.get("lop"));
		Kiem.xong();
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}
}
