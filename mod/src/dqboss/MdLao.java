package dqboss;

/** Boss lao theo vệt kẻ sẵn, vài lượt thì mỗi lượt khoá hướng lại; đâm tường, hay đi bộ mà tới mép vực, là dừng lượt đó. Né bằng cách bước ngang khỏi vệt. */
final class MdLao implements MoDun {
	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		if (t.boss == null) return i -> false;
		return Mau.lao(t, l.p.nguyen("lan"), l.p.so("dai"), l.p.so("rong"), bao, l.p.so("toc"), l.rgb, l.he.hat(), l.cham(t), null);
	}

	/**
	 * Người ở (x, z) tính từ chỗ boss khoá hướng, hướng lao là trục x: cú lao có chạm không (như Mau.lao: mỗi tick boss tiến toc khối,
	 * ai cách thân boss dưới rong + 0,5 khối theo mặt ngang thì trúng).
	 */
	static boolean trung(double x, double z, double dai, double rong, double toc) {
		for (int i = 1, di = (int) Math.ceil(dai / toc); i <= di; i++) if (Math.hypot(x - toc * i, z) < rong + 0.5) return true;
		return false;
	}
}
