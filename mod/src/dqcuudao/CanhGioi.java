package dqcuudao;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import dqchung.SoDo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Điều kiện, phí và đột phá cảnh giới. */
final class CanhGioi {
	static final String KHOA_CANH = "cuudao.canh", KHOA_QUA = "cuudao.qua";
	static final String CHUA_KHAI_MO = "Bạn chưa khai mở Cửu Đạo.";
	static final String TOI_DINH = "Bạn đã tới cảnh giới cao nhất của bản này.";
	static final String KIEP_TAT = "Độ kiếp đang tắt nên chưa lên được Trúc Cơ, Kim Đan.";
	private static final String[] TEN = {"Phàm", "Luyện Khí", "Trúc Cơ", "Kim Đan"};
	/** Cấp tối thiểu của Đạo cao nhất, nhì, ba cho từng cảnh giới 1..3. */
	private static final int[][] CAP = {{5}, {10, 5, 5}, {20, 20, 10}};
	private static final String[] THU = {"nhất", "nhì", "ba"};

	/** Đường qua kiếp ("van" hoặc "vo") của người đang chờ đột phá, chỉ để ghi sổ đo. */
	static final Map<UUID, String> DUONG = new HashMap<>();

	private CanhGioi() {}

	static void dangKy() {}

	static String ten(int canh) {
		return TEN[canh];
	}

	static int cua(ServerPlayer p) {
		return (int) Math.clamp(HoSo.docSo(p, KHOA_CANH), 0, 3);
	}

	/** Rỗng = đủ tu vi và cấp Đạo. */
	static List<String> thieu(ServerPlayer p, int canh) {
		if (canh < 1 || canh > 3) return List.of(TOI_DINH);
		List<String> ds = new ArrayList<>();
		int tuVi = CauHinh.canhGioi.get(canh - 1).tuVi();
		double tong = TuVi.tong(p);
		if (tong < tuVi) ds.add("Tu vi: " + (long) tong + "/" + tuVi + ".");
		int[] cap = new int[Dao.values().length];
		for (Dao d : Dao.values()) cap[d.ordinal()] = TuVi.cap(p, d);
		Arrays.sort(cap);
		int[] can = CAP[canh - 1];
		for (int i = 0; i < can.length; i++) {
			int co = cap[cap.length - 1 - i];
			if (co < can[i]) ds.add("Đạo cao thứ " + THU[i] + " cần cấp " + can[i] + " (đang " + co + ").");
		}
		return ds;
	}

	static boolean canKiep(int canh) {
		return canh == 2 || canh == 3;
	}

	/** Đường võ gọi hàm này; văn kiếp ghi lại đường sau khi gọi. */
	static void quaKiep(ServerPlayer p, int canh) {
		if (!CongTac.bat("cuudao") || HoSo.docSo(p, TuVi.KHOA_MO) <= 0 || !canKiep(canh)) return;
		HoSo.ghiSo(p, KHOA_QUA, canh);
		DUONG.put(p.getUUID(), "vo");
	}

	/** null = thành, khác null = lý do. Mọi phép kiểm đứng trước phép trừ đầu tiên. */
	static @Nullable String dotPha(ServerPlayer p) {
		if (!CongTac.bat("cuudao")) return DqCuuDao.CHUA_BAT;
		if (HoSo.docSo(p, TuVi.KHOA_MO) <= 0) return CHUA_KHAI_MO;
		TuVi.xa(p);
		int moi = cua(p) + 1;
		if (moi > 3) return TOI_DINH;
		List<String> thieu = thieu(p, moi);
		if (!thieu.isEmpty()) return String.join(" ", thieu);
		if (canKiep(moi)) {
			if (!CongTac.bat("cuudao.kiep")) return KIEP_TAT;
			if (HoSo.docSo(p, KHOA_QUA) != moi) return "Bạn chưa qua độ kiếp (bài thử trước khi lên " + TEN[moi] + ").";
		}
		CauHinh.Canh gia = CauHinh.canhGioi.get(moi - 1);
		Map<Item, Integer> nop = new LinkedHashMap<>();
		if (gia.ngoc() > 0) nop.put(Items.EMERALD, gia.ngoc());
		if (gia.thoi() > 0) nop.put(Items.NETHERITE_INGOT, gia.thoi());
		int[] tru = tinhTru(p, nop);
		if (tru == null) return "Thiếu vật liệu: cần " + gia.ngoc() + " ngọc lục bảo, " + gia.thoi() + " thỏi netherite (không nhận món đã đặt tên hay sửa).";
		long xp = KinhNghiem.co(p);
		if (xp < gia.xp() || !KinhNghiem.tru(p, gia.xp())) return "Thiếu kinh nghiệm: " + xp + "/" + gia.xp() + " điểm.";
		tru(p, tru);
		HoSo.ghiSo(p, KHOA_CANH, moi);
		HoSo.ghiSo(p, KHOA_QUA, 0);
		String duong = DUONG.remove(p.getUUID());
		ghiSoDo(p, moi, canKiep(moi) ? duong == null ? "khong_ro" : duong : "khong");
		mung(p, moi);
		return null;
	}

	/** Số phải trừ ở từng ô túi; null nếu không đủ. Chỉ nhận món nguyên bản. */
	static int @Nullable [] tinhTru(ServerPlayer p, Map<Item, Integer> nop) {
		List<ItemStack> tui = p.getInventory().getNonEquipmentItems();
		int[] tru = new int[tui.size()];
		for (var e : nop.entrySet()) {
			int con = e.getValue();
			for (int i = 0; i < tru.length && con > 0; i++) {
				if (!khop(tui.get(i), e.getKey())) continue;
				int lay = Math.min(con, tui.get(i).getCount() - tru[i]);
				tru[i] += lay;
				con -= lay;
			}
			if (con > 0) return null;
		}
		return tru;
	}

	static boolean khop(ItemStack s, Item mon) {
		return !s.isEmpty() && s.is(mon) && s.getComponentsPatch().isEmpty();
	}

	static void tru(ServerPlayer p, int[] tru) {
		List<ItemStack> tui = p.getInventory().getNonEquipmentItems();
		for (int i = 0; i < tru.length; i++) tui.get(i).shrink(tru[i]);
	}

	private static void ghiSoDo(ServerPlayer p, int canh, String duong) {
		if (!SoDo.dangMo()) return; // chơi đơn không mở sổ đo
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("canh", canh);
		m.put("phut", HoSo.phut(p));
		m.put("duong", duong);
		Map<String, Long> diem = new LinkedHashMap<>();
		for (Dao d : Dao.values()) diem.put(d.ma, Math.round(TuVi.diem(p, d)));
		m.put("diem", diem);
		SoDo.ghi("cuudao_dotpha", p.getUUID(), m);
	}

	/** Sét chỉ có hình; từ Trúc Cơ báo cho cả nhóm. */
	private static void mung(ServerPlayer p, int canh) {
		ServerLevel w = p.level();
		var set = EntityTypes.LIGHTNING_BOLT.create(w, EntitySpawnReason.EVENT);
		if (set != null) {
			set.snapTo(p.getX(), p.getY(), p.getZ(), 0, 0);
			set.setVisualOnly(true);
			w.addFreshEntity(set);
		}
		Component bao = Component.literal(p.getGameProfile().name() + " đã đột phá lên " + TEN[canh] + ".");
		if (canh >= 2) w.getServer().getPlayerList().broadcastSystemMessage(bao, false);
		else p.sendSystemMessage(bao);
	}
}
