package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.ItemStack;

/** Sảnh hội nâng cấp: góp nguyên liệu mở ba phòng; lò nung không tốn than, bãi tập cho sức, bia sảnh gỡ hiệu ứng xấu. */
public final class CcSanhHoiNangCap implements CoChe {
	private static final String[] TEN = {"Lò sảnh", "Bãi tập", "Bia sảnh"}, CONG_DUNG = {"nung đồ đang cầm, không tốn than", "chạy nhanh và đào nhanh trong ba phút", "gỡ hiệu ứng xấu và thêm máu tạm"}, NUT = {"Nung đồ đang cầm", "Khởi động", "Nhận lời chúc"};
	@Override
	public void mo(KhungCoChe k) {
		k.trang("minecraft:blast_furnace", (p, man) -> ve(k, p, man), (p, nut) -> {
			String[] x = (nut + ":").split(":");
			int i = List.of(LuatSanh.PHONG).indexOf(x.length < 2 ? "" : x[1]);
			if (i < 0) return;
			if (x[0].equals("gop") && x.length == 3) gop(k, p, i, x[2]);
			else if (x[0].equals("dung")) dung(k, p, i);
			k.moTrang(p);
		});
	}

	/** Sảnh của người này: sảnh chung của hội khi cơ chế Huy hội đang bật và đã vào hội, không thì sảnh riêng. */
	private static JsonObject sanh(KhungCoChe k, ServerPlayer p) {
		String id = Bat.co("cc.huy_hoi") ? SoHoi.hoiCua(SoTG.so("cc_huy_hoi"), p.getStringUUID()) : "", khoa = id.isEmpty() ? "n:" + p.getStringUUID() : "h:" + id;
		JsonObject s = LuatSanh.con(k.soTheGioi(), khoa); // "cap" chỉ để tính giá, ghi lại mỗi lần mở trang
		s.addProperty("cap", id.isEmpty() ? 1 : SoHoi.ds(SoTG.so("cc_huy_hoi")).getAsJsonObject(id).get("cap").getAsInt());
		s.addProperty("chung", !id.isEmpty());
		return s;
	}

	private static void ve(KhungCoChe k, ServerPlayer p, Man man) {
		JsonObject s = sanh(k, p), gop = LuatSanh.con(s, "gop"), ai = LuatSanh.con(s, "ai");
		int cap = s.get("cap").getAsInt();
		man.them(Khoi.dong(s.get("chung").getAsBoolean() ? "Sảnh chung của hội: góp đủ nguyên liệu để mở phòng cho cả hội, cấp hội càng cao giá càng rẻ."
			: "Sảnh riêng của bạn: góp đủ nguyên liệu để mở phòng. Vào huy hội thì chuyển sang sảnh chung của hội, hai sảnh tính riêng."));
		for (int i = 0; i < 3; i++) {
			Map<String, Integer> can = LuatSanh.gia(k, i, cap);
			boolean mo = LuatSanh.daMo(can, gop, LuatSanh.PHONG[i]);
			Khoi dau = Khoi.the(TEN[i] + (mo ? ": đã mở, " : ": chưa mở, ") + CONG_DUNG[i]);
			man.them(mo ? dau.nut("dung:" + LuatSanh.PHONG[i], NUT[i]) : dau);
			if (!mo) for (var e : can.entrySet()) {
				int da = Math.min(e.getValue(), LuatSanh.so(gop, LuatSanh.PHONG[i] + "." + e.getKey()));
				man.them(Khoi.muc(NguyenLieu.ten(e.getKey()) + ": " + da + "/" + e.getValue() + ", bạn có " + NguyenLieu.co(p, e.getKey())).nut("gop:" + LuatSanh.PHONG[i] + ":" + e.getKey(), "Góp"));
			}
		}
		if (!ai.isEmpty()) man.them(Khoi.dong("Công góp: " + String.join(", ", ai.entrySet().stream().map(e -> e.getKey() + " " + e.getValue().getAsInt()).toList())).mau("gold"));
	}

	private static void gop(KhungCoChe k, ServerPlayer p, int phong, String vat) {
		JsonObject s = sanh(k, p), gop = LuatSanh.con(s, "gop"), ai = LuatSanh.con(s, "ai");
		Map<String, Integer> can = LuatSanh.gia(k, phong, s.get("cap").getAsInt());
		String o = LuatSanh.PHONG[phong] + "." + vat;
		if (!can.containsKey(vat) || LuatSanh.daMo(can, gop, LuatSanh.PHONG[phong])) return;
		int n = LuatSanh.gopDuoc(can.get(vat), LuatSanh.so(gop, o), NguyenLieu.co(p, vat), k.nguyen("moi_lan", 10));
		if (n == 0 || !NguyenLieu.tru(p, Map.of(vat, (long) n))) return;
		gop.addProperty(o, LuatSanh.so(gop, o) + n);
		ai.addProperty(p.getScoreboardName(), LuatSanh.so(ai, p.getScoreboardName()) + n);
		k.ghi();
		if (LuatSanh.daMo(can, gop, LuatSanh.PHONG[phong])) Chu.chat(p, TEN[phong] + " đã mở: " + CONG_DUNG[phong] + ".", ChatFormatting.GOLD);
	}

	private static void dung(KhungCoChe k, ServerPlayer p, int phong) {
		if (!p.isAlive() || Guc.dangGuc(p)) return; // nút màn hình không qua cửa chặn lệnh của người đang gục
		JsonObject s = sanh(k, p);
		if (!LuatSanh.daMo(LuatSanh.gia(k, phong, s.get("cap").getAsInt()), LuatSanh.con(s, "gop"), LuatSanh.PHONG[phong])) return;
		if (Nhip2.tuGiaoChien(p) < 600) Chu.chat(p, "Đang giao chiến. Yên tĩnh nửa phút rồi hãy vào sảnh.", ChatFormatting.YELLOW);
		else if (phong == 0) nung(k, p);
		else if (phong == 1 && k.hoi(p, "tap", k.nguyen("hoi_tap", 12000))) {
			p.addEffect(new MobEffectInstance(MobEffects.SPEED, 3600, 0));
			p.addEffect(new MobEffectInstance(MobEffects.HASTE, 3600, 0));
			Chu.chat(p, "Người đã nóng lên: chạy và đào nhanh hơn trong ba phút.", ChatFormatting.GREEN);
		} else if (phong == 2 && k.tranGio(p, "bia", 1, k.nguyen("tran_bia", 1)) > 0) {
			for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) p.removeEffect(e.getEffect());
			p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 6000, 1));
			Chu.chat(p, "Bia sảnh che chở bạn: hiệu ứng xấu tan đi, thêm máu tạm trong năm phút.", ChatFormatting.GREEN);
		} else Chu.chat(p, phong == 1 ? "Vừa tập xong, nghỉ một lúc đã." : "Giờ chơi này bạn đã nhận lời chúc rồi.", ChatFormatting.YELLOW);
	}

	private static void nung(KhungCoChe k, ServerPlayer p) {
		ItemStack s = p.getMainHandItem();
		var ma = BuiltInRegistries.ITEM.getKey(s.getItem());
		String ra = LuatSanh.nungRa(ma.getNamespace(), ma.getPath());
		if (s.isEmpty() || ra == null || !s.getComponentsPatch().isEmpty()) {
			Chu.chat(p, "Lò chỉ nung quặng thô, thịt cá, khoai, cát và đá cuội còn nguyên trên tay chính.", ChatFormatting.YELLOW);
			return;
		}
		int n = k.tranGio(p, "lo", s.getCount(), k.nguyen("tran_lo", 128));
		if (n == 0) Chu.chat(p, "Lò đã đỏ hết mức trong giờ chơi này.", ChatFormatting.YELLOW);
		s.shrink(n);
		if (n > 0) k.qua(p, "minecraft:" + ra, n);
	}
}

/** Phần tính của sảnh hội. */
final class LuatSanh {
	static final String[] PHONG = {"lo", "bai", "bia"};
	static final Map<String, String> NUNG = Map.ofEntries(Map.entry("raw_iron", "iron_ingot"), Map.entry("raw_gold", "gold_ingot"), Map.entry("raw_copper", "copper_ingot"),
		Map.entry("beef", "cooked_beef"), Map.entry("porkchop", "cooked_porkchop"), Map.entry("chicken", "cooked_chicken"), Map.entry("mutton", "cooked_mutton"), Map.entry("rabbit", "cooked_rabbit"),
		Map.entry("cod", "cooked_cod"), Map.entry("salmon", "cooked_salmon"), Map.entry("potato", "baked_potato"), Map.entry("sand", "glass"), Map.entry("cobblestone", "stone"));

	/** Giá một phòng theo số trong tệp, đã giảm theo cấp hội. */
	static Map<String, Integer> gia(KhungCoChe k, int phong, int capHoi) {
		Map<String, Integer> ra = new LinkedHashMap<>();
		for (String v : SoHoi.VAT) {
			int goc = k.nguyen(PHONG[phong] + "_" + v, 0);
			if (goc > 0) ra.put(v, giaSau(goc, capHoi, k.so("giam_moi_cap", 0.05)));
		}
		return ra;
	}
	/** Món nung ra từ một món gốc của game; null khi lò không nhận (kể cả món trùng tên của mod khác). */
	static String nungRa(String goc, String ten) { return goc.equals("minecraft") ? NUNG.get(ten) : null; }
	static JsonObject con(JsonObject o, String ten) { if (!o.has(ten)) o.add(ten, new JsonObject()); return o.getAsJsonObject(ten); }
	static int so(JsonObject o, String ten) { return o.has(ten) ? o.get(ten).getAsInt() : 0; }
	/** Giá sau khi giảm theo cấp hội: mỗi cấp trên cấp 1 bớt giam, không rẻ quá một nửa. */
	static int giaSau(int goc, int capHoi, double giam) { return (int) Math.max(1, Math.ceil(goc * Math.max(0.5, 1 - giam * Math.max(0, capHoi - 1)) - 1.0E-9)); }
	static int gopDuoc(int can, int da, long co, int motLan) { return (int) Math.max(0, Math.min(motLan, Math.min(can - da, co))); }
	static boolean daMo(Map<String, Integer> can, JsonObject gop, String phong) { return can.entrySet().stream().allMatch(e -> so(gop, phong + "." + e.getKey()) >= e.getValue()); }
}
