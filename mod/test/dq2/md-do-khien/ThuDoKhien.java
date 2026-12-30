package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import dqboss.MdDoKhien.Ket;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Đỡ khiên đúng lúc: đúng nhịp thì sạch, sớm quá thì nửa đòn, lùi xa thì yên, ở tham số tu, mac, den. */
public class ThuDoKhien {
	/** Người đi bộ được chừng này khối mỗi tick. */
	private static final double DI_BO = 0.216;
	/** Khiên thường giơ lên 5 tick mới ăn đòn. */
	private static final int TRE_KHIEN = 5;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "do_khien");
		Kiem.dung("khai tro dung lop", "dqboss.MdDoKhien".equals(khai.get("lop").getAsString()), khai.get("lop"));
		int baoKhai = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int cua = khai.getAsJsonObject("so").getAsJsonObject("cua").get(muc).getAsInt();
			Kiem.dung(muc + ": gio vua kip an don thi sach", xet(MdDoKhien.CHO, true, cua) == Ket.SACH, cua);
			Kiem.dung(muc + ": gio dung mep cua thi sach", xet(cua, true, cua) == Ket.SACH, cua);
			Kiem.dung(muc + ": gio som hon mot tick thi nua don", xet(cua + 1, true, cua) == Ket.MUON, cua + 1);
			Kiem.dung(muc + ": gio sat nhip, khien chua an don thi cho", xet(0, false, cua) == Ket.CHO_KHIEN && xet(MdDoKhien.CHO - 1, false, cua) == Ket.CHO_KHIEN, cua);
			Kiem.dung(muc + ": gio sau nhip thi trung", xet(-1, false, cua) == Ket.TRUNG, cua);
			Kiem.dung(muc + ": khong khien, trong tam thi trung", MdDoKhien.xet(true, false, false, -1, cua) == Ket.TRUNG, cua);
			Kiem.dung(muc + ": ngoai tam thi yen du co khien hay khong", MdDoKhien.xet(false, false, false, -1, cua) == Ket.HUT && MdDoKhien.xet(false, true, true, 99, cua) == Ket.HUT, cua);
			Kiem.dung(muc + ": chuong reo sau khi boss dung lai", !MdDoKhien.dangTheo(baoKhai - cua, baoKhai), baoKhai - cua);

			boolean sach = true;
			for (int d = 0; d <= cua; d++) sach &= chem(d, TRE_KHIEN, cua) == Ket.SACH;
			Kiem.dung(muc + ": gio tu luc chuong toi dung nhip chem deu sach, ke ca phai cho khien", sach, cua);
			Kiem.dung(muc + ": gio som, cho xong van la nua don", chem(cua + 1, TRE_KHIEN, cua) == Ket.MUON && chem(cua + 40, TRE_KHIEN, cua) == Ket.MUON, cua);
			Kiem.dung(muc + ": khien cham hon han cho thi trung", chem(0, MdDoKhien.CHO + 1, cua) == Ket.TRUNG, cua);
			Kiem.dung(muc + ": bo khien trong luc cho thi trung", MdDoKhien.chot(false, false, 0, cua, false) == Ket.TRUNG, cua);
			Kiem.dung(muc + ": ha roi gio lai sau nhip thi trung", MdDoKhien.chot(true, false, -2, cua, false) == Ket.TRUNG, cua);
		}

		Kiem.dung("sat ben thi trong tam", MdDoKhien.trongTam(2, 0, 0) && MdDoKhien.trongTam(0, -3.9, 0) && MdDoKhien.trongTam(2.4, 3.1, 1), MdDoKhien.TAM);
		Kiem.dung("lui qua bon khoi thi ngoai tam", !MdDoKhien.trongTam(4.1, 0, 0) && !MdDoKhien.trongTam(0, -4.1, 0) && !MdDoKhien.trongTam(3, 3, 0), MdDoKhien.TAM);
		Kiem.dung("cao han hay thap han thi ngoai tam", !MdDoKhien.trongTam(1, 0, 4) && !MdDoKhien.trongTam(1, 0, -3), "dy");

		int lui = 0;
		for (int u = 0; u < baoKhai; u++) if (!MdDoKhien.dangTheo(u, baoKhai)) lui++;
		double xa = MdDoKhien.TOI + (lui - 5) * DI_BO; // trừ một phần tư giây phản ứng
		Kiem.dung("mot minh, khong khien: di bo cung lui kip", !MdDoKhien.trongTam(xa, 0, 0), xa + " khoi sau " + lui + " tick");

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":11,\"so\":{\"nhat\":9,\"cua\":2}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("tham so ep vao khoang", l.p.nguyen("nhat") == 3 && l.p.nguyen("cua") == 6 && l.st == 11 && l.bao >= 24, l.p.nguyen("nhat") + ", " + l.p.nguyen("cua"));
		baoDo();
		Kiem.xong();
	}

	/** Đỡ sạch phải tới tai các cách phá qua bảng tin, và không vướng người chưa theo vai nào. */
	private static void baoDo() throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		ServerPlayer p = (ServerPlayer) ((sun.misc.Unsafe) f.get(null)).allocateInstance(ServerPlayer.class); // chỉ để so, không gọi gì tới nó
		List<String> nghe = new ArrayList<>();
		DlNghe.them(new DlNghe.NgheTran() {
			@Override
			public void viec(Tran t, String viec, ServerPlayer ai) {
				if (ai == p) nghe.add(viec);
			}
		});
		MdDoKhien.baoDo(null, p);
		MdDoKhien.baoDo(null, p);
		Kiem.dung("moi lan do sach bao dung mot viec do_khien", nghe.equals(List.of("do_khien", "do_khien")), nghe);
	}

	/** Cả lượt xét một nhát: daGio tick đã giơ lúc chém, khiên ăn đòn sau tre tick; chờ tới khi ngã ngũ. */
	private static Ket chem(int daGio, int tre, int cua) {
		Ket k = xet(daGio, daGio >= tre, cua);
		for (int sau = 1; k == Ket.CHO_KHIEN && sau <= MdDoKhien.CHO; sau++) k = MdDoKhien.chot(true, daGio + sau >= tre, daGio, cua, sau >= MdDoKhien.CHO);
		return k;
	}

	/** Người đứng trong tầm, đang giơ khiên được daGio tick. */
	private static Ket xet(int daGio, boolean chan, int cua) {
		return MdDoKhien.xet(true, true, chan, daGio, cua);
	}
}
