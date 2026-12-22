package dqraid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/** Bể quái: chủ đề từng đợt, gồm quái vanilla và quái mod có trong registry. */
final class BeQuai {
	record ChuDe(String ten, List<String> ds) {}

	/** Loài nặng đô: mỗi đợt không quá chừng này con. */
	private static final Map<String, Integer> TRAN = Map.of("minecraft:ravager", 2, "minecraft:evoker", 2, "minecraft:ghast", 3, "minecraft:warden", 1,
		"minecraft:shulker", 3, "minecraft:guardian", 2, "minecraft:phantom", 6, "minecraft:piglin_brute", 3, "minecraft:breeze", 3, "minecraft:illusioner", 2);
	/** Raid 1 và 2 chưa cho gặp mấy con này. */
	private static final Set<String> KHO = Set.of("minecraft:ravager", "minecraft:evoker", "minecraft:ghast", "minecraft:warden", "minecraft:piglin_brute", "minecraft:breeze", "minecraft:illusioner", "minecraft:guardian");

	static List<ChuDe> chuDe = List.of();
	static List<String> mod = List.of();
	static List<String> tatCa = List.of();

	private BeQuai() {}

	static void nap(ServerLevel w) {
		List<String> m = new ArrayList<>();
		for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
			Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
			if (id.getNamespace().equals("minecraft") || t.getCategory() != MobCategory.MONSTER) continue;
			try {
				var e = t.create(w, EntitySpawnReason.EVENT);
				if (e instanceof Mob x && x.getMaxHealth() < 150) m.add(id.toString()); // máu trâu hơn là boss, không đưa vào đợt thường
			} catch (RuntimeException ex) {
				DqRaid.LOG.warn("[Raid] bo qua {}: {}", id, ex.toString());
			}
		}
		m.removeIf(CauHinh.boQua::contains);
		mod = m;
		chuDe = List.of(
			de("Bầy Xác Sống", "zombie", "zombie", "husk", "drowned", "zombie_villager"),
			de("Mưa Tên", "skeleton", "skeleton", "stray", "bogged", "parched"),
			de("Tổ Ong Vỡ Trận", "spider", "cave_spider", "creeper", "silverfish", "slime"),
			de("Đại Chiến Illager", "pillager", "pillager", "vindicator", "vindicator", "witch", "evoker", "ravager", "illusioner", "vex"),
			new ChuDe("Hội Mod", List.copyOf(m)),
			de("Hoả Ngục Mở Cửa", "blaze", "wither_skeleton", "piglin", "zombified_piglin", "piglin_brute", "magma_cube", "ghast", "hoglin", "zoglin"),
			de("Đêm Của Kẻ Dịch Chuyển", "enderman", "enderman", "endermite", "phantom", "shulker"),
			de("Điềm Lạ", "breeze", "creaking", "guardian", "phantom", "witch", "slime", "warden"),
			new ChuDe("Tổng Tấn Công", List.of()));
		Set<String> all = new LinkedHashSet<>();
		chuDe.forEach(c -> all.addAll(c.ds));
		tatCa = List.copyOf(all);
		DqRaid.LOG.info("[Raid] {} loai quai, trong do {} cua mod: {}", tatCa.size(), m.size(), m);
	}

	private static ChuDe de(String ten, String... ds) {
		List<String> ra = new ArrayList<>();
		for (String s : ds) {
			String id = "minecraft:" + s;
			if (BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(id)) && !CauHinh.boQua.contains(id)) ra.add(id);
		}
		return new ChuDe(ten, ra);
	}

	static ChuDe cua(int dot) {
		return chuDe.get((dot - 1) % chuDe.size());
	}

	/** Danh sách loài cho một đợt. Đợt sau pha thêm càng nhiều loài của chủ đề khác. */
	static List<String> chon(int soRaid, int dot, int n, RandomSource r) {
		List<String> rieng = new ArrayList<>(cua(dot).ds);
		List<String> chung = new ArrayList<>(tatCa);
		if (soRaid <= 2) {
			rieng.removeAll(KHO);
			chung.removeAll(KHO);
		}
		if (rieng.isEmpty()) rieng = new ArrayList<>(chung);
		double pha = dot <= 3 ? 0 : Math.min(0.5, 0.05 * dot);
		List<String> ra = new ArrayList<>();
		List<String> boc = new ArrayList<>();
		List<String> bocChung = new ArrayList<>();
		for (int i = 0, thu = 0; i < n && thu < n * 10; thu++) {
			boolean p = r.nextDouble() < pha;
			List<String> b = p ? bocChung : boc; // rút không hoàn lại: hết bộ mới xáo lại, nên loài nào cũng có lượt
			if (b.isEmpty()) {
				b.addAll(p ? chung : rieng);
				for (int k = b.size() - 1; k > 0; k--) Collections.swap(b, k, r.nextInt(k + 1));
			}
			String id = b.removeLast();
			if (ra.stream().filter(id::equals).count() >= TRAN.getOrDefault(id, 99)) continue;
			ra.add(id);
			i++;
		}
		return ra;
	}
}
