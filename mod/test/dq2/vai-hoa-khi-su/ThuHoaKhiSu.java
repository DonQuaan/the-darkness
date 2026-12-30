package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Hoả Khí Sư: nòng nóng và nguội, hệ số riêng, nón đạn ria, phát xa, khoét giáp, lịch bắn của pháo, chọn đám đông, vạch; tệp dữ liệu khớp với mã. */
public class ThuHoaKhiSu {
	public static void main(String[] a) {
		nongNong();
		heSo();
		chieu();
		phao();
		vach();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	private static void nongNong() {
		VaiHoaKhiSu.Nong n = new VaiHoaKhiSu.Nong();
		boolean mot = n.ban(100), hai = n.ban(130), ba = n.ban(160);
		Kiem.dung("ban lien 3 phat thi nong, chi bao mot lan", !mot && !hai && ba && n.nong && !n.ban(190) && n.nong, n.phat);
		Kiem.dung("con di chuyen thi khong nguoi", !n.nghi(220, true) && !n.nghi(250, false) && n.nong, "");
		Kiem.dung("dung yen chua du 2 giay", !n.nghi(259, false) && n.nong, "");
		Kiem.dung("dung yen du 2 giay thi nguoi", n.nghi(260, false) && !n.nong && n.phat == 0, "");
		Kiem.dung("da nguoi thi khong bao lai", !n.nghi(400, false), "");

		VaiHoaKhiSu.Nong dung = new VaiHoaKhiSu.Nong();
		dung.ban(100);
		dung.ban(130);
		dung.ban(160);
		Kiem.dung("dung yen ma van ban deu thi van nong", !dung.nghi(199, false) && dung.nong, "");

		VaiHoaKhiSu.Nong thua = new VaiHoaKhiSu.Nong();
		thua.ban(100);
		thua.ban(130);
		Kiem.dung("ngat qua 5 giay thi dem lai", !thua.ban(231) && thua.phat == 1 && !thua.nong, thua.phat);

		VaiHoaKhiSu.Nong chum = new VaiHoaKhiSu.Nong();
		chum.ban(100);
		chum.ban(100);
		chum.ban(100);
		Kiem.dung("mot lan bop co ra ba ten chi la mot phat", chum.phat == 1 && !chum.nong, chum.phat);
		Kiem.dung("nap cham 20 %", VaiHoaKhiSu.napCham(25) == 5 && VaiHoaKhiSu.napCham(10) == 2 && VaiHoaKhiSu.napCham(0) == 1, VaiHoaKhiSu.napCham(25));
	}

	private static void heSo() {
		Kiem.gan("nong thi danh them 10 %", VaiHoaKhiSu.heRieng(true, true, false), 1.10, 1e-9);
		Kiem.gan("nguoi thi khong cong", VaiHoaKhiSu.heRieng(true, false, true), 1, 0);
		Kiem.gan("mot minh chiu nhe hon", VaiHoaKhiSu.heRieng(false, true, true), 0.92, 1e-9);
		Kiem.gan("co ban thi chiu nhu thuong", VaiHoaKhiSu.heRieng(false, true, false), 1, 0);
		Kiem.gan("dan ria mot minh hoi nhanh 25 %", 260 * VaiHoaKhiSu.heHoi(VaiHoaKhiSu.RIA, true), 195, 1e-9);
		Kiem.gan("co ban thi hoi du", VaiHoaKhiSu.heHoi(VaiHoaKhiSu.RIA, false), 1, 0);
		Kiem.gan("phat xuyen khong duoc hoi nhanh", VaiHoaKhiSu.heHoi(VaiHoaKhiSu.XUYEN, true), 1, 0);
	}

	private static void chieu() {
		Kiem.dung("non dai 7 khoi", VaiHoaKhiSu.trongNon(1, 7) && !VaiHoaKhiSu.trongNon(1, 7.1), "");
		Kiem.dung("lech qua goc thi truot, tru con sat nong", !VaiHoaKhiSu.trongNon(0.7, 5) && VaiHoaKhiSu.trongNon(0.3, 1.2) && !VaiHoaKhiSu.trongNon(-0.5, 1), "");
		double thuong = vang(VaiHoaKhiSu.tocDay(false, 0)), boss = vang(VaiHoaKhiSu.tocDay(true, 0));
		Kiem.dung("quai thuong vang khoang 4 khoi", thuong >= 3.6 && thuong <= 4.4, thuong);
		Kiem.dung("boss chi nhich chung 1 khoi", boss >= 0.5 && boss <= 1.1, boss);
		Kiem.dung("khang day lui het thi dung yen, so la bi ep", VaiHoaKhiSu.tocDay(false, 1) == 0 && VaiHoaKhiSu.tocDay(false, 3) == 0, "");
		Kiem.gan("xa hon 16 khoi 220 %", VaiHoaKhiSu.heXuyen(16.01), 2.20, 1e-9);
		Kiem.gan("tu 16 khoi tro vao 120 %", VaiHoaKhiSu.heXuyen(16), 1.20, 1e-9);
		Kiem.gan("khoet du 40 %", VaiHoaKhiSu.thungGiap(1), 0.40, 1e-9);
		Kiem.gan("chua chon nhanh khoet 28 %", VaiHoaKhiSu.thungGiap(0.7), 0.28, 1e-9);
		Kiem.dung("lan yeu khong de lan manh dang con", !VaiHoaKhiSu.deLen(0.4, 200, 0.28, 100) && VaiHoaKhiSu.deLen(0.4, 200, 0.4, 100) && VaiHoaKhiSu.deLen(0.4, 100, 0.28, 100), "");
		Kiem.dung("boss theo the, linh boss khong tinh", VaiHoaKhiSu.laBoss(Set.of("dqboss")) && VaiHoaKhiSu.laBoss(Set.of("dqraid.boss"))
			&& !VaiHoaKhiSu.laBoss(Set.of("dqboss.linh", "dqboss.x")) && !VaiHoaKhiSu.laBoss(Set.of("dq2.doan")), "");
	}

	/** Quãng ngang của một con quái đứng trên đất phẳng bị hất, theo lực cản của game: đất 0,546 mỗi tick, trên không 0,91, rơi 0,08. */
	private static double vang(double toc) {
		double x = 0, y = 0, ngang = toc, doc = VaiHoaKhiSu.nayLen(toc);
		boolean cham = true;
		for (int i = 0; i < 200 && ngang >= 0.003; i++) {
			double can = (cham ? 0.6 : 1.0) * 0.91;
			x += ngang;
			y += doc;
			cham = y <= 0;
			if (cham) {
				y = 0;
				doc = 0;
			}
			doc = (doc - 0.08) * 0.98;
			ngang *= can;
		}
		return x;
	}

	private static void phao() {
		for (int bac : new int[] {5, 7, 8, 12}) {
			int phat = 0, cuoi = 0;
			for (int i = 0; i < VaiHoaKhiSu.soNhip(bac); i++) {
				if (!VaiHoaKhiSu.denPhat(i, bac)) continue;
				phat++;
				cuoi = (i + 1) * VaiHoaKhiSu.NHIP_PHAO + VaiHoaKhiSu.BAO;
			}
			int song = VaiHoaKhiSu.soNhip(bac) * VaiHoaKhiSu.NHIP_PHAO;
			Kiem.dung("bac " + bac + ": " + (bac < 8 ? "3 phat trong 6 giay" : "5 phat trong 10 giay"), phat == (bac < 8 ? 3 : 5) && song == (bac < 8 ? 120 : 200) && cuoi <= song, phat + " phat, phat cuoi no o tick " + cuoi);
		}
		Kiem.dung("phat dau sau nua giay, giua hai phat 2 giay, het so phat thi thoi", VaiHoaKhiSu.denPhat(0, 8) && !VaiHoaKhiSu.denPhat(1, 8) && VaiHoaKhiSu.denPhat(4, 8)
			&& VaiHoaKhiSu.denPhat(16, 8) && !VaiHoaKhiSu.denPhat(20, 8) && !VaiHoaKhiSu.denPhat(12, 7), "");
		Vec3 goc = Vec3.ZERO;
		Kiem.dung("khong co quai thi khong ban", VaiHoaKhiSu.chonCum(List.of(), goc, 3.5) == -1, "");
		int dong = VaiHoaKhiSu.chonCum(List.of(new Vec3(2, 0, 0), new Vec3(10, 0, 0), new Vec3(11, 0, 0), new Vec3(12, 0, 0)), goc, 3.5);
		Kiem.dung("nham dam dong truoc con le o gan", dong == 1, dong);
		int gan = VaiHoaKhiSu.chonCum(List.of(new Vec3(12, 0, 0), new Vec3(4, 0, 0)), goc, 3.5);
		Kiem.dung("bang nhau thi lay con gan phao", gan == 1, gan);
	}

	private static void vach() {
		Kiem.gan("moi con trung 2 diem", VaiHoaKhiSu.congCho(0, 5), 10, 1e-9);
		Kiem.gan("giu toi da 100", VaiHoaKhiSu.congCho(96, 5), 100, 1e-9);
		Kiem.gan("so am khong tru", VaiHoaKhiSu.congCho(8, -3), 8, 1e-9);
		VaiHoaKhiSu.Nong n = new VaiHoaKhiSu.Nong();
		n.vachCho = 6;
		Kiem.gan("tra vach mot lan", n.rutVach(), 6, 0);
		Kiem.gan("lan sau het", n.rutVach(), 0, 0);
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "hoa_khi_su");
		Kiem.dung("co tep vai/hoa_khi_su.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiHoaKhiSu.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("so nen", Json2.so(o, "gay", 0) == 1.44 && Json2.so(o, "chiu", 0) == 1.02 && Json2.so(o, "ban_cong", 0) == 0.03 && Json2.so(o, "ban_song", 0) == 0.01, "");
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			boolean ria = m.equals(VaiHoaKhiSu.RIA);
			Kiem.dung(m + ": nhanh, hoi", Json2.chu(c, "nhanh", "").equals(ria ? "a" : "b") && Json2.nguyen(c, "hoi", 0) == (ria ? 260 : 300), c.get("hoi"));
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiHoaKhiSu.RIA, VaiHoaKhiSu.XUYEN)), ma);
		Kiem.gan("vach moi muc tieu khop tep", SoVai.diem(o, "danh"), VaiHoaKhiSu.VACH_TRUNG, 0);
		Kiem.dung("vach bi danh trong 1..6", SoVai.diem(o, "bi_danh") >= 1 && SoVai.diem(o, "bi_danh") <= 6, SoVai.diem(o, "bi_danh"));
		for (String t : List.of(VaiHoaKhiSu.TIENG_RIA, VaiHoaKhiSu.TIENG_LUA, VaiHoaKhiSu.TIENG_XUYEN, VaiHoaKhiSu.TIENG_NO, VaiHoaKhiSu.TIENG_DAT, VaiHoaKhiSu.TIENG_GIAP, VaiHoaKhiSu.TIENG_NGUOI))
			Kiem.dung("co tieng " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), "");
	}
}
