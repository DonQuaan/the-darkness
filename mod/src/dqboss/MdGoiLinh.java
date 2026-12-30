package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Noi;
import dq2nen.SuatQuai;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Gọi lính: quái thù địch cùng vùng với boss hiện quanh nó. Lính tính vào suất quái của trận và vào sổ quái phụ của Tran,
 * nên không rơi đồ, hết hạn thì tan, và khi bật khien thì lính phát sáng, boss chưa ăn đòn cho tới lúc chúng chết hết.
 */
final class MdGoiLinh implements MoDun {
	/** Trần quái phụ của một trận trong Tran. */
	static final int TOI_DA = 8;
	/** Thân không đem làm lính: nổ hay đào phá địa hình, tự gọi thêm quái, đứng một chỗ, hoặc quá tầm một con lính. */
	static final Set<String> BO_THAN = Set.of("creeper", "ghast", "enderman", "silverfish", "evoker", "ravager", "elder_guardian", "shulker");
	/** Nết tự gọi thêm quái: con gọi ra nằm ngoài sổ quái phụ, không tính vào trần lính và không tan theo trận. */
	static final Set<String> BO_NET = Set.of("goi_bay", "phan_than");
	/** Boss mà tên chiêu hay dấu hiệu nói rõ ai bước ra: gọi đúng loài ấy thay vì bốc trong vùng. */
	static final Map<String, String> LINH_RIENG = Map.of(
		"phe_tich_bong_gieng", "q_phe_tich_x_day_gieng",
		"phe_tich_cuu_quan", "q_phe_tich_linh_khien_muc");
	private static final Set<String> CHI_O_NUOC = Set.of("guardian", "pufferfish", "squid", "glow_squid", "dolphin", "axolotl");
	/** Thân sống được khi ngâm nước. */
	private static final Set<String> O_NUOC = Set.of("guardian", "pufferfish", "squid", "glow_squid", "axolotl", "drowned", "zombie", "husk",
		"zombie_villager", "zombified_piglin", "skeleton", "stray", "bogged", "wither_skeleton");

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int song = l.p.nguyen("song");
		boolean khien = l.p.so("khien") >= 0.5;
		int so = Math.min(soLinh(l.p.nguyen("so"), t.gan.size()), Math.min(TOI_DA - t.linh.size(), SuatQuai.con(t.id)));
		if (so <= 0) return i -> false;
		JsonObject boss = Kho2.mot("boss", t.loai.ma);
		String vung = boss == null ? "" : Json2.chu(boss, "vung", "");
		List<String> loai = linhCua(t.loai.ma, Kho2.tatCa("quai"), vung, t.loai.kieu == LoaiBoss.Kieu.BOI);
		Chieu.Dien goi = Mau.goi(t, so, l.bao, l.rgb, (i, c) -> sinh(t, c, loai.isEmpty() ? null : loai.get(t.rnd.nextInt(loai.size())), song, khien));
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) {
					String loi = khien ? "Lính hộ vệ đang tới. Hạ hết đám phát sáng thì mới đánh được boss." : "Lính đang tới, dọn sớm kẻo bị vây!";
					for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, ChatFormatting.GOLD);
				}
				return goi.tick(i);
			}

			@Override
			public void dut() {
				goi.dut();
			}
		};
	}

	private static void sinh(Tran t, Vec3 c, @Nullable String ma, int song, boolean khien) {
		if (t.xong || t.boss == null || t.linh.size() >= TOI_DA || SuatQuai.con(t.id) <= 0) return;
		Mob m = null;
		try {
			if (ma != null) m = Noi.quai.goi(ma, t.w, c, t.id);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong goi duoc quai {} lam linh", ma, e);
		}
		if (m != null) {
			nhan(t, m, song, khien);
			return;
		}
		// chưa có loài nào gọi được: dùng lính thường của trận để chiêu vẫn ra
		Mob thay = t.goi(t.loai.kieu == LoaiBoss.Kieu.BOI ? EntityTypes.DROWNED : EntityTypes.HUSK, "Lính Hộ Vệ", c, 24, 5, song, khien, x -> sua(x, song, khien), null);
		if (thay != null) SuatQuai.nhan(t.id, thay);
	}

	/** Đưa con quái đã đứng trong thế giới vào sổ quái phụ, giống con do Tran.goi sinh. */
	private static void nhan(Tran t, Mob m, int song, boolean khien) {
		m.addTag(DqBoss.LINH);
		if (t.loai.laDuLieu()) { // con này được thả trước khi vào sổ nên mixin chặn cấp chưa thấy thẻ: gắn thẻ và gỡ cấp đã lỡ nhận ngay tại đây
			m.addTag(Tran.THE_KHONG_CAP);
			Tran.goCapQuai(m);
		}
		SoTran.song.add(m.getUUID());
		m.setPersistenceRequired();
		m.setCanPickUpLoot(false);
		m.skipDropExperience();
		sua(m, song, khien);
		// kẻ chết đuối ban ngày không đánh người đứng trên cạn: lính trong trận thì lúc nào cũng phải đánh
		if (m instanceof Drowned d) d.getGoalSelector().addGoal(0, new ZombieAttackGoal(d, 1, false));
		if (t.muc != null && !m.isNoAi()) m.setTarget(t.muc);
		t.linh.put(m.getUUID(), new Tran.Linh(m, song, khien, null));
		if (khien) t.khienLinh++;
	}

	/** Trận đánh giữa ban ngày thì xác sống, xương khô không được cháy nắng mà chết; lính khiên phát sáng để người chơi tìm ra. */
	private static void sua(Mob m, int song, boolean khien) {
		m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, song + 40, 0, false, false));
		if (khien) m.setGlowingTag(true);
	}

	/** Một mình thì bớt một con; từ hai người, cứ thêm hai người thêm một con. */
	static int soLinh(int so, int nguoi) {
		return nguoi <= 1 ? Math.max(1, so - 1) : Math.min(TOI_DA, so + (nguoi - 2) / 2);
	}

	/** Loài lính của một boss: loài riêng nếu có trong dữ liệu quái, không thì các loài cùng vùng. */
	static List<String> linhCua(String boss, Map<String, JsonObject> quai, String vung, boolean boi) {
		String rieng = LINH_RIENG.get(boss);
		return rieng != null && quai.containsKey(rieng) ? List.of(rieng) : chon(quai, vung, boi);
	}

	/** Mã các loài làm lính cho boss vùng này: thù địch, lấy loại thường, không có mới lấy loại ít gặp. boi: boss đánh dưới nước. */
	static List<String> chon(Map<String, JsonObject> quai, String vung, boolean boi) {
		for (String hiem : new String[] {"thuong", "it"}) {
			List<String> hop = new ArrayList<>(), moi = new ArrayList<>();
			for (var e : quai.entrySet()) {
				JsonObject o = e.getValue();
				String than = Json2.chu(o, "than", "");
				if (!vung.equals(Json2.chu(o, "vung", "")) || !"thu_dich".equals(Json2.chu(o, "loai", "")) || !hiem.equals(Json2.chu(o, "do_hiem", ""))
					|| BO_THAN.contains(than) || Json2.ds(o, "net").stream().anyMatch(n -> BO_NET.contains(Json2.chu(n, "ma", "")))) continue;
				moi.add(e.getKey());
				if (boi ? O_NUOC.contains(than) : !CHI_O_NUOC.contains(than)) hop.add(e.getKey());
			}
			if (!hop.isEmpty()) return hop;
			if (!moi.isEmpty()) return moi;
		}
		return List.of();
	}
}
