package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.mixin.ItemEntity2Accessor;
import dqchung.*;
import dqmay.MayApi;
import java.util.*;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;

/** Lõi máy farm, mỗi máy một lõi: đa dạng cho người chơi cạnh máy thỉnh thoảng một phụ phẩm, nhẹ tải gom đồ rơi. Sản lượng máy không đổi. */
public final class CcNangCapMayBangLoi implements CoChe {
	private KhungCoChe k;
	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		k.moiNguoi(100, this::chay);
		k.trang("minecraft:redstone_block", this::ve, this::bam);
	}
	private void chay(ServerPlayer p) {
		int[] h = tai(p); JsonObject l = h == null || Guc.dangGuc(p) ? null : loi().getAsJsonObject(khoaMay(chieu(p), h)); if (l == null) return;
		if (nheTai(l)) {
			int gom = gom(p, h); if (gom == 0) return;
			l.addProperty("gom", l.get("gom").getAsLong() + gom); k.ghi();
			k.nhanh(p, "Lõi nhẹ tải vừa gom " + gom + " cụm đồ rơi trong máy.", ChatFormatting.AQUA);
		} else if ((k.<int[]>nho(p, "dem", () -> new int[1])[0] += 100) >= k.nguyen("nhip_phu", 1200)) {
			k.quen(p, "dem");
			if (k.tranGio(p, "phu", 1, k.nguyen("tran_phu", 6)) > 0) k.qua(p, phuPham(k.chu("phu_pham", "minecraft:flint"), HoSo.congSo(p, k.khoa("lan"), 1)), 1);
		}
	}
	private int gom(ServerPlayer p, int[] h) {
		double ban = k.so("gom_ban", 1.5); int gom = 0;
		List<ItemEntity> ds = p.level().getEntitiesOfClass(ItemEntity.class, vungGom(h), e -> e.isAlive() && e.getAge() >= 0 && !e.hasPickUpDelay()); // đồ đang cấm nhặt (đồ bày cho đẹp) để yên
		ds.sort(Comparator.comparingInt(ItemEntity::getAge)); // quá 200 cụm thì xét cụm mới rơi trước
		for (int i = 0, n = Math.min(ds.size(), 200); i < n; i++) for (int j = i + 1; j < n; j++) {
			ItemEntity a = ds.get(i), b = ds.get(j); // chỉ gom hai cụm cùng nhãn, đồ hệ khác đánh dấu riêng thì để yên
			if (!a.isAlive() || !b.isAlive() || a.distanceToSqr(b) > ban * ban || !a.entityTags().equals(b.entityTags())) continue;
			// đường gộp của chính game: xét người được nhặt và loại đồ, giữ tên người ném (ở server riêng có móc của dqtoiuu) để đồ tự ném không tự về túi, giữ tuổi nhỏ hơn nên không mất đồ sớm
			((ItemEntity2Accessor) a).dq2$gop(b);
			if (!a.isAlive() || !b.isAlive()) gom++; // một bên đã dồn hết sang bên kia
		}
		return gom;
	}
	private void ve(ServerPlayer p, Man man) {
		if (loi().entrySet().removeIf(e -> cuaToi(p, e.getValue().getAsJsonObject()) && !conMay(e.getKey(), MayApi::hopMay) && traLai(p))) k.ghi(); // máy đã bị gỡ thì trả lại vật liệu làm lõi
		man.them(Khoi.dong("Cầm " + k.nguyen("gia_so", 4) + " khối đá đỏ rồi bấm lắp. Lõi đa dạng: chơi cạnh máy thỉnh thoảng nhận thêm một món, tối đa " + k.nguyen("tran_phu", 6) + " món mỗi giờ chơi. Lõi nhẹ tải: gom đồ rơi cho đỡ giật."));
		int[] h = tai(p); JsonObject l = h == null ? null : loi().getAsJsonObject(khoaMay(chieu(p), h));
		if (h == null) man.them(Khoi.dong("Đứng cạnh một máy farm rồi mở lại trang này để lắp lõi."));
		else if (l == null) man.them(Khoi.the("Máy này chưa có lõi").nut("lap:da_dang", "Lắp lõi đa dạng").nut("lap:nhe_tai", "Lắp lõi nhẹ tải"));
		else {
			Khoi the = Khoi.the("Máy này dùng lõi " + (nheTai(l) ? "nhẹ tải" : "đa dạng") + " do " + l.get("ten").getAsString() + " lắp" + (nheTai(l) ? ", đã gom " + l.get("gom").getAsLong() + " cụm đồ rơi." : ".")); man.them(cuaToi(p, l) ? the.nut("doi", "Đổi chế độ").nut("thao", "Tháo lõi, lấy lại vật liệu") : the);
		}
	}
	private void bam(ServerPlayer p, String nut) {
		if (Guc.dangGuc(p)) return; int[] h = tai(p); String kh = h == null ? "" : khoaMay(chieu(p), h);
		JsonObject l = loi().getAsJsonObject(kh);
		if (h != null && l == null && (nut.equals("lap:da_dang") || nut.equals("lap:nhe_tai"))) lap(p, kh, nut.substring(4));
		else if (l != null && cuaToi(p, l) && nut.equals("doi")) l.addProperty("che", nheTai(l) ? "da_dang" : "nhe_tai");
		else if (l != null && cuaToi(p, l) && nut.equals("thao") && traLai(p)) loi().remove(kh);
		k.ghi(); k.moTrang(p);
	}
	private void lap(ServerPlayer p, String kh, String che) {
		ItemStack tay = p.getMainHandItem();
		int so = k.nguyen("gia_so", 4), toiDa = k.nguyen("toi_da_loi", 4);
		if (loi().entrySet().stream().filter(e -> cuaToi(p, e.getValue().getAsJsonObject())).count() >= toiDa) Chu.chat(p, "Bạn đã gắn đủ " + toiDa + " lõi, tháo bớt một cái trước đã.", ChatFormatting.YELLOW);
		else if (!ItemStack.isSameItemSameComponents(tay, new ItemStack(Items.REDSTONE_BLOCK)) || tay.getCount() < so) Chu.chat(p, "Cầm " + so + " khối đá đỏ trên tay chính để làm lõi.", ChatFormatting.YELLOW);
		else {
			tay.shrink(so); JsonObject l = new JsonObject();
			l.addProperty("che", che); l.addProperty("chu", p.getStringUUID()); l.addProperty("ten", p.getGameProfile().name()); l.addProperty("gom", 0); loi().add(kh, l);
		}
	}
	private boolean traLai(ServerPlayer p) { k.qua(p, "minecraft:redstone_block", k.nguyen("gia_so", 4)); return true; }
	private JsonObject loi() { if (!k.soTheGioi().has("loi")) k.soTheGioi().add("loi", new JsonObject()); return k.soTheGioi().getAsJsonObject("loi"); }
	private int[] tai(ServerPlayer p) { return may(MayApi.hopMay(chieu(p)), p.getBlockX(), p.getBlockY(), p.getBlockZ(), k.nguyen("le", 12)); }
	private static boolean nheTai(JsonObject l) { return l.get("che").getAsString().equals("nhe_tai"); }
	private static boolean cuaToi(ServerPlayer p, JsonObject l) { return l.get("chu").getAsString().equals(p.getStringUUID()); }
	private static String chieu(ServerPlayer p) { return p.level().dimension().identifier().toString(); }
	/** Hộp máy {x1,y1,z1,x2,y2,z2} chứa điểm này (ưu tiên đúng trong hộp, rồi nới le khối); null khi không gần máy nào. */
	static int[] may(List<int[]> ds, int x, int y, int z, int le) {
		for (int noi : new int[] {0, le}) for (int[] h : ds) if (x >= h[0] - noi && x <= h[3] + noi && y >= h[1] - noi && y <= h[4] + noi && z >= h[2] - noi && z <= h[5] + noi) return h;
		return null;
	}
	static String khoaMay(String chieu, int[] h) { return chieu + "|" + h[0] + "," + h[1] + "," + h[2]; }
	static boolean conMay(String khoa, Function<String, List<int[]>> hop) { String c = khoa.substring(0, Math.max(0, khoa.indexOf('|'))); return hop.apply(c).stream().anyMatch(h -> khoaMay(c, h).equals(khoa)); }
	static String phuPham(String ds, long lan) { String[] a = ds.split(","); return a[(int) Math.floorMod(lan, (long) a.length)].strip(); }
	static AABB vungGom(int[] h) { AABB a = new AABB(h[0], h[1], h[2], h[3] + 1, h[4] + 1, h[5] + 1); return AABB.ofSize(a.getCenter(), Math.min(32, a.getXsize()), Math.min(32, a.getYsize()), Math.min(32, a.getZsize())); } // không quét quá 16 khối kể từ tâm
}
