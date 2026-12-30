package dqboss;

import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.jspecify.annotations.Nullable;

/** Một chiêu của một boss dữ liệu: tham số đã ép khoảng, sát thương, hiệu ứng, hình của hệ. Dựng một lần lúc nạp, dùng lại mọi trận. */
final class LuotChieu {
	final String ten;
	final ThamSo p;
	/** Sát thương gốc, cùng thang với t.danh (boss gốc dùng 6 tới 16). */
	final double st;
	final boolean phep;
	final He he;
	final int rgb;
	/** Số tick báo trước; khuôn đưa vào Mau.bao. */
	final int bao;
	private final @Nullable Holder<MobEffect> hieuUng;
	private final int hieuUngTick;
	private final int hieuUngCap;

	/** khai: tệp khuôn (dq2/modun); o: một phần tử của "chieu" trong tệp boss. */
	LuotChieu(JsonObject khai, JsonObject o, He he) {
		ten = o.get("ten").getAsString();
		this.he = he;
		rgb = o.has("rgb") ? He.rgb(o.get("rgb").getAsString()) : he.rgb();
		p = new ThamSo(khai, o.has("so") ? o.getAsJsonObject("so") : new JsonObject(), rgb);
		st = Json2.so(o, "st", Json2.so(khai, "st", 8));
		phep = Json2.co(o, "phep", Json2.co(khai, "phep", true));
		bao = Math.max(Json2.nguyen(khai, "bao", 24), Json2.nguyen(o, "bao", 0));
		// "hieu_ung": "slowness:60:1" = mã, tick, cấp (0 là cấp I)
		String[] h = Json2.chu(o, "hieu_ung", "").split(":");
		hieuUng = h[0].isEmpty() ? null : BuiltInRegistries.MOB_EFFECT.get(Identifier.withDefaultNamespace(h[0])).orElseThrow(() -> new IllegalArgumentException("khong co hieu ung " + h[0]));
		hieuUngTick = h.length > 1 ? Math.min(200, Integer.parseInt(h[1])) : 60;
		hieuUngCap = h.length > 2 ? Math.min(2, Integer.parseInt(h[2])) : 0;
	}

	/** Gây đòn của chiêu lên một người; trúng thì kèm hiệu ứng. */
	void trung(Tran t, ServerPlayer nguoi) {
		trung(t, nguoi, 1);
	}

	void trung(Tran t, ServerPlayer nguoi, double nhan) {
		if (t.danh(nguoi, st * nhan, phep) && hieuUng != null) nguoi.addEffect(new MobEffectInstance(hieuUng, hieuUngTick, hieuUngCap));
	}

	Consumer<ServerPlayer> cham(Tran t) {
		return nguoi -> trung(t, nguoi);
	}
}
