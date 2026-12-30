package dqboss;

import dq2nen.loi.ThamSo;

/** Sân trống: dành cho boss đã nhiều chiêu. Vẫn là một lớp để bộ nạp dùng chung một đường. */
final class LsKhongLuat implements LuatSan {
	@Override
	public Dang dung(Tran t, ThamSo p) {
		return tuoi -> {};
	}
}
