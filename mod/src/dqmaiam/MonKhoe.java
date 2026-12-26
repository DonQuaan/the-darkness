package dqmaiam;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Món khoe, lời nhắn. Sổ chỉ chép id, tên món và bốn thành phần hình; món thật không bị đụng. */
final class MonKhoe {
	static final int CHU_TOI_DA = 60;
	/** Khoá trong Khoe.tp giữ tên hiển thị của món (không phải thành phần). */
	static final String TEN_MON = "ten";
	static final List<DataComponentType<?>> HINH = List.of(DataComponents.ITEM_MODEL, DataComponents.DYED_COLOR, DataComponents.TRIM, DataComponents.ENCHANTMENT_GLINT_OVERRIDE);

	record KyVat(String khach, Item hinh) {}

	/** Mã khách -> tên khách và hình kỷ vật, theo thứ tự hiện trên lò. */
	static final Map<String, KyVat> KY_VAT = new LinkedHashMap<>();

	static {
		KY_VAT.put("ong_do", new KyVat("ông đồ lỡ đường", Items.BOOK));
		KY_VAT.put("chi_bep", new KyVat("chị bếp gánh", Items.BOWL));
		KY_VAT.put("anh_dan", new KyVat("anh nhạc rong", Items.NOTE_BLOCK));
		KY_VAT.put("tho_ve", new KyVat("thợ vẽ truyền thần", Items.PAINTING));
		KY_VAT.put("bac_vuon", new KyVat("bác làm vườn", Items.FLOWER_POT));
		KY_VAT.put("be_den", new KyVat("cô thả đèn", Items.LANTERN));
		KY_VAT.put("ba_tham", new KyVat("bà dệt thảm", BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("red_wool"))));
		KY_VAT.put("tho_tac", new KyVat("thợ tạc tượng", Items.ARMOR_STAND));
		KY_VAT.put("lao_cau", new KyVat("lão câu", Items.FISHING_ROD));
	}

	private MonKhoe() {}

	static void dangKy() {}

	/** Ký tự đảo chiều và vô hình. */
	private static boolean an(int c) {
		return c >= 0x200B && c <= 0x200F || c >= 0x202A && c <= 0x202E || c >= 0x2060 && c <= 0x2069 || c == 0xFEFF;
	}

	/** Bỏ ký tự điều khiển, đảo chiều, vô hình và '§', bỏ trắng hai đầu, cắt còn tối đa max ký tự. */
	static String sach(String s, int max) {
		StringBuilder b = new StringBuilder();
		s.codePoints().filter(c -> c != '§' && !Character.isISOControl(c) && !an(c)).forEach(b::appendCodePoint);
		String t = b.toString().strip();
		return t.codePointCount(0, t.length()) <= max ? t : t.substring(0, t.offsetByCodePoints(0, max)).strip();
	}

	/** Người này thôi ở lò l: gỡ món khoe và lời nhắn của họ ở đó; vật hiển thị đổi ở lượt Vat.soat kế. */
	static void roiNha(SoNha.Lo l, UUID ai) {
		l.khoe.remove(ai);
		l.loi.remove(ai);
	}

	/** null = được, khác null = lý do từ chối. */
	static @Nullable String khoe(ServerPlayer p) {
		String chan = Bep.chan(p);
		if (chan != null) return chan;
		SoNha.Lo l = SoNha.loCua(p.getUUID());
		if (l == null) return "Bạn chưa có nhà để khoe món.";
		if (ChuyenNha.trongNha.apply(p) != l) return "Về nhà mình rồi hãy khoe món.";
		ItemStack mon = p.getMainHandItem();
		if (mon.isEmpty()) return "Cầm món muốn khoe ở tay chính đã.";
		var ops = p.level().registryAccess().createSerializationContext(JsonOps.INSTANCE);
		JsonObject tp = new JsonObject();
		for (DataComponentType<?> loai : HINH) ma(tp, mon, loai, ops);
		tp.addProperty(TEN_MON, sach(mon.getHoverName().getString(), CHU_TOI_DA));
		boKhoe(p);
		l.khoe.put(p.getUUID(), new SoNha.Khoe(p.getGameProfile().name(), BuiltInRegistries.ITEM.getKey(mon.getItem()).toString(), tp, mon.hasFoil()));
		return null;
	}

	private static <T> void ma(JsonObject tp, ItemStack mon, DataComponentType<T> loai, DynamicOps<JsonElement> ops) {
		T v = mon.get(loai);
		if (v != null) tp.add(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(loai).toString(), loai.codecOrThrow().encodeStart(ops, v).getOrThrow());
	}

	/** Món MỚI chỉ từ id và bốn thành phần hình; id không còn thì rỗng. */
	static ItemStack monHien(SoNha.Khoe k, HolderLookup.Provider kho) {
		Identifier id = Identifier.tryParse(k.mon());
		Item loai = id == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
		if (loai == Items.AIR) return ItemStack.EMPTY;
		ItemStack mon = new ItemStack(loai);
		var ops = kho.createSerializationContext(JsonOps.INSTANCE);
		for (DataComponentType<?> t : HINH) giai(k.tp(), mon, t, ops);
		return mon;
	}

	private static <T> void giai(JsonObject tp, ItemStack mon, DataComponentType<T> loai, DynamicOps<JsonElement> ops) {
		JsonElement v = tp.get(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(loai).toString());
		// dữ liệu của mod đã gỡ thì món hiện không có thành phần đó
		if (v != null) loai.codecOrThrow().parse(ops, v).result().ifPresent(x -> mon.set(loai, x));
	}

	static String tenMon(SoNha.Khoe k) {
		return k.tp().has(TEN_MON) ? sach(k.tp().get(TEN_MON).getAsString(), CHU_TOI_DA) : k.mon();
	}

	/** Món khoe của những người đang ở lò l. */
	static List<SoNha.Khoe> cuaNha(SoNha.Lo l) {
		List<SoNha.Khoe> ds = new ArrayList<>();
		for (var e : l.khoe.entrySet()) {
			SoNha.O o = SoNha.so.o.get(e.getKey());
			if (o != null && o.lo() == l.id) ds.add(e.getValue());
		}
		return ds;
	}

	static void boKhoe(ServerPlayer p) {
		if (!CongTac.bat("maiam") || SoNha.so.ngung) return;
		UUID u = p.getUUID();
		for (SoNha.Lo l : SoNha.so.lo.values()) l.khoe.remove(u);
	}

	/** Lời nhắn ở lò đang đứng, mỗi người một dòng; câu mới thay câu cũ. */
	static @Nullable String nhan(ServerPlayer p, String chu) {
		String chan = Bep.chan(p);
		if (chan != null) return chan;
		SoNha.Lo l = ChuyenNha.trongNha.apply(p);
		if (l == null) return "Đứng trong một mái ấm rồi mới để lời nhắn được.";
		String gon = sach(chu, CHU_TOI_DA);
		if (gon.isEmpty()) return "Lời nhắn đang trống.";
		l.loi.put(p.getUUID(), new SoNha.Loi(p.getGameProfile().name(), ChuyenNha.ngay.getAsLong(), gon));
		return null;
	}
}
