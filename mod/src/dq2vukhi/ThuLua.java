package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dq2nen.loi.TuiRut;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.SuatTai;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Thử lửa: cầm món cây bậc XI thì gọi được một boss hạng A có hệ khắc hệ của món. Người gọi phải tự gây đủ phần máu boss;
 * thắng thì HoSo "bac.thulua.&lt;vai&gt;" = 1 (lò rèn đọc khoá này để cho lên bậc XII), chưa qua thì chỉ phải chờ.
 */
final class ThuLua implements Goi2 {
	static final double MOT_MINH = 0.60, DI_DONG = 0.25;
	/** Người khác gây từ chừng này máu boss thì mới tính là đi đông. */
	static final double CO_BAN = 0.05;
	/** Mười phút chơi, tính bằng tick. */
	static final long CHO = 12_000;
	/** Đòn của thú nuôi: không phải tự tay gây. */
	static final UUID NGOAI = new UUID(0, 0);
	private static final String QUA = "bac.thulua.", HEN = "bac.thulua_cho.";
	private static final double XA = 96;
	/** Số lần soát (mỗi 5 giây) người gọi ở quá xa thì bỏ lượt: 3 phút. */
	private static final int LAN_XA = 36;

	private static final Map<UUID, Thu> DANG = new HashMap<>();
	private static final Map<String, TuiRut<String>> TUI = new HashMap<>();

	/** Một lượt thử đang đánh. */
	private static final class Thu {
		final UUID chu;
		final String vai, boss;
		final ServerLevel w;
		final Vec3 cho;
		/** Phần máu tối đa của boss mà từng người đã lấy đi. */
		final Map<UUID, Double> phan = new HashMap<>();
		private final Map<UUID, Double> trongTick = new HashMap<>();
		private @Nullable LivingEntity than;
		private double truoc;
		int xa;

		Thu(UUID chu, String vai, String boss, ServerLevel w, Vec3 cho) {
			this.chu = chu;
			this.vai = vai;
			this.boss = boss;
			this.w = w;
			this.cho = cho;
		}

		boolean laThan(LivingEntity e) {
			if (than != null) return e.getUUID().equals(than.getUUID());
			return e.level() == w && e.entityTags().contains("dqboss." + boss) && e.position().distanceToSqr(cho) < XA * XA;
		}

		/** Gọi trước khi máu bị trừ; đo lại cuối tick để lấy đúng phần đã mất, sau mọi trần đòn và mốc giai đoạn. */
		void danh(LivingEntity e, UUID ai, double st) {
			than = e;
			if (trongTick.isEmpty()) {
				truoc = tyLe(e);
				Nhip2.sau(1, this::chot);
			}
			trongTick.merge(ai, st, Double::sum);
		}

		void chot() {
			if (trongTick.isEmpty() || than == null) return;
			chia(phan, trongTick, truoc - tyLe(than));
			trongTick.clear();
		}

		private static double tyLe(LivingEntity e) {
			return e.getMaxHealth() > 0 ? e.getHealth() / e.getMaxHealth() : 0;
		}
	}

	@Override
	public void dangKy() {
		So2.trang("thulua", "Lò Rèn", "Thử lửa", "minecraft:blaze_powder", () -> Bat.co("bac.khac"), ThuLua::ve, ThuLua::bam);
		LopDon.nghe(ThuLua::nghe);
		Nhip2.moiNguoi(100, ThuLua::soatXa);
		Nhip2.RA.add(p -> {
			Thu t = DANG.remove(p.getUUID());
			if (t != null) nghi(p, t.vai);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			DANG.clear();
			TUI.clear();
		});
	}

	// ---------- phần tính ----------
	/** Boss hạng A mà hệ của nó khắc hệ của món. Có con đã làm xong thì chỉ lấy con xong; chưa có con nào thì đành lấy con còn nháp. */
	static List<String> chonBoss(Map<String, JsonObject> boss, String heMon) {
		List<String> xong = new ArrayList<>(), nhap = new ArrayList<>();
		if (heMon.isEmpty()) return xong;
		boss.forEach((ma, o) -> {
			String he = Json2.chu(o, "he", "");
			if (Json2.chu(o, "hang", "").equals("A") && !he.isEmpty() && He.cua(he).nhan(heMon) > 1) (Json2.co(o, "nhap", false) ? nhap : xong).add(ma);
		});
		return xong.isEmpty() ? nhap : xong;
	}

	/** Chia phần máu boss mất trong một tick theo sức của từng bên đánh trong tick đó. */
	static void chia(Map<UUID, Double> phan, Map<UUID, Double> danh, double mat) {
		double tong = 0;
		for (double v : danh.values()) tong += v;
		if (!(mat > 0) || !(tong > 0)) return;
		for (var e : danh.entrySet()) phan.merge(e.getKey(), mat * e.getValue() / tong, Double::sum);
	}

	/** Phần máu người gọi phải tự gây. */
	static double can(Map<UUID, Double> phan, UUID chu) {
		for (var e : phan.entrySet())
			if (!e.getKey().equals(chu) && !e.getKey().equals(NGOAI) && e.getValue() >= CO_BAN) return DI_DONG;
		return MOT_MINH;
	}

	static boolean datThu(boolean ha, Map<UUID, Double> phan, UUID chu) {
		return ha && phan.getOrDefault(chu, 0d) >= can(phan, chu) - 1e-6;
	}

	/** Số tick chơi còn phải chờ. */
	static long conCho(long hen, long nay) {
		return Math.max(0, Math.min(CHO, hen - nay));
	}

	// ---------- phần đụng game ----------
	private static void nghe(LopDon.Don d, double st) {
		if (DANG.isEmpty() || !d.nguoiDanh() || !(st > 0)) return;
		try {
			for (Thu t : DANG.values()) {
				if (!t.laThan(d.doi())) continue;
				t.danh(d.doi(), d.nguon().getEntity() == d.nguoi() ? d.nguoi().getUUID() : NGOAI, st);
				return;
			}
		} catch (RuntimeException e) {
			// danh sách người nghe của LopDon không tự bắt lỗi
			Khoi2.LOG.error("[2.0] thu lua: khong ghi duoc don", e);
		}
	}

	private static long choi(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
	}

	private static void nghi(ServerPlayer p, String vai) {
		HoSo.ghiSo(p, HEN + vai, choi(p) + CHO);
	}

	private static String heMon(ItemStack s) {
		JsonObject o = Mon2.duLieu(Mon2.ma(s));
		return o == null ? "" : Json2.chu(o, "he", "");
	}

	/** Lý do chưa bắt đầu được với món đang cầm; null là bắt đầu được. */
	private static @Nullable String vuong(ServerPlayer p) {
		if (DANG.containsKey(p.getUUID())) return "Bạn đang trong một lượt thử lửa, đánh xong đã.";
		ItemStack s = p.getMainHandItem();
		String vai = Mon2.vai(s);
		if (vai.isEmpty() || !Mon2.ma(s).startsWith("cay_") || Mon2.bac(s) != 11) return "Cầm món cây bậc XI ở tay chính.";
		if (HoSo.docSo(p, QUA + vai) > 0) return "Vai này đã qua thử lửa, cứ sang Lò Rèn lên bậc XII.";
		long con = conCho(HoSo.docSo(p, HEN + vai), choi(p));
		if (con > 0) return "Lò còn nguội, chơi thêm " + (con + 1199) / 1200 + " phút nữa rồi thử lại.";
		if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return "Đứng dậy đã rồi mới thử lửa được.";
		if (!Bat.co("nd.boss")) return "Boss đang nghỉ trên máy chủ này nên chưa thử lửa được.";
		return null;
	}

	private static void batDau(ServerPlayer p) {
		String ly = vuong(p);
		if (ly != null) {
			Chu.chat(p, ly, ChatFormatting.YELLOW);
			return;
		}
		ItemStack s = p.getMainHandItem();
		String he = heMon(s);
		List<String> ds = chonBoss(Kho2.tatCa("boss"), he);
		if (ds.isEmpty()) {
			Chu.chat(p, "Chưa có boss nào hợp để thử món này.", ChatFormatting.YELLOW);
			return;
		}
		Vec3 cho = choDat(p);
		if (cho == null) {
			Chu.chat(p, "Chỗ này chật quá, boss không đứng được. Ra khoảng trống rộng rồi thử lại.", ChatFormatting.YELLOW);
			return;
		}
		// trận mang mã riêng thì lúc có raid khung boss coi là trùm của raid và khỏi hỏi suất, nên phải tự hỏi; trả ngay vì trận tự giữ thẻ của nó
		SuatTai.The suat = SuatTai.xin(SuatTai.Loai.TRAN_BOSS, "dq2.thulua", () -> true);
		if (suat == null) {
			Chu.chat(p, "Máy chủ đang bận việc nặng khác, đợi một lát rồi thử lại.", ChatFormatting.YELLOW);
			return;
		}
		SuatTai.tra(suat);
		TuiRut<String> tui = TUI.computeIfAbsent(he, k -> new TuiRut<>(ds));
		for (int i = 0; i < Math.min(3, ds.size()); i++) {
			Thu t = new Thu(p.getUUID(), Mon2.vai(s), tui.rut(ThreadLocalRandom.current()), p.level(), cho);
			DANG.put(t.chu, t);
			// trận mang một mã riêng thì khung boss không trao quà, nên không cày được quà boss hạng A ở đây; người chơi vẫn được báo thắng thua ở xong()
			if (!Noi.boss.goi(t.boss, t.w, cho, 1, 1, UUID.randomUUID(), (ha, duCong) -> xong(t, ha))) {
				DANG.remove(t.chu);
				continue;
			}
			JsonObject b = Kho2.mot("boss", t.boss);
			He hb = He.cua(Json2.chu(b, "he", ""));
			Chu.chat(p, "Thử lửa: " + Json2.chu(b, "ten", t.boss) + " mang hệ " + hb.ten() + ", khắc hệ " + He.cua(he).ten() + " của món.", ChatFormatting.GOLD);
			Chu.chat(p, "Tự gây ít nhất 60 % máu boss nếu đánh một mình, 25 % nếu có bạn cùng đánh. Đòn của thú nuôi không tính.", ChatFormatting.GRAY);
			return;
		}
		Chu.chat(p, "Chưa gọi được boss. Cần đứng xa trận boss khác, thế giới không để Yên bình và máy chủ không đang bận.", ChatFormatting.YELLOW);
	}

	/** Cách người gọi vài khối về phía đang nhìn, chỗ có nền và đủ trống; không có thì ngay chỗ đứng. null: chỗ đứng cũng chật, gọi ra là boss kẹt tường. */
	private static @Nullable Vec3 choDat(ServerPlayer p) {
		ServerLevel w = p.level();
		Vec3 nhin = p.getLookAngle();
		Vec3 ngang = new Vec3(nhin.x, 0, nhin.z);
		ngang = ngang.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : ngang.normalize();
		for (int xa = 8; xa >= 4; xa -= 2) {
			Vec3 c = p.position().add(ngang.scale(xa));
			BlockPos duoi = BlockPos.containing(c).below();
			if (!w.getBlockState(duoi).getCollisionShape(w, duoi).isEmpty() && thoang(w, c)) return c;
		}
		return thoang(w, p.position()) ? p.position() : null;
	}

	/** Khoảng 2 x 3 x 2 khối quanh chân không vướng gì. */
	private static boolean thoang(ServerLevel w, Vec3 c) {
		return w.noCollision(new AABB(c.x - 1, c.y + 0.01, c.z - 1, c.x + 1, c.y + 3, c.z + 1));
	}

	private static void xong(Thu t, boolean ha) {
		if (DANG.get(t.chu) != t) return; // lượt đã bỏ
		DANG.remove(t.chu);
		t.chot();
		ServerPlayer p = t.w.getServer().getPlayerList().getPlayer(t.chu);
		if (p == null) return;
		double minh = t.phan.getOrDefault(t.chu, 0d);
		if (datThu(ha, t.phan, t.chu)) {
			HoSo.ghiSo(p, QUA + t.vai, 1);
			Chu.chat(p, "Món đã qua thử lửa: bạn tự gây " + Math.round(minh * 100) + " % máu boss. Sang Lò Rèn để lên bậc XII.", ChatFormatting.GOLD);
			return;
		}
		nghi(p, t.vai);
		String ly = ha ? "Boss ngã nhưng bạn mới tự gây " + (int) (minh * 100) + " % máu, cần " + Math.round(can(t.phan, t.chu) * 100) + " %."
			: "Boss đã rút đi khi chưa gục.";
		Chu.chat(p, ly + " Chưa qua thử lửa, không mất gì. Chơi thêm 10 phút rồi thử lại.", ChatFormatting.YELLOW);
	}

	private static void soatXa(ServerPlayer p) {
		Thu t = DANG.get(p.getUUID());
		if (t == null) return;
		if (p.level() == t.w && p.position().distanceToSqr(t.cho) <= XA * XA) t.xa = 0;
		else if (++t.xa >= LAN_XA) {
			DANG.remove(t.chu);
			nghi(p, t.vai);
			Chu.chat(p, "Bạn rời trận quá lâu nên lượt thử lửa tính là chưa qua. Không mất gì.", ChatFormatting.YELLOW);
		}
	}

	// ---------- trang Sổ ----------
	private static void ve(ServerPlayer p, Man m) {
		m.them(Khoi.dong("Muốn lên bậc XII phải hạ một boss hạng A có hệ khắc hệ của món."));
		m.them(Khoi.dong("Tự gây 60 % máu boss khi đánh một mình, 25 % khi có bạn cùng đánh."));
		m.them(Khoi.dong("Chưa qua thì không mất gì, chơi thêm 10 phút là thử lại được."));
		m.them(Khoi.dong("Trận thử lửa không rơi quà boss, trừ một Vật Chứng nếu đây là lần đầu bạn hạ con ấy.").mau("gray"));
		ItemStack s = p.getMainHandItem();
		String he = heMon(s);
		if (!he.isEmpty()) {
			String khac = "";
			for (String h : He.TAM_HE) if (He.cua(h).nhan(he) > 1) khac = He.cua(h).ten();
			m.them(Khoi.the(s.getHoverName().getString() + ": hệ " + He.cua(he).ten() + ", boss sẽ mang hệ " + khac + ".").mau("gold"));
		}
		String ly = vuong(p);
		if (ly == null) m.them(Khoi.the("Đứng ở nơi rộng, bằng phẳng rồi bắt đầu.").nut("thu.bat_dau", "Bắt đầu thử lửa"));
		else m.them(Khoi.dong(ly).mau("gray"));
	}

	private static void bam(ServerPlayer p, String nut) {
		if (!nut.equals("thu.bat_dau")) return;
		batDau(p);
		So2.moTrang(p, "thulua");
	}
}
