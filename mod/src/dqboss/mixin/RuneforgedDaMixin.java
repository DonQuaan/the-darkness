package dqboss.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.JsonOps;
import dqboss.DqBoss;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runeforged tự quay đá rune cho mọi quái chết, không nhìn bảng đồ của con đó. Con đã định là không rơi gì thì hàm ấy coi như luật rơi đồ tắt.
 * Danh sách chỉ gồm thẻ mà mã nơi khác đã quy định là không rơi: Thủ Khu, lính của boss (dqboss.mixin.LivingEntityMixin), quái trong trận 2.0
 * (DqQuai2.duocRoi: trận tự trả thưởng), con do nết gọi bầy hay phân thân sinh ra (SoQuai.khongRoi). Con của lồng sinh quái vẫn rơi đồ thường và
 * nuôi máy farm nên chỉ chặn khi chính nó mang bảng đồ rỗng. Bảng ấy phải xem trước lúc chết: Mob.dropFromLootTable rơi đồ xong là xoá bảng riêng, tới
 * AFTER_DEATH, lúc Runeforged quay đá, getLootTable đã trả về bảng của loài. Raid 1.5 cất đồ của quái vào kho, thân boss là quái có thưởng: cả hai để nguyên.
 */
@Pseudo
@Mixin(targets = "com.ultimatearpg.monster.ArpgMonsterService")
abstract class RuneforgedDaMixin {
	/** Con của lồng vừa được phép chết khi đang mang bảng đồ rỗng. Giữ yếu theo chính mã UUID của nó: nơi khác có thể huỷ cái chết sau khi đã ghi. */
	@Unique
	private static final Set<UUID> dqboss$RONG = Collections.newSetFromMap(new WeakHashMap<>());

	/** ALLOW_DEATH nằm ngay trước die trong hurtServer, cả ở bản của MCEndgame, nên bảng riêng còn nguyên. */
	@Inject(method = "register", require = 0, at = @At("TAIL"))
	private static void dqboss$nhoBangRong(CallbackInfo c) {
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, nguon, st) -> {
			if (e instanceof Mob m && m.entityTags().contains("quantri.spawner")) {
				if (dqboss$bangRong(m)) dqboss$RONG.add(m.getUUID());
				else dqboss$RONG.remove(m.getUUID());
			}
			return true;
		});
	}

	@ModifyExpressionValue(method = "onAfterDeath", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private static Object dqboss$khongRoi(Object luat, @Local(argsOnly = true) LivingEntity e) {
		return dqboss$khongRoiGi(e.entityTags(), dqboss$RONG.remove(e.getUUID())) ? Boolean.FALSE : luat;
	}

	/** Chỉ tính bảng gắn riêng cho con này. Loài vốn có bảng trống như bọ bạc thì Runeforged đã tự định tỷ lệ, để nguyên như 1.5. */
	@Unique
	private static boolean dqboss$bangRong(Mob m) {
		var b = m.getLootTable();
		if (b.isEmpty() || b.equals(m.getType().getDefaultLootTable())) return false;
		return b.get().identifier().toString().equals("minecraft:empty")
			|| m.level() instanceof ServerLevel w && dqboss$khongLuotQuay(w.getServer().reloadableRegistries().getLootTable(b.get()));
	}

	/** Tên bảng không tồn tại thì game trả LootTable.EMPTY; bảng trong gói dữ liệu để trống là một bảng khác, không có mục pools. */
	@Unique
	private static boolean dqboss$khongLuotQuay(LootTable t) {
		return t == LootTable.EMPTY || LootTable.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, t).result().filter(j -> !j.getAsJsonObject().has("pools")).isPresent();
	}

	/** Viết thẳng chữ của thẻ: SoQuai.THE_TRAN, NetGoiBay.THE_DUOC_GOI, NetPhanThan.CON không mở ra ngoài gói của chúng. */
	@Unique
	private static boolean dqboss$khongRoiGi(Collection<String> the, boolean bangRong) {
		for (String t : the) switch (t) {
			case DqBoss.KHONG_ROI, DqBoss.LINH, "dq2raid", "dq2.goibay", "dq2.con" -> { return true; }
			case "quantri.spawner" -> { if (bangRong) return true; }
			default -> { }
		}
		return false;
	}
}
