package dq2raid;

import chung.Kiem;
import dq2raid.MayTrang.Gd;
import dq2raid.MoRaid.KetQua;
import java.util.ArrayList;
import java.util.List;

/** Đồng hồ của trận: đủ đường đi, thua, rút, chờ quá giờ, kéo giờ nghỉ, và các câu trả lời đổi ngay giữa nhịp. */
public class ThuMayTrang {
	static final int B = 10;

	/** Phía game giả: người thử vặn từng câu trả lời, mọi lời báo được ghi lại theo thứ tự. */
	static class Gia implements MayTrang.Ngoai {
		boolean san = true, moi = true, dotXong, nghiXong = true;
		int nguoi = 2, hoiDot, hoiNghi;
		final List<String> moc = new ArrayList<>();
		MayTrang may;

		@Override public boolean sanXong() { return san; }

		@Override public boolean moiXong() { return moi; }

		@Override public int soNguoi() { return nguoi; }

		@Override public boolean dotXong() {
			hoiDot++;
			return dotXong;
		}

		@Override public boolean nghiXong() {
			hoiNghi++;
			return nghiXong;
		}

		@Override public void vaoSan() { moc.add("vao"); }

		@Override public void moDot(int dot) { moc.add("dot" + dot); }

		@Override public void nghi(int dot) { moc.add("nghi" + dot); }

		@Override public void het(KetQua kq, String lyDo) { moc.add("het" + kq); }

		@Override public void huy(String lyDo) { moc.add("huy"); }

		@Override public void xong() { moc.add("xong"); }

		/** Chạy tới khi sang bước g, trả số tick đã qua; quá han thì -1. */
		int toi(Gd g, int han) {
			for (int t = 0; t <= han; t += B) {
				if (may.gd() == g) return t;
				may.nhip(B);
			}
			return -1;
		}

		void chay(int tick) {
			for (int t = 0; t < tick; t += B) may.nhip(B);
		}
	}

	static Gia gia(int soDot) {
		Gia g = new Gia();
		g.may = new MayTrang(soDot, g);
		return g;
	}

	/** Trận đã mở đợt đầu. */
	static Gia dangDanh(int soDot) {
		Gia g = gia(soDot);
		g.toi(soDot == 1 ? Gd.TRUM : Gd.DOT, 1000);
		return g;
	}

	public static void main(String[] a) {
		duDuong();
		cho();
		thua();
		rut();
		nghi();
		giuaNhip();
		so();
		Kiem.xong();
	}

	static void duDuong() {
		Gia g = gia(3);
		Kiem.dung("mở ra là CHO, chưa có đợt", g.may.gd() == Gd.CHO && g.may.dot() == 0, g.may.gd());
		g.chay(B);
		Kiem.dung("sân và người đủ thì vào sân", g.may.gd() == Gd.DEM && g.moc.equals(List.of("vao")), g.moc);
		Kiem.dung("đếm đúng 20 giây rồi mở đợt 1", g.may.conGiay() == 20 && g.toi(Gd.DOT, 1000) == 400 && g.may.dot() == 1, g.may.dot());
		g.chay(2000);
		Kiem.dung("còn quái thì đợt chưa xong", g.may.gd() == Gd.DOT && g.may.dot() == 1, g.may.gd());
		g.dotXong = true;
		Kiem.dung("hết quái thì nghỉ ngay nhịp sau", g.toi(Gd.NGHI, 100) == B, "");
		Kiem.dung("nghỉ đúng 15 giây", g.toi(Gd.DOT, 1000) == 300 && g.may.dot() == 2, g.may.dot());
		Kiem.dung("đợt cuối là TRUM", g.toi(Gd.TRUM, 1000) > 0 && g.may.dot() == 3 && g.may.dangDanh(), g.may.dot());
		Kiem.dung("hạ trùm thì xem kết quả 15 giây rồi xong", g.toi(Gd.HET, 100) == B && g.toi(Gd.XONG, 1000) == 300, g.may.gd());
		g.chay(2000);
		Kiem.dung("đủ mốc, đúng thứ tự, mỗi mốc một lần", g.moc.equals(List.of("vao", "dot1", "nghi1", "dot2", "nghi2", "dot3", "hetTHANG", "xong")), g.moc);
		Gia m = dangDanh(1);
		m.dotXong = true;
		m.toi(Gd.XONG, 1000);
		Kiem.dung("trận một đợt vào thẳng trùm, không nghỉ", m.moc.equals(List.of("vao", "dot1", "hetTHANG", "xong")), m.moc);
	}

	static void cho() {
		Gia g = gia(3);
		g.san = false;
		g.chay(MayTrang.HAN_SAN - B);
		Kiem.dung("sân dựng chưa quá 60 giây thì còn đợi", g.may.gd() == Gd.CHO && g.moc.isEmpty(), g.moc);
		g.chay(B);
		Kiem.dung("sân quá 60 giây thì huỷ, không ai bị đưa vào", g.may.gd() == Gd.XONG && g.moc.equals(List.of("huy")), g.moc);
		Gia n = gia(3);
		n.moi = false;
		n.chay(MayTrang.HAN_SAN + 200);
		Kiem.dung("sân xong rồi thì đợi hết hạn lời mời", n.may.gd() == Gd.CHO, n.may.gd());
		n.moi = true;
		n.chay(B);
		Kiem.dung("có người thì vào, dù đã đợi lâu", n.may.gd() == Gd.DEM, n.may.gd());
		Gia k = gia(3);
		k.moi = false;
		k.chay(MayTrang.HAN_MOI + 100);
		Kiem.dung("không ai trả lời thì huỷ đúng một lần", k.moc.equals(List.of("huy")), k.moc);
		Gia v = gia(3);
		v.nguoi = 0;
		v.chay(B);
		Kiem.dung("lúc CHO chưa ai ở sân là chuyện thường", v.may.gd() == Gd.DEM, v.may.gd());
	}

	static void thua() {
		Gia g = dangDanh(3);
		Kiem.dung("có người thì không đếm giờ thua", g.may.conVang() == 0, g.may.conVang());
		g.nguoi = 0;
		int hoi = g.hoiDot;
		g.dotXong = true;
		g.chay(MayTrang.VANG - B);
		Kiem.dung("sân trống chưa đủ 60 giây: chưa thua, đợt cũng không tự qua", g.may.gd() == Gd.DOT && g.hoiDot == hoi, g.may.gd());
		Kiem.dung("còn một nhịp thì báo còn 1 giây", g.may.conVang() == 1, g.may.conVang());
		g.chay(B);
		Kiem.dung("thua rồi thì thôi đếm", g.may.conVang() == 0, g.may.conVang());
		Kiem.dung("sân trống 60 giây thì THUA", g.may.gd() == Gd.HET && g.moc.getLast().equals("hetTHUA"), g.moc);
		Gia n = dangDanh(3);
		for (int i = 0; i < 5; i++) {
			n.nguoi = 0;
			n.chay(MayTrang.VANG - B);
			n.nguoi = 1;
			n.chay(B);
		}
		Kiem.dung("có người đứng dậy thì đếm lại từ đầu", n.may.gd() == Gd.DOT, n.may.gd());
		Gia d = gia(3);
		d.chay(B);
		d.nguoi = 0;
		d.chay(MayTrang.VANG);
		Kiem.dung("không ai tới được sân thì đợt 1 không mở, rồi thua", d.moc.equals(List.of("vao", "hetTHUA")), d.moc);
		Gia l = dangDanh(3);
		l.chay(MayTrang.HAN_DOT);
		Kiem.dung("một đợt không bao giờ xong thì thua ở phút 20, không treo", l.moc.getLast().equals("hetTHUA"), l.moc);
	}

	static void rut() {
		for (Gd khi : new Gd[] {Gd.DEM, Gd.DOT, Gd.NGHI, Gd.TRUM}) {
			Gia g = gia(2);
			g.dotXong = true;
			g.toi(khi, 5000);
			Kiem.dung("rút lúc " + khi, g.may.gd() == khi && g.may.dung(KetQua.RUT, "thử") && g.may.gd() == Gd.HET && g.moc.getLast().equals("hetRUT"), g.moc);
			Kiem.dung("rút rồi thì không đổi kết quả được nữa (" + khi + ")", !g.may.dung(KetQua.THUA, "thử") && g.moc.getLast().equals("hetRUT"), g.moc);
			Kiem.dung("rút vẫn đủ 15 giây rồi dọn (" + khi + ")", g.toi(Gd.XONG, 1000) == 300 && g.moc.getLast().equals("xong"), g.moc);
		}
		Gia c = gia(2);
		c.san = false;
		c.may.dung(KetQua.RUT, "thử");
		Kiem.dung("dừng lúc chưa ai vào là huỷ, không có màn kết quả", c.may.gd() == Gd.XONG && c.moc.equals(List.of("huy")), c.moc);
		Kiem.dung("trận đã xong thì dừng nữa cũng vô hại", !c.may.dung(KetQua.THUA, "thử") && c.moc.size() == 1, c.moc);
	}

	static void nghi() {
		Gia g = dangDanh(3);
		g.dotXong = true;
		g.nghiXong = false;
		g.toi(Gd.NGHI, 100);
		int truoc = g.hoiNghi;
		g.chay(MayTrang.NGHI - B);
		Kiem.dung("chưa hết 15 giây thì chưa hỏi ai", g.hoiNghi == truoc, g.hoiNghi);
		g.chay(MayTrang.NGHI_TOI_DA - MayTrang.NGHI);
		Kiem.dung("còn người bầu ngã rẽ thì nghỉ thêm", g.may.gd() == Gd.NGHI && g.hoiNghi > truoc, g.may.gd());
		g.chay(B);
		Kiem.dung("tới 30 giây là mở đợt kế, không đợi nữa", g.may.gd() == Gd.DOT && g.may.dot() == 2, g.may.gd());
		Gia n = dangDanh(3);
		n.dotXong = true;
		n.nghiXong = false;
		n.toi(Gd.NGHI, 100);
		n.chay(400);
		n.nghiXong = true;
		n.chay(B);
		Kiem.dung("bầu xong ở giây 20 thì đi ngay", n.may.gd() == Gd.DOT, n.may.gd());
	}

	/** Gói khác gọi dung() ngay trong lúc được hỏi hay được báo. */
	static void giuaNhip() {
		Gia g = new Gia() {
			@Override public boolean dotXong() {
				may.dung(KetQua.RUT, "thử");
				return true;
			}
		};
		g.may = new MayTrang(3, g);
		g.chay(600);
		Kiem.dung("dừng ngay trong câu hỏi hết quái: chỉ một kết quả", g.moc.equals(List.of("vao", "dot1", "hetRUT")), g.moc);
		Gia n = new Gia() {
			@Override public boolean nghiXong() {
				may.dung(KetQua.RUT, "thử");
				return true;
			}
		};
		n.may = new MayTrang(3, n);
		n.dotXong = true;
		n.chay(1000);
		Kiem.dung("bầu rút lúc nghỉ: không mở thêm đợt", n.moc.contains("hetRUT") && !n.moc.contains("dot2"), n.moc);
		Gia m = new Gia() {
			@Override public void moDot(int dot) {
				super.moDot(dot);
				may.dung(KetQua.THUA, "thử");
			}
		};
		m.may = new MayTrang(3, m);
		m.chay(1000);
		Kiem.dung("dừng ngay lúc mở đợt vẫn đi hết đường dọn", m.moc.equals(List.of("vao", "dot1", "hetTHUA", "xong")), m.moc);
	}

	/** Giả lại vòng thả của TranRaid: mỗi nhịp tối đa hai con, không con nào chết. Trả tick lúc con cuối ra. */
	static int thaHet(int so, boolean chetNgay) {
		int daTha = 0, luc = 0, t = 0;
		for (; daTha < so && t < 100_000; t += B) for (int i = 0; i < 2 && daTha < so && MayTrang.duocTha(daTha, t - luc, chetNgay ? 0 : daTha); i++) {
			daTha++;
			luc = t;
		}
		return t - B;
	}

	static void nhipTop() {
		Kiem.dung("tốp đầu ra ngay, bốn con trong hai nhịp", thaHet(4, false) == B, thaHet(4, false));
		Kiem.dung("tốp thứ hai cách tốp đầu ba giây", thaHet(5, false) == B + MayTrang.GIAN_TOP, thaHet(5, false));
		Kiem.dung("ba mươi con ra trong nửa phút, không dồn một lúc", thaHet(30, false) >= 400 && thaHet(30, false) <= 600, thaHet(30, false));
		Kiem.dung("sân sạch thì tốp sau ra luôn, không bắt đợi", thaHet(30, true) == 14 * B, thaHet(30, true));
	}

	static void so() {
		boolean trong = true, tang = true;
		for (int n = 0; n <= 12; n++) for (int d = 1; d <= 12; d++) for (int t = 1; t <= 200; t += 7) {
			int x = MayTrang.soQuai(n, d, t);
			trong &= x >= 12 && x <= 30;
			tang &= MayTrang.soQuai(n + 1, d, t) >= x && MayTrang.soQuai(n, d + 1, t) >= x && MayTrang.soQuai(n, d, t + 1) >= x;
		}
		Kiem.dung("số quái mỗi đợt trong 12 tới 30", trong, "");
		Kiem.dung("đông hơn, sâu hơn thì không ít quái đi", tang, "");
		Kiem.dung("một người 22 con một lúc, từ hai người là 30", MayTrang.songCungLuc(1) == 22 && MayTrang.songCungLuc(2) == 30 && MayTrang.songCungLuc(9) == 30, "");
		Kiem.gan("hệ số nhân dồn", MayTrang.nhanHe(MayTrang.nhanHe(1, 1.5), 2), 3, 1e-9);
		Kiem.dung("hệ số ép 0,25 tới 20, số lạ bị bỏ", MayTrang.nhanHe(1, 1e9) == 20 && MayTrang.nhanHe(1, 1e-9) == 0.25 && MayTrang.nhanHe(3, Double.NaN) == 3
			&& MayTrang.nhanHe(3, 0) == 3 && MayTrang.nhanHe(3, -1) == 3 && MayTrang.nhanHe(3, Double.POSITIVE_INFINITY) == 3, "");
		boolean cua = true;
		int[] dem = new int[4];
		for (int i = 0; i < 32; i++) {
			int c = MayTrang.cuaThu(2, i, 0, 4);
			dem[c]++;
			cua &= c == MayTrang.cuaThu(2, i / 4 * 4, 0, 4);
		}
		Kiem.dung("bốn con liền ra một cửa, chia đều bốn cửa", cua && dem[0] == 8 && dem[1] == 8 && dem[2] == 8 && dem[3] == 8, "");
		Kiem.dung("sân không khai cửa thì trả -1", MayTrang.cuaThu(1, 5, 0, 0) == -1, "");
		java.util.Set<Integer> thu = new java.util.HashSet<>();
		for (int t = 0; t < 4; t++) thu.add(MayTrang.cuaThu(3, 9, t, 4));
		Kiem.dung("thả hụt bốn lần là đã thử đủ bốn cửa", thu.size() == 4, thu);
		nhipTop();
		Kiem.dung("máy chủ tắt khi còn người thì như rút lui; đóng thế giới chơi đơn hay sân đã trống thì như thua", MayTrang.khiTatMay(true, true) == KetQua.RUT
			&& MayTrang.khiTatMay(false, true) == KetQua.THUA && MayTrang.khiTatMay(true, false) == KetQua.THUA, "");
		Kiem.dung("rời sớm: góp từ 20 % mức trung bình trở lên mới có phần", MayTrang.duGop(20, 300, 3) && !MayTrang.duGop(19.9, 300, 3), "");
		Kiem.dung("đội một người: đã góp gì là đủ, chưa góp gì thì không", MayTrang.duGop(1, 1, 1) && !MayTrang.duGop(0, 0, 1) && !MayTrang.duGop(0, 0, 0), "");
	}
}
