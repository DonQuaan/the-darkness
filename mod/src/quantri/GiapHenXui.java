package quantri;

import dqchung.CongTac;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.Nullable;

/** Giáp hên xui: bậc chất liệu, quay dòng, đọc/ghi dòng trên món giáp. Hiệu lực khi mặc nằm ở HieuUngGiap. */
final class GiapHenXui {
	static final int SO_DONG = 3;
	static final int CAP_TOI_DA = 10;
	private static final String KHOA_DATA = "giap_hx";
	/** giap_moi: kiểu mới (một dòng tốt, trị số cố định); giap_doi: đã dùng lượt đổi miễn phí. */
	private static final String KHOA_MOI = "giap_moi";
	private static final String KHOA_DOI = "giap_doi";
	/** Dấu trên dòng lore do mod này viết, để viết lại mà không đụng lore của mod khác. */
	static final String DAU_LORE = "qt:giap";

	private GiapHenXui() {}

	/** tyLe: xác suất một dòng là tốt; he: hệ số trị số; diem: giáp + độ cứng của mũ, áo, quần, giày. */
	enum Bac {
		DA(0.70, 0.6, 1, 3, 2, 1),
		XICH(0.60, 0.7, 2, 5, 4, 1),
		SAT(0.55, 0.8, 2, 6, 5, 2),
		KIM_CUONG(0.40, 1.0, 5, 10, 8, 5),
		NETHERITE(0.28, 1.3, 6, 11, 9, 6);

		final double tyLe;
		final double he;
		private final int[] diem;

		Bac(double tyLe, double he, int... diem) {
			this.tyLe = tyLe;
			this.he = he;
			this.diem = diem;
		}

		static Bac cua(ItemStack s) {
			var e = s.get(DataComponents.EQUIPPABLE);
			var asset = e.assetId().map(k -> k.identifier()).orElse(null);
			if (asset != null && asset.getNamespace().equals("minecraft")) {
				switch (asset.getPath()) {
					case "leather": return DA;
					case "chainmail", "copper", "gold", "turtle_scute": return XICH;
					case "iron": return SAT;
					case "diamond": return KIM_CUONG;
					case "netherite": return NETHERITE;
					default: break;
				}
			}
			int o = switch (e.slot()) {
				case HEAD -> 0;
				case CHEST -> 1;
				case LEGS -> 2;
				default -> 3;
			};
			double d = diemGiap(s);
			Bac gan = DA;
			for (Bac b : values()) if (Math.abs(b.diem[o] - d) <= Math.abs(gan.diem[o] - d)) gan = b; // bằng nhau thì lấy bậc cao
			return gan;
		}
	}

	/** Trị số gốc (tính ở kim cương) và trần tổng 4 món, bên tốt rồi bên xấu; 0 = không có bên đó. */
	enum Loai {
		MAU("Máu tối đa", "", 1, 2, 10, -2, -12, Attributes.MAX_HEALTH, false),
		CHAY("Tốc độ chạy", " %", 100, 0.05, 0.20, -0.06, -0.30, Attributes.MOVEMENT_SPEED, true),
		CUNG("Độ cứng giáp", "", 1, 1.2, 6, 0, 0, Attributes.ARMOR_TOUGHNESS, false),
		DANH("Sát thương cận chiến", " %", 100, 0.06, 0.25, -0.07, -0.30, Attributes.ATTACK_DAMAGE, true),
		TOC_DANH("Tốc độ đánh", " %", 100, 0.06, 0.25, -0.06, -0.25, Attributes.ATTACK_SPEED, true),
		MAY("May mắn", "", 1, 0.8, 4, -0.8, -4, Attributes.LUCK, false),
		DAY("Chống đẩy lùi", " %", 100, 0.10, 0.40, -0.15, -0.60, Attributes.KNOCKBACK_RESISTANCE, false),
		DAO("Tốc độ đào", " %", 100, 0.12, 0.50, -0.12, -0.45, Attributes.BLOCK_BREAK_SPEED, true),
		ROI("Sát thương rơi", " %", 100, -0.15, -0.60, 0.20, 0.80, Attributes.FALL_DAMAGE_MULTIPLIER, true),
		HOI("Hồi máu mỗi phút", "", 1, 3, 12, 0, 0, null, false),
		LUA("Kháng lửa khi bén lửa", " giây", 1, 3, 10, 0, 0, null, false),
		DEM("Nhìn rõ trong đêm", null, 1, 1, 1, 0, 0, null, false),
		DOI("Tốn độ no mỗi 10 phút", "", 1, 0, 0, 3, 12, null, false),
		SANG("Phát sáng, ai cũng thấy", null, 1, 0, 0, 1, 1, null, false);

		final String ten;
		/** null = dòng bật/tắt, không có trị số. */
		final @Nullable String donVi;
		private final int nhan;
		final double tot;
		final double tranTot;
		final double xau;
		final double tranXau;
		final @Nullable Holder<Attribute> thuocTinh;
		final AttributeModifier.Operation phep;

		Loai(String ten, @Nullable String donVi, int nhan, double tot, double tranTot, double xau, double tranXau, @Nullable Holder<Attribute> thuocTinh, boolean nhanTong) {
			this.ten = ten;
			this.donVi = donVi;
			this.nhan = nhan;
			this.tot = tot;
			this.tranTot = tranTot;
			this.xau = xau;
			this.tranXau = tranXau;
			this.thuocTinh = thuocTinh;
			this.phep = nhanTong ? AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL : AttributeModifier.Operation.ADD_VALUE;
		}

		/** Ép tổng 4 món vào giữa hai trần. */
		double ep(double tong) {
			return Math.clamp(tong, Math.min(tranTot, tranXau), Math.max(tranTot, tranXau));
		}
	}

	/** loai = null: dòng chưa quay, hiện "???" và chỉ quay lúc lấy ra khỏi ô kết quả. */
	record Dong(@Nullable Loai loai, boolean tot, double luc, int cap, boolean khoa) {
		static final Dong AN = new Dong(null, false, 0, 0, false);

		double gia() {
			return (tot ? loai.tot : loai.xau) * luc * (1 + 0.2 * cap);
		}

		/** Độ mạnh (hoặc độ nặng) để so các dòng khác loại với nhau. */
		double nang() {
			return luc * (1 + 0.2 * cap) * (loai.donVi == null ? 0.6 : 1);
		}

		/** Trị số một mình dòng này đã chạm trần cả bộ thì thôi: ép tiếp chỉ tốn sách (Kháng lửa netherite chạm 10 giây ở +8). */
		boolean cuongHoaDuoc() {
			return tot && loai.donVi != null && cap < CAP_TOI_DA && Math.abs(gia()) < Math.abs(loai.tranTot);
		}

		/** Tên dòng kèm trị số và cấp, không có mũi tên. */
		String chu() {
			return loai.ten + (loai.donVi == null ? "" : " " + so(gia() * loai.nhan) + loai.donVi) + (cap > 0 ? " (+" + cap + ")" : "");
		}

		Component lore() {
			var c = Component.empty().withStyle(s -> s.withItalic(false).withInsertion(DAU_LORE));
			if (loai == null) return c.append(Component.literal("? ??? (lấy ra mới biết)").withStyle(ChatFormatting.GRAY));
			String t = (tot ? "▲ " : "▼ ") + chu();
			c.append(Component.literal(t).withStyle(tot ? ChatFormatting.GREEN : ChatFormatting.RED));
			return khoa ? c.append(Component.literal(" [Khoá]").withStyle(ChatFormatting.GOLD)) : c;
		}
	}

	/** Số có dấu, kiểu Việt Nam: +2,5 hoặc −6. */
	static String so(double v) {
		return String.format(Locale.ROOT, "%+.1f", v).replace(".0", "").replace('.', ',').replace('-', '−');
	}

	private static double diemGiap(ItemStack s) {
		var m = s.getItem().components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		if (m.modifiers().isEmpty()) m = s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		double d = 0;
		for (var e : m.modifiers()) if (e.attribute().equals(Attributes.ARMOR) || e.attribute().equals(Attributes.ARMOR_TOUGHNESS)) d += e.modifier().amount();
		return d;
	}

	/** Mặc được ở 4 ô giáp và có điểm giáp (loại elytra, đầu lâu, bí ngô). */
	static boolean laGiap(ItemStack s) {
		var e = s.get(DataComponents.EQUIPPABLE);
		return e != null && e.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR && diemGiap(s) > 0;
	}

	static boolean coDong(ItemStack s) {
		return !doc(s).isEmpty();
	}

	static List<Dong> doc(ItemStack s) {
		List<Dong> ds = new ArrayList<>();
		var d = s.get(DataComponents.CUSTOM_DATA);
		if (d == null) return ds;
		for (var t : d.copyTag().getListOrEmpty(KHOA_DATA)) {
			if (!(t instanceof CompoundTag c)) continue;
			String ten = c.getStringOr("l", "?");
			Loai loai = null;
			for (Loai x : Loai.values()) if (x.name().equals(ten)) loai = x;
			ds.add(loai == null ? Dong.AN : new Dong(loai, c.getBooleanOr("t", false), c.getDoubleOr("s", 0), c.getIntOr("c", 0), c.getBooleanOr("k", false)));
		}
		return ds;
	}

	/** Ghi dòng vào custom_data và viết lại phần lore của mình; danh sách rỗng = xoá sạch. */
	static void ghi(ItemStack s, List<Dong> ds) {
		ListTag l = new ListTag();
		for (Dong d : ds) {
			CompoundTag c = new CompoundTag();
			c.putString("l", d.loai == null ? "?" : d.loai.name());
			if (d.loai != null) {
				c.putBoolean("t", d.tot);
				c.putDouble("s", d.luc);
				c.putInt("c", d.cap);
				c.putBoolean("k", d.khoa);
			}
			l.add(c);
		}
		CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> {
			if (l.isEmpty()) {
				tag.remove(KHOA_DATA);
				tag.remove(KHOA_MOI);
				tag.remove(KHOA_DOI);
			} else tag.put(KHOA_DATA, l);
		});
		ghiLore(s, ds.stream().map(Dong::lore).toList());
	}

	static void ghiLore(ItemStack s, List<Component> cuaMinh) {
		List<Component> dong = new ArrayList<>(cuaMinh);
		for (Component c : s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) if (!DAU_LORE.equals(c.getStyle().getInsertion())) dong.add(c);
		if (dong.isEmpty()) s.remove(DataComponents.LORE);
		else s.set(DataComponents.LORE, new ItemLore(dong));
	}

	static Component loreCuongHoa(int cap) {
		return Component.literal("▲ Cường hoá +" + cap + ": sát thương +" + 4 * cap + " %")
			.withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GREEN).withInsertion(DAU_LORE));
	}

	static Dong quayMot(Bac b, Collection<Loai> daCo) {
		var r = ThreadLocalRandom.current();
		boolean tot = r.nextDouble() < b.tyLe;
		List<Loai> chon = new ArrayList<>();
		for (Loai l : Loai.values()) if ((tot ? l.tot : l.xau) != 0 && !daCo.contains(l)) chon.add(l);
		return new Dong(chon.get(r.nextInt(chon.size())), tot, b.he * r.nextDouble(0.75, 1.25), 0, false);
	}

	// ---------- Kiểu mới (g12): một dòng tốt, tự chọn, không quay ----------
	/** Ba dòng của ô đó; phần tử đầu là dòng có sẵn. */
	static Loai[] doiDuoc(ItemStack s) {
		return switch (s.get(DataComponents.EQUIPPABLE).slot()) {
			case HEAD -> new Loai[] {Loai.DAO, Loai.DEM, Loai.MAY};
			case CHEST -> new Loai[] {Loai.MAU, Loai.CUNG, Loai.LUA};
			case LEGS -> new Loai[] {Loai.DANH, Loai.TOC_DANH, Loai.HOI};
			default -> new Loai[] {Loai.CHAY, Loai.ROI, Loai.DAY};
		};
	}

	static boolean laKieuMoi(ItemStack s) {
		return co(s, KHOA_MOI);
	}

	static boolean daDoi(ItemStack s) {
		return co(s, KHOA_DOI);
	}

	private static boolean co(ItemStack s, String khoa) {
		var d = s.get(DataComponents.CUSTOM_DATA);
		return d != null && d.copyTag().getBooleanOr(khoa, false);
	}

	/** Ghi món thành kiểu mới: một dòng tốt, trị số theo chất liệu. */
	static void ghiMoi(ItemStack s, Loai loai, int cap, boolean daDoi) {
		ghi(s, List.of(new Dong(loai, true, Bac.cua(s).he, cap, false)));
		datCo(s, daDoi);
	}

	private static void datCo(ItemStack s, boolean daDoi) {
		CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> {
			tag.putBoolean(KHOA_MOI, true);
			if (daDoi) tag.putBoolean(KHOA_DOI, true);
			else tag.remove(KHOA_DOI);
		});
	}

	/** Sửa, ghép, nhuộm: mang dòng và cả hai dấu từ món cũ sang, để không hồi lượt đổi. */
	static void chep(ItemStack mon, ItemStack cu) {
		ghi(mon, doc(cu));
		if (laKieuMoi(cu)) datCo(mon, daDoi(cu));
	}

	/** Viết lại lore từ dữ liệu, bỏ dòng cảnh báo chỉ dành cho ô xem trước ở đe. */
	static void boCanhBao(ItemStack s) {
		if (laKieuMoi(s)) ghi(s, doc(s));
	}

	// ---------- Kiểu cũ ----------
	/** Quay mới đủ 3 dòng (món vừa chế tạo). */
	static void quay(ItemStack s) {
		lat(s, new ArrayList<>(List.of(Dong.AN, Dong.AN, Dong.AN)));
	}

	static boolean coDongAn(ItemStack s) {
		return doc(s).contains(Dong.AN);
	}

	/** Quay thật các dòng "???"; các dòng khác giữ nguyên. Bật g12 thì không quay: dòng "???" còn sót bị bỏ. */
	static void quayDongAn(ItemStack s) {
		List<Dong> ds = doc(s);
		if (!ds.contains(Dong.AN)) return;
		if (CongTac.bat("g12")) {
			ds.removeIf(Dong.AN::equals);
			ghi(s, ds);
		} else lat(s, ds);
	}

	/** Bốc ngẫu nhiên vào các chỗ "???". Đã bốc thì món không còn là kiểu mới. */
	private static void lat(ItemStack s, List<Dong> ds) {
		List<Loai> daCo = new ArrayList<>();
		for (Dong d : ds) if (d.loai != null) daCo.add(d.loai);
		Bac b = Bac.cua(s);
		for (int i = 0; i < ds.size(); i++) {
			if (ds.get(i).loai != null) continue;
			Dong moi = quayMot(b, daCo);
			daCo.add(moi.loai);
			ds.set(i, moi);
		}
		ghi(s, ds);
		CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> {
			tag.remove(KHOA_MOI);
			tag.remove(KHOA_DOI);
		});
	}

	/** Nâng chất liệu ở bàn rèn. Kiểu mới: giữ loại và cấp, trị số theo chất liệu mới. Giáp cũ: bật g12 thì giữ nguyên, tắt thì giữ dòng đã khoá, phần còn lại thành "???". */
	static void cheKhiNang(ItemStack s) {
		if (laKieuMoi(s)) { // món đã là kiểu mới thì tắt g12 cũng không được làm mất dòng đã chọn
			double he = Bac.cua(s).he;
			ghi(s, doc(s).stream().map(d -> new Dong(d.loai, d.tot, he, d.cap, d.khoa)).toList());
			return;
		}
		if (CongTac.bat("g12")) return;
		List<Dong> ds = new ArrayList<>(doc(s).stream().filter(Dong::khoa).toList());
		while (ds.size() < SO_DONG) ds.add(Dong.AN);
		ghi(s, ds);
	}

	/** Vị trí dòng thoả điều kiện có độ nặng lớn nhất (hoặc nhỏ nhất); -1 nếu không có. */
	static int tim(List<Dong> ds, Predicate<Dong> dieuKien, boolean lonNhat) {
		var c = Comparator.comparingDouble((Integer i) -> ds.get(i).nang());
		return IntStream.range(0, ds.size()).boxed().filter(i -> dieuKien.test(ds.get(i))).max(lonNhat ? c : c.reversed()).orElse(-1);
	}
}
