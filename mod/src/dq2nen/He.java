package dq2nen;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Một trong tám hệ (dq2/bang/he.json): màu, hạt, tiếng, và hệ mà nó khắc. Boss, quái, vũ khí đều lấy hình dáng của hệ từ đây. */
public record He(String ma, String ten, int rgb, ParticleOptions hat, SoundEvent tieng, String khoi, String khac) {
	private static final Map<String, He> SO = new HashMap<>();
	public static final List<String> TAM_HE = List.of("tro", "suong", "loi", "trieu", "gai", "huyet", "tich", "quang");

	/** Mã lạ thì trả hệ tro. */
	public static He cua(String ma) {
		return SO.computeIfAbsent(ma, He::doc);
	}

	private static He doc(String ma) {
		JsonObject b = Kho2.mot("bang", "he");
		JsonObject o = b == null ? null : b.getAsJsonObject("muc").getAsJsonObject(ma);
		if (o == null) return new He(ma, ma, 0xFFB74D, ParticleTypes.FLAME, SoundEvents.FIRECHARGE_USE, "magma_block", "");
		return new He(ma, Json2.chu(o, "ten", ma), rgb(Json2.chu(o, "rgb", "FFB74D")), hat(Json2.chu(o, "hat", "flame")), tieng(Json2.chu(o, "tieng", "item.firecharge.use")), Json2.chu(o, "khoi", "stone"), Json2.chu(o, "khac", ""));
	}

	/** Đòn hệ này lên mục tiêu hệ kia: 1,25 khi khắc, 0,85 khi bị khắc, 1 khi không liên quan. */
	public double nhan(String heDich) {
		return khac.equals(heDich) ? 1.25 : cua(heDich).khac.equals(ma) ? 0.85 : 1;
	}

	public static int rgb(String hex) {
		return Integer.parseInt(hex.startsWith("#") ? hex.substring(1) : hex, 16);
	}

	/** Chỉ hạt không cần tham số; mã khác thì về khói. */
	public static ParticleOptions hat(String ma) {
		return BuiltInRegistries.PARTICLE_TYPE.getValue(Identifier.withDefaultNamespace(ma)) instanceof ParticleOptions h ? h : ParticleTypes.SMOKE;
	}

	public static SoundEvent tieng(String ma) {
		SoundEvent s = BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace(ma));
		return s != null ? s : SoundEvents.FIRECHARGE_USE;
	}
}
