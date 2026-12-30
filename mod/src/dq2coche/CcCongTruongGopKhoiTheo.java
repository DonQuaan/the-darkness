package dq2coche;

import com.google.gson.*;
import dq2coche.CcKhoiPhucNhaSauTonHai.KhoiNha;
import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;

/** Công trường góp khối: chụp một mẫu làm bản vẽ, đăng công trường ở chỗ khác, cả nhóm nạp vật liệu vào kho chung và xem ai góp gì. */
public final class CcCongTruongGopKhoiTheo implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int r = k.nguyen("ban_kinh", 4), cao = k.nguyen("cao", 7), toiDaKhoi = k.nguyen("toi_da_khoi", 300), toiDa = k.nguyen("toi_da_ct", 8), cach = k.nguyen("cach_mau", 12), xa = k.nguyen("xa", 48);
		int moi = k.nguyen("moi_khoi", 8), tran = k.nguyen("tran_gio", 32);
		k.moiNguoi(100, p -> {
			for (var e : new ArrayList<>(KhoiNha.muc(k.soTheGioi(), "ct").entrySet())) {
				JsonObject n = e.getValue().getAsJsonObject();
				if (!KhoiNha.gan(p, n, xa)) continue;
				if (KhoCongTruong.tinh(p.level(), n).values().stream().allMatch(a -> a[1] >= a[0])) KhoCongTruong.xong(k, p.level(), e.getKey(), n, moi, tran);
				else if (KhoiNha.gan(p, n, 16)) KhoCongTruong.chiCho(p, n);
			}
		});
		k.trang("minecraft:scaffolding", (p, man) -> {
			man.them(Khoi.dong("Dựng mẫu (rộng " + (2 * r + 1) + ", cao " + cao + " khối), đứng giữa mẫu mà chụp. Rồi ra chỗ xây, cách mẫu " + cach + " khối trở lên, đứng vào chỗ ứng với chỗ vừa chụp mà đăng. Đốm sáng chỉ ô còn thiếu."));
			man.nut("chup", "Chụp bản vẽ quanh tôi").nut("dang", "Đăng công trường tại đây");
			for (var e : KhoiNha.muc(k.soTheGioi(), "ct").entrySet()) {
				JsonObject n = e.getValue().getAsJsonObject();
				boolean chu = e.getKey().equals(p.getStringUUID()), gan = KhoiNha.gan(p, n, xa);
				Khoi the = Khoi.the("Công trường của " + n.get("ten").getAsString() + " tại " + KhoiNha.so(n, "x") + ", " + KhoiNha.so(n, "z")).mon("minecraft:scaffolding");
				if (gan) the.nut("nap:" + e.getKey(), "Nạp").nut("lay:" + e.getKey(), chu ? "Lấy để xây" : "Rút phần mình");
				man.them(chu ? the.nut("go:" + e.getKey(), "Gỡ") : the);
				if (!gan) continue;
				var t = KhoCongTruong.tinh(p.level(), n);
				int can = t.values().stream().mapToInt(a -> a[0]).sum(), da = t.values().stream().mapToInt(a -> a[1]).sum();
				man.them(Khoi.thanh("Đã đặt " + da + "/" + can + " khối", da / (double) Math.max(1, can)));
				t.entrySet().stream().filter(x -> x.getValue()[1] < x.getValue()[0]).limit(5).forEach(x ->
					man.them(Khoi.muc("Còn thiếu " + (x.getValue()[0] - x.getValue()[1]) + " " + KhoiNha.ten(x.getKey()) + ", kho có " + KhoCongTruong.trongKho(KhoiNha.muc(n, "kho"), x.getKey())).mon(x.getKey())));
				KhoiNha.muc(n, "gop").entrySet().stream().limit(4).forEach(g -> g.getValue().getAsJsonObject().getAsJsonObject("mon").entrySet().stream().limit(3).forEach(x ->
					man.them(Khoi.muc(g.getValue().getAsJsonObject().get("ten").getAsString() + " đã góp " + x.getValue().getAsInt() + " " + KhoiNha.ten(x.getKey())).mon(x.getKey()))));
			}
		}, (p, nut) -> { bam(k, p, nut, r, cao, toiDaKhoi, toiDa, cach, xa); k.moTrang(p); });
	}
	private static void bam(KhungCoChe k, ServerPlayer p, String nut, int r, int cao, int toiDaKhoi, int toiDa, int cach, int xa) {
		if (Guc.dangGuc(p)) { Chu.chat(p, Guc.CHUA_DUNG, ChatFormatting.RED); return; }
		JsonObject tat = KhoiNha.muc(k.soTheGioi(), "ct"), mau = k.nho(p, "mau", JsonObject::new);
		if (nut.equals("chup")) {
			JsonArray ds = new JsonArray();
			KhoiNha.quet(p.level(), p.blockPosition(), r, 0, cao, (d, s) -> {
				if (KhoiNha.gia(s) == 0) return;
				JsonArray mon = new JsonArray(); mon.add(KhoiNha.vatLieu(s)); mon.add(KhoiNha.gia(s)); ds.add(KhoiNha.o(d, mon));
			});
			if (ds.isEmpty() || ds.size() > toiDaKhoi) { Chu.chat(p, ds.isEmpty() ? "Quanh bạn chưa có mẫu nào." : "Mẫu quá lớn, tối đa " + toiDaKhoi + " khối.", ChatFormatting.GRAY); return; }
			KhoiNha.dau(p).entrySet().forEach(e -> mau.add(e.getKey(), e.getValue())); mau.add("ds", ds);
			Chu.chat(p, "Đã chụp bản vẽ " + ds.size() + " khối. Ra chỗ xây rồi đăng công trường.", ChatFormatting.GREEN);
		} else if (nut.equals("dang")) {
			String loi = !mau.has("ds") ? "Hãy chụp bản vẽ trước." : tat.has(p.getStringUUID()) ? "Bạn đang có một công trường, gỡ nó trước đã." : tat.size() >= toiDa ? "Đã đủ số công trường." : KhoiNha.gan(p, mau, cach) ? "Đứng xa mẫu hơn " + cach + " khối rồi đăng." : "";
			if (!loi.isEmpty()) { Chu.chat(p, loi, ChatFormatting.GRAY); return; }
			JsonObject n = KhoiNha.dau(p); n.addProperty("ten", p.getName().getString()); n.add("ds", mau.get("ds").deepCopy());
			// chỉ phần chưa có sẵn mới tính công, để chỗ đã xây rồi hay nạp đi rút lại không đẻ ra thưởng
			JsonObject can = KhoCongTruong.canXay(KhoCongTruong.tinh(p.level(), n));
			if (can.size() == 0) { Chu.chat(p, "Chỗ này đã đúng như bản vẽ rồi, chọn chỗ khác nhé.", ChatFormatting.GRAY); return; }
			n.add("can", can); tat.add(p.getStringUUID(), n); k.ghi();
			String tin = p.getName().getString() + " mở công trường tại " + p.getBlockX() + ", " + p.getBlockZ() + ". Góp vật liệu trong Sổ Thắp Đêm.";
			if (!k.hoi(p, "bao", 1200)) Chu.chat(p, tin, ChatFormatting.GOLD); // gỡ rồi đăng liên tục thì không réo cả server
			else for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) Chu.chat(q, tin, ChatFormatting.GOLD);
		} else if (nut.indexOf(':') > 0 && tat.get(nut.substring(nut.indexOf(':') + 1)) instanceof JsonObject n) {
			String viec = nut.substring(0, nut.indexOf(':')), chu = nut.substring(nut.indexOf(':') + 1), ai = p.getStringUUID();
			if (viec.equals("go") && chu.equals(ai)) { tat.remove(chu); k.ghi(); KhoCongTruong.tra(k, p.level(), n); return; }
			if (!KhoiNha.gan(p, n, xa)) return;
			JsonObject kho = KhoiNha.muc(n, "kho"), gop = KhoiNha.muc(n, "gop");
			int tong = 0;
			boolean laChu = chu.equals(ai);
			JsonObject phan = laChu ? kho : KhoCongTruong.phanCua(kho, ai); // người góp chỉ rút được đồ của chính mình
			for (var e : KhoCongTruong.tinh(p.level(), n).entrySet()) {
				String id = e.getKey(); int thieu = Math.max(0, e.getValue()[0] - e.getValue()[1]);
				int so = viec.equals("lay") ? KhoCongTruong.rut(phan, id, Math.min(KhoiNha.mon(id).getMaxStackSize(), laChu ? thieu : Integer.MAX_VALUE)) : viec.equals("nap") ? KhoiNha.lay(p, id, KhoiNha.canNap(thieu, KhoCongTruong.trongKho(kho, id))) : 0;
				tong += so;
				if (so > 0 && viec.equals("lay")) {
					k.qua(p, id, so);
					if (!laChu && gop.has(ai)) KhoCongTruong.bot(KhoiNha.muc(gop.getAsJsonObject(ai), "mon"), id, so);
				} else if (so > 0) {
					JsonObject o = KhoiNha.muc(kho, ai); o.addProperty(id, KhoiNha.so(o, id) + so);
					KhoCongTruong.ghiCong(gop, KhoiNha.muc(n, "can"), ai, p.getName().getString(), id, so);
				}
			}
			k.ghi();
			Chu.chat(p, tong == 0 ? (viec.equals("lay") ? (laChu ? "Kho chưa có thứ còn thiếu." : "Bạn không còn phần nào trong kho để rút.") : "Túi bạn không có thứ công trường đang thiếu.") : (viec.equals("lay") ? "Đã lấy " : "Đã góp ") + tong + " món.", ChatFormatting.GOLD);
		}
	}

	/** Phần tính và kho của công trường: đếm khối cần, đã đặt, rút và trả vật liệu. */
	static final class KhoCongTruong {
		private KhoCongTruong() {}
		/** Công trường đủ khối: chia thưởng theo phần góp, báo người liên quan, trả đồ còn thừa. */
		static void xong(KhungCoChe k, ServerLevel w, String chu, JsonObject n, int moi, int tran) {
			KhoiNha.muc(k.soTheGioi(), "ct").remove(chu); k.ghi();
			int can = 0;
			for (JsonElement e : n.getAsJsonArray("ds")) can += e.getAsJsonArray().get(3).getAsJsonArray().get(1).getAsInt();
			for (var g : KhoiNha.muc(n, "gop").entrySet()) {
				int thuong = KhoCongTruong.thuong(g.getValue().getAsJsonObject().getAsJsonObject("mon").entrySet().stream().mapToInt(x -> x.getValue().getAsInt()).sum(), can, moi, tran);
				ServerPlayer q = w.getServer().getPlayerList().getPlayer(UUID.fromString(g.getKey()));
				if (q != null) {
					HoSo.congSo(q, k.khoa("xong"), 1); thuong = k.tranGio(q, "xong", thuong, tran);
					Chu.chat(q, "Công trường của " + n.get("ten").getAsString() + " đã hoàn thành. Cảm ơn bạn đã góp sức!", ChatFormatting.GREEN);
				}
				Qua2.trao(w.getServer(), UUID.fromString(g.getKey()), "nl:tro_canh", 1, thuong, k.ten());
			}
			ServerPlayer c = w.getServer().getPlayerList().getPlayer(UUID.fromString(chu));
			if (c != null && !KhoiNha.muc(n, "gop").has(chu)) Chu.chat(c, "Công trường của bạn đã hoàn thành.", ChatFormatting.GREEN);
			KhoCongTruong.tra(k, w, n);
		}
		/** Mỗi vật liệu: {số bản vẽ cần, số đã đặt đúng chỗ}. */
		static Map<String, int[]> tinh(ServerLevel w, JsonObject n) {
			Map<String, int[]> ra = new LinkedHashMap<>();
			for (JsonElement e : n.getAsJsonArray("ds")) {
				JsonArray a = e.getAsJsonArray(), mon = a.get(3).getAsJsonArray();
				int[] t = ra.computeIfAbsent(mon.get(0).getAsString(), x -> new int[2]);
				var b = KhoiNha.cho(n, a);
				t[0] += mon.get(1).getAsInt();
				if (w.isLoaded(b) && mon.get(0).getAsString().equals(KhoiNha.vatLieu(w.getBlockState(b)))) t[1] += Math.min(mon.get(1).getAsInt(), KhoiNha.gia(w.getBlockState(b)));
			}
			return ra;
		}
		/** Đốm sáng ở tối đa 24 ô chưa đúng, lớp dưới trước, chỉ người đứng đó thấy. */
		static void chiCho(ServerPlayer p, JsonObject n) {
			int dem = 0;
			for (JsonElement e : n.getAsJsonArray("ds")) {
				JsonArray a = e.getAsJsonArray();
				var b = KhoiNha.cho(n, a);
				if (!p.level().isLoaded(b) || a.get(3).getAsJsonArray().get(0).getAsString().equals(KhoiNha.vatLieu(p.level().getBlockState(b)))) continue;
				p.level().sendParticles(p, ParticleTypes.END_ROD, false, false, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 1, 0, 0, 0, 0);
				if (++dem == 24) return;
			}
		}
		/** Số còn phải xây của từng vật liệu lúc mở công trường; vật liệu đã đủ sẵn thì không ghi. */
		static JsonObject canXay(Map<String, int[]> t) {
			JsonObject can = new JsonObject();
			t.forEach((id, a) -> { if (a[0] > a[1]) can.addProperty(id, a[0] - a[1]); });
			return can;
		}
		/** Ghi công nạp: tổng công của mọi người cho một vật liệu không vượt số phải xây. */
		static void ghiCong(JsonObject gop, JsonObject can, String ai, String ten, String id, int so) {
			int da = gop.entrySet().stream().mapToInt(g -> KhoiNha.so(KhoiNha.muc(g.getValue().getAsJsonObject(), "mon"), id)).sum();
			int them = Math.min(so, KhoiNha.so(can, id) - da);
			if (them <= 0) return;
			JsonObject toi = KhoiNha.muc(gop, ai), mon = KhoiNha.muc(toi, "mon");
			toi.addProperty("ten", ten);
			mon.addProperty(id, KhoiNha.so(mon, id) + them);
		}
		/** Rút lại đồ đã nạp thì công cũng rút theo. */
		static void bot(JsonObject mon, String id, int so) {
			int con = KhoiNha.so(mon, id) - so;
			if (con > 0) mon.addProperty(id, con); else mon.remove(id);
		}
		/** Phần kho của riêng một người; sửa trên đó là sửa thẳng vào kho. */
		static JsonObject phanCua(JsonObject kho, String ai) {
			JsonObject phan = new JsonObject();
			if (kho.has(ai)) phan.add(ai, kho.get(ai));
			return phan;
		}
		/** Trả phần còn trong kho về đúng người đã góp; người vắng nhận khi vào lại. */
		static void tra(KhungCoChe k, ServerLevel w, JsonObject n) {
			for (var g : KhoiNha.muc(n, "kho").entrySet()) g.getValue().getAsJsonObject().entrySet().forEach(x -> Qua2.trao(w.getServer(), UUID.fromString(g.getKey()), x.getKey(), 1, x.getValue().getAsInt(), k.ten()));
		}
		static int trongKho(JsonObject kho, String id) { return kho.entrySet().stream().mapToInt(e -> KhoiNha.so(e.getValue().getAsJsonObject(), id)).sum(); }
		/** Rút tối đa can món từ kho, lần lượt theo người góp trước; trả số rút được. */
		static int rut(JsonObject kho, String id, int can) {
			int duoc = 0;
			for (var e : kho.entrySet()) {
				JsonObject o = e.getValue().getAsJsonObject();
				int n = Math.max(0, Math.min(can - duoc, KhoiNha.so(o, id)));
				if (n > 0) o.addProperty(id, KhoiNha.so(o, id) - n);
				duoc += n;
			}
			return duoc;
		}
		static int thuong(int gop, int tong, int moi, int tran) { return Math.max(0, Math.min(tran, Math.min(gop, tong) / Math.max(1, moi))); }
	}
}
