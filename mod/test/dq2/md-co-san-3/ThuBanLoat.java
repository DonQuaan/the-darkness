package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;

/** Bắn loạt: đứng trên đường đạn thì trúng, đứng giữa hai viên hay ngoài quạt thì không, ở mọi mức số viên và độ xoè. */
public class ThuBanLoat {
	private static final double XA = 12;

	/** Người đứng cách boss XA khối, lệch do độ so với hướng ngắm. */
	private static boolean trung(double[] goc, double lech) {
		return MdBanLoat.trung(XA * Math.cos(Math.toRadians(lech)), XA * Math.sin(Math.toRadians(lech)), goc, MdBanLoat.NUA);
	}

	public static void main(String[] a) {
		Kiem.moKho();
		JsonObject so = Kho2.mot("modun", "ban_loat").getAsJsonObject("so");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int n = so.getAsJsonObject("so").get(muc).getAsInt();
			double xoe = so.getAsJsonObject("xoe").get(muc).getAsDouble();
			int dot = so.getAsJsonObject("dot").get(muc).getAsInt();
			double buoc = xoe >= 360 ? 360.0 / n : xoe / (n - 1);
			double[] chan = MdBanLoat.goc(n, xoe, 0), le = MdBanLoat.goc(n, xoe, 1);
			Kiem.dung(muc + ": du so vien", chan.length == n && le.length == n, n);
			Kiem.dung(muc + ": dot dau dung nguyen thi trung", trung(chan, 0), 0);
			Kiem.dung(muc + ": dot dau lach nua khe thi yen", !trung(chan, buoc / 2) && !trung(chan, -buoc / 2), buoc / 2);
			Kiem.dung(muc + ": dot sau dung nguyen thi yen", !trung(le, 0), 0);
			Kiem.dung(muc + ": dot sau buoc nua khe thi trung", trung(le, buoc / 2), buoc / 2);
			if (xoe < 180) Kiem.dung(muc + ": ra ngoai quat thi yen", !trung(chan, xoe / 2 + buoc + 15) && !trung(le, -(xoe / 2 + buoc + 15)), xoe / 2 + buoc + 15);
			Kiem.dung(muc + ": tren moi duong dan deu trung", java.util.Arrays.stream(chan).allMatch(g -> trung(chan, g)) && java.util.Arrays.stream(le).allMatch(g -> trung(le, g)), n);
			Kiem.dung(muc + ": duoi 40 vien mot chieu", n * dot < 40, n * dot);
		}
		// quạt hẹp mà nhiều viên thì không lách được, nhưng bước hẳn ra ngoài vẫn thoát
		double[] day = MdBanLoat.goc(9, 20, 0);
		Kiem.dung("quat day: trong quat trung", trung(day, 0) && trung(day, 1.25), 1.25);
		Kiem.dung("quat day: ra ngoai quat thi yen", !trung(day, 30) && !trung(day, -30), 30);
		double[] bon = MdBanLoat.goc(4, 40, 0);
		Kiem.dung("so vien chan van co vien nham thang o dot dau", trung(bon, 0) && !trung(MdBanLoat.goc(4, 40, 1), 0), bon.length);
		Kiem.dung("sau lung boss khong trung quat hep", !trung(day, 180), 180);
		Kiem.xong();
	}
}
