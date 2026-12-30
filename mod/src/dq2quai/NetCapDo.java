package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Khoi2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Qua2;
import dq2nen.SoTG;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Cắp đồ rồi chạy: khựng lại rình túi (hạt, tiếng hít), sau đó đòn nào trúng là mất vài nguyên liệu rẻ và nó bỏ chạy, phát sáng. Hạ nó trong thời
 * hạn thì nhận lại gấp đôi; nó thoát, biến mất hay server tắt thì đồ về đúng chủ, không ai mất gì. Sổ thế giới "capdo" giữ đồ đang bị cắp.
 */
public final class NetCapDo implements Net {
	static final int KHUNG = 14;
	/** Rình chừng này tick; hết mà chưa chạm được thì nghỉ NGHI rồi rình lại. */
	private static final int RINH = 80;
	private static final int NGHI = 60;
	private static final double TAM_RINH = 5;
	/** Chạy chừng này tick rồi bỏ đồ lại. */
	private static final int HAN = 600;
	private static final int CACH = 5;
	/** Chỉ cắp thứ rẻ: thứ quý mà được trả gấp đôi thì thành máy in. */
	static final List<String> NL = List.of("tro_canh", "dong_an");
	private static final String SO = "capdo";
	/** Đầu thẻ trên con đang bị trận kéo đi (dq2raid.KeoQuai.THE). */
	private static final String THE_KEO = "dq2raid.keo.";

	record Giu(Mob m, UUID nguoi) {}

	/** Nơi nhận đồ được trả: người chủ, mã nguyên liệu, số lượng. */
	interface Trao { void trao(UUID nguoi, String nl, int so); }

	static final Map<UUID, Giu> DANG = new HashMap<>();

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> DANG.clear());
	}

	/** c.nho: [0] đã cắp rồi, [1] và [2] tick bắt đầu và hết rình, [3] tick được rình lại. */
	@Override
	public void nhip(Con c, int nay) {
		traMoCoi(c.w().getServer());
		// cắp được là phải bỏ chạy, nên con đang bị bên khác khoá thì không rình, không cắp
		if (c.nho[0] != 0 || SoQuai.dangKhoa(c.m) || SoQuai.coChu(c.m) || c.m.isVehicle()) return;
		if (dangRinh(nay, c.nho[1], c.nho[2])) {
			NetDayLui.vong(c, ParticleTypes.WAX_ON);
			return;
		}
		// đang khựng vì chiêu khác thì chờ; bị dắt hay đang cưỡi thì không chạy được, khỏi cắp
		if (nay < c.nho[3] || NetDayLui.dangBan(c.m) || c.m.isPassenger() || c.m.isLeashed()) return;
		ServerPlayer p = NetDayLui.doiThu(c, TAM_RINH);
		if (p == null || !c.m.hasLineOfSight(p) || chonNl(tui(p)) == null) return;
		c.nho[1] = nay + KHUNG;
		c.nho[2] = c.nho[1] + RINH;
		c.nho[3] = c.nho[2] + NGHI;
		NetDayLui.khung(c.m, KHUNG);
		NetDayLui.tieng(c.m, SoundEvents.FOX_SNIFF, 1, 1.2f);
		NetDayLui.vong(c, ParticleTypes.WAX_ON);
		Chu.nhanh(p, c.m.getName().getString() + " đang rình túi bạn, đừng để nó chạm!", ChatFormatting.GOLD);
	}

	@Override
	public void danhTrung(Con c, LivingEntity nan, float st) {
		// đỡ được bằng khiên thì không mất máu, cũng không mất đồ
		if (c.nho[0] != 0 || st <= 0 || SoQuai.dangKhoa(c.m) || !(nan instanceof ServerPlayer p) || !dangRinh(Nhip2.tick(), c.nho[1], c.nho[2]) || SoQuai.coChu(c.m)) return;
		Map<String, Long> tui = tui(p);
		String nl = chonNl(tui);
		if (nl == null) return;
		int so = soLay(c.p.nguyen("so"), tui.get(nl));
		if (!NguyenLieu.tru(p, Map.of(nl, (long) so))) return;
		c.nho[0] = 1;
		Mob m = c.m;
		UUID id = m.getUUID();
		Giu g = new Giu(m, p.getUUID());
		DANG.put(id, g);
		JsonObject x = new JsonObject();
		x.addProperty("nguoi", p.getUUID().toString());
		x.addProperty("nl", nl);
		x.addProperty("so", so);
		SoTG.so(SO).add(id.toString(), x);
		SoTG.ghi(SO);
		boChay(m, p);
		m.addEffect(new MobEffectInstance(MobEffects.GLOWING, HAN, 0, false, false));
		NetDayLui.tieng(m, SoundEvents.ITEM_PICKUP, 1, 0.6f);
		NetDayLui.tieng(m, SoundEvents.FOX_AGGRO, 1, 1.3f);
		Chu.chat(p, m.getName().getString() + " cắp mất " + so + " " + NguyenLieu.ten(nl) + ". Hạ nó trong " + HAN / 20 + " giây để lấy lại"
			+ (DqQuai2.duocRoi(m.entityTags()) ? " gấp đôi." : "."), ChatFormatting.YELLOW);
		Nhip2.lap(CACH, HAN / CACH, i -> canh(c, g, i == HAN / CACH - 1));
		// trí nhớ nhắm lại người ngay tick sau, không khoá được như bộ chọn mục tiêu: quên mỗi tick cho tới khi bỏ đồ. Riêng heo đã có mối sợ giữ nó chạy
		if (SoQuai.danhTheoTri(m) && !(m instanceof Piglin)) Nhip2.lap(1, HAN, i -> {
			if (DANG.get(id) != g || m.isRemoved()) return false;
			quenNguoi(m);
			return true;
		});
	}

	@Override
	public void chet(Con c, DamageSource s) {
		UUID id = c.m.getUUID();
		if (!DANG.containsKey(id)) return;
		Entity k = s.getEntity();
		boolean nguoiHa = k instanceof Player || k instanceof OwnableEntity o && o.getOwner() instanceof Player;
		int he = heSoTra(nguoiHa, DqQuai2.duocRoi(c.m.entityTags()));
		tra(c.w().getServer(), id, he, he > 1 ? "hạ kẻ cắp, được gấp đôi" : "lấy lại đồ bị cắp");
	}

	/** Theo dõi một lần cắp: giữ con quái chạy xa người; false là thôi theo dõi. */
	private static boolean canh(Con c, Giu g, boolean het) {
		Mob m = g.m;
		if (DANG.get(m.getUUID()) != g) {
			SoQuai.khoaNham(m, false);
			return false;
		}
		MinecraftServer s = c.w().getServer();
		ServerPlayer p = s.getPlayerList().getPlayer(g.nguoi);
		if (het || p == null || !m.isAlive() || SoQuai.coChu(m) || !Bat.co("nd.quai")) {
			m.removeEffect(MobEffects.GLOWING);
			SoQuai.khoaNham(m, false);
			tra(s, m.getUUID(), 1, "kẻ cắp bỏ lại");
			return false;
		}
		// trận đang kéo nó tới lõi hay tới xe: đồ vẫn giữ, chỉ thôi lái nó chạy
		if (tranDangKeo(m.entityTags())) return true;
		boChay(m, p);
		if (p.level() != m.level() || m.distanceTo(p) > 24) return true;
		double toc = 1 + c.p.so("toc");
		// đường thẳng ra xa bị chặn thì lách sang hai bên
		for (int lech : new int[] {0, 60, -60, 120, -120}) {
			double[] d = diemChay(m.getX(), m.getZ(), p.getX(), p.getZ(), 8, lech);
			if (m.getNavigation().moveTo(d[0], m.getY(), d[1], toc)) return true;
		}
		double[] d = diemChay(m.getX(), m.getZ(), p.getX(), p.getZ(), 8, 0);
		m.getMoveControl().setWantedPosition(d[0], m.getY(), d[1], toc);
		return true;
	}

	/** Trận đang kéo thì chỉ quên người: SoQuai.boNham quên cả chỗ đang đi tới, mà chỗ ấy là lõi hay xe trận vừa chỉ. */
	static void quenNguoi(Mob m) {
		if (tranDangKeo(m.entityTags())) m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		else SoQuai.boNham(m);
	}

	static boolean tranDangKeo(Iterable<String> the) {
		for (String t : the) if (t.startsWith(THE_KEO)) return true;
		return false;
	}

	/** Thôi nhắm ai và chạy khỏi người. Khoá nhắc lại mỗi lượt vì hệ khác (bầy mất đầu đàn) có thể vừa mở. Heo có sẵn trong trí khôn việc chạy trốn một kẻ nó sợ: ghi người ấy vào, hết canh là tự quên. */
	private static void boChay(Mob m, ServerPlayer p) {
		SoQuai.khoaNham(m, true);
		SoQuai.boNham(m);
		if (m instanceof Piglin && p.level() == m.level()) m.getBrain().setMemoryWithExpiry(MemoryModuleType.AVOID_TARGET, p, 4 * CACH);
	}

	/** Con này đang ôm đồ vừa cắp: từ lúc cắp trúng tới lúc bị hạ hoặc bỏ đồ lại. */
	static boolean dangOm(Mob m) {
		Giu g = DANG.isEmpty() ? null : DANG.get(m.getUUID());
		return g != null && g.m == m;
	}

	private static void tra(MinecraftServer s, UUID id, int he, String ly) {
		DANG.remove(id);
		if (traMot(SoTG.so(SO), id.toString(), he, trao(s, ly))) SoTG.ghi(SO);
	}

	/** Người chủ vắng mặt thì Qua2 ghi nợ, vào lại là nhận. */
	private static Trao trao(MinecraftServer s, String ly) {
		return (nguoi, nl, so) -> Qua2.trao(s, nguoi, "nl:" + nl, 1, so, ly);
	}

	/** Gỡ một món khỏi sổ rồi mới trao, nên không bao giờ trao hai lần. false: sổ không có món ấy. */
	static boolean traMot(JsonObject so, String khoa, int he, Trao trao) {
		if (!(so.remove(khoa) instanceof JsonObject x)) return false;
		trao.trao(UUID.fromString(x.get("nguoi").getAsString()), x.get("nl").getAsString(), x.get("so").getAsInt() * he);
		return true;
	}

	/** Đồ còn trong sổ mà không con nào đang giữ (server từng tắt hay sập giữa chừng): trả về chủ. Chạy lúc mở server và trong nhịp của nết. */
	static void traMoCoi(MinecraftServer s) {
		JsonObject so = SoTG.so(SO);
		if (traMoCoi(so, DANG.keySet(), trao(s, "kẻ cắp bỏ lại"))) SoTG.ghi(SO);
	}

	/** true khi sổ có đổi. Dòng hỏng thì bỏ và ghi log, các dòng khác vẫn được trả. */
	static boolean traMoCoi(JsonObject so, Set<UUID> dangGiu, Trao trao) {
		boolean doi = false;
		for (String k : List.copyOf(so.keySet())) {
			try {
				if (dangGiu.contains(UUID.fromString(k))) continue;
				doi = true;
				traMot(so, k, 1, trao);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] so capdo hong o {}", k, e);
				so.remove(k);
				doi = true;
			}
		}
		return doi;
	}

	private static Map<String, Long> tui(ServerPlayer p) {
		Map<String, Long> m = new LinkedHashMap<>();
		for (String ma : NL) m.put(ma, NguyenLieu.co(p, ma));
		return m;
	}

	/** Thứ đang có nhiều nhất trong số cắp được; null khi người ấy không có gì để cắp. */
	static @Nullable String chonNl(Map<String, Long> tui) {
		String chon = null;
		long nhieu = 0;
		for (String ma : NL) {
			long n = tui.getOrDefault(ma, 0L);
			if (n > nhieu) {
				chon = ma;
				nhieu = n;
			}
		}
		return chon;
	}

	static int soLay(int so, long co) {
		return (int) Math.max(0, Math.min(so, co));
	}

	static boolean dangRinh(int nay, int tu, int den) {
		return den > 0 && nay >= tu && nay <= den;
	}

	/** Gấp đôi khi người hạ và con ấy được rơi đồ; quái lồng, quái trận và chết vì thứ khác chỉ trả đúng số đã lấy. */
	static int heSoTra(boolean nguoiHa, boolean duocRoi) {
		return nguoiHa && duocRoi ? 2 : 1;
	}

	/** Điểm cách con quái xa khối, theo hướng rời khỏi người, quay lệch lech độ. */
	static double[] diemChay(double x, double z, double nguoiX, double nguoiZ, double xa, double lech) {
		double goc = Math.atan2(z - nguoiZ, x - nguoiX) + Math.toRadians(lech);
		return new double[] {x + Math.cos(goc) * xa, z + Math.sin(goc) * xa};
	}
}
