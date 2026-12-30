package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import org.jspecify.annotations.Nullable;

/**
 * Đọc mọi dq2/boss/&lt;mã&gt;.json thành LoaiBoss lúc khởi động. Chỉ ghi vào sổ loài, không gọi con nào ra: việc gọi đi qua Noi.boss và công tắc nd.boss.
 * Con nào hỏng thì ghi Khoi2.HONG và bỏ riêng con ấy.
 */
final class DlNap implements Goi2 {
	@Override
	public void dangKy() {
		int dat = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) {
			try {
				LoaiBoss.them(dung(e.getValue()));
				dat++;
			} catch (RuntimeException | LinkageError x) {
				Khoi2.HONG.put("boss/" + e.getKey(), x.toString());
				Khoi2.LOG.error("[2.0] khong nap duoc boss {}: {}", e.getKey(), x.toString());
			}
		}
		Khoi2.LOG.info("[2.0] nap {}/{} boss du lieu", dat, Kho2.tatCa("boss").size());
	}

	/** Dựng một loài từ tệp của nó, chưa ghi vào sổ. Dữ liệu sai hay thiếu quá nhiều khuôn chiêu thì ném lỗi kèm lý do. */
	static LoaiBoss dung(JsonObject o) {
		return dung(o, DlChieu::khuon);
	}

	/** khuon: mã khuôn ra khuôn chiêu, null là chưa có lớp. */
	static LoaiBoss dung(JsonObject o, Function<String, @Nullable MoDun> khuon) {
		String ma = o.get("ma").getAsString();
		JsonObject cs = o.getAsJsonObject("chi_so");
		He he = He.cua(o.get("he").getAsString());
		int rgb = He.rgb(o.get("rgb").getAsString());
		int soGd = Math.clamp(Json2.nguyen(cs, "so_gd", 2), 2, 4);
		LoaiBoss.Kieu kieu = LoaiBoss.Kieu.valueOf(Json2.chu(o, "kieu", "BO"));
		EntityType<? extends Mob> than = than(o.get("than").getAsString());
		List<Chieu> chieu = DlChieu.dung(Json2.ds(o, "chieu"), he, kieu, soGd, !coDon(than), khuon);
		return new LoaiBoss(ma, o.get("ten").getAsString(), duong(cs, "mau"), Json2.so(cs, "giap", 0), duong(cs, "chem"), duong(cs, "toc_do"), duong(cs, "co"), kieu, rgb,
			BossBarColor.valueOf(Json2.chu(o, "thanh", "WHITE")), than, l -> {
				l.soGd = soGd;
				l.nghi = Math.max(20, Json2.nguyen(cs, "nghi", 60));
				l.cuoiRieng = "S".equals(Json2.chu(o, "hang", "B"));
				l.meo = Json2.chu(o, "meo", "");
				l.chieu = chieu;
				l.mac = DlMac.mac(o.has("mac") ? o.getAsJsonObject("mac") : new JsonObject());
				l.trangSuc = DlMac.trangSuc(Json2.ds(o, "trang_suc"));
				l.tiengGam = he.tieng();
				l.nen = t -> BoChieu.khi(t, he.hat(), 12);
				l.loi(rgb, DlLoi.nhat(rgb), DlLoi.kho(o.getAsJsonObject("loi"), soGd));
			});
	}

	private static double duong(JsonObject cs, String k) {
		double v = Json2.so(cs, k, 0);
		if (!(v > 0)) throw new IllegalArgumentException("chi_so." + k + " phai lon hon 0");
		return v;
	}

	/** Thân phải là Mob: Tran ép kiểu lúc sinh. Chỉ Mob mới có sẵn FOLLOW_RANGE trong bảng thuộc tính gốc. */
	@SuppressWarnings("unchecked")
	private static EntityType<? extends Mob> than(String ma) {
		EntityType<?> e = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace(ma)).orElseThrow(() -> new IllegalArgumentException("khong co than " + ma));
		if (!DefaultAttributes.hasSupplier(e) || !DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) e).hasAttribute(Attributes.FOLLOW_RANGE))
			throw new IllegalArgumentException("than " + ma + " khong phai quai");
		return (EntityType<? extends Mob>) e;
	}

	/** Nhát chém thường của con này đi đường phép: tệp ghi chem_phep, hoặc thân không có sát thương đánh gần. Boss gốc luôn là không. */
	static boolean chemPhep(LoaiBoss l) {
		if (!l.laDuLieu()) return false;
		JsonObject o = Kho2.mot("boss", l.ma);
		return !coDon(l.than) || o != null && o.get("chi_so") instanceof JsonObject cs && Json2.co(cs, "chem_phep", false);
	}

	/** Loài có sẵn sát thương đánh gần. Không có thì đòn đánh thường không đặt được số, mọi chiêu phải đi đường phép. */
	static boolean coDon(EntityType<? extends Mob> than) {
		return DefaultAttributes.getSupplier(than).hasAttribute(Attributes.ATTACK_DAMAGE);
	}
}
