package dqboss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Một hay vài vành sóng sát đất lan ra từ boss. Né bằng cách nhảy đúng lúc vành chạm tới chân, mỗi vành một lần. */
final class MdSong implements MoDun {
	/** Chân cao hơn mặt sàn chừng này là qua được sóng (như Mau.song). */
	static final double CAO_NE = 0.45;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		if (t.boss == null) return i -> false;
		Vec3 goc = Mau.nen(t, t.boss.position()); // mọi vành chung một tâm để người chơi canh nhịp
		double tam = l.p.so("tam"), toc = l.p.so("toc");
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int i = 0, so = l.p.nguyen("so"); i < so; i++) ds.add(Mau.song(t, () -> goc, tam, bao, toc, l.rgb, l.he.hat(), l.cham(t)));
		return Mau.noi(ds, l.p.nguyen("cach"));
	}

	/** Bán kính vành thứ k (từ 0) ở tick i của cả chiêu; -1 khi vành đó chưa lan hoặc đã tắt (lịch của Mau.noi và Mau.song). */
	static double vanh(int i, int k, int cach, int bao, double toc, double tam) {
		int tu = i - k * cach - bao;
		if (tu < 0 || tu > 0 && 1 + (tu - 1) * toc >= tam) return -1;
		return 1 + tu * toc;
	}

	/** Vành bán kính r có quật trúng người cách tâm xa khối, chân cao hơn sàn cao khối không (như Mau.song). */
	static boolean trung(double xa, double cao, double r) {
		return r >= 0 && xa > r - 0.9 && xa < r + 0.75 && cao < CAO_NE;
	}
}
