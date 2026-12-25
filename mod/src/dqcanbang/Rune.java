package dqcanbang;

import com.ultimatearpg.combat.ArpgArmorCombatStats;
import com.ultimatearpg.combat.ArpgWeaponCombatStats;
import com.ultimatearpg.item.ArpgWeaponHelper;
import dqchung.CongTac;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/**
 * Nối lại các dòng đá rune (mod Runeforged) mà MCEndgame làm mất tác dụng: nó tự tính sát thương từ đầu, không đi qua chỗ Runeforged trừ và cộng.
 * Chỗ DUY NHẤT gọi vào Runeforged. Công tắc "rune": tắt là như chưa nối.
 */
public final class Rune {
	/** Vắng MCEndgame thì Runeforged tự lo, nối thêm là tính hai lần. */
	private static final boolean CO = FabricLoader.getInstance().isModLoaded("runeforged") && FabricLoader.getInstance().isModLoaded("mcendgame");
	/** Phần trăm giảm tối đa. Không trần thì bốn món T1 cộng áo đã giảm 79 %, Runeforged cho tới 80 %. */
	private static final double TRAN = 30;
	/** Đòn quét của kiếm, MCEndgame dùng kiểu riêng. */
	private static final ResourceKey<DamageType> QUET = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.parse("mcendgame:sweeping"));
	private static boolean daBao;

	private Rune() {}

	/** Nhân vào đòn người chơi phải chịu, từ 0,7 tới 1. Ăn cả lửa, nổ không ai gây ra; đòn xuyên mọi thứ (lệnh giết, rơi khỏi thế giới) thì Runeforged tự bỏ qua. */
	public static double heChiu(LivingEntity nan, DamageSource nguon) {
		if (!CO || !CongTac.bat("rune")) return 1;
		try {
			return 1 - Math.min(TRAN, Mod.giam(nan, nguon)) / 100;
		} catch (RuntimeException | LinkageError e) {
			bao(e);
			return 1;
		}
	}

	/** Cộng dòng vật lý của vũ khí vào phiếu tính sát thương (DamageCalculationCommand) của MCEndgame, trước khi nó tính. Chỉ đòn chém, đòn quét, cung và nỏ của người chơi. */
	public static void themVatLy(Object phieu, DamageSource nguon) {
		if (!CO || !(nguon.getEntity() instanceof Player) || !CongTac.bat("rune")) return;
		boolean ten = nguon.getDirectEntity() instanceof AbstractArrow && nguon.is(DamageTypeTags.IS_PROJECTILE);
		// dòng nguyên tố là đòn riêng kiểu runeforged.*, đã tự nhân: không đụng
		if (!ten && !nguon.is(DamageTypes.PLAYER_ATTACK) && !nguon.is(QUET)) return;
		ItemStack vk = nguon.getWeaponItem();
		if (vk == null || vk.isEmpty()) return;
		try {
			Mod.them(phieu, vk, ten ? nguon.getDirectEntity() : null);
		} catch (RuntimeException | LinkageError e) {
			bao(e);
		}
	}

	private static void bao(Throwable e) {
		if (daBao) return;
		daBao = true;
		LoggerFactory.getLogger("dqcanbang").error("[Rune] loi khi hoi Runeforged, dong rune khong co tac dung (chi bao mot lan)", e);
	}

	/** Java chỉ nạp lớp này khi có lời gọi đầu tiên, nên thiếu jar Runeforged cũng không văng. */
	private static final class Mod {
		static double giam(LivingEntity nan, DamageSource nguon) {
			return ArpgArmorCombatStats.from(nan).totalReductionPercent(nan, nguon);
		}

		/** Công thức gốc của Runeforged: (gốc x (1 + nền %) + cộng thẳng) x (1 + phần trăm). Dòng kép (physical_damage_compound) đã nằm sẵn trong hai số sau; nền chỉ có ở món đã biến đổi. dan = mũi tên, null là đánh gần. */
		static void them(Object phieu, ItemStack vk, Entity dan) {
			if (ArpgWeaponHelper.isRangedWeapon(vk) != (dan != null)) return; // cầm cung mà đập thì Runeforged cũng không cộng
			ArpgWeaponCombatStats s = ArpgWeaponCombatStats.from(vk);
			double nen = 1 + s.basePhysicalDamagePercent() / 100, thang = s.physicalDamage(), nhan = nen * (1 + s.physicalDamagePercent() / 100) - 1;
			if (nen <= 0) return;
			thang /= nen; // MCEndgame nhân cả cụm
			if (dan != null) thang /= Math.max(dan.getDeltaMovement().length(), 0.01); // và với tên thì nhân thêm tốc độ bay
			if (thang != 0) o(phieu, dan != null ? "getFlatProjectileDamage" : "getAttackDamage").add(thang);
			if (nhan != 0) o(phieu, dan != null ? "getMoreDamage" : "getMoreAttackDamage").add(nhan);
		}

		/** Một danh sách số trong phiếu của MCEndgame; gọi theo tên vì mod nhà không biên dịch cùng jar đó. */
		@SuppressWarnings("unchecked")
		private static List<Double> o(Object phieu, String ten) {
			try {
				return (List<Double>) MethodHandles.publicLookup().findVirtual(phieu.getClass(), ten, MethodType.methodType(List.class)).invoke(phieu);
			} catch (Throwable e) {
				throw new IllegalStateException(ten, e);
			}
		}
	}
}
