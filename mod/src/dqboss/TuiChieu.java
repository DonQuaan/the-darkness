package dqboss;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/** Túi xáo có trọng số: không chiêu nào ra quá hai lần liền, vắng quá 2 x (số chiêu) lượt thì ra ngay. */
final class TuiChieu<T> {
	private final List<T> tui = new ArrayList<>();
	private final Map<T, Integer> vang = new HashMap<>();
	private List<T> dung = List.of();
	private @Nullable T truoc;
	private int lien;

	/** Lượt rút kế sẽ nạp túi mới. */
	void napLai() {
		tui.clear();
	}

	void xoa() {
		tui.clear();
		vang.clear();
		dung = List.of();
		truoc = null;
		lien = 0;
	}

	T rut(List<T> ds, ToIntFunction<T> trongSo, RandomSource rnd) {
		if (!ds.equals(dung)) {
			dung = List.copyOf(ds);
			vang.keySet().retainAll(dung);
			tui.clear();
		}
		T ra = quaHan();
		if (ra != null) tui.remove(ra);
		else ra = tuTui(trongSo, rnd);
		for (T x : dung) vang.put(x, x.equals(ra) ? 0 : vang.getOrDefault(x, 0) + 1);
		lien = ra.equals(truoc) ? lien + 1 : 1;
		truoc = ra;
		return ra;
	}

	/** Chiêu phải ra ngay. Nhiều chiêu cùng sắp tới hạn thì bắt đầu trả sớm để không chiêu nào trễ. */
	private @Nullable T quaHan() {
		if (dung.size() == 1) return dung.getFirst();
		List<T> xep = new ArrayList<>(dung);
		xep.sort((x, y) -> vang.getOrDefault(y, 0) - vang.getOrDefault(x, 0));
		for (int i = 0; i < xep.size(); i++) if (vang.getOrDefault(xep.get(i), 0) >= 2 * dung.size() + 1 - i) return xep.getFirst();
		return null;
	}

	private T tuTui(ToIntFunction<T> trongSo, RandomSource rnd) {
		T cam = lien >= 2 ? truoc : null;
		if (tui.stream().allMatch(x -> x.equals(cam))) nap(trongSo, rnd);
		int i = tui.size() - 1;
		while (tui.get(i).equals(cam)) i--;
		return tui.remove(i);
	}

	/** Lô mới nằm dưới phần còn lại, rút từ cuối. */
	private void nap(ToIntFunction<T> trongSo, RandomSource rnd) {
		List<T> moi = new ArrayList<>();
		for (T x : dung) for (int i = Math.clamp(trongSo.applyAsInt(x), 1, 4); i > 0; i--) moi.add(x);
		for (int i = moi.size() - 1; i > 0; i--) {
			int j = rnd.nextInt(i + 1);
			T x = moi.get(i);
			moi.set(i, moi.get(j));
			moi.set(j, x);
		}
		tui.addAll(0, moi);
	}
}
