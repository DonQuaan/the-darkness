package dq2coche;

import chung.Kiem;
import dq2coche.CcDaiVinhDanhBoss.LuatDai;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.List;

/** Đài vinh danh: hệ của ấn, sức theo số ấn, hệ số đòn. */
public class ThuDaiVinhDanh {
	public static void main(String[] a) {
		Kiem.moKho();
		int la = 0, he = 0;
		for (var b : Kho2.tatCa("boss").entrySet()) if (!LuatDai.heCua(b.getKey()).equals(Json2.chu(b.getValue(), "he", ""))) la++;
		for (var x : Kho2.mot("bang", "he").getAsJsonObject("muc").keySet()) if (LuatDai.PHUC.containsKey(x)) he++;
		Kiem.dung("an cua moi boss du lieu mang dung he cua no", la == 0 && Kho2.tatCa("boss").size() > 100, la);
		Kiem.dung("du tam he deu co phuc", he == 8 && LuatDai.PHUC.size() == 8, he);
		for (String ma : List.of("moc_tinh", "tho_mo", "pharaoh")) Kiem.dung("boss doi dau " + ma + " co he on dinh", LuatDai.PHUC.containsKey(LuatDai.heAn("", ma)) && LuatDai.heAn("", ma).equals(LuatDai.heAn("la", ma)), LuatDai.heAn("", ma));
		var so = Kho2.mot("coche", "dai_vinh_danh_boss").getAsJsonObject("so");
		double goc = Json2.so(so, "goc", 0), them = Json2.so(so, "them", 0), tran = Json2.so(so, "tran", 0);
		Kiem.gan("chua treo thi khong co suc", LuatDai.suc(goc, them, tran, 0), 0, 0);
		Kiem.gan("so an am coi nhu chua treo", LuatDai.suc(goc, them, tran, -2), 0, 0);
		Kiem.gan("mot an", LuatDai.suc(goc, them, tran, 1), 0.04, 1e-9);
		Kiem.gan("ba an", LuatDai.suc(goc, them, tran, 3), 0.05, 1e-9);
		Kiem.gan("160 an van bi tran", LuatDai.suc(goc, them, tran, 160), 0.09, 1e-9);
		Kiem.gan("phuc danh, dung the", LuatDai.heSo(true, true, true, 0.09), 1.09, 1e-9);
		Kiem.gan("phuc chiu, dung the", LuatDai.heSo(false, false, true, 0.09), 0.91, 1e-9);
		Kiem.dung("sai ben hoac sai the thi khong doi", LuatDai.heSo(true, false, true, 0.09) == 1 && LuatDai.heSo(false, true, true, 0.09) == 1 && LuatDai.heSo(true, true, false, 0.09) == 1, "");
		Kiem.xong();
	}
}
