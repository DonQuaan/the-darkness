package dqcanbang;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.fabricmc.fabric.api.item.v1.FabricComponentMapBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Đặt lại chỉ số gốc theo canbang.json: giap = [giáp, độ cứng], vuKhi = [sát thương, tốc độ] đúng như dòng chữ trên món đồ. Chỉ số khác của món giữ nguyên. */
public final class DqCanBang implements ModInitializer {
	private static final Logger LOG = LoggerFactory.getLogger("dqcanbang");
	private static final Identifier CUOI = Identifier.fromNamespaceAndPath("dqcanbang", "cuoi");

	@Override
	public void onInitialize() {
		TuKiemDao.khoiDong();
		NapTruoc.khoiDong();
		TuKiemNap.khoiDong();
		TuKiemRune.khoiDong();
		quantri.ChuanDo.dangKy();
		JsonObject goc;
		try (var in = new InputStreamReader(DqCanBang.class.getResourceAsStream("/canbang.json"), StandardCharsets.UTF_8)) {
			goc = JsonParser.parseReader(in).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException("canbang.json", e);
		}
		// chạy sau các mod khác cũng sửa chỉ số gốc
		DefaultItemComponentEvents.MODIFY.addPhaseOrdering(Event.DEFAULT_PHASE, CUOI);
		DefaultItemComponentEvents.MODIFY.register(CUOI, ctx -> {
			int n = nhom(ctx, goc.getAsJsonObject("giap"), Attributes.ARMOR, 0, Attributes.ARMOR_TOUGHNESS, 0)
				+ nhom(ctx, goc.getAsJsonObject("vuKhi"), Attributes.ATTACK_DAMAGE, 1, Attributes.ATTACK_SPEED, 4); // 1 và 4 là chỉ số tay không
			LOG.info("[CanBang] dat lai chi so goc cua {} mon", n);
		});
	}

	private static int nhom(DefaultItemComponentEvents.ModifyContext ctx, JsonObject ds, Holder<Attribute> a, double goc1, Holder<Attribute> b, double goc2) {
		int n = 0;
		for (var e : ds.entrySet()) {
			var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(e.getKey())).orElse(null);
			if (item == null) {
				LOG.warn("[CanBang] khong co mon {}", e.getKey());
				continue;
			}
			JsonArray v = e.getValue().getAsJsonArray();
			double x = v.get(0).getAsDouble() - goc1, y = v.get(1).getAsDouble() - goc2;
			ctx.modify(item, builder -> {
				var cu = ((FabricComponentMapBuilder) (Object) builder).getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
				builder.set(DataComponents.ATTRIBUTE_MODIFIERS, dat(dat(cu, a, x), b, y));
			});
			n++;
		}
		return n;
	}

	/** Đổi con số cộng thẳng của một chỉ số; món vốn không có chỉ số đó thì để nguyên. */
	static ItemAttributeModifiers dat(ItemAttributeModifiers m, Holder<Attribute> chiSo, double giaTri) {
		List<ItemAttributeModifiers.Entry> ra = new ArrayList<>();
		boolean xong = false;
		for (var e : m.modifiers()) {
			if (!e.attribute().equals(chiSo) || e.modifier().operation() != AttributeModifier.Operation.ADD_VALUE) {
				ra.add(e);
			} else if (!xong) { // có nhiều dòng thì gộp thành một
				ra.add(new ItemAttributeModifiers.Entry(e.attribute(), new AttributeModifier(e.modifier().id(), giaTri, AttributeModifier.Operation.ADD_VALUE), e.slot(), e.display()));
				xong = true;
			}
		}
		return new ItemAttributeModifiers(ra);
	}
}
