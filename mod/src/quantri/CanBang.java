package quantri;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Đọc config/quantri-canbang.json: hệ số sát thương từng vũ khí, từng loại đạn (rìu ném không nhớ vũ khí nào bắn ra), máu và sát thương từng loại quái. */
final class CanBang {
	private static final Identifier MAU = Identifier.fromNamespaceAndPath("quantri", "canbang/mau");
	private static final Map<Item, Double> vuKhi = new HashMap<>();
	private static final Map<EntityType<?>, Double> dan = new HashMap<>();
	private static final Map<EntityType<?>, Double> mau = new HashMap<>();
	private static final Map<EntityType<?>, Double> satThuong = new HashMap<>();

	private CanBang() {}

	static void doc() {
		doc(FabricLoader.getInstance().getConfigDir().resolve("quantri-canbang.json"));
	}

	static void doc(Path file) {
		vuKhi.clear();
		dan.clear();
		mau.clear();
		satThuong.clear();
		if (!Files.exists(file)) return;
		JsonObject goc;
		try {
			goc = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		} catch (Exception e) {
			Bridge.LOG.error("[CanBang] khong doc duoc {}, bo qua ca file: {}", file, e.toString());
			return;
		}
		tungMuc(goc, "vuKhi", (id, v) -> {
			Item item = BuiltInRegistries.ITEM.getOptional(id).orElseThrow(() -> new IllegalArgumentException("khong co item nay"));
			vuKhi.put(item, heSo(v));
		});
		tungMuc(goc, "dan", (id, v) -> dan.put(loai(id), heSo(v)));
		tungMuc(goc, "quai", (id, v) -> {
			EntityType<?> loai = loai(id);
			JsonObject o = v.getAsJsonObject();
			double m = o.has("mau") ? heSo(o.get("mau")) : 1;
			double s = o.has("satThuong") ? heSo(o.get("satThuong")) : 1;
			mau.put(loai, m);
			satThuong.put(loai, s);
		});
		Bridge.LOG.info("[CanBang] {} vu khi, {} dan, {} quai", vuKhi.size(), dan.size(), mau.size());
	}

	private static EntityType<?> loai(Identifier id) {
		return BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElseThrow(() -> new IllegalArgumentException("khong co loai nay"));
	}

	private static void tungMuc(JsonObject goc, String nhom, BiConsumer<Identifier, JsonElement> lam) {
		if (!goc.has(nhom)) return;
		if (!goc.get(nhom).isJsonObject()) {
			Bridge.LOG.error("[CanBang] muc {} phai la object, bo qua", nhom);
			return;
		}
		goc.getAsJsonObject(nhom).entrySet().forEach(e -> {
			try {
				lam.accept(Identifier.parse(e.getKey()), e.getValue());
			} catch (RuntimeException x) {
				Bridge.LOG.error("[CanBang] bo qua {}.{}: {}", nhom, e.getKey(), x.toString());
			}
		});
	}

	private static double heSo(JsonElement v) {
		double d = v.getAsDouble();
		if (!(d > 0 && d <= 100)) throw new IllegalArgumentException("he so phai lon hon 0 va khong qua 100: " + v);
		return d;
	}

	static double vuKhi(ItemStack s) {
		return vuKhi.getOrDefault(s.getItem(), 1.0);
	}

	static double dan(Entity e) {
		return e == null ? 1 : dan.getOrDefault(e.getType(), 1.0);
	}

	static double satThuong(EntityType<?> t) {
		return satThuong.getOrDefault(t, 1.0);
	}

	/** Nhân máu một lần: modifier lưu theo quái nên nạp lại chunk thấy đã có thì thôi. */
	static void khiVaoTheGioi(Entity e) {
		double k = mau.getOrDefault(e.getType(), 1.0);
		if (k == 1 || !(e instanceof LivingEntity q)) return;
		var a = q.getAttribute(Attributes.MAX_HEALTH);
		if (a == null || a.hasModifier(MAU)) return;
		float tyLe = q.getHealth() / q.getMaxHealth();
		a.addPermanentModifier(new AttributeModifier(MAU, k - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		q.setHealth(q.getMaxHealth() * tyLe);
	}
}
