package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dqchung.*;
import java.text.Normalizer;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;

/** Trưng bày công trình: /trungbay rồi tên để đăng chỗ đang đứng; khách tới nơi thả dấu, dân làng ở cạnh góp dấu mỗi sáng. Đủ dấu thì thành danh thắng. */
public final class CcTrungBayVaChamCong implements CoChe {
	private KhungCoChe k;
	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		LenhChoi.dang("trungbay", (p, a) -> dang(p, String.join(" ", a)), k::bat);
		k.trang("minecraft:painting", this::ve, (p, nut) -> { if (nut.startsWith("dau:")) thaDau(p, nut.substring(4)); k.moTrang(p); });
		k.moiNguoi(40, this::tham);
		k.ngayMoi((s, ngay) -> s.getPlayerList().getPlayers().forEach(this::langGhe));
	}
	private void tham(ServerPlayer p) {
		String[] truoc = k.nho(p, "o", () -> new String[] {""}); var toi = ds().entrySet().stream().filter(e -> oDay(p, e.getValue().getAsJsonObject())).findFirst().orElse(null);
		if (toi != null) {
			JsonObject o = toi.getValue().getAsJsonObject(); boolean xong = o.get("xong").getAsBoolean();
			if (xong) ((ServerLevel) p.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, so(o, "x") + 0.5, so(o, "y") + 2.5, so(o, "z") + 0.5, 8, 2, 1, 2, 0);
			if (!toi.getKey().equals(truoc[0])) k.nhanh(p, (xong ? "Danh thắng " : "Đang trưng bày: ") + chu(o, "ten") + " của " + chu(o, "chu"), ChatFormatting.GOLD);
		}
		truoc[0] = toi == null ? "" : toi.getKey();
	}
	private void langGhe(ServerPlayer p) {
		JsonObject o = ds().getAsJsonObject(p.getStringUUID());
		if (o == null || o.get("xong").getAsBoolean() || Guc.dangGuc(p) || p.isSpectator() || !oDay(p, o) || p.level().getEntitiesOfClass(Villager.class, new AABB(new BlockPos(so(o, "x"), so(o, "y"), so(o, "z"))).inflate(16)).isEmpty()) return;
		o.addProperty("lang", so(o, "lang") + 1); k.ghi(); Chu.chat(p, "Dân làng đã ghé xem " + chu(o, "ten") + " và để lại một dấu.", ChatFormatting.GREEN);
		xet(p, p.getStringUUID(), o);
	}
	private void dang(ServerPlayer p, String tho) {
		String ai = p.getStringUUID(), ten = tenSach(tho, 24); JsonObject cu = ds().getAsJsonObject(ai);
		if (tho.isBlank()) k.moTrang(p);
		else if (ten.isEmpty()) Chu.chat(p, "Tên công trình dài từ 3 đến 24 ký tự, chỉ gồm chữ, số và khoảng trắng.", ChatFormatting.YELLOW);
		else if (cu == null && ds().size() >= k.nguyen("toi_da", 60)) Chu.chat(p, "Phòng trưng bày đã kín chỗ.", ChatFormatting.YELLOW);
		else {
			boolean giu = cu != null && chu(cu, "chieu").equals(chieu(p)) && gan(p.getX(), p.getY(), p.getZ(), so(cu, "x"), so(cu, "y"), so(cu, "z"), 8); JsonObject o = giu ? cu : new JsonObject(); // dời đi nơi khác thì chấm lại từ đầu
			o.addProperty("ten", ten); o.addProperty("chu", p.getGameProfile().name());
			if (!giu) {
				o.addProperty("chieu", chieu(p)); o.addProperty("x", p.getBlockX()); o.addProperty("y", p.getBlockY()); o.addProperty("z", p.getBlockZ()); o.add("dau", new JsonArray()); o.addProperty("lang", 0); o.addProperty("xong", false);
			}
			ds().add(ai, o); k.ghi();
			Chu.chat(p, "Đã trưng bày " + ten + " tại chỗ bạn đứng. Rủ bạn tới tận nơi rồi mở Sổ Thắp Đêm để thả dấu.", ChatFormatting.GREEN);
		}
	}
	private void thaDau(ServerPlayer p, String chu) {
		JsonObject o = ds().getAsJsonObject(chu); JsonPrimitive ai = new JsonPrimitive(p.getStringUUID());
		if (o == null || chu.equals(ai.getAsString()) || Guc.dangGuc(p) || !oDay(p, o) || o.getAsJsonArray("dau").contains(ai)) return;
		o.getAsJsonArray("dau").add(ai); k.ghi(); if (k.tranGio(p, "tham", 1, k.nguyen("tran_tham", 5)) > 0) k.qua(p, "minecraft:emerald", 1);
		xet(p, chu, o);
	}
	private void xet(ServerPlayer p, String chu, JsonObject o) {
		if (o.get("xong").getAsBoolean() || !du(o.getAsJsonArray("dau").size(), so(o, "lang"), k.nguyen("can", 3))) return;
		o.addProperty("xong", true); k.ghi(); var s = p.level().getServer();
		for (ServerPlayer q : s.getPlayerList().getPlayers()) Chu.chat(q, "Công trình " + chu(o, "ten") + " của " + chu(o, "chu") + " đã thành danh thắng.", ChatFormatting.GOLD);
		if (!k.soTheGioi().has("nhan")) k.soTheGioi().add("nhan", new JsonArray()); if (k.soTheGioi().getAsJsonArray("nhan").contains(new JsonPrimitive(chu))) return; k.soTheGioi().getAsJsonArray("nhan").add(chu); // đồ trang trí mỗi người một lần
		for (String mon : k.chu("phuc", "minecraft:lantern").split(",")) Qua2.trao(s, UUID.fromString(chu), mon.strip(), 1, k.nguyen("so_phuc", 12), k.ten());
	}
	private void ve(ServerPlayer p, Man man) {
		String ai = p.getStringUUID(); int can = k.nguyen("can", 3);
		man.them(Khoi.dong("Gõ /trungbay rồi tên để đăng chỗ đang đứng. Công trình cần " + can + " dấu: bạn bè tới tận nơi thả, hoặc dân làng ở cạnh góp một dấu mỗi sáng khi bạn có mặt."));
		ds().entrySet().stream().sorted(Comparator.comparingInt((Map.Entry<String, JsonElement> e) -> e.getKey().equals(ai) ? 0 : oDay(p, e.getValue().getAsJsonObject()) ? 1 : 2)).limit(20).forEach(e -> {
			JsonObject o = e.getValue().getAsJsonObject();
			Khoi muc = Khoi.muc(chu(o, "ten") + " của " + chu(o, "chu") + ", x " + so(o, "x") + " z " + so(o, "z") + (chu(o, "chieu").equals(chieu(p)) ? "" : " (ở chiều khác)") + ": " + (o.get("xong").getAsBoolean() ? "danh thắng" : o.getAsJsonArray("dau").size() + Math.min(can, so(o, "lang")) + "/" + can + " dấu")).mon("minecraft:painting");
			if (!e.getKey().equals(ai) && oDay(p, o) && !o.getAsJsonArray("dau").contains(new JsonPrimitive(ai))) muc.nut("dau:" + e.getKey(), "Thả dấu");
			man.them(muc);
		});
	}
	private boolean oDay(ServerPlayer p, JsonObject o) { return chu(o, "chieu").equals(chieu(p)) && gan(p.getX(), p.getY(), p.getZ(), so(o, "x"), so(o, "y"), so(o, "z"), k.so("ban_kinh", 24)); }
	private JsonObject ds() { if (!k.soTheGioi().has("ds")) k.soTheGioi().add("ds", new JsonObject()); return k.soTheGioi().getAsJsonObject("ds"); }
	private static String chu(JsonObject o, String ten) { return o.get(ten).getAsString(); }
	private static int so(JsonObject o, String ten) { return o.get(ten).getAsInt(); }
	private static String chieu(ServerPlayer p) { return p.level().dimension().identifier().toString(); }
	static String tenSach(String s, int dai) { // rỗng khi tên không dùng được
		String t = s == null ? "" : Normalizer.normalize(s, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
		return t.length() >= 3 && t.length() <= dai && t.matches("[\\p{L}\\p{N} '.\\-]+") ? t : "";
	}
	static boolean du(int khach, int lang, int can) { return khach + Math.min(lang, can) >= can; } // dấu dân làng nhiều nhất bằng mức cần
	static boolean gan(double x, double y, double z, double a, double b, double c, double r) { return (x - a) * (x - a) + (y - b) * (y - b) + (z - c) * (z - c) <= r * r; }
}
