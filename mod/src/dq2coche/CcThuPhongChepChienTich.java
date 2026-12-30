package dq2coche;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.Kho2;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Thư phòng: cạnh bục đọc sách, chép sách về boss đã hạ rồi đọc trước trận. Lại gần đúng boss ấy thì lời gợi ý trong sách hiện lại trong khung chat. */
public final class CcThuPhongChepChienTich implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		String doc = Mon2.khoa(k.khoa("doc"));
		k.moiNguoi(40, p -> {
			String ma = HoSo.docChu(p, doc);
			if (ma.isEmpty() || !(Kho2.mot("boss", ma) instanceof JsonObject b) || p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), x -> x.isAlive() && x.entityTags().contains("dqboss." + ma)).isEmpty()) return;
			List<String> y = LuatSach.goiY(b);
			if (!y.isEmpty() && k.hoi(p, "goi_y", k.nguyen("giay", 30) * 20)) Chu.chat(p, "Sách ghi: " + y.get(k.nho(p, "lan", () -> new int[1])[0]++ % y.size()), ChatFormatting.GOLD); // câu dài, thanh đồ sẽ cắt mất chữ
		});
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> duCong.forEach(id -> {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null && ma.equals(HoSo.docChu(p, doc))) HoSo.ghiChu(p, doc, "");
		}));
		k.trang("minecraft:lectern", (p, m) -> ve(k, p, m), (p, nut) -> {
			String[] x = nut.split(":");
			if (x.length != 2 || !p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return;
			if (x[0].equals("tu")) k.nho(p, "tu", () -> new int[1])[0] = Integer.parseInt(x[1]);
			else if (!coBuc(p, k.nguyen("gan_buc", 4))) k.nhanh(p, "Phải đứng cạnh bục đọc sách mới chép và đọc được.", ChatFormatting.YELLOW);
			else if (x[0].equals("chep")) chep(k, p, x[1]);
			else if (x[0].equals("doc") && daChep(k, p, x[1])) {
				HoSo.ghiChu(p, doc, x[1]);
				Chu.chat(p, "Đã đọc xong. Gặp lại boss này, lời trong sách sẽ hiện lại trong khung chat.", ChatFormatting.GOLD);
			}
			k.moTrang(p);
		});
	}

	private void ve(KhungCoChe k, ServerPlayer p, Man m) {
		m.them(Khoi.the("Đứng cạnh bục đọc sách để chép sách về boss bạn từng hạ (1 tờ giấy, 1 túi mực), rồi đọc trước trận để nhớ cách phá. Cứ đủ " + k.nguyen("moc", 5) + " cuốn thì được Tro Canh.").mon("minecraft:writable_book").mau("aqua"));
		List<JsonObject> ds = Kho2.tatCa("boss").values().stream().filter(b -> daHa(p, b)).toList();
		if (ds.isEmpty()) m.them(Khoi.dong("Chưa có gì để chép. Hạ một boss của Miền Thắp Đêm rồi quay lại."));
		String dang = HoSo.docChu(p, Mon2.khoa(k.khoa("doc")));
		int tu = Math.clamp(k.nho(p, "tu", () -> new int[1])[0], 0, Math.max(0, ds.size() - 1));
		for (JsonObject b : ds.subList(tu, Math.min(ds.size(), tu + 8))) {
			String ma = Json2.chu(b, "ma", "");
			boolean roi = daChep(k, p, ma);
			m.them(Khoi.muc(Json2.chu(b, "ten", ma) + (roi ? ": đã chép" : ": chưa chép")).mon(roi ? "minecraft:written_book" : "minecraft:paper").nut((roi ? "doc:" : "chep:") + ma, roi ? "Đọc" : "Chép"));
			if (ma.equals(dang)) LuatSach.goiY(b).forEach(y -> m.them(Khoi.dong(y).mau("gold")));
		}
		if (tu > 0) m.nut("tu:" + Math.max(0, tu - 8), "Trang trước");
		if (tu + 8 < ds.size()) m.nut("tu:" + (tu + 8), "Trang sau");
	}

	private void chep(KhungCoChe k, ServerPlayer p, String ma) {
		if (!(Kho2.mot("boss", ma) instanceof JsonObject b) || !daHa(p, b) || daChep(k, p, ma)) return;
		int giay = oMon(p, Items.PAPER), muc = oMon(p, Items.INK_SAC);
		if (giay < 0 || muc < 0) {
			k.nhanh(p, "Cần một tờ giấy và một túi mực trong túi.", ChatFormatting.YELLOW);
			return;
		}
		p.getInventory().removeItem(giay, 1);
		p.getInventory().removeItem(muc, 1);
		HoSo.ghiSo(p, Mon2.khoa(k.khoa("chep." + ma)), 1);
		long so = HoSo.congSo(p, Mon2.khoa(k.khoa("so")), 1);
		Chu.chat(p, "Đã chép xong sách về " + Json2.chu(b, "ten", ma) + ". Thư phòng có " + so + " cuốn.", ChatFormatting.GREEN);
		if (LuatSach.datMoc(so, k.nguyen("moc", 5))) k.qua(p, "nl:tro_canh", k.nguyen("tro", 10));
	}

	private static boolean daChep(KhungCoChe k, ServerPlayer p, String ma) {
		return HoSo.docSo(p, Mon2.khoa(k.khoa("chep." + ma))) > 0;
	}

	private static boolean daHa(ServerPlayer p, JsonObject b) {
		return !Json2.co(b, "nhap", false) && HoSo.docSo(p, Mon2.khoa("boss2." + Json2.chu(b, "ma", ""))) > 0;
	}

	private static int oMon(ServerPlayer p, Item mon) {
		for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(mon)) return i;
		return -1;
	}

	private static boolean coBuc(ServerPlayer p, int r) {
		BlockPos o = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-r, -2, -r), o.offset(r, 2, r))) if (p.level().getBlockState(q).is(Blocks.LECTERN)) return true;
		return false;
	}
}

/** Phần tính của thư phòng, không đụng game. */
final class LuatSach {
	/** Các câu chỉ cách phá của một boss: lời của từng cách phá rồi tới mẹo, bỏ câu trùng. */
	static List<String> goiY(JsonObject boss) {
		List<String> ra = new ArrayList<>();
		if (boss.has("cach_pha") && boss.get("cach_pha").isJsonArray()) for (JsonElement e : boss.getAsJsonArray("cach_pha")) {
			String loi = Json2.chu(e.getAsJsonObject(), "loi", "");
			if (!loi.isEmpty() && !ra.contains(loi)) ra.add(loi);
		}
		String meo = Json2.chu(boss, "meo", "");
		if (!meo.isEmpty() && !ra.contains(meo)) ra.add(meo);
		return ra;
	}

	/** Vừa tròn một mốc sách. Mỗi boss chỉ chép một lần nên mỗi mốc chỉ tới một lần. */
	static boolean datMoc(long soSach, int moc) {
		return moc > 0 && soSach > 0 && soSach % moc == 0;
	}
}
