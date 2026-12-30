package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqboss.BossApi;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;

/** Chiến tích hội trên bia. Sổ thế giới: tang, tang_ten; boss {mã: {giay, ten}}; do {"uuid>uuid": số đòn}; ten {uuid: tên}. */
public final class CcChienTichHoiTrenBia implements CoChe {
	private record Tran(LivingEntity boss, int dau, int cuoi) {}

	private final Map<UUID, Tran> dang = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int thuong = k.nguyen("thuong", 4), tran = k.nguyen("tran_gio", 16), tranDo = k.nguyen("tran_do", 60);
		double gan = k.so("gan", 6);
		k.dongServer(dang::clear);
		LopDon.nghe((d, st) -> { // bấm giờ từ đòn đầu lên boss đầy máu; không được ném lỗi ra ngoài đòn đánh
			try {
				if (!k.bat() || Luat.maBoss(d.doi().entityTags()).isEmpty()) return;
				Tran cu = dang.get(d.doi().getUUID());
				int dau = d.nguoi().isCreative() ? Luat.KHONG : Luat.batDau(cu == null ? null : cu.dau, Nhip2.tick(), d.doi().getHealth() / d.doi().getMaxHealth());
				dang.put(d.doi().getUUID(), new Tran(d.doi(), dau, Nhip2.tick()));
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] bam gio boss loi", e);
			}
		});
		// chỉ bỏ con đã biến mất: boss còn đứng đó thì đồng hồ vẫn chạy, ngưng đánh không làm nó đếm lại
		k.moiNhip(100, s -> dang.values().removeIf(t -> t.boss.isRemoved() && Nhip2.tick() - t.cuoi > 1200));
		k.biDanh((p, e, s, st) -> {
			List<ServerPlayer> ban = p.level().players().stream().filter(q -> q != p && q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q) && q.distanceToSqr(p) <= gan * gan).toList();
			int i = Luat.nguoiDuocDo(p.getHealth() / p.getMaxHealth(), ban.stream().mapToDouble(q -> q.getHealth() / q.getMaxHealth()).toArray());
			if (i < 0 || Guc.dangGuc(p) || !k.hoi(p, "do", 20) || k.tranGio(p, "do", 1, tranDo) == 0) return;
			JsonObject cap = con(k.soTheGioi(), "do");
			String khoa = p.getUUID() + ">" + ban.get(i).getUUID();
			cap.addProperty(khoa, Json2.nguyen(cap, khoa, 0) + 1);
			for (ServerPlayer q : List.of(p, ban.get(i))) con(k.soTheGioi(), "ten").addProperty(q.getUUID().toString(), q.getGameProfile().name());
			k.ghi();
		});
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			Tran x = dang.values().stream().filter(t -> t.boss.isDeadOrDying() && Luat.maBoss(t.boss.entityTags()).equals(ma)).max(Comparator.comparingInt(Tran::cuoi)).orElse(null);
			if (x == null) return;
			dang.remove(x.boss.getUUID());
			if (trongRaid || x.dau == Luat.KHONG) return; // trận raid, trận phụ chỉnh máu boss nên không so giờ được
			List<ServerPlayer> ds = duCong.stream().map(u -> s.getPlayerList().getPlayer(u)).filter(q -> q != null).toList();
			int giay = Math.max(1, (Nhip2.tick() - x.dau) / 20);
			JsonObject so = con(k.soTheGioi(), "boss");
			int cu = so.has(ma) ? Json2.nguyen(so.getAsJsonObject(ma), "giay", 0) : 0;
			if (ds.isEmpty() || !Luat.nhanhHon(giay, cu)) return;
			con(so, ma).addProperty("giay", giay);
			con(so, ma).addProperty("ten", Luat.ke(ds.stream().map(q -> q.getGameProfile().name()).toList()));
			k.ghi();
			if (cu > 0) ds.forEach(p -> thuongKyLuc(k, p, thuong, tran)); // lần đầu chỉ ghi bảng, phá kỷ lục mới có thưởng
			bao(s, "Bia vừa khắc thời gian nhanh nhất hạ " + Bia.tenBoss(ma) + ": " + Luat.thoiGian(giay) + ".");
		});
		k.moiNguoi(200, p -> {
			long tang = HoSo.docSo(p, "raid2.tang");
			int cu = Json2.nguyen(k.soTheGioi(), "tang", 0);
			if (tang <= cu) return;
			k.soTheGioi().addProperty("tang", tang);
			k.soTheGioi().addProperty("tang_ten", p.getGameProfile().name());
			k.ghi();
			if (cu > 0) thuongKyLuc(k, p, thuong, tran);
			bao(p.level().getServer(), "Bia vừa khắc kỷ lục tầng raid " + tang + " của " + p.getGameProfile().name() + ".");
		});
		k.dungKhoi((p, tay, hit) -> {
			if (tay != InteractionHand.MAIN_HAND || !p.isCrouching() || !p.getMainHandItem().isEmpty() || !p.level().getBlockState(hit.getBlockPos()).is(Blocks.CHISELED_TUFF)) return InteractionResult.PASS;
			k.moTrang(p);
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:chiseled_tuff", (p, m) -> Bia.ve(k, m), (p, nut) -> {});
	}

	private static void thuongKyLuc(KhungCoChe k, ServerPlayer p, int thuong, int tran) {
		int duoc = k.tranGio(p, "ky", thuong, tran);
		if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
	}

	private static void bao(MinecraftServer s, String chu) {
		for (ServerPlayer q : s.getPlayerList().getPlayers()) Chu.chat(q, chu, ChatFormatting.GOLD);
	}

	private static JsonObject con(JsonObject o, String k) {
		if (!o.has(k)) o.add(k, new JsonObject());
		return o.getAsJsonObject(k);
	}

	/** Trang của bia. */
	static final class Bia {
		static void ve(KhungCoChe k, Man m) {
			JsonObject so = k.soTheGioi(), boss = con(so, "boss"), cap = con(so, "do"), ten = con(so, "ten");
			m.them(Khoi.dong("Đặt đá tuff chạm khắc ở căn cứ làm bia, cúi rồi bấm tay không vào để đọc."))
				.them(Khoi.the(so.has("tang") ? "Tầng raid cao nhất: " + Json2.nguyen(so, "tang", 0) + ", " + Json2.chu(so, "tang_ten", "") : "Chưa ai ghi tầng raid.").mau("gold"));
			m.them(Khoi.dong("Giờ hạ boss chỉ tính khi đội đánh từ lúc nó đầy máu, ngoài trận raid và trận phụ."));
			if (boss.size() == 0) m.them(Khoi.dong("Chưa bấm được giờ boss nào."));
			boss.keySet().stream().sorted(Comparator.comparingInt((String a) -> Json2.nguyen(boss.getAsJsonObject(a), "giay", 0))).limit(60)
				.forEach(a -> m.them(Khoi.muc(tenBoss(a) + ": " + Luat.thoiGian(Json2.nguyen(boss.getAsJsonObject(a), "giay", 0)) + " (" + Json2.chu(boss.getAsJsonObject(a), "ten", "") + ")")));
			Map<String, Integer> dem = new HashMap<>();
			cap.entrySet().forEach(e -> dem.put(e.getKey(), e.getValue().getAsInt()));
			m.them(Khoi.dong(dem.isEmpty() ? "Chưa ai đỡ đòn cho bạn mình. Đứng cạnh người yếu máu hơn và nhận đòn thay." : "Đỡ cho nhau nhiều nhất:"));
			Luat.dau(dem, 5).forEach(c -> m.them(Khoi.muc(Json2.chu(ten, c.split(">")[0], "?") + " đỡ cho " + Json2.chu(ten, c.split(">")[1], "?") + ": " + dem.get(c) + " đòn").mau("aqua")));
		}

		private static String tenBoss(String ma) {
			JsonObject b = Kho2.mot("boss", ma);
			var t = b == null ? BossApi.thongTin(ma) : null;
			return b != null ? Json2.chu(b, "ten", ma) : t != null ? t.ten() : ma;
		}
	}

	/** Luật thuần, thử được ngoài game. */
	static final class Luat {
		/** Đồng hồ không tính được: thấy boss khi nó đã mất máu, hoặc có người đánh bằng chế độ sáng tạo. */
		static final int KHONG = -1;

		/** Tick bắt đầu bấm giờ. cu: số đang giữ (null khi chưa thấy con này); tyLe: phần máu trước đòn. Đầy máu là đếm lại từ đầu. */
		static int batDau(Integer cu, int nay, double tyLe) {
			if (tyLe >= 0.999) return nay;
			if (cu != null) return cu;
			return tyLe >= 0.95 ? nay : KHONG;
		}

		static String maBoss(Set<String> the) {
			return !the.contains("dqboss") ? "" : the.stream().filter(s -> s.startsWith("dqboss.") && !s.equals("dqboss.khongqua")).map(s -> s.substring(7)).findFirst().orElse("");
		}

		/** Tên đội ghi trên một dòng; đông quá thì gộp, để cả bảng vẫn vừa một màn. */
		static String ke(List<String> ten) {
			return ten.size() <= 4 ? String.join(", ", ten) : String.join(", ", ten.subList(0, 3)) + " và " + (ten.size() - 3) + " người nữa";
		}

		static boolean nhanhHon(int giay, int cu) {
			return cu <= 0 || giay < cu;
		}

		static String thoiGian(int giay) {
			return giay < 60 ? giay + " giây" : giay / 60 + " phút " + giay % 60 + " giây";
		}

		/** Đồng đội ít máu nhất (theo phần trăm) và ít hơn mình; -1 khi không ai cần đỡ. */
		static int nguoiDuocDo(double mauToi, double[] mauBan) {
			int chon = -1;
			for (int i = 0; i < mauBan.length; i++) if (mauBan[i] < mauToi && (chon < 0 || mauBan[i] < mauBan[chon])) chon = i;
			return chon;
		}

		static List<String> dau(Map<String, Integer> dem, int n) {
			return dem.keySet().stream().sorted(Comparator.comparingInt((String a) -> -dem.get(a)).thenComparing(Comparator.naturalOrder())).limit(n).toList();
		}
	}
}
