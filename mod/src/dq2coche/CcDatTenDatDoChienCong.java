package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dqchung.*;
import java.text.Normalizer;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Đặt tên đất do chiến công: hạ boss, hạ chúa vùng hoặc đóng khe nứt ở nơi chưa có tên thì được quyền đặt tên; ai bước vào sẽ thấy tên ấy.
 * Sổ thế giới: "ten" là các nơi đã đặt, "cho" là các nơi đang đợi tên. Quyền không hết hạn.
 */
public final class CcDatTenDatDoChienCong implements CoChe {
	private static final String[] DAU = {"Đồi", "Ải", "Bãi", "Thung Lũng", "Ghềnh"}, DUOI = {"Tàn Lửa", "Bình Minh", "Chiến Công", "Sương Sớm", "Đuốc Đỏ", "Gió Ngàn"};
	private KhungCoChe k;
	private double banKinh;
	private int tran, daiNhat;

	/** Tên đã làm sạch để hiện cho mọi người, rỗng khi không dùng được (ngắn, dài, không có chữ cái, hoặc có ký tự lạ). */
	static String lamSach(String s, int toiDa) {
		String t = s == null ? "" : Normalizer.normalize(s, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
		return t.length() >= 3 && t.length() <= toiDa && t.matches("[\\p{L}\\p{N} '.\\-]+") && t.matches(".*\\p{L}.*") ? t : "";
	}

	/** Nơi đầu tiên cùng chiều nằm trong bán kính r quanh (x, z), hoặc null. */
	static JsonObject tim(JsonArray ds, String chieu, double x, double z, double r) {
		for (JsonElement e : ds) {
			JsonObject o = e.getAsJsonObject();
			if (o.get("chieu").getAsString().equals(chieu) && Math.hypot(o.get("x").getAsDouble() - x, o.get("z").getAsDouble() - z) <= r) return o;
		}
		return null;
	}

	/** Ba tên gợi ý (i từ 0 tới 2) cho nơi số id. */
	static String goiY(int id, int i) { return DAU[Math.floorMod(id + i, DAU.length)] + " " + DUOI[Math.floorMod(id * 7 + i, DUOI.length)]; }

	/** Một nơi đang đợi tên; ai: UUID những người được quyền đặt. */
	static JsonObject noiCho(int id, String chieu, int x, int z, String vung, List<String> ai) { return new Gson().toJsonTree(Map.of("id", id, "chieu", chieu, "x", x, "z", z, "vung", vung, "ai", ai)).getAsJsonObject(); }

	/** Thêm người góp công vào nơi đang đợi tên; trả những người trước đó chưa có quyền. */
	static List<String> themQuyen(JsonObject noi, List<String> ai) {
		JsonArray co = noi.getAsJsonArray("ai");
		List<String> moi = ai.stream().filter(u -> !co.contains(new JsonPrimitive(u))).toList();
		moi.forEach(co::add);
		return moi;
	}

	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		banKinh = k.so("ban_kinh", 64);
		tran = k.nguyen("tran_gio", 3);
		daiNhat = k.nguyen("dai_nhat", 24);
		String khoaKhe = k.chu("khoa_khe", "cc.khe_nut_bong_toi.dong");
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			List<ServerPlayer> ds = duCong.stream().map(s.getPlayerList()::getPlayer).filter(Objects::nonNull).toList();
			var cho = trongRaid || ds.isEmpty() ? null : CcVetTichSauTran.choHa(ds);
			if (cho == null) return;
			// người đã bỏ về từ trước không có mặt ở nơi vừa thắng thì không đặt tên nơi ấy
			List<ServerPlayer> gan = ds.stream().filter(q -> q.level() == cho.w() && q.blockPosition().closerThan(cho.o(), 128)).toList();
			if (!gan.isEmpty()) capQuyen(gan, cho.w(), cho.o());
		});
		String theChua = k.chu("the_chua", "dq2.chuavung"); // thẻ con chúa vùng mang trên mình, người đứng gần cùng được quyền
		k.haQuai((p, e, nguon) -> {
			if (e.entityTags().contains(theChua)) capQuyen(((ServerLevel) p.level()).players().stream().filter(q -> q == p || q.distanceToSqr(e) <= 1024).toList(), (ServerLevel) e.level(), e.blockPosition());
		});
		k.moiNguoi(40, p -> {
			long khe = HoSo.docSo(p, khoaKhe); // số khe người này đã dập, hệ khe nứt ghi; chưa có hệ ấy thì luôn 0
			long[] cu = k.nho(p, "khe", () -> new long[] {khe});
			if (khe > cu[0]) capQuyen(List.of(p), p.level(), p.blockPosition());
			cu[0] = khe;
			JsonObject noi = tim(mang("ten"), chieu(p), p.getX(), p.getZ(), banKinh);
			String ten = noi == null ? "" : noi.get("ten").getAsString();
			String[] truoc = k.nho(p, "noi", () -> new String[] {""});
			if (!ten.isEmpty() && !ten.equals(truoc[0])) k.nhanh(p, "Bạn bước vào " + ten, ChatFormatting.GOLD);
			truoc[0] = ten;
		});
		LenhChoi.dang("datten", (p, a) -> datTen(p, 0, String.join(" ", a)), k::bat);
		k.trang("minecraft:name_tag", this::ve, (p, nut) -> {
			if (nut.matches("g:\\d{1,9}:[0-2]")) {
				String[] x = nut.split(":");
				datTen(p, Integer.parseInt(x[1]), goiY(Integer.parseInt(x[1]), Integer.parseInt(x[2])));
			}
			k.moTrang(p);
		});
	}

	private void ve(ServerPlayer p, Man man) {
		man.them(Khoi.dong("Hạ boss, chúa vùng hay đóng khe nứt ở nơi chưa có tên thì được đặt tên. Chọn gợi ý, hoặc gõ /datten rồi tên bạn muốn."));
		mang("cho").asList().stream().map(JsonElement::getAsJsonObject).filter(o -> coQuyen(o, p)).limit(3).forEach(o -> {
			int id = o.get("id").getAsInt();
			Khoi the = Khoi.the("Đang đợi tên: " + toaDo(o) + " (" + Vung.ten(o.get("vung").getAsString()) + ")").mau("gold");
			for (int i = 0; i < 3; i++) the.nut("g:" + id + ":" + i, goiY(id, i));
			man.them(the);
		});
		JsonArray ten = mang("ten");
		for (int i = ten.size() - 1; i >= Math.max(0, ten.size() - 20); i--) {
			JsonObject o = ten.get(i).getAsJsonObject();
			man.them(Khoi.muc(o.get("ten").getAsString() + ", " + toaDo(o) + " (do " + o.get("ai").getAsString() + " đặt)").mon("minecraft:map"));
		}
	}

	/** Cho những người này quyền đặt tên nơi o của chiều w. */
	private void capQuyen(List<ServerPlayer> ds, ServerLevel w, BlockPos o) {
		String chieu = w.dimension().identifier().toString();
		if (chieu.equals("thapdem:san") || tim(mang("ten"), chieu, o.getX(), o.getZ(), banKinh * 2) != null) return;
		JsonArray cho = mang("cho");
		List<String> ai = ds.stream().map(q -> q.getUUID().toString()).toList();
		JsonObject noi = tim(cho, chieu, o.getX(), o.getZ(), banKinh * 2);
		if (noi == null) {
			if (cho.size() >= 40 || mang("ten").size() >= 200 || k.tranGio(ds.getFirst(), "dat", 1, tran) == 0) return;
			JsonObject so = k.soTheGioi();
			int id = so.has("id") ? so.get("id").getAsInt() + 1 : 1;
			so.addProperty("id", id);
			noi = noiCho(id, chieu, o.getX(), o.getZ(), Vung.cua(w, o), new ArrayList<>());
			cho.add(noi);
		}
		// đóng khe nứt báo từng người một, nên người tới sau vào chung nơi đang đợi tên
		List<String> moi = themQuyen(noi, ai);
		if (moi.isEmpty()) return;
		k.ghi();
		for (ServerPlayer q : ds) if (moi.contains(q.getUUID().toString())) Chu.chat(q, "Nơi này chưa có tên. Mở Sổ Thắp Đêm hoặc gõ /datten rồi tên bạn muốn để đặt.", ChatFormatting.GOLD);
	}

	/** id 0: nơi đợi lâu nhất mà người này có quyền. */
	private void datTen(ServerPlayer p, int id, String tho) {
		JsonArray cho = mang("cho"), ds = mang("ten");
		JsonObject o = cho.asList().stream().map(JsonElement::getAsJsonObject).filter(x -> coQuyen(x, p) && (id == 0 || x.get("id").getAsInt() == id)).findFirst().orElse(null);
		String ten = lamSach(tho, daiNhat);
		if (o == null) Chu.chat(p, "Bạn chưa có nơi nào đang đợi đặt tên.", ChatFormatting.YELLOW);
		else if (ten.isEmpty()) Chu.chat(p, "Tên dài từ 3 đến " + daiNhat + " ký tự, có chữ cái, không dùng ký hiệu lạ.", ChatFormatting.YELLOW);
		else if (ds.asList().stream().anyMatch(e -> e.getAsJsonObject().get("ten").getAsString().equalsIgnoreCase(ten))) Chu.chat(p, "Đã có nơi mang tên ấy, chọn tên khác nhé.", ChatFormatting.YELLOW);
		else {
			cho.remove(o);
			o.addProperty("ten", ten);
			o.addProperty("ai", p.getGameProfile().name());
			ds.add(o);
			k.ghi();
			for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) Chu.chat(q, p.getGameProfile().name() + " đặt tên vùng đất: " + ten, ChatFormatting.GOLD);
		}
	}

	private JsonArray mang(String ten) {
		if (!k.soTheGioi().has(ten)) k.soTheGioi().add(ten, new JsonArray());
		return k.soTheGioi().getAsJsonArray(ten);
	}

	private static boolean coQuyen(JsonObject o, ServerPlayer p) { return o.getAsJsonArray("ai").contains(new JsonPrimitive(p.getUUID().toString())); }
	private static String chieu(ServerPlayer p) { return p.level().dimension().identifier().toString(); }
	private static String toaDo(JsonObject o) { return "x " + o.get("x").getAsInt() + ", z " + o.get("z").getAsInt(); }
}
