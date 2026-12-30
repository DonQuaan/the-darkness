import com.google.gson.GsonBuilder;
import java.io.FileOutputStream;
import java.io.FileDescriptor;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/** Xuất danh mục mã của game gốc để kiem_noi_dung.py tra: món, khối, thực thể sống, hiệu ứng, thuộc tính, tiếng, hạt đơn. Tham số: tệp ra. */
public final class XuatSoGame {
	public static void main(String[] a) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		PrintStream ra = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
		Map<String, Object> o = new LinkedHashMap<>();
		o.put("mon", ds(BuiltInRegistries.ITEM));
		o.put("khoi", ds(BuiltInRegistries.BLOCK));
		o.put("hieu_ung", ds(BuiltInRegistries.MOB_EFFECT));
		o.put("thuoc_tinh", ds(BuiltInRegistries.ATTRIBUTE));
		o.put("tieng", ds(BuiltInRegistries.SOUND_EVENT));
		o.put("hat", BuiltInRegistries.PARTICLE_TYPE.keySet().stream().filter(k -> BuiltInRegistries.PARTICLE_TYPE.getValue(k) instanceof ParticleOptions).map(k -> k.getPath()).sorted().toList());
		Map<String, Object> than = new TreeMap<>();
		for (var t : BuiltInRegistries.ENTITY_TYPE) {
			if (!DefaultAttributes.hasSupplier(t)) continue;
			@SuppressWarnings("unchecked") var s = DefaultAttributes.getSupplier((net.minecraft.world.entity.EntityType<? extends LivingEntity>) t);
			than.put(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath(), Map.of("mau", s.getBaseValue(Attributes.MAX_HEALTH), "danh", s.hasAttribute(Attributes.ATTACK_DAMAGE) ? s.getBaseValue(Attributes.ATTACK_DAMAGE) : -1,
				"rong", t.getDimensions().width(), "cao", t.getDimensions().height(), "nhom", t.getCategory().getName()));
		}
		o.put("than", than);
		Files.writeString(Path.of(a[0]), new GsonBuilder().disableHtmlEscaping().create().toJson(o));
		ra.println("than " + than.size());
		System.exit(0);
	}

	private static java.util.List<String> ds(Registry<?> r) {
		return r.keySet().stream().map(k -> k.getPath()).sorted().toList();
	}
}
