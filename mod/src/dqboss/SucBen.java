package dqboss;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * "Lì Đòn": trong một trận (một boss, hoặc cả phiên raid kể cả boss của nó) ai chết nhiều thì quái của trận đó đánh người ấy nhẹ dần, có trần.
 * Kèm hai phần cùng sổ: vừa hồi sinh vào lại sân thì quái của trận chưa đụng tới, và trận chỉ có một người thì đòn nhẹ hơn.
 * Mỗi trận giữ một sổ, trận hết là sổ mất. Chỉ gọi trên luồng game.
 */
public final class SucBen {
	/** Số ở khối "liDon" của dq-boss.json và dq-raid.json; tỷ lệ là 0 tới 1, giờ tính bằng tick. */
	public record So(int tuLan, double moiLan, double tran, double motMinh, int motMinhSau, int che) {
		public static final So GOC = new So(2, 0.08, 0.5, 0.8, 1200, 100);

		public static So doc(JsonObject o, Consumer<String> loi) {
			JsonObject d = o.has("liDon") && o.get("liDon").isJsonObject() ? o.getAsJsonObject("liDon") : new JsonObject();
			return new So((int) so(d, "tuLanChet", GOC.tuLan, 1, 100, loi), so(d, "moiLanPhanTram", GOC.moiLan * 100, 0, 100, loi) / 100, so(d, "tranPhanTram", GOC.tran * 100, 0, 90, loi) / 100,
				so(d, "motMinh", GOC.motMinh, 0.1, 1, loi), (int) so(d, "motMinhSauGiay", GOC.motMinhSau / 20, 1, 3600, loi) * 20, (int) (so(d, "cheHoiSinhGiay", GOC.che / 20.0, 0, 60, loi) * 20));
		}

		private static double so(JsonObject o, String k, double macDinh, double tu, double den, Consumer<String> loi) {
			if (!o.has(k)) return macDinh;
			try {
				double v = o.get(k).getAsDouble();
				if (v >= tu && v <= den) return v;
			} catch (RuntimeException e) {
				// rơi xuống dòng báo lỗi chung
			}
			loi.accept("liDon." + k + " = " + o.get(k) + " khong hop le (tu " + tu + " den " + den + "), dung " + macDinh);
			return macDinh;
		}

		/** Phần sát thương được bớt sau n lần chết. */
		public double giam(int n) {
			return n < tuLan ? 0 : Math.min(tran, moiLan * (n - tuLan + 1));
		}
	}

	/** Mod raid cắm vào: vật này của phiên raid đang đánh thì trả sổ của phiên, không thì null. */
	public static Function<Entity, @Nullable SucBen> raid = e -> null;
	/** Hạn che xa nhất ở mọi trận: qua rồi thì các chỗ hỏi mỗi tick trả lời ngay, khỏi tìm sổ. */
	private static int cheToi;

	private final So so;
	private final Map<UUID, Integer> chet = new HashMap<>();
	private final Map<UUID, Integer> thay = new HashMap<>();
	private final Map<UUID, Integer> che = new HashMap<>();
	/** Đã chết trong trận, chưa trở lại sân. */
	private final Set<UUID> choVe = new HashSet<>();

	public SucBen(So so) {
		this.so = so;
	}

	private static int nay(ServerPlayer p) {
		return p.level().getServer().getTickCount();
	}

	// ---------- Trận gọi ----------
	public void chet(ServerPlayer p) {
		chet.merge(p.getUUID(), 1, Integer::sum);
		che.remove(p.getUUID());
		choVe.add(p.getUUID());
	}

	/** Có người đợi về sân: trận phải hỏi thay() mỗi tick, không thì họ ăn đòn trước khi được che. */
	public boolean dangCho() {
		return !choVe.isEmpty();
	}

	/** Người này đang ở trong sân. Vừa chết mà nay sống lại thì bắt đầu che: tính từ lúc vào sân, vì có người hồi sinh ở xa rồi mới quay lại. */
	public void thay(ServerPlayer p) {
		int t = nay(p);
		thay.put(p.getUUID(), t);
		if (!p.isAlive() || !choVe.remove(p.getUUID())) return;
		if (so.che > 0) {
			che.put(p.getUUID(), t + so.che);
			cheToi = Math.max(cheToi, t + so.che);
			p.sendOverlayMessage(Component.literal(so.che / 20 + " giây đầu quái chưa đụng được bạn. Đánh trúng một đòn là hết.").withStyle(ChatFormatting.AQUA));
		}
		int n = lan(p.getUUID());
		double g = so.giam(n), cu = so.giam(n - 1);
		if (g <= cu) return;
		long phan = Math.round(g * 100);
		p.sendSystemMessage(DqBoss.hien(cu == 0 ? "🛡 Lì Đòn: chết " + n + " lần rồi nên quái trận này đánh bạn nhẹ hơn " + phan + " %. Hết trận là hết."
			: "🛡 Lì Đòn tăng: quái trận này đánh bạn nhẹ hơn " + phan + " %.", ChatFormatting.AQUA), false);
	}

	public int lan(UUID u) {
		return chet.getOrDefault(u, 0);
	}

	/** Nối lại trận sau khi bật lại server. */
	public void datLan(UUID u, int n) {
		if (n > 0) chet.put(u, n);
	}

	Map<UUID, Integer> soLan() {
		return chet;
	}

	/** Che người vừa hồi sinh ngay ở bệ, không rút ngắn hạn che đang có. */
	void mien(ServerPlayer p, int tick) {
		int het = nay(p) + tick;
		che.merge(p.getUUID(), het, Math::max);
		cheToi = Math.max(cheToi, het);
	}

	public boolean dangChe(ServerPlayer p) {
		Integer het = che.get(p.getUUID());
		return het != null && nay(p) < het;
	}

	/** Trong khoảng motMinhSau vừa rồi chỉ thấy đúng người này: bạn đang ở màn hình chết hay chạy ra ngoài một lát vẫn tính là có hai người. */
	public boolean motMinh(ServerPlayer p) {
		int t = nay(p);
		return thay.containsKey(p.getUUID()) && thay.entrySet().stream().allMatch(e -> e.getKey().equals(p.getUUID()) || t - e.getValue() > so.motMinhSau);
	}

	public double he(ServerPlayer p) {
		return (1 - so.giam(lan(p.getUUID()))) * (motMinh(p) ? so.motMinh : 1);
	}

	// ---------- Chỗ khác hỏi ----------
	/** Sổ của trận mà vật này (thân boss, quái phụ, quái raid, đạn của chúng) thuộc về. */
	static @Nullable SucBen cua(@Nullable Entity e) {
		if (e == null || e.entityTags().isEmpty()) return null;
		if (e.entityTags().contains(DqBoss.THE)) {
			Tran t = SoTran.cua(e.getUUID());
			if (t != null) return t.suc;
		}
		if (e.entityTags().contains(DqBoss.LINH)) for (Tran t : SoTran.dang.values()) if (t.linh.containsKey(e.getUUID())) return t.suc;
		return raid.apply(e);
	}

	private static @Nullable SucBen cua(DamageSource s) {
		SucBen b = cua(s.getEntity());
		return b != null ? b : cua(s.getDirectEntity());
	}

	/** Hệ số nhân vào đòn này. quantri.SatThuong gọi, sau khi đã chừa đòn kết liễu của Hardcore Revival. */
	public static double heSo(ServerPlayer nan, DamageSource s) {
		SucBen b = cua(s);
		return b == null ? 1 : b.he(nan);
	}

	/** Quái này có đang phải chừa người kia ra không. Gọi rất nhiều lần mỗi tick. */
	public static boolean phaiChua(Entity ke, @Nullable Entity nan) {
		if (!(nan instanceof ServerPlayer p) || nay(p) >= cheToi) return false;
		SucBen b = cua(ke);
		return b != null && b.dangChe(p);
	}

	static boolean chanDon(ServerPlayer p, DamageSource s) {
		if (nay(p) >= cheToi) return false;
		SucBen b = cua(s);
		return b != null && b.dangChe(p);
	}

	/** Người chơi tự tay đánh trúng quái của trận: hết che ở trận đó. */
	static void danhTrung(Entity nan, DamageSource s) {
		if (!(s.getEntity() instanceof ServerPlayer p) || nay(p) >= cheToi) return;
		SucBen b = cua(nan);
		if (b != null) b.che.remove(p.getUUID());
	}
}
