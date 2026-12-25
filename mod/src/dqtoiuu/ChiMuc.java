package dqtoiuu;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * Chỉ mục entity của một thế giới theo loài và theo thẻ (scoreboard tag). Bản gốc duyệt mọi entity cho mỗi bộ chọn @e của datapack:
 * vài nghìn entity nhân hàng trăm bộ chọn mỗi tick. Có chỉ mục thì chỉ duyệt đúng nhóm cần tìm; thứ tự kết quả giữ như bản gốc.
 */
public final class ChiMuc {
	/** Entity nhớ nó đang nằm trong chỉ mục nào, được ghi dưới những thẻ nào và số thứ tự lúc vào. */
	public interface Muc {
		ChiMuc dqtoiuu$chiMuc();

		void dqtoiuu$vao(ChiMuc c, long stt);

		long dqtoiuu$stt();

		Set<String> dqtoiuu$the();
	}

	private static final Entity[] RONG = {};
	private static final Comparator<Entity> THU_TU = Comparator.comparingLong(e -> ((Muc) e).dqtoiuu$stt());

	/** Thẻ mà bộ chọn sắp chạy bắt buộc phải có; EntityLookup lấy ra dùng đúng một lần. Chỉ luồng game đụng tới. */
	private static List<String> can;
	private static Thread luong;
	/** "#không_gian:nhãn" -> khoá nhãn, khỏi đọc lại chuỗi mỗi nhịp. Chỉ luồng game đụng tới. */
	private static final Map<String, TagKey<EntityType<?>>> NHAN = new HashMap<>();

	private final Map<EntityType<?>, ReferenceLinkedOpenHashSet<Entity>> loai = new Reference2ObjectOpenHashMap<>();
	private final Map<String, ReferenceLinkedOpenHashSet<Entity>> the = new Object2ObjectOpenHashMap<>();
	private long dem;

	public static void canThe(List<String> ds) {
		can = ds;
		luong = Thread.currentThread();
	}

	public static List<String> layThe() {
		if (can == null || luong != Thread.currentThread()) return null;
		List<String> ds = can;
		can = null;
		return ds;
	}

	public void them(Entity e) {
		Muc m = (Muc) e;
		if (m.dqtoiuu$chiMuc() != null) m.dqtoiuu$chiMuc().bot(e);
		m.dqtoiuu$vao(this, dem++);
		loai.computeIfAbsent(e.getType(), k -> new ReferenceLinkedOpenHashSet<>()).add(e);
		for (String t : e.entityTags()) themThe(e, t);
	}

	public void bot(Entity e) {
		Muc m = (Muc) e;
		if (m.dqtoiuu$chiMuc() != this) return;
		m.dqtoiuu$vao(null, 0);
		var s = loai.get(e.getType());
		if (s != null) s.remove(e);
		for (String t : List.copyOf(m.dqtoiuu$the())) botThe(e, t);
	}

	public void themThe(Entity e, String t) {
		if (((Muc) e).dqtoiuu$the().add(t)) the.computeIfAbsent(t, k -> new ReferenceLinkedOpenHashSet<>()).add(e);
	}

	public void botThe(Entity e, String t) {
		if (!((Muc) e).dqtoiuu$the().remove(t)) return;
		var s = the.get(t);
		if (s != null && s.remove(e) && s.isEmpty()) the.remove(t);
	}

	/** Thẻ vừa được đọc lại từ NBT. */
	public void lamLaiThe(Entity e) {
		for (String t : List.copyOf(((Muc) e).dqtoiuu$the())) if (!e.entityTags().contains(t)) botThe(e, t);
		for (String t : e.entityTags()) themThe(e, t);
	}

	/** Nhóm nhỏ nhất chắc chắn chứa đủ kết quả, chép ra mảng để người gọi thêm bớt entity trong lúc duyệt. null: phải duyệt hết như bản gốc. */
	public Entity[] ungVien(EntityType<?> l, List<String> ds) {
		ReferenceLinkedOpenHashSet<Entity> nho = null;
		if (l != null && (nho = loai.get(l)) == null) return RONG;
		boolean theoThe = false;
		String nhan = null;
		if (ds != null) for (String t : ds) {
			if (t.charAt(0) == '#') {
				nhan = t;
				continue;
			}
			var s = the.get(t);
			if (s == null) return RONG;
			if (nho == null || s.size() < nho.size()) {
				nho = s;
				theoThe = true;
			}
		}
		if (nhan != null) {
			Entity[] ra = theoNhan(NHAN.computeIfAbsent(nhan, t -> TagKey.create(Registries.ENTITY_TYPE, Identifier.parse(t.substring(1)))), nho == null ? Integer.MAX_VALUE : nho.size());
			if (ra != null) return ra;
		}
		if (nho == null) return null;
		if (nho.isEmpty()) return RONG;
		Entity[] ra = nho.toArray(RONG);
		if (theoThe && ra.length > 1) Arrays.sort(ra, THU_TU);
		return ra;
	}

	/** Mọi entity thuộc các loài có nhãn này; null khi không ít hơn "it" con (dùng nhóm kia lợi hơn). */
	private Entity[] theoNhan(TagKey<EntityType<?>> nhan, int it) {
		List<ReferenceLinkedOpenHashSet<Entity>> nhom = new ArrayList<>();
		int n = 0;
		for (var x : loai.entrySet()) {
			if (x.getValue().isEmpty() || !x.getKey().builtInRegistryHolder().is(nhan)) continue;
			nhom.add(x.getValue());
			if ((n += x.getValue().size()) >= it) return null;
		}
		Entity[] ra = new Entity[n];
		int i = 0;
		for (var s : nhom) for (Entity e : s) ra[i++] = e;
		if (nhom.size() > 1) Arrays.sort(ra, THU_TU);
		return ra;
	}
}
