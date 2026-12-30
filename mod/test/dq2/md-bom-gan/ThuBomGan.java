package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;

/** Bom gắn người: tản ra thì đồng đội không trúng, đứng chùm thì trúng, sát boss thì trả được bom, ở mọi mức tham số. */
public class ThuBomGan {
	/** Chạy nhanh: 5,612 khối mỗi giây. */
	private static final double CHAY = 5.612 / 20;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "bom_gan");

		Kiem.dung("mot minh van bi gan", MdBomGan.soBom(2, 1) == 1, MdBomGan.soBom(2, 1));
		Kiem.dung("khong ai thi khong gan", MdBomGan.soBom(2, 0) == 0, MdBomGan.soBom(2, 0));
		Kiem.dung("khong qua nua so nguoi", MdBomGan.soBom(4, 2) == 1 && MdBomGan.soBom(4, 3) == 1 && MdBomGan.soBom(4, 5) == 2, MdBomGan.soBom(4, 5));
		Kiem.dung("khong qua tham so so", MdBomGan.soBom(1, 10) == 1 && MdBomGan.soBom(2, 10) == 2 && MdBomGan.soBom(4, 10) == 4, MdBomGan.soBom(4, 10));

		Vec3 boss = new Vec3(0, 64, 0);
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double r = khai.getAsJsonObject("so").getAsJsonObject("ban_kinh").get(muc).getAsDouble();
			int so = khai.getAsJsonObject("so").getAsJsonObject("so").get(muc).getAsInt();
			Kiem.dung(muc + ": so bom hop le voi nhom 8", MdBomGan.soBom(so, 8) >= 1 && MdBomGan.soBom(so, 8) <= 4, MdBomGan.soBom(so, 8));
			Vec3 xa = new Vec3(30, 64, 0);

			// một người: sát boss thì không mất máu, đứng ngoài thì chịu phần của mình
			dot(muc + ": mot minh sat boss thi yen", new Vec3[] {new Vec3(r - 0.3, 64, 0)}, new boolean[] {true}, boss, r, false, 0);
			dot(muc + ": mot minh dung xa thi an 0,4", new Vec3[] {new Vec3(r + 0.3, 64, 0)}, new boolean[] {true}, boss, r, false, 0.4);

			// hai người: tách quá bán kính thì bạn yên, đứng gần thì bạn ăn đủ
			dot(muc + ": tan ra thi ban yen", new Vec3[] {xa, xa.add(r + 0.3, 0, 0)}, new boolean[] {true, false}, boss, r, false, 0.4, 0);
			dot(muc + ": dung chum thi ban trung", new Vec3[] {xa, xa.add(r - 0.3, 0, 0)}, new boolean[] {true, false}, boss, r, false, 0.4, 1);
			dot(muc + ": tang duoi khong trung", new Vec3[] {xa, xa.add(1, -5, 0)}, new boolean[] {true, false}, boss, r, false, 0.4, 0);

			// hai quả chồng nhau: mỗi người vẫn chỉ trúng một lần
			dot(muc + ": hai qua chong chi tinh mot lan", new Vec3[] {xa, xa.add(1, 0, 0), xa.add(2, 0, 0)}, new boolean[] {true, true, false}, boss, r, false, 1, 1, 1);
			// sát boss tắt được bom của mình nhưng không đỡ được bom của người khác
			dot(muc + ": tra bom van dinh bom nguoi khac", new Vec3[] {new Vec3(1, 64, 0), new Vec3(-1, 64, 0)}, new boolean[] {true, true}, boss, r, false, 1, 1);
			dot(muc + ": hai nguoi tra bom hai phia xa nhau", new Vec3[] {new Vec3(r - 0.3, 64, 0), new Vec3(-(r - 0.3), 64, 0)}, new boolean[] {true, true}, boss, r, false, 0, 0);

			// dưới nước đo cả chiều sâu
			dot(muc + ": nuoc, lan sau hon ban kinh thi yen", new Vec3[] {xa, xa.add(0, -(r + 0.3), 0)}, new boolean[] {true, false}, boss, r, true, 0.4, 0);
			dot(muc + ": nuoc, sat nhau thi trung", new Vec3[] {xa, xa.add(0, -(r - 0.3), 0)}, new boolean[] {true, false}, boss, r, true, 0.4, 1);
			Kiem.dung(muc + ": nuoc, lan xa boss theo chieu sau khong tra duoc", !MdBomGan.satBoss(boss.add(0, -(r + 0.3), 0), boss, r, true), r);
			Kiem.dung(muc + ": boss bay tren dau van tra duoc", MdBomGan.satBoss(boss.add(1, -8, 0), boss, r, false), r);
		}

		dot("boss khong con thi nguoi mang van an 0,4", new Vec3[] {boss}, new boolean[] {true}, null, 5, false, 0.4);
		Kiem.gan("tra mot qua mat 1 % mau", MdBomGan.sauTra(800, 1000, 1, 0), 790, 0.01);
		Kiem.gan("tra bon qua mat 4 % mau", MdBomGan.sauTra(800, 1000, 4, 0), 760, 0.01);
		Kiem.gan("bom tra khong ket lieu boss", MdBomGan.sauTra(5, 1000, 2, 0), 1, 0.01);
		Kiem.gan("bom tra khong nhay qua moc giai doan", MdBomGan.sauTra(505, 1000, 2, 0.5f), 501, 0.01);
		Kiem.gan("sat moc roi thi bom tra khong hoi mau cho boss", MdBomGan.sauTra(500, 1000, 1, 0.5f), 500, 0.01);
		Kiem.gan("khong qua bom nao thi mau giu nguyen", MdBomGan.sauTra(800, 1000, 0, 0), 800, 0.01);

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"ban_kinh\":6,\"so\":3}}").getAsJsonObject(), He.cua("loi"));
		Kiem.dung("tham so vao luot chieu", l.st == 9 && l.p.so("ban_kinh") == 6 && l.p.nguyen("so") == 3 && l.bao >= 60, l.bao);
		Kiem.dung("du gio chay ve sat boss tu cach 16 khoi", l.bao * CHAY >= 16, l.bao * CHAY);
		Kiem.xong();
	}

	private static void dot(String y, Vec3[] cho, boolean[] mang, Vec3 boss, double r, boolean boi, double... can) {
		double[] thay = MdBomGan.chia(cho, mang, boss, r, boi);
		Kiem.dung(y, Arrays.equals(thay, can), Arrays.toString(thay));
	}
}
