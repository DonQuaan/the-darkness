package dq2nen;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import dqchung.HoSo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Đọc một món 2.0 (vũ khí, công cụ) và trao món theo nguồn. Dấu nhận ra: custom_data.dq2 = {m: mã, v: 1, bac, sr: số seri, chu: UUID hoặc rỗng}.
 * Chỗ GHI dấu là dq2vukhi.DungMon2 (qua Noi.mon.tao); mọi gói khác chỉ đọc qua đây.
 */
public final class Mon2 {
	private Mon2() {}

	/** Bản sao dấu dq2, hoặc null khi không phải món 2.0. */
	public static @Nullable CompoundTag dau(ItemStack s) {
		var d = s.get(DataComponents.CUSTOM_DATA);
		if (d == null) return null;
		CompoundTag t = d.copyTag().getCompoundOrEmpty("dq2");
		return t.getStringOr("m", "").isEmpty() ? null : t;
	}

	/** Lò nung, máy chế tạo có nhận món do phễu, máy thả đưa tới không: game cho (duoc) và không phải món 2.0. */
	public static boolean vaoMayDuoc(boolean duoc, ItemStack s) {
		return duoc && dau(s) == null;
	}

	/** Mã món, rỗng khi không phải món 2.0. */
	public static String ma(ItemStack s) {
		CompoundTag t = dau(s);
		return t == null ? "" : t.getStringOr("m", "");
	}

	public static int bac(ItemStack s) {
		CompoundTag t = dau(s);
		return t == null ? 0 : t.getIntOr("bac", 0);
	}

	/**
	 * Tên món để ghép vào chuỗi gửi người chơi. Server chỉ có tiếng Anh nên tên của món gốc tra trong dq2/bang/ten_mon.json;
	 * tên người chơi đặt, tên món 2.0 và món của mod khác giữ nguyên.
	 */
	public static String ten(ItemStack s) {
		return ten(s.getHoverName(), s.getItem().getDescriptionId());
	}

	/** khoaMon: khoá tên chung của món, dùng khi khoá con của nó (thuốc theo hiệu ứng, khiên theo màu) không có trong bảng; món gốc được datapack đổi tên bằng khoá khác thì giữ tên ấy. */
	static String ten(Component c, String khoaMon) {
		if (c.getContents() instanceof TranslatableContents t && c.getSiblings().isEmpty()) {
			String v = tenViet(t.getKey());
			if (v == null && t.getKey().startsWith(khoaMon + ".")) v = tenViet(khoaMon);
			Object[] so = t.getArgs();
			if (v != null) return so.length == 1 ? v.replace("%s", so[0] instanceof Component x ? x.getString() : String.valueOf(so[0])) : v;
		}
		return c.getString();
	}

	/** Chữ tiếng Việt của một khoá tên trong game ("item.minecraft.diamond", "enchantment.minecraft.mending"); null khi bảng không có. */
	public static @Nullable String tenViet(String khoa) {
		JsonObject b = Kho2.mot("bang", "ten_mon");
		return b != null && b.get("muc") instanceof JsonObject m && m.has(khoa) ? m.get(khoa).getAsString() : null;
	}

	/** Dữ liệu của một mã món, tìm ở vukhi rồi congcu. */
	public static @Nullable JsonObject duLieu(String ma) {
		JsonObject o = Kho2.mot("vukhi", ma);
		return o != null ? o : Kho2.mot("congcu", ma);
	}

	/** Mã vai của món đang cầm, rỗng khi là công cụ hoặc đồ thường. */
	public static String vai(ItemStack s) {
		JsonObject o = duLieu(ma(s));
		return o == null ? "" : Json2.chu(o, "vai", "");
	}

	/** Mọi món có "nguon": {kieu: ma}. kieu: boss, congtrinh, raid, coche, quai, lo_ren. */
	public static List<String> theoNguon(String kieu, String ma) {
		List<String> ra = new ArrayList<>();
		for (String loai : List.of("vukhi", "congcu")) Kho2.tatCa(loai).forEach((m, o) -> {
			JsonObject n = o.has("nguon") && o.get("nguon").isJsonObject() ? o.getAsJsonObject("nguon") : null;
			if (n != null && n.has(kieu) && n.get(kieu).getAsString().equals(ma)) ra.add(m);
		});
		return ra;
	}

	/**
	 * Thử trao một món rơi từ nguồn này: tỉ lệ tiLe mỗi lần, chắc chắn ở lần thứ chac kể từ lần trúng trước. Nguồn có nhiều món thì lần lượt từng món.
	 * Trả mã món vừa trao, null khi trượt hoặc nguồn không có món. Đếm trong hồ sơ người chơi.
	 */
	public static @Nullable String thuTrao(ServerPlayer p, String kieu, String ma, double tiLe, int chac, String lyDo) {
		List<String> ds = theoNguon(kieu, ma);
		if (ds.isEmpty()) return null;
		String k = khoa("xui." + kieu + "." + ma), kn = khoa("rot." + kieu + "." + ma);
		long truot = HoSo.docSo(p, k);
		if (!trung(p.getRandom().nextDouble(), tiLe, truot, chac)) {
			HoSo.ghiSo(p, k, truot + 1);
			return null;
		}
		HoSo.ghiSo(p, k, 0);
		String mon = ds.get((int) (HoSo.docSo(p, kn) % ds.size()));
		HoSo.congSo(p, kn, 1);
		Qua2.trao(p.level().getServer(), p.getUUID(), mon, 0, 1, lyDo);
		return mon;
	}

	/** Luật trần xui: trúng khi rút nhỏ hơn tỉ lệ, hoặc đã trượt chac - 1 lần liền. */
	public static boolean trung(double rut, double tiLe, long daTruot, int chac) {
		return rut < tiLe || daTruot + 1 >= chac;
	}

	/** Khoá hồ sơ dài quá 48 ký tự thì cắt và gắn mã băm, để hai mã dài khác nhau không đụng nhau. */
	public static String khoa(String k) {
		return k.length() <= 48 ? k : k.substring(0, 40) + "." + String.format("%07x", k.hashCode() & 0xFFFFFFF);
	}
}
