package dq2quai;

import chung.Kiem;

/** Quái của trận raid được khung dắt từ xa hơn; quái ngoài trận giữ đúng tầm cũ. */
public class ThuQuaiTran {
	public static void main(String[] a) {
		Kiem.dung("ngoai tran van bo luot khi khong ai trong 48 khoi", DqQuai2.tamXet(false) == 48, DqQuai2.tamXet(false));
		Kiem.dung("quai tran xet toi 96 khoi, qua cua xa cach be 74 khoi", DqQuai2.tamXet(true) == 96, DqQuai2.tamXet(true));
		Kiem.dung("quai tran giu muc tieu toi 96 khoi, cung chieu", DqQuai2.conDuoi(true, 74 * 74, true) && DqQuai2.conDuoi(true, 96 * 96, true)
			&& !DqQuai2.conDuoi(true, 96.1 * 96.1, true) && !DqQuai2.conDuoi(false, 0, true), "");
		Kiem.dung("quai ngoai tran van thoi duoi qua 32 khoi", DqQuai2.conDuoi(true, 32 * 32, false) && !DqQuai2.conDuoi(true, 32.1 * 32.1, false), "");
		for (String net : new String[] {"giu_khoang_cach", "rinh_sau"}) {
			Kiem.dung(net + ": ngoai tran luon tu lo cho dung", DqQuai2.mienDat(net, 90 * 90, false), "");
			Kiem.dung(net + ": quai tran chi tu lo khi da vao trong 32 khoi", DqQuai2.mienDat(net, 32 * 32, true) && !DqQuai2.mienDat(net, 32.1 * 32.1, true), "");
		}
		Kiem.dung("canh giu khong canh quai tran nen khung dat ca khi da gan", DqQuai2.mienDat("canh_giu", 25, false) && !DqQuai2.mienDat("canh_giu", 25, true), "");
		Kiem.xong();
	}
}
