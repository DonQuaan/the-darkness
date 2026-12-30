package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.CoChe;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhungCoChe;

/** Bốn cơ chế gắn được vào khung đúng như lúc mở server: lớp trong JSON có thật, trang, lệnh và lớp sát thương không đăng ký trùng. */
public class ThuMoCoChe {
	public static void main(String[] a) throws ReflectiveOperationException {
		Kiem.moGame();
		Kiem.moKho();
		var tao = KhungCoChe.class.getDeclaredConstructor(String.class, JsonObject.class);
		tao.setAccessible(true);
		for (String ma : new String[] {"cay_la_theo_tho_nhuong", "dat_ten_dat_do_chien_cong", "dai_nan_theo_tuan", "vet_tich_sau_tran"}) {
			JsonObject o = Kho2.mot("coche", ma);
			try {
				((CoChe) Khoi2.dung(o.get("lop").getAsString())).mo(tao.newInstance(ma, o));
				Kiem.dung(ma + " mo duoc", true, o.get("lop").getAsString());
			} catch (RuntimeException | LinkageError e) {
				Kiem.dung(ma + " mo duoc", false, e);
			}
		}
		Kiem.xong();
	}
}
