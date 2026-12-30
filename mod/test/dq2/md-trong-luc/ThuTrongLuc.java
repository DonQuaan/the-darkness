package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Trọng lực: ra khỏi vòng hoặc lên cao hơn cột thì yên, đứng trong thì trúng; một mình chạy kịp; ba ô không dính nhau;
 * cú hất của ô nhẹ không làm ai chết rơi; ghì chân gỡ được sạch. Ở mọi mức tham số.
 */
public class ThuTrongLuc {
	private static final String[] MUC = {"tu", "mac", "den"};
	/** Đi bộ: khối mỗi tick. */
	private static final double DI_BO = 0.2158;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "trong_luc");
		LuotChieu l = luot(khai, "{}");
		for (String mr : MUC) {
			double r = so(khai, "ban_kinh", mr);
			hinhHoc(mr, r);
			tamO(mr, r);
			for (String ml : MUC) {
				int lau = (int) so(khai, "lau", ml);
				double chayKip = l.bao * DI_BO; // xấu nhất: đứng giữa ô, bị hất ngay khi ô mở
				double ghiCham = chayKip + lau * DI_BO * (1 + MdTrongLuc.CHAM_CHAN.amount());
				Kiem.dung("r " + mr + ": roi giua o trong luc bao la thoat, ca o nhe", chayKip > r + 0.25, chayKip);
				Kiem.dung("r " + mr + ", lau " + ml + ": bi ghi van kip di ra khoi o nang", ghiCham > r + 0.25, ghiCham);
			}
		}

		Kiem.dung("nang duoi 0,5 la o nang", !MdTrongLuc.nhe(so(khai, "nang", "tu")) && !MdTrongLuc.nhe(so(khai, "nang", "mac")) && !MdTrongLuc.nhe(0.49), so(khai, "nang", "mac"));
		Kiem.dung("nang tu 0,5 la o nhe", MdTrongLuc.nhe(0.5) && MdTrongLuc.nhe(so(khai, "nang", "den")), so(khai, "nang", "den"));

		Kiem.dung("nguoi vua vao san duoc nhin truoc", !MdTrongLuc.daNhin(100, 100) && !MdTrongLuc.daNhin(100 + MdTrongLuc.KIP_NHIN - 1, 100) && MdTrongLuc.daNhin(100 + MdTrongLuc.KIP_NHIN, 100), MdTrongLuc.KIP_NHIN);
		Kiem.dung("co mat tu dau thi du thoi gian bao", MdTrongLuc.daNhin(l.bao, 0), l.bao);

		roi();
		ghiChan();
		canhChan();

		Kiem.dung("mui ten o nang troi xuong", MdTrongLuc.caoNgon(false, 0) > MdTrongLuc.caoNgon(false, 6) && MdTrongLuc.caoNgon(false, 6) > MdTrongLuc.caoNgon(false, 12), MdTrongLuc.caoNgon(false, 12));
		Kiem.dung("mui ten o nhe troi len", MdTrongLuc.caoNgon(true, 0) < MdTrongLuc.caoNgon(true, 6) && MdTrongLuc.caoNgon(true, 6) < MdTrongLuc.caoNgon(true, 12), MdTrongLuc.caoNgon(true, 12));
		Kiem.dung("tieng bao nang di xuong, nhe di len", MdTrongLuc.caoDo(false, 29, 30) < MdTrongLuc.caoDo(false, 0, 30) && MdTrongLuc.caoDo(true, 29, 30) > MdTrongLuc.caoDo(true, 0, 30), MdTrongLuc.caoDo(false, 29, 30));

		Kiem.dung("luot chieu doc dung mac dinh", l.st == khai.get("st").getAsDouble() && l.bao >= 24 && l.p.so("ban_kinh") == so(khai, "ban_kinh", "mac")
			&& l.p.nguyen("lau") == so(khai, "lau", "mac") && !MdTrongLuc.nhe(l.p.so("nang")), l.bao);
		Kiem.dung("boss chon o nhe", MdTrongLuc.nhe(luot(khai, "{\"nang\":1}").p.so("nang")), 1);
		Kiem.dung("khuon tro dung lop", khai.get("lop").getAsString().equals(MdTrongLuc.class.getName()), khai.get("lop"));
		Kiem.xong();
	}

	/** Đứng đúng chỗ né thì không trúng, đứng sai thì trúng. */
	private static void hinhHoc(String muc, double r) {
		Vec3 c = new Vec3(10.5, 64, -3.5);
		Vec3[] tam = {c};
		Kiem.dung("r " + muc + ": giua o thi trung", MdTrongLuc.trongMotO(c, tam, r), c);
		for (int g = 0; g < 360; g += 45) {
			Vec3 h = Mau.xoayNgang(new Vec3(0, 0, 1), g);
			Kiem.dung("r " + muc + ", huong " + g + ": sat mep trong thi trung, ra khoi vong thi yen",
				MdTrongLuc.trongMotO(c.add(h.scale(r - 0.2)), tam, r) && !MdTrongLuc.trongMotO(c.add(h.scale(r + 0.4)), tam, r), r);
		}
		Kiem.dung("r " + muc + ": nhay len van con trong cot", MdTrongLuc.trongO(0, 1.25, 0, r), 1.25);
		Kiem.dung("r " + muc + ": sat dinh cot van trung", MdTrongLuc.trongO(0, MdTrongLuc.CAO - 0.1, 0, r), MdTrongLuc.CAO);
		Kiem.dung("r " + muc + ": o cao hon cot thi yen", !MdTrongLuc.trongO(0, MdTrongLuc.CAO, 0, r) && !MdTrongLuc.trongO(0, 6, 0, r), MdTrongLuc.CAO);
		Kiem.dung("r " + muc + ": o sau duoi san thi yen", !MdTrongLuc.trongO(0, MdTrongLuc.DUOI - 0.5, 0, r), MdTrongLuc.DUOI);
	}

	/** Ô đầu dưới chân mốc, các ô cách nhau, ra khỏi ô này theo hướng nào cũng không lọt ngay vào ô kia. */
	private static void tamO(String muc, double r) {
		Vec3 nha = new Vec3(0, 70, 0);
		Vec3[] moc = {nha, new Vec3(14, 70, -9), new Vec3(-20, 72, 3)};
		for (Vec3 m : moc) {
			for (double them : new double[] {0, 1.5, 3}) {
				for (double lech : new double[] {-30, 0, 30}) {
					Vec3[] tam = MdTrongLuc.choO(m, nha, r, them, lech);
					boolean dung = tam.length == 3 && tam[0].equals(m);
					for (int i = 0; i < 3; i++) for (int j = i + 1; j < 3; j++) dung &= tam[i].distanceTo(tam[j]) >= 2 * r + MdTrongLuc.KHE - 0.01; // bảng sin của game lệch vài phần nghìn khối
					for (int i = 0; i < 3; i++) for (int g = 0; g < 360; g += 15) dung &= !MdTrongLuc.trongMotO(tam[i].add(Mau.xoayNgang(new Vec3(0, 0, r + 0.4), g)), tam, r);
					Kiem.dung("r " + muc + ", moc " + m + ", them " + them + ", lech " + lech + ": ba o roi nhau", dung, tam[1]);
				}
			}
		}
		Vec3 ria = new Vec3(22, 70, 0);
		Vec3[] tam = MdTrongLuc.choO(ria, nha, r, 0, 0);
		Kiem.dung("r " + muc + ": moc o ria thi hai o kia nga vao giua san", tam[1].distanceTo(nha) < ria.distanceTo(nha) && tam[2].distanceTo(nha) < ria.distanceTo(nha), tam[1]);
	}

	/** Bay theo luật rơi của game: hất HAT, rơi chậm ROI_CHAM tick, phần còn lại rơi thường phải dưới 3 khối (không mất máu). */
	private static void roi() {
		double v = MdTrongLuc.HAT, cao = 0, dinh = 0;
		for (int i = 0; i < MdTrongLuc.ROI_CHAM; i++) {
			cao += v;
			dinh = Math.max(dinh, cao);
			v = (v - (v <= 0 ? 0.01 : 0.08)) * 0.98;
		}
		Kiem.dung("o nhe hat len cao thay ro", dinh > 3, dinh);
		Kiem.dung("het roi cham thi con thap, khong chet roi", cao < 3, cao);
	}

	/** Chỉ số thật của game: đang ghì thì hết nhảy và chậm lại, gỡ ra thì về như cũ. */
	private static void ghiChan() {
		Kiem.dung("may nguoi choi duoc bao chi so nhay va di", Attributes.JUMP_STRENGTH.value().isClientSyncable() && Attributes.MOVEMENT_SPEED.value().isClientSyncable(), Attributes.JUMP_STRENGTH);
		AttributeInstance nhay = new AttributeInstance(Attributes.JUMP_STRENGTH, x -> {});
		nhay.setBaseValue(0.42);
		AttributeInstance di = new AttributeInstance(Attributes.MOVEMENT_SPEED, x -> {});
		di.setBaseValue(0.1);
		MdTrongLuc.gan(nhay, MdTrongLuc.KHONG_NHAY);
		MdTrongLuc.gan(nhay, MdTrongLuc.KHONG_NHAY);
		MdTrongLuc.gan(di, MdTrongLuc.CHAM_CHAN);
		Kiem.dung("trong o nang: khong nhay duoc", nhay.getValue() == 0, nhay.getValue());
		Kiem.gan("trong o nang: di cham", di.getValue(), 0.06, 1e-9);
		MdTrongLuc.go(nhay, MdTrongLuc.KHONG_NHAY);
		MdTrongLuc.go(di, MdTrongLuc.CHAM_CHAN);
		MdTrongLuc.go(di, MdTrongLuc.CHAM_CHAN);
		Kiem.gan("ra khoi o: nhay lai nhu cu", nhay.getValue(), 0.42, 1e-9);
		Kiem.gan("ra khoi o: di lai nhu cu", di.getValue(), 0.1, 1e-9);
		MdTrongLuc.gan(null, MdTrongLuc.KHONG_NHAY);
		MdTrongLuc.go(null, MdTrongLuc.KHONG_NHAY);
	}

	/** Chiêu đứng yên (boss choáng) thì việc nền trả chân; chiêu chạy đều thì không đụng; xong chiêu thì việc nền tự thôi. */
	private static void canhChan() {
		int[] nhip = {0}, tra = {0};
		boolean[] xong = {false};
		Chieu.Dien canh = MdTrongLuc.canhChan(() -> nhip[0], () -> xong[0], () -> tra[0]++);
		boolean con = true;
		for (int k = 0; k < 10; k++) {
			con &= canh.tick(k);
			nhip[0]++;
		}
		Kiem.dung("chieu chay deu thi khong tra chan", con && tra[0] == 0, tra[0]);
		canh.tick(10); // chiêu vừa chạy thêm một tick rồi đứng
		Kiem.dung("tick cuoi truoc khi dung chua tra chan", tra[0] == 0, tra[0]);
		Kiem.dung("chieu dung mot nhip thi tra chan, viec nen con canh", canh.tick(11) && tra[0] == 1, tra[0]);
		nhip[0]++;
		Kiem.dung("chieu chay lai thi thoi tra", canh.tick(12) && tra[0] == 1, tra[0]);
		xong[0] = true;
		Kiem.dung("chieu xong thi viec nen thoi", !canh.tick(13) && tra[0] == 1, tra[0]);
	}

	private static LuotChieu luot(JsonObject khai, String so) {
		return new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"so\":" + so + "}").getAsJsonObject(), He.cua("tro"));
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}
}
