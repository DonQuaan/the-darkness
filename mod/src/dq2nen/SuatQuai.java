package dq2nen;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/** Trần quái do 2.0 thả: 30 con mỗi trận, 60 con toàn server. Xin trước, thả được con nào thì nhan() con đó.
 * Con ấy mang thẻ của trận, nên chunk ngủ rồi tỉnh (hay mở lại server) thì nó vẫn được tính. */
public final class SuatQuai {
	public static final int MOI_TRAN = 30;
	public static final int TOAN_SERVER = 60;
	private static final Map<UUID, Set<UUID>> TRAN = new HashMap<>();
	private static final Map<UUID, UUID> CUA = new HashMap<>();

	private static final String THE = "dq2.suat.";

	private SuatQuai() {}

	/** Trận ghi trong thẻ của con quái; null khi không có. */
	static @Nullable UUID tranCua(Set<String> the) {
		for (String t : the) if (t.startsWith(THE)) {
			try {
				return UUID.fromString(t.substring(THE.length()));
			} catch (IllegalArgumentException e) {
				return null;
			}
		}
		return null;
	}

	private static void ghi(UUID tran, UUID con) {
		TRAN.computeIfAbsent(tran, k -> new HashSet<>()).add(con);
		CUA.put(con, tran);
	}

	static void dangKy() {
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			UUID t = e instanceof Mob ? tranCua(e.entityTags()) : null;
			if (t != null) ghi(t, e.getUUID());
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
			UUID t = CUA.remove(e.getUUID());
			if (t == null) return;
			Set<UUID> ds = TRAN.get(t);
			if (ds != null && ds.remove(e.getUUID()) && ds.isEmpty()) TRAN.remove(t);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			TRAN.clear();
			CUA.clear();
		});
	}

	/** Còn thả được bao nhiêu con cho trận này. */
	public static int con(UUID tran) {
		return Math.max(0, Math.min(MOI_TRAN - dangSong(tran), TOAN_SERVER - CUA.size()));
	}

	public static int dangSong(UUID tran) {
		return TRAN.getOrDefault(tran, Set.of()).size();
	}

	/** Ghi con vừa thêm vào thế giới vào sổ của trận. */
	public static void nhan(UUID tran, Mob m) {
		for (String t : Set.copyOf(m.entityTags())) if (t.startsWith(THE)) m.removeTag(t);
		m.addTag(THE + tran);
		ghi(tran, m.getUUID());
	}
}
