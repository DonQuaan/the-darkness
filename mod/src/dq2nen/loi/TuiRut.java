package dq2nen.loi;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Rút ngẫu nhiên nhưng không quá xui: mỗi vòng trộn cả danh sách rồi phát hết mới trộn lại, hai lần liền không trùng nhau.
 * Dùng cho chọn boss, quái, sự kiện. Thuần Java.
 */
public final class TuiRut<T> {
	private final List<T> tat;
	private final List<T> con = new ArrayList<>();
	private T vua;

	public TuiRut(List<T> tat) {
		if (tat.isEmpty()) throw new IllegalArgumentException("tui rong");
		this.tat = List.copyOf(tat);
	}

	public T rut(RandomGenerator r) {
		if (con.isEmpty()) {
			con.addAll(tat);
			for (int i = con.size() - 1; i > 0; i--) con.set(i, con.set(r.nextInt(i + 1), con.get(i)));
			if (con.size() > 1 && con.getLast().equals(vua)) con.addFirst(con.removeLast());
		}
		return vua = con.removeLast();
	}
}
