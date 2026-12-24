package quantri;

import dqchung.CongTac;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import quantri.mixin.ResultSlotAccessor;

/** Nối giáp hên xui và sách vào ô kết quả của bàn chế tạo, máy crafter, bàn rèn và đe. */
public final class OKetQua {
	private OKetQua() {}

	// ---------- Chế tạo ----------
	/** Minecraft gọi cho từng món, trước khi trừ nguyên liệu. Mua từ dân làng, cắt đá... không có ô chế tạo nên không quay. */
	public static void cheTao(ItemStack mon, Player p) {
		if (!(p instanceof ServerPlayer) || !GiapHenXui.laGiap(mon)) return;
		for (var o : p.containerMenu.slots) {
			if (o instanceof ResultSlot r) {
				vuaCheTao(mon, luoi(r));
				return;
			}
		}
	}

	/** Sửa hoặc nhuộm (nguyên liệu có chính món đó) không phải chế tạo mới: giữ dòng cũ, không quay. Món mới: bật g12 thì có sẵn một dòng tốt. */
	public static void vuaCheTao(ItemStack mon, List<ItemStack> nguyenLieu) {
		if (!GiapHenXui.laGiap(mon) || GiapHenXui.coDong(mon)) return;
		boolean suaDo = false;
		ItemStack baDong = null; // giáp kiểu cũ: không làm lại được, nên luôn được giữ
		List<ItemStack> kieuMoi = new ArrayList<>();
		for (ItemStack n : nguyenLieu) {
			if (!n.is(mon.getItem())) continue;
			suaDo = true;
			if (!GiapHenXui.coDong(n)) continue;
			if (GiapHenXui.laKieuMoi(n)) kieuMoi.add(n);
			else if (baDong == null) baDong = n;
		}
		if (baDong != null) GiapHenXui.chep(mon, baDong);
		else if (!kieuMoi.isEmpty()) gopKieuMoi(mon, kieuMoi);
		else if (suaDo) return;
		else if (CongTac.bat("g12")) GiapHenXui.ghiMoi(mon, GiapHenXui.doiDuoc(mon)[0], 0, false);
		else GiapHenXui.quay(mon);
	}

	/**
	 * Loại dòng lấy của món đã dùng lượt đổi (ghép với món mới chế không được hồi lượt, cũng không mất dòng đã chọn),
	 * còn cấp Cường Hoá lấy cao nhất của hai món.
	 */
	private static void gopKieuMoi(ItemStack mon, List<ItemStack> ds) {
		ItemStack chon = ds.stream().filter(GiapHenXui::daDoi).findFirst().orElse(ds.getFirst());
		GiapHenXui.chep(mon, chon);
		var dong = GiapHenXui.doc(chon).getFirst();
		int cap = ds.stream().mapToInt(n -> GiapHenXui.doc(n).getFirst().cap()).max().orElse(0);
		if (cap > dong.cap() && dong.loai() != null) GiapHenXui.ghiMoi(mon, dong.loai(), cap, GiapHenXui.daDoi(chon));
	}

	/** Ghép hai vũ khí (bàn chế tạo, máy crafter, đá mài) tạo món mới: giữ cấp Cường Hoá cao nhất. */
	public static void giuCapVuKhi(ItemStack kq, List<ItemStack> nguyenLieu) {
		if (kq.isEmpty()) return;
		int cap = nguyenLieu.stream().mapToInt(Sach::capVuKhi).max().orElse(0);
		if (cap > Sach.capVuKhi(kq)) Sach.ghiCapVuKhi(kq, cap);
	}

	private static List<ItemStack> luoi(ResultSlot r) {
		return ((ResultSlotAccessor) r).quantri$luoi().getItems();
	}

	// ---------- Bàn rèn ----------
	/** Đổi chất liệu thì tính lại dòng (xem GiapHenXui.cheKhiNang); gắn hoa văn (vẫn món cũ) thì để yên. */
	public static void cheBanRen(ItemCombinerMenu m) {
		if (!(m instanceof SmithingMenu)) return;
		ItemStack kq = m.getSlot(m.getResultSlot()).getItem();
		if (nangChatLieu(m, kq) && !GiapHenXui.coDongAn(kq)) GiapHenXui.cheKhiNang(kq);
	}

	private static boolean nangChatLieu(ItemCombinerMenu m, ItemStack kq) {
		return m instanceof SmithingMenu && GiapHenXui.laGiap(kq) && !m.getSlot(SmithingMenu.BASE_SLOT).getItem().is(kq.getItem());
	}

	// ---------- Bấm vào ô kết quả ----------
	/** Tính lại theo đúng đồ đang nằm trong đe (đe của Easy Anvils dùng chung nhiều người), rồi mới quay dòng "???". */
	public static void truocKhiBam(AbstractContainerMenu menu, int o, Player p) {
		if (!laOKetQua(menu, o, p)) return;
		ItemCombinerMenu m = (ItemCombinerMenu) menu;
		if (dungSach(m)) m.createResult();
		var slot = m.getSlot(o);
		if (!slot.hasItem() || !slot.mayPickup(p)) return;
		GiapHenXui.quayDongAn(slot.getItem());
		if (dungSach(m)) GiapHenXui.boCanhBao(slot.getItem());
	}

	/** Không lấy được (đầy túi...) thì che lại, để không ai xem trước kết quả miễn phí. Chạy trước khi gửi ô đồ về máy người chơi. */
	public static void sauKhiBam(AbstractContainerMenu menu, int o, Player p) {
		if (laOKetQua(menu, o, p)) {
			ItemCombinerMenu m = (ItemCombinerMenu) menu;
			if (dungSach(m) || nangChatLieu(m, m.getSlot(o).getItem())) {
				m.createResult();
				cheBanRen(m);
			}
		} else if (p instanceof ServerPlayer && o >= 0 && o < menu.slots.size() && menu.getSlot(o) instanceof ResultSlot r) {
			ItemStack con = r.getItem();
			if (GiapHenXui.coDong(con) && luoi(r).stream().noneMatch(n -> n.is(con.getItem()))) GiapHenXui.ghi(con, List.of());
		}
	}

	private static boolean laOKetQua(AbstractContainerMenu menu, int o, Player p) {
		return p instanceof ServerPlayer && (menu instanceof AnvilMenu || menu instanceof SmithingMenu) && o == ((ItemCombinerMenu) menu).getResultSlot();
	}

	private static boolean dungSach(ItemCombinerMenu m) {
		return m instanceof AnvilMenu && Sach.cua(m.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem()) != null;
	}
}
