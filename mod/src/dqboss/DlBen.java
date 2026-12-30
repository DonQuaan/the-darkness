package dqboss;

import dq2nen.LopDon;
import dq2nen.loi.LuatDon;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Lớp bền của boss dữ liệu: chia sát thương người chơi gây lên boss, vì khuôn chỉ cho 2.500 máu và game chặn máu tối đa ở 8.192. Boss hạng S chia
 * HANG_S; boss mọi hạng còn chia thêm phần máu vượt trần của game (trùm raid tầng sâu), nên tầng sâu hơn thì vẫn trâu hơn. 12 boss gốc không qua đây.
 * Máu tối đa, thanh máu, mốc giai đoạn và trần một đòn vẫn tính theo máu thật. Còn hai loại số phải quy đổi:
 * - Cửa phá đếm sát thương người chơi so với phần máu tối đa thì cộng truocBen(...), nếu không cửa khó lên đúng bằng hệ số.
 * - Boss tự hồi theo phần máu tối đa thì qua hoi(...), vì mỗi máu của nó nay đáng nhiều sát thương hơn.
 * Trừ thẳng một phần máu tối đa (trả bom, kích mồi, mảnh sáng, chiêu ký tên) không đi qua lớp này nên giữ nguyên.
 */
final class DlBen {
	/** Boss hạng S chịu đòn bền gấp chừng này. tools/v2/can_bang.py đọc cùng số. */
	static final double HANG_S = 1.5;

	private DlBen() {}

	static void dangKy() {
		// bậc KHE đứng sau Uy Hiếp: sức đánh ghi cho người chơi là số chưa chia
		LopDon.them("boss2.ben", LuatDon.KHE, DlBen::lop);
	}

	private static double lop(LopDon.Don d) {
		if (!d.nguoiDanh()) return 1;
		Tran t = SoTran.cua(d.doi().getUUID());
		return t == null || t.boss != d.doi() ? 1 : 1 / he(t);
	}

	/** Một máu của boss đáng chừng này sát thương người chơi; 1 với boss gốc và boss hạng B, A chưa chạm trần máu. */
	static double he(Tran t) {
		if (t.boss == null || !t.loai.laDuLieu()) return 1;
		var a = t.boss.getAttribute(Attributes.MAX_HEALTH);
		return a == null ? 1 : he(t.loai.cuoiRieng, a.getBaseValue(), a.getAttribute().value().sanitizeValue(a.getBaseValue()));
	}

	/** Sát thương người chơi ứng với mat máu boss vừa mất, để đếm cho cửa phá. */
	static float truocBen(Tran t, float mat) {
		return t.boss == null ? mat : truocBen(mat, he(t), t.boss.getMaxHealth() * CauHinh.tranMoiDon);
	}

	/** Boss đang cu máu, tự hồi lên moi theo phần máu tối đa: trả số máu sau khi quy đổi. */
	static float hoi(Tran t, float cu, float moi) {
		return hoi(cu, moi, he(t));
	}

	// ---------- Phần tính thuần ----------
	/** mong: máu tối đa cần có; that: máu tối đa game cho. */
	static double he(boolean hangS, double mong, double that) {
		return (hangS ? HANG_S : 1) * (that > 0 && mong > that ? mong / that : 1);
	}

	/** Một nhát vẫn không tính quá trần một đòn, y như khi chưa có lớp bền. */
	static float truocBen(float mat, double he, double tran) {
		return (float) Math.max(mat, Math.min(mat * he, tran));
	}

	static float hoi(float cu, float moi, double he) {
		return moi > cu ? (float) (cu + (moi - cu) / he) : moi;
	}
}
