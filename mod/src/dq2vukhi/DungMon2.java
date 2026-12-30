package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Tool;

/**
 * Dựng một món 2.0 từ dq2/vukhi hoặc dq2/congcu: vật phẩm có sẵn cộng thành phần dữ liệu, không đăng ký mã mới.
 * Hỏi bằng Noi.mon.tao. Không xét công tắc: bên gọi quyết định lúc nào được trao món.
 */
public final class DungMon2 {
	private DungMon2() {}

	/** Dấu trên các dòng mô tả của món, để chỗ khác thay đúng dòng này mà không đụng dòng Cường Hoá, rune. */
	public static final String DAU_LORE = "dq2:mon";
	private static final String[] LA_MA = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};
	/** Màu tên theo bậc: tro nguội, than, lửa, hồn hoả xanh, rồi rạng đông. */
	private static final int[] MAU = {0xBDB5AC, 0xE08A5B, 0xFFB74D, 0xFFE082, 0xFF8A65, 0xFF5252, 0x4FC3F7, 0x4DD0A6, 0xB388FF, 0xF06292, 0xFFF59D, 0xFFD700};
	private static final int DAI_DONG = 46;
	/** Tốc từ mức này trở lên là luật "cắt đứt ngay" (mạng nhện, lá), không phải tốc đào. */
	private static final float CAT_NGAY = 15;

	/** Món theo mã; bac 0 thì lấy bậc trong tệp. Mã lạ hoặc tệp hỏng: rỗng. */
	public static ItemStack tao(String ma, int bac, HolderLookup.Provider so) {
		JsonObject o = ma == null ? null : Mon2.duLieu(ma);
		if (o == null) return ItemStack.EMPTY;
		try {
			return dung(ma, o, bac > 0 ? bac : Json2.nguyen(o, "bac", 1), Kho2.mot("congcu", ma) == o);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong dung duoc mon {}", ma, e);
			return ItemStack.EMPTY;
		}
	}

	private static ItemStack dung(String ma, JsonObject o, int bacGoc, boolean congCu) {
		int bac = Math.clamp(bacGoc, 1, 12);
		Identifier maNen = Identifier.tryParse(Json2.chu(o, "nen", ""));
		Item nen = maNen == null ? null : BuiltInRegistries.ITEM.getOptional(maNen).orElse(null);
		if (nen == null) throw new IllegalArgumentException("nen la: " + Json2.chu(o, "nen", ""));
		ItemStack s = new ItemStack(nen);
		if (s.isEmpty()) throw new IllegalArgumentException("nen rong");
		if (s.getMaxStackSize() > 1) s.set(DataComponents.MAX_STACK_SIZE, 1); // mỗi món một seri nên không được chồng
		s.set(DataComponents.ITEM_NAME, Component.literal(Json2.chu(o, "ten", ma)).withStyle(x -> x.withColor(mau(bac))));
		Identifier hinh = hinh(Json2.chu(o, "hinh", ""));
		if (hinh != null) s.set(DataComponents.ITEM_MODEL, hinh);
		s.set(DataComponents.LORE, new ItemLore(moTa(o, bac)));
		thuocTinh(s, ma, o);
		if (congCu) doNghe(s, o);
		else s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
		CompoundTag d = new CompoundTag();
		d.putString("m", ma);
		d.putInt("v", 1);
		d.putInt("bac", bac);
		d.putLong("sr", ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
		d.putString("chu", "");
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.put("dq2", d));
		return s;
	}

	/** Hình mượn: phải là món có thật trong sổ đăng ký, tức là mod chủ đang có mặt. Không thì null, món giữ hình của nền thay vì khối tím đen. */
	static Identifier hinh(String ma) {
		Identifier i = ma.isEmpty() ? null : Identifier.tryParse(ma);
		return i != null && BuiltInRegistries.ITEM.containsKey(i) ? i : null;
	}

	// ---------- Chỉ số ----------
	/** Thành phần này thay hẳn chỉ số gốc của nền. Công cụ không khai danh, toc thì giữ hai số ấy của nền. */
	private static void thuocTinh(ItemStack s, String ma, JsonObject o) {
		double danh = Json2.so(o, "danh", 0), toc = Json2.so(o, "toc", 0), tam = Json2.so(o, "tam", 0), giap = Json2.so(o, "giap", 0);
		var b = ItemAttributeModifiers.builder();
		for (var e : s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			boolean thay = danh > 0 && e.attribute().equals(Attributes.ATTACK_DAMAGE) || toc > 0 && e.attribute().equals(Attributes.ATTACK_SPEED);
			if (!thay) b.add(e.attribute(), e.modifier(), e.slot(), e.display());
		}
		// cung, nỏ: danh đi theo mũi tên (ChayDong.tenBan); thuộc tính vẫn giữ vì GayDon.goc lấy số ở đó làm gốc cho chiêu
		boolean ban = ChayDong.nenBan(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath());
		// người tay không có sẵn 1 sát thương và 4 nhát mỗi giây
		if (danh > 0) them(b, ma, "danh", Attributes.ATTACK_DAMAGE, danh - 1, " " + chuSo(danh) + (ban ? " sát thương mỗi phát căng đủ" : " sát thương mỗi nhát"));
		if (toc > 0) them(b, ma, "toc", Attributes.ATTACK_SPEED, toc - 4, ban ? "" : " " + chuSo(toc) + " nhát mỗi giây");
		if (tam != 0) {
			AttackRange r = s.get(DataComponents.ATTACK_RANGE); // giáo có tầm riêng, game bỏ qua thuộc tính tầm với
			if (r != null) s.set(DataComponents.ATTACK_RANGE, new AttackRange(r.minReach(), xa(r, r.maxReach(), tam), r.minCreativeReach(), xa(r, r.maxCreativeReach(), tam), r.hitboxMargin(), r.mobFactor()));
			them(b, ma, "tam", Attributes.ENTITY_INTERACTION_RANGE, tam, " " + (tam > 0 ? "+" : "") + chuSo(tam) + " tầm với");
		}
		if (giap != 0) them(b, ma, "giap", Attributes.ARMOR, giap, " " + (giap > 0 ? "+" : "") + chuSo(giap) + " giáp khi cầm");
		s.set(DataComponents.ATTRIBUTE_MODIFIERS, b.build());
	}

	private static float xa(AttackRange r, float goc, double tam) {
		return Math.clamp((float) (goc + tam), r.minReach(), 64);
	}

	/** chu rỗng thì số vẫn chạy nhưng không hiện trên món. */
	private static void them(ItemAttributeModifiers.Builder b, String ma, String ten, Holder<Attribute> a, double v, String chu) {
		b.add(a, new AttributeModifier(Identifier.fromNamespaceAndPath("thapdem", ma + "/" + ten), tron(v), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND,
			chu.isEmpty() ? ItemAttributeModifiers.Display.hidden() : ItemAttributeModifiers.Display.override(Component.literal(chu).withStyle(ChatFormatting.DARK_GREEN)));
	}

	/** Độ bền và tốc đào của công cụ; nền không phải đồ đào (cần câu, la bàn) thì chỉ có độ bền. */
	private static void doNghe(ItemStack s, JsonObject o) {
		int ben = Json2.nguyen(o, "ben", 0);
		if (ben > 0) {
			s.set(DataComponents.MAX_DAMAGE, ben);
			s.set(DataComponents.DAMAGE, 0);
		}
		float toc = (float) Json2.so(o, "toc_dao", 0);
		Tool t = s.get(DataComponents.TOOL);
		if (t == null || toc <= 0) return;
		List<Tool.Rule> luat = new ArrayList<>();
		for (Tool.Rule r : t.rules()) luat.add(r.speed().isPresent() && r.speed().get() < CAT_NGAY ? new Tool.Rule(r.blocks(), Optional.of(toc), r.correctForDrops()) : r);
		s.set(DataComponents.TOOL, new Tool(luat, t.defaultMiningSpeed(), t.damagePerBlock(), t.canDestroyBlocksInCreative()));
	}

	// ---------- Chữ ----------
	private static List<Component> moTa(JsonObject o, int bac) {
		List<Component> ra = new ArrayList<>();
		for (String c : Json2.dsChu(o, "mo_ta")) for (String d : ngat(c, DAI_DONG)) ra.add(dong(d, 0xAAAAAA));
		He he = He.cua(Json2.chu(o, "he", ""));
		for (JsonObject x : Json2.ds(o, "dong")) {
			JsonObject k = Kho2.mot("dong", Json2.chu(x, "ma", ""));
			if (k == null) continue;
			List<String> ds = ngat(Json2.chu(k, "ten", "") + ": " + Json2.chu(k, "mo_ta", ""), DAI_DONG);
			for (int i = 0; i < ds.size(); i++) ra.add(dong((i == 0 ? "» " : "   ") + ds.get(i), he.rgb()));
		}
		JsonObject b = Kho2.mot("bac", String.format("b%02d", bac));
		String tenBac = b == null ? "" : Json2.chu(b, "ten", "");
		ra.add(dong("Bậc " + laMa(bac) + (tenBac.isEmpty() ? "" : " · " + tenBac), mau(bac)));
		JsonObject v = Kho2.mot("vai", Json2.chu(o, "vai", ""));
		ra.add(dong("Hệ " + he.ten() + (v == null ? "" : " · " + Json2.chu(v, "ten", "")), 0x8A8A8A));
		return ra;
	}

	private static Component dong(String chu, int rgb) {
		return Component.literal(chu).withStyle(x -> x.withColor(rgb).withItalic(false).withInsertion(DAU_LORE));
	}

	/** Bậc 1 tới 12 bằng số La Mã; ngoài khoảng thì ép vào. */
	public static String laMa(int bac) {
		return LA_MA[Math.clamp(bac, 1, 12) - 1];
	}

	public static int mau(int bac) {
		return MAU[Math.clamp(bac, 1, 12) - 1];
	}

	/** Ngắt câu dài thành nhiều dòng ở khoảng trắng, vì khung mô tả của game không tự xuống dòng. */
	static List<String> ngat(String cau, int dai) {
		List<String> ra = new ArrayList<>();
		StringBuilder d = new StringBuilder();
		for (String tu : cau.strip().split("\\s+")) {
			if (!d.isEmpty() && d.length() + 1 + tu.length() > dai) {
				ra.add(d.toString());
				d.setLength(0);
			}
			if (!d.isEmpty()) d.append(' ');
			d.append(tu);
		}
		if (!d.isEmpty()) ra.add(d.toString());
		return ra;
	}

	/** Số kiểu Việt, tối đa hai chữ số lẻ: 10,2 hay 22. */
	static String chuSo(double v) {
		double t = tron(v);
		return (t == Math.rint(t) ? String.valueOf((long) t) : String.valueOf(t)).replace('.', ',');
	}

	private static double tron(double v) {
		return Math.round(v * 100) / 100.0;
	}
}
