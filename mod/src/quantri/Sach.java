package quantri;

import dqchung.CongTac;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;
import quantri.GiapHenXui.Dong;

/** Bốn loại sách dùng ở đe. Món sách khai báo trong datapack canbang (loot table giap:sach/...), nhận ra nhờ custom_data "giap_sach". */
public enum Sach {
	THANH_TAY, DOI_MENH, KHOA, CUONG_HOA;

	private static final String KHOA_VU_KHI = "giap_vk";

	/** soSach: số cuốn bị trừ; xp: số cấp kinh nghiệm phải trả. */
	public record KetQua(ItemStack mon, int soSach, int xp) {}

	public static @Nullable Sach cua(ItemStack s) {
		var d = s.is(Items.ENCHANTED_BOOK) ? s.get(DataComponents.CUSTOM_DATA) : null;
		if (d == null) return null;
		String t = d.copyTag().getStringOr("giap_sach", "");
		for (Sach x : values()) if (x.name().toLowerCase(Locale.ROOT).equals(t)) return x;
		return null;
	}

	/** Kết quả ở đe, null nếu sách không dùng được cho món này. Dòng quay lại chỉ hiện "???". */
	public static @Nullable KetQua thu(ItemStack goc, ItemStack chongSach) {
		Sach sach = cua(chongSach);
		if (sach == null || goc.getCount() != 1) return null;
		ItemStack mon = goc.copy();
		if (!GiapHenXui.laGiap(mon)) return sach == CUONG_HOA ? cuongHoaVuKhi(mon, chongSach.getCount()) : null;
		List<Dong> ds = GiapHenXui.doc(mon);
		if (ds.contains(Dong.AN)) return null;
		// g12: không bốc lại; Thanh Tẩy, Khoá còn trong túi dùng như Đổi Mệnh
		if (sach != CUONG_HOA && CongTac.bat("g12")) return veKieuMoi(mon, ds);
		int soSach = 1;
		int xp = 5;
		switch (sach) {
			case THANH_TAY -> {
				int i = GiapHenXui.tim(ds, d -> !d.tot(), true);
				if (i < 0) return null;
				ds.remove(i);
			}
			case DOI_MENH -> {
				int i = GiapHenXui.tim(ds, d -> !d.tot() && !d.khoa(), true);
				if (i < 0) i = GiapHenXui.tim(ds, d -> !d.khoa(), false); // hết dòng xấu thì đổi dòng tốt yếu nhất
				if (i < 0) return null;
				ds.set(i, Dong.AN);
			}
			case KHOA -> {
				int i = GiapHenXui.tim(ds, d -> d.tot() && !d.khoa(), true);
				if (i < 0) return null;
				Dong d = ds.get(i);
				ds.set(i, new Dong(d.loai(), true, d.luc(), d.cap(), true));
				xp = 8;
			}
			case CUONG_HOA -> {
				int i = GiapHenXui.tim(ds, Dong::cuongHoaDuoc, true);
				if (i < 0) return null;
				Dong d = ds.get(i);
				int cap = d.cap() + 1;
				KetQua gia = gia(mon, cap);
				soSach = gia.soSach();
				if (chongSach.getCount() < soSach) return null;
				ds.set(i, new Dong(d.loai(), true, d.luc(), cap, d.khoa()));
				xp = gia.xp();
			}
		}
		GiapHenXui.ghi(mon, ds);
		return new KetQua(mon, soSach, xp);
	}

	/** Đổi Mệnh khi bật g12: về dòng có sẵn của kiểu mới và được chọn lại, giữ cấp Cường Hoá cao nhất. */
	private static @Nullable KetQua veKieuMoi(ItemStack mon, List<Dong> ds) {
		if (ds.isEmpty()) return null; // đồ huyền thoại, giáp mua hay nhặt không có dòng
		boolean moi = GiapHenXui.laKieuMoi(mon);
		var goc = GiapHenXui.doiDuoc(mon)[0];
		if (moi && !GiapHenXui.daDoi(mon) && ds.getFirst().loai() == goc) return null; // còn lượt đổi thì sách không thêm được gì
		GiapHenXui.ghiMoi(mon, goc, ds.stream().mapToInt(Dong::cap).max().getAsInt(), false);
		if (!moi) { // chỉ ở ô xem trước, lấy ra thì OKetQua xoá dòng này
			Dong con = GiapHenXui.doc(mon).getFirst();
			GiapHenXui.ghiLore(mon, List.of(con.lore(), canhBao("Lấy ra là mất " + ds.size() + " dòng cũ."), canhBao("Món này chỉ còn 1 dòng trên.")));
		}
		return new KetQua(mon, 1, 5);
	}

	private static Component canhBao(String t) {
		return Component.literal(t).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.YELLOW).withInsertion(GiapHenXui.DAU_LORE));
	}

	private static @Nullable KetQua cuongHoaVuKhi(ItemStack mon, int coSach) {
		int cap = capVuKhi(mon) + 1;
		KetQua gia = gia(mon, cap);
		if (!laVuKhi(mon) || cap > GiapHenXui.CAP_TOI_DA || coSach < gia.soSach()) return null;
		ghiCapVuKhi(mon, cap);
		return gia;
	}

	/** Giá lên cấp này: cấp 1-5 tốn đúng số cuốn bằng cấp, từ cấp 6 mỗi cấp 5 cuốn; kinh nghiệm luôn 3 × cấp. */
	private static KetQua gia(ItemStack mon, int cap) {
		return new KetQua(mon, Math.min(cap, 5), 3 * cap);
	}

	/** Vũ khí cận chiến hoặc bắn xa; cuốc, xẻng, cuốc đất thì không. */
	private static boolean laVuKhi(ItemStack s) {
		return (s.has(DataComponents.WEAPON) || s.getItem() instanceof ProjectileWeaponItem) && !s.is(ItemTags.PICKAXES) && !s.is(ItemTags.SHOVELS) && !s.is(ItemTags.HOES);
	}

	static void ghiCapVuKhi(ItemStack mon, int cap) {
		CustomData.update(DataComponents.CUSTOM_DATA, mon, t -> t.putInt(KHOA_VU_KHI, cap));
		GiapHenXui.ghiLore(mon, List.of(GiapHenXui.loreCuongHoa(cap)));
	}

	static int capVuKhi(ItemStack s) {
		var d = s.get(DataComponents.CUSTOM_DATA);
		return d == null ? 0 : Math.clamp(d.copyTag().getIntOr(KHOA_VU_KHI, 0), 0, GiapHenXui.CAP_TOI_DA);
	}
}
