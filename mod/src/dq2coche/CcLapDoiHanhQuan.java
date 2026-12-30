package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;

/** Đội hành quân: mời nhau vào đội, xem máu, vai, trạng thái, hướng của nhau, chia công khi hạ quái gần nhau. Đội lưu trong sổ, vắng không mất. */
public final class CcLapDoiHanhQuan implements CoChe {
	private static final String[] HUONG = {"Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc", "Bắc", "Đông Bắc"};
	private static final Map<String, String> BENH = Map.of("poison", "trúng độc", "wither", "héo mòn", "slowness", "bị chậm", "weakness", "yếu đi", "blindness", "bị mù", "darkness", "tối mắt", "levitation", "lơ lửng", "hunger", "đói lả");
	private static final Map<UUID, Map.Entry<UUID, Integer>> MOI = new HashMap<>(); // người được mời: ai mời và hạn (tick)
	private KhungCoChe k;
	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		k.dongServer(MOI::clear); k.ra(p -> MOI.remove(p.getUUID()));
		LenhChoi.dang("doi", (p, a) -> {
			if (a.length == 0) k.moTrang(p); else if (a[0].equals("nhan")) nhan(p); else if (a[0].equals("roi")) roiDoi(p);
			else if (a[0].equals("moi") && a.length == 2) moi(p, p.level().getServer().getPlayerList().getPlayerByName(a[1])); else Chu.chat(p, "Dùng: /doi, /doi moi <tên>, /doi nhan, /doi roi", ChatFormatting.YELLOW);
		}, k::bat);
		k.trang("minecraft:white_banner", this::ve, (p, nut) -> { if (nut.equals("nhan")) nhan(p); else if (nut.equals("roi")) roiDoi(p); else if (nut.startsWith("moi:")) moi(p, ai(p).stream().filter(q -> q.getStringUUID().equals(nut.substring(4))).findFirst().orElse(null)); k.moTrang(p); });
		k.moiNguoi(40, p -> ban(p).stream().filter(q -> q.level() == p.level() && q.isAlive() && !q.isSpectator() && (Guc.dangGuc(q) || nguy(q.getHealth(), q.getMaxHealth(), k.so("nguy", 0.3)))).findFirst()
			.ifPresent(q -> k.nhanh(p, q.getGameProfile().name() + (Guc.dangGuc(q) ? " đã gục, " : " sắp gục, ") + cach(p, q), ChatFormatting.RED)));
		k.haQuai((p, e, nguon) -> {
			double xa = k.so("xa_cong", 32); if (!CcXuongGiaCongTheoGio.laDich(e)) return;
			List<ServerPlayer> gan = new ArrayList<>(ban(p).stream().filter(q -> q.level() == e.level() && q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q) && q.distanceToSqr(e) <= xa * xa).toList());
			if (gan.isEmpty()) return; if (!Guc.dangGuc(p)) gan.add(p);
			for (ServerPlayer q : gan) {
				if (++k.<int[]>nho(q, "cong", () -> new int[1])[0] < k.nguyen("moc_cong", 10)) continue;
				k.quen(q, "cong"); if (k.tranGio(q, "cong", 1, k.nguyen("tran_gio", 4)) > 0) k.qua(q, "minecraft:emerald", k.nguyen("so_qua", 2));
			}
		});
	}
	private void moi(ServerPlayer p, ServerPlayer q) {
		String d = doiCua(ds(), p.getStringUUID()); int toiDa = k.nguyen("toi_da", 5), han = k.nguyen("han_moi", 2400);
		if (q == null || q == p) Chu.chat(p, "Không thấy người ấy đang chơi.", ChatFormatting.YELLOW);
		else if (doiCua(ds(), q.getStringUUID()) != null) Chu.chat(p, d != null && d.equals(doiCua(ds(), q.getStringUUID())) ? "Người ấy đã ở trong đội của bạn." : "Người ấy đang ở trong một đội khác.", ChatFormatting.YELLOW);
		else if (d != null && ds().getAsJsonArray(d).size() >= toiDa) Chu.chat(p, "Đội đã đủ " + toiDa + " người.", ChatFormatting.YELLOW);
		else if (k.hoi(p, "moi", 100)) {
			MOI.put(q.getUUID(), Map.entry(p.getUUID(), Nhip2.tick() + han)); Chu.chat(p, "Đã mời " + q.getGameProfile().name() + " vào đội.", ChatFormatting.GREEN);
			Chu.chat(q, p.getGameProfile().name() + " mời bạn vào đội. Gõ /doi nhan trong " + han / 20 + " giây để vào.", ChatFormatting.GOLD);
		} else Chu.chat(p, "Đợi vài giây rồi hãy mời tiếp.", ChatFormatting.YELLOW);
	}
	private void nhan(ServerPlayer p) {
		if (doiCua(ds(), p.getStringUUID()) != null) { Chu.chat(p, "Bạn đang ở trong một đội. Gõ /doi roi trước đã.", ChatFormatting.YELLOW); return; }
		var m = MOI.remove(p.getUUID()); ServerPlayer chu = m == null || m.getValue() < Nhip2.tick() ? null : p.level().getServer().getPlayerList().getPlayer(m.getKey());
		if (chu == null) Chu.chat(p, "Không có lời mời nào còn hiệu lực.", ChatFormatting.YELLOW);
		else if (!vao(ds(), chu.getStringUUID(), p.getStringUUID(), k.nguyen("toi_da", 5))) Chu.chat(p, "Đội ấy vừa đủ người, không còn chỗ.", ChatFormatting.YELLOW);
		else {
			k.ghi(); Chu.chat(p, "Bạn đã vào đội. Hạ quái gần nhau để chia công.", ChatFormatting.GREEN); Chu.chat(chu, p.getGameProfile().name() + " đã vào đội.", ChatFormatting.GREEN);
		}
	}
	private void roiDoi(ServerPlayer p) { roi(ds(), p.getStringUUID()); k.ghi(); Chu.chat(p, "Bạn không còn ở trong đội nào.", ChatFormatting.GRAY); }
	private void ve(ServerPlayer p, Man man) {
		man.them(Khoi.dong("Đội tối đa " + k.nguyen("toi_da", 5) + " người. Cứ " + k.nguyen("moc_cong", 10) + " con quái hạ khi có đồng đội trong " + k.nguyen("xa_cong", 32) + " khối thì mỗi người được ngọc lục bảo, tối đa " + k.nguyen("tran_gio", 4) + " lần mỗi giờ chơi."));
		for (ServerPlayer q : ban(p)) man.them(Khoi.muc(dong(q) + ", " + (q.level() == p.level() ? cach(p, q) : "ở chiều khác")).mon("minecraft:player_head"));
		var m = MOI.get(p.getUUID()); String d = doiCua(ds(), p.getStringUUID()); if (m != null && m.getValue() >= Nhip2.tick()) man.them(Khoi.the("Bạn đang có một lời mời vào đội").nut("nhan", "Vào đội"));
		ai(p).stream().filter(q -> q != p && doiCua(ds(), q.getStringUUID()) == null).limit(8).forEach(q -> man.them(Khoi.muc(q.getGameProfile().name() + " chưa có đội").mon("minecraft:paper").nut("moi:" + q.getStringUUID(), "Mời")));
		if (d != null) man.them(Khoi.dong("Đội có " + ds().getAsJsonArray(d).size() + " người, người vắng vẫn giữ chỗ.")).nut("roi", "Rời đội");
	}
	private String dong(ServerPlayer q) {
		var vai = Kho2.mot("vai", Noi.vai.vai(q)); 
		List<String> tt = new ArrayList<>(q.getActiveEffects().stream().map(e -> BENH.get(BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect().value()).getPath())).filter(Objects::nonNull).toList());
		if (q.isOnFire()) tt.add("đang cháy"); if (Guc.dangGuc(q)) tt.add("đã gục");
		return q.getGameProfile().name() + ": " + (int) Math.ceil(q.getHealth()) + "/" + (int) q.getMaxHealth() + " máu, " + (vai == null ? "chưa nhập vai" : Json2.chu(vai, "ten", "")) + (tt.isEmpty() ? "" : ", " + String.join(", ", tt));
	}
	private List<ServerPlayer> ai(ServerPlayer p) { return p.level().getServer().getPlayerList().getPlayers(); }
	private List<ServerPlayer> ban(ServerPlayer p) { String d = doiCua(ds(), p.getStringUUID()); return d == null ? List.of() : ai(p).stream().filter(q -> q != p && d.equals(doiCua(ds(), q.getStringUUID()))).toList(); }
	private static String cach(ServerPlayer p, ServerPlayer q) { return (int) p.distanceTo(q) + " khối về hướng " + huong(q.getX() - p.getX(), q.getZ() - p.getZ()); }
	private JsonObject ds() { if (!k.soTheGioi().has("doi")) k.soTheGioi().add("doi", new JsonObject()); return k.soTheGioi().getAsJsonObject("doi"); }
	static String doiCua(JsonObject ds, String ai) { return ds.entrySet().stream().filter(e -> e.getValue().getAsJsonArray().contains(new JsonPrimitive(ai))).map(Map.Entry::getKey).findFirst().orElse(null); }
	static boolean vao(JsonObject ds, String chu, String khach, int toiDa) {
		String d = doiCua(ds, chu);
		if (chu.equals(khach) || doiCua(ds, khach) != null || (d == null ? 1 : ds.getAsJsonArray(d).size()) >= toiDa) return false;
		if (d == null) { JsonArray moi = new JsonArray(); moi.add(d = chu); ds.add(d, moi); } ds.getAsJsonArray(d).add(khach); return true;
	}
	static void roi(JsonObject ds, String ai) { // còn một người thì đội giải tán
		String d = doiCua(ds, ai); if (d == null) return;
		JsonArray a = ds.getAsJsonArray(d); a.remove(new JsonPrimitive(ai)); ds.remove(d); if (a.size() >= 2) ds.add(a.get(0).getAsString(), a);
	}
	static String huong(double dx, double dz) { return HUONG[Math.floorMod(Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]; }
	static boolean nguy(double mau, double toiDa, double nguong) { return mau <= toiDa * nguong; }
}
