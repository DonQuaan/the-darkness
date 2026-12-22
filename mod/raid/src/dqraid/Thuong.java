package dqraid;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Thưởng: đồ rơi thêm và kinh nghiệm mỗi con, túi tiếp tế mỗi 3 đợt, quà thắng raid theo đóng góp. */
final class Thuong {
	/** Phần thưởng thắng raid còn nợ người vắng mặt. */
	record No(int dot, double phan) {}

	private Thuong() {}

	/** Gọi khi người chơi hạ một quái raid. */
	static void haQuai(ServerLevel w, Mob m, int soRaid, int dot) {
		ExperienceOrb.award(w, m.position(), kinhNghiem(soRaid, dot, m.getMaxHealth()));
		RandomSource r = m.getRandom();
		if (r.nextInt(100) < 12) m.spawnAtLocation(w, switch (r.nextInt(4)) {
			case 0 -> new ItemStack(Items.IRON_INGOT, 1 + r.nextInt(3));
			case 1 -> new ItemStack(Items.GOLD_INGOT, 1 + r.nextInt(2));
			case 2 -> new ItemStack(Items.ARROW, 4 + r.nextInt(5));
			default -> new ItemStack(Items.COOKED_BEEF, 1 + r.nextInt(2));
		});
		if (r.nextInt(100) < 2 + Math.min(4, dot / 3)) m.spawnAtLocation(w, new ItemStack(Items.DIAMOND));
	}

	/** Kinh nghiệm thêm mỗi con, con trâu (từ 40 máu) được gấp ba. */
	static int kinhNghiem(int soRaid, int dot, float mauToiDa) {
		int xp = 6 + 2 * dot + soRaid;
		return mauToiDa >= 40 ? xp * 3 : xp;
	}

	static void tiepTe(ServerPlayer p, int dot) {
		ItemStack thuoc = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING);
		thuoc.setCount(2);
		for (ItemStack s : List.of(new ItemStack(Items.COOKED_BEEF, 16), new ItemStack(Items.ARROW, 32), new ItemStack(Items.GOLDEN_APPLE, 1 + dot / 6), thuoc)) dua(p, s);
		p.sendSystemMessage(Raid.hien("📦 Túi tiếp tế đợt " + dot + " đã tới: thịt, tên, táo vàng và thuốc.", ChatFormatting.GREEN), false);
	}

	/** Quà thắng raid. phan = đóng góp so với người góp nhiều nhất (0..1). */
	static void trao(ServerPlayer p, No n) {
		double he = 0.5 + 0.5 * Math.clamp(n.phan(), 0, 1);
		int dot = n.dot();
		List<ItemStack> qua = new ArrayList<>();
		qua.add(chong(Items.DIAMOND, (2 + dot / 2.0) * he));
		qua.add(chong(Items.GOLDEN_APPLE, 4 * he));
		qua.add(chong(Items.NETHERITE_SCRAP, (1 + dot / 4.0) * he));
		if (dot >= 9) qua.add(chong(Items.NETHERITE_INGOT, dot / 9.0 * he));
		if (dot >= 12) qua.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
		int bac = dot >= 9 ? 3 : dot >= 5 ? 2 : 1;
		for (int i = 0, c = 1 + (int) (dot / 6.0 * he); i < c; i++) qua.addAll(sach(p, bac));
		for (ItemStack s : qua) if (!s.isEmpty()) dua(p, s);
		int xp = (int) Math.min(8000, (400 + 220 * dot) * he);
		p.giveExperiencePoints(xp);
		p.sendSystemMessage(Raid.hien("🏆 Quà thắng raid: kim cương, netherite, sách phù phép và " + xp + " kinh nghiệm. Túi đầy thì đồ nằm dưới chân.", ChatFormatting.GOLD), false);
	}

	private static ItemStack chong(ItemLike i, double n) {
		return new ItemStack(i, (int) Math.clamp(Math.round(n), 1, 64));
	}

	/** Sách phù phép từ datapack phuphep; chưa có bảng thì trả chai kinh nghiệm. */
	private static List<ItemStack> sach(ServerPlayer p, int bac) {
		LootTable t = p.level().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse("dq:sach/bac" + bac)));
		if (t != LootTable.EMPTY) {
			LootParams g = new LootParams.Builder(p.level()).withParameter(LootContextParams.THIS_ENTITY, p).withParameter(LootContextParams.ORIGIN, p.position()).create(LootContextParamSets.GIFT);
			List<ItemStack> ra = new ArrayList<>(t.getRandomItems(g));
			ra.removeIf(ItemStack::isEmpty);
			if (!ra.isEmpty()) return ra;
		}
		return List.of(new ItemStack(Items.EXPERIENCE_BOTTLE, 8));
	}

	static void dua(ServerPlayer p, ItemStack s) {
		if (p.getInventory().add(s) && s.isEmpty()) return;
		ItemEntity e = new ItemEntity(p.level(), p.getX(), p.getY() + 0.3, p.getZ(), s);
		e.setTarget(p.getUUID()); // túi đầy: rơi dưới chân, chỉ mình người đó nhặt được
		e.setDeltaMovement(Vec3.ZERO);
		p.level().addFreshEntity(e);
	}

	static void traNo(ServerPlayer p) {
		if (!p.isAlive()) return; // đang ở màn hình chết: chờ hồi sinh, kẻo đồ mất theo xác
		No n = Raid.so.no.remove(p.getStringUUID());
		if (n == null) return;
		trao(p, n);
		Raid.luu();
	}
}
