package quantri;

import dqboss.SucBen;
import dqcanbang.Rune;
import dqchung.DonDung;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Một chỗ duy nhất chỉnh sát thương: độ khó theo ngày, file cân bằng, cường hoá vũ khí. Không có người chơi là một bên thì trả nguyên. */
public final class SatThuong {
	/** Gắn cho quái sinh từ spawner và trial spawner, lưu theo quái (slime tách ra, xác sống chết đuối cũng giữ). */
	public static final String TU_SPAWNER = "quantri.spawner";
	public static final boolean CO_MCENDGAME = FabricLoader.getInstance().isModLoaded("mcendgame");
	/** Quái còn từng này máu (vừa rơi trong farm) thì không được giảm sát thương, để vẫn chết một đòn. */
	private static final float MAU_FARM = 2;

	/** Đòn kết liễu của Hardcore Revival khi hết giờ gục. */
	static final ResourceKey<DamageType> HET_GIO_GUC = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.parse("hardcorerevival:not_rescued_in_time"));

	private SatThuong() {}

	public static float tinh(LivingEntity nan, DamageSource nguon, float goc) {
		// mod kia đánh Float.MAX_VALUE cho chết hẳn; để các phần nhân sát thương chạm vào thì máu người chơi ra NaN, không sống cũng không chết (đo 25/12)
		if (nguon.is(HET_GIO_GUC)) return Float.MAX_VALUE;
		// trước câu thoát sớm bên dưới để ăn cả lửa, dung nham, nổ không ai gây ra. Tiếng thét Warden bỏ qua giáp và Bảo Vệ nhưng vẫn được rune giảm: cố ý
		if (goc > 0 && nan instanceof Player) goc *= (float) Rune.heChiu(nan, nguon);
		Entity ke = nguon.getEntity() != null ? nguon.getEntity() : nguon.getDirectEntity();
		if (ke == null || goc <= 0) return goc;
		double he = 1;
		if (ke instanceof Player nguoiDanh) {
			ItemStack vk = DonDung.vuKhi(nan, ke, nguon.getWeaponItem());
			if (vk != null && !vk.isEmpty()) he *= CanBang.vuKhi(vk) * (1 + 0.04 * Sach.capVuKhi(vk));
			he *= CanBang.dan(nguon.getDirectEntity());
			if (nan instanceof Enemy) {
				if (!nan.entityTags().contains(TU_SPAWNER)) he *= 1 - 0.025 * DoKho.bacCua(nguoiDanh);
				if (nan.getHealth() <= MAU_FARM) he = Math.max(he, 1);
			}
		} else if (nan instanceof Player nguoiChiu) {
			he *= CanBang.satThuong(ke.getType());
			if (ke instanceof Enemy && !ke.entityTags().contains(TU_SPAWNER)) he *= 1 + 0.04 * DoKho.bacCua(nguoiChiu);
			if (nguoiChiu instanceof ServerPlayer x) he *= SucBen.heSo(x, nguon); // Lì Đòn và đánh một mình, chỉ với quái của trận boss hay raid đang diễn ra
		}
		return he == 1 ? goc : (float) (goc * he);
	}

	public static Entity danhDauSpawner(Entity e) {
		e.getSelfAndPassengers().forEach(x -> x.addTag(TU_SPAWNER));
		return e;
	}
}
