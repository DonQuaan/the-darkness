package dqmaiam;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Bảng bậc, kiểm và trừ. */
final class NangLo {
	/** tran tính bằng phút; nap = phút Hơi Ấm mỗi phút nghỉ; o = số ô Nếp; suc = sức Nếp; mau = máu hấp thụ của Phòng Ngủ. */
	record Bac(int tienNghi, Map<String, Integer> nop, int xp, int tran, int o, int nap, double suc, int mau) {}

	private static final Map<String, String> TEN_MON = Map.of("minecraft:cobblestone", "đá cuội", "#minecraft:logs", "gỗ", "minecraft:emerald", "ngọc lục bảo",
		"minecraft:slime_block", "khối slime", "minecraft:netherite_ingot", "thỏi netherite");

	private NangLo() {}

	static void dangKy() {}

	/** Dòng của bậc 1..10; ngoài khoảng thì lấy đầu gần nhất. */
	static Bac bang(int bac) {
		return CauHinh.bac.get(Math.clamp(bac, 1, CauHinh.bac.size()) - 1);
	}

	static int bac(ServerPlayer p) {
		return (int) Math.clamp(HoSo.docSo(p, "maiam.bac"), 0, 10);
	}

	static int bacTinh(ServerPlayer p) {
		return Math.max(1, bac(p));
	}

	/** Tên món nộp để hiện cho người chơi. */
	static String ten(String khoa) {
		return TEN_MON.getOrDefault(khoa, khoa);
	}

	/** Số món khớp khoá này trong túi (không tính món có thành phần riêng). */
	static int dem(ServerPlayer p, String khoa) {
		int n = 0;
		for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
			if (khop(s, khoa)) n += s.getCount();
		}
		return n;
	}

	/** null = nâng được, khác null = lý do từ chối. */
	static @Nullable String lyDo(ServerPlayer p) {
		if (!CongTac.bat("maiam")) return DqMaiAm.CHUA_BAT;
		String loi = Bep.chan(p);
		if (loi != null) return loi;
		int bac = bac(p);
		if (bac >= CauHinh.bac.size()) return "Lò của bạn đã ở bậc cao nhất.";
		SoNha.Lo l = SoNha.loCua(p.getUUID());
		if (l == null) return "Bạn chưa có nhà.";
		if (Bep.trongNha(p) != l) return "Hãy về vùng nhà của mình để nâng lò.";
		if (l.do_ == null || DqMaiAm.gio.getAsLong() - l.do_.luc > CauHinh.doHanPhut * 60_000L) return "Hãy đo nhà trước (lần đo chỉ dùng trong " + CauHinh.doHanPhut + " phút).";
		Bac can = bang(bac + 1);
		if (l.do_.diem < can.tienNghi()) return "Tiện nghi mới " + l.do_.diem + "/" + can.tienNghi() + ".";
		if (tinhTru(p, can.nop()) == null) {
			for (var e : can.nop().entrySet()) {
				if (dem(p, e.getKey()) < e.getValue()) return "Thiếu " + ten(e.getKey()) + ": " + dem(p, e.getKey()) + "/" + e.getValue() + ".";
			}
			return "Chưa đủ vật liệu.";
		}
		long xp = KinhNghiem.co(p);
		if (xp < can.xp()) return "Thiếu kinh nghiệm: " + xp + "/" + can.xp() + " điểm.";
		return null;
	}

	/** Trừ đủ vật liệu và XP rồi lên bậc trong cùng nhịp; thiếu một thứ thì không trừ thứ nào. */
	static boolean nang(ServerPlayer p) {
		if (lyDo(p) != null) return false;
		int moi = bac(p) + 1;
		Bac can = bang(moi);
		SoNha.Lo l = SoNha.loCua(p.getUUID());
		int[] tru = tinhTru(p, can.nop());
		if (tru == null || !KinhNghiem.tru(p, can.xp())) return false;
		List<ItemStack> tui = p.getInventory().getNonEquipmentItems();
		for (int i = 0; i < tru.length; i++) tui.get(i).shrink(tru[i]);
		HoSo.ghiSo(p, "maiam.bac", moi);
		Bep.ghiChuyen.ghi(l, "bac", p, Integer.toString(moi));
		return true;
	}

	/** Số phải trừ ở từng ô túi; null nếu không đủ. Một món khớp hai khoá thì chỉ tính một lần. */
	private static int @Nullable [] tinhTru(ServerPlayer p, Map<String, Integer> nop) {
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

	/** khoa là id món hoặc "#thẻ". */
	private static boolean khop(ItemStack s, String khoa) {
		if (s.isEmpty() || !s.getComponentsPatch().isEmpty()) return false;
		boolean the = khoa.startsWith("#");
		Identifier id = Identifier.tryParse(the ? khoa.substring(1) : khoa);
		if (id == null) return false;
		if (the) return s.is(TagKey.create(Registries.ITEM, id));
		return BuiltInRegistries.ITEM.getKey(s.getItem()).equals(id);
	}
}
