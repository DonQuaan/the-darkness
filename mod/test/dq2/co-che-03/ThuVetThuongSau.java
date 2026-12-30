package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;

/** Vết thương sâu: đòn nhẹ không để lại gì, đòn nặng cắt một phần, có trần, chữa bớt dần tới khi lành. Số lấy từ tệp thật. */
public class ThuVetThuongSau {
	public static void main(String[] a) {
		Kiem.moKho();
		JsonObject so = Kho2.mot("coche", "vet_thuong_sau").getAsJsonObject("so");
		double nguong = so.get("nguong").getAsDouble(), phan = so.get("phan").getAsDouble(), tran = so.get("tran").getAsDouble();
		Kiem.gan("don nhe khong cat", CcVetThuongSau.them(6, 20, 0, nguong, phan, tran), 0, 1e-9);
		Kiem.gan("don nang cat mot nua so mau mat", CcVetThuongSau.them(10, 20, 0, nguong, phan, tran), 5, 1e-9);
		Kiem.gan("cong don khong qua tran", CcVetThuongSau.them(18, 20, 5, nguong, phan, tran), tran * 20, 1e-9);
		Kiem.gan("mau toi da giam thi vet cu giu nguyen", CcVetThuongSau.them(18, 10, 8, nguong, phan, tran), 8, 1e-9);
		Kiem.gan("so la thi bo qua", CcVetThuongSau.them(Double.NaN, 20, 2, nguong, phan, tran), 2, 1e-9);
		Kiem.gan("chua bot", CcVetThuongSau.bot(8, so.get("bang").getAsDouble()), 5, 1e-9);
		Kiem.gan("con duoi nua mau thi lanh", CcVetThuongSau.bot(3.2, 3), 0, 1e-9);
		Kiem.dung("tran khong cat qua nua mau", tran <= 0.5, tran);
		Kiem.gan("mau mat la phan chenh trong cung tick", CcVetThuongSau.matThat(new double[] {20, 7}, 7, 11), 9, 1e-9);
		Kiem.gan("mau ghi tu don ket lieu truoc do thi bo", CcVetThuongSau.matThat(new double[] {20, 7}, 90, 4), 0, 1e-9);
		Kiem.gan("chua ghi mau thi khong co vet", CcVetThuongSau.matThat(new double[] {0, -1}, 0, 20), 0, 1e-9);
		Kiem.gan("phan cat theo mau toi da", CcVetThuongSau.phanCat(5, 20, tran), 0.25, 1e-9);
		Kiem.gan("cat do thi vet cu khong qua tran", CcVetThuongSau.phanCat(16, 20, tran), tran, 1e-9);
		Kiem.gan("tep dat tran qua lon van con mau", CcVetThuongSau.phanCat(30, 20, 5), 0.9, 1e-9);
		Kiem.gan("lanh thi khong cat", CcVetThuongSau.phanCat(0, 20, tran), 0, 1e-9);
		Kiem.gan("khong co mau toi da thi khong chia", CcVetThuongSau.phanCat(3, 0, tran), 0, 1e-9);
		Kiem.xong();
	}
}
