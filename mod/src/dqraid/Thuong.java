package dqraid;

import dqchung.QuaSuc;
import dqchung.SoDo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
	/**
	 * Mốc đợt của luật chuông: netherite thỏi và sách bậc 3, rồi táo vàng phù phép. Luật cũ (trận tới 60 phút): 9 và 12.
	 * Đo 23/12/2026 bằng 3 người giả (dqraid-do): hết 20 phút tới đợt 8-12 ở raid 4, đợt 10-15 ở raid 1.
	 * Đội thường có thỏi; táo phù phép cần đội đánh nhanh hoặc một lần đánh tiếp.
	 */
	static final int MOC_NETHERITE = 10;
	static final int MOC_TAO = 13;

	/** Phần thưởng còn nợ người vắng mặt: tới đợt dot, trừ phần đã trả tới đợt tu; moi = theo mốc của luật chuông. */
	record No(int dot, double phan, int tu, boolean moi) {}

	private Thuong() {}

	/** Gọi khi người chơi hạ một quái raid. */
	static void haQuai(ServerPlayer ke, ServerLevel w, Mob m, int soRaid, int dot) {
		ExperienceOrb.award(w, m.position(), kinhNghiem(soRaid, dot, m.getMaxHealth()));
		RandomSource r = m.getRandom();
		if (r.nextInt(100) < 12) m.spawnAtLocation(w, switch (r.nextInt(4)) {
			case 0 -> new ItemStack(Items.IRON_INGOT, 1 + r.nextInt(3));
			case 1 -> new ItemStack(Items.GOLD_INGOT, 1 + r.nextInt(2));
			case 2 -> new ItemStack(Items.ARROW, 4 + r.nextInt(5));
			default -> new ItemStack(Items.COOKED_BEEF, 1 + r.nextInt(2));
		});
		if (r.nextInt(100) < 2 + Math.min(4, dot / 3)) {
			m.spawnAtLocation(w, new ItemStack(Items.DIAMOND));
			monQuy(ke, "minecraft:diamond", 1);
		}
	}

	private static void monQuy(ServerPlayer p, String mon, int so) {
		if (so > 0) SoDo.ghi("monquy", p.getUUID(), Map.of("nguon", "raid", "mon", mon, "so", so));
	}

	/** Số lượng từng món theo đợt và hệ số: kim cương, táo vàng, mảnh netherite, thỏi netherite, táo phù phép, sách, kinh nghiệm, Sách Cường Hoá, Đá Gia Cố, Đá Tôi Luyện, Đá Thăng Hoa. */
	static int[] dem(int dot, double he, boolean moi) {
		int thoi = moi ? MOC_NETHERITE : 9;
		return new int[] {
			tron((2 + dot / 2.0) * he),
			tron(4 * he),
			tron((1 + dot / 4.0) * he),
			dot >= thoi ? tron(dot / (double) thoi * he) : 0,
			dot >= (moi ? MOC_TAO : 12) ? 1 : 0,
			1 + (int) (dot / 6.0 * he),
			(int) Math.min(8000, (400 + 220 * dot) * he),
			(int) (dot / 3.0 * he),
			(int) (dot / 3.0 * he),
			(int) (dot / 6.0 * he),
			dot >= 10 ? 1 : 0};
	}

	private static int tron(double n) {
		return (int) Math.clamp(Math.round(n), 1, 64);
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

	/** Quà thắng raid. phan = đóng góp so với người góp nhiều nhất (0..1). doThoi: chỉ trả lại phần đồ, kinh nghiệm đã nhận rồi. Đồ nằm trọn trong kho, hoặc trọn trong túi nếu kho không chứa hết. Trả lời đồ có vào kho không. */
	static boolean trao(ServerPlayer p, No n, boolean doThoi) {
		double he = 0.5 + 0.5 * Math.clamp(n.phan(), 0, 1);
		int dot = n.dot();
		int[] co = dem(dot, he, n.moi());
		if (n.tu() > 0) { // đã nhận ở mốc trước: chỉ phần chênh
			int[] cu = dem(n.tu(), he, n.moi());
			for (int i = 0; i < co.length; i++) co[i] = Math.max(0, co[i] - cu[i]);
		}
		List<ItemStack> qua = new ArrayList<>();
		ItemLike[] mon = {Items.DIAMOND, Items.GOLDEN_APPLE, Items.NETHERITE_SCRAP, Items.NETHERITE_INGOT, Items.ENCHANTED_GOLDEN_APPLE};
		for (int i = 0; i < mon.length; i++) if (co[i] > 0) qua.add(new ItemStack(mon[i], co[i]));
		int bac = dot >= (n.moi() ? MOC_NETHERITE : 9) ? 3 : dot >= 5 ? 2 : 1;
		for (int i = 0; i < co[5]; i++) qua.addAll(sach(p, bac));
		int xp = doThoi ? 0 : co[6];
		int cuongHoa = 0;
		for (ItemStack s : QuaSuc.sachCuongHoa(p, co[7])) {
			cuongHoa += s.getCount();
			qua.add(s);
		}
		String[] da = {"runeforged:reinforcement_stone", "runeforged:tempering_stone", "runeforged:ascension_stone"};
		int[] coDa = new int[da.length]; // số thật sự phát: thiếu mod thì 0
		for (int i = 0; i < da.length; i++) {
			ItemStack s = QuaSuc.da(da[i], co[8 + i]);
			coDa[i] = s.getCount();
			if (!s.isEmpty()) qua.add(s);
		}
		if (qua.isEmpty() && xp == 0) return false;
		boolean vaoKho = DauTruong.dungDuoc() && Kho.co() && Kho.catTron(p, qua, n);
		if (!vaoKho) for (ItemStack s : qua) dua(p, s);
		monQuy(p, "minecraft:diamond", co[0]);
		monQuy(p, "minecraft:netherite_scrap", co[2]);
		monQuy(p, "minecraft:netherite_ingot", co[3]);
		monQuy(p, "minecraft:enchanted_golden_apple", co[4]);
		monQuy(p, "giap:sach/cuong_hoa", cuongHoa);
		for (int i = 0; i < da.length; i++) monQuy(p, da[i], coDa[i]);
		p.giveExperiencePoints(xp);
		p.sendSystemMessage(Raid.hien("🏆 " + (n.tu() > 0 ? "Quà thêm" : "Quà thắng raid") + ": đồ quý, sách phù phép" + (cuongHoa > 0 ? ", " + cuongHoa + " Sách Cường Hoá" : "") + (coDa[0] + coDa[1] + coDa[2] > 0 ? ", đá rune" : "") + (doThoi ? "" : " và " + xp + " kinh nghiệm") + ". " + (vaoKho ? "Đồ nằm trong Kho chiến lợi phẩm cạnh thùng góp." : "Túi đầy thì đồ nằm dưới chân."), ChatFormatting.GOLD), false);
		if (vaoKho && xp > 0) Raid.so.choKn.merge(p.getStringUUID(), xp, Integer::sum);
		return vaoKho;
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

	/** sau nối tiếp truoc (chỉ trả phần chênh của cùng trận) thì gộp, tính lại từ đầu món trước. */
	static No gop(No truoc, No sau) {
		return sau.tu() > 0 && sau.tu() == truoc.dot() ? new No(sau.dot(), sau.phan(), truoc.tu(), sau.moi()) : sau;
	}

	/** Đưa quà và còn nhớ trong sổ tới khi người được ghi xuống đĩa (Raid.daLuu); quà vào kho thì đồ nhớ tới khi chunk có rương được ghi (Kho.daGhi), kinh nghiệm vẫn theo người. */
	static void traoChoLuu(ServerPlayer p, No n) {
		if (!trao(p, n, false)) Raid.so.choLuu.merge(p.getStringUUID(), n, Thuong::gop);
	}

	static void traNo(ServerPlayer p) {
		if (!p.isAlive()) return; // đang ở màn hình chết: chờ hồi sinh, kẻo đồ mất theo xác
		Kho.doiTem(p.level().getServer());
		String u = p.getStringUUID();
		No n = Raid.so.no.remove(u), d = Raid.so.noDo.remove(u);
		Integer kn = Raid.so.noKn.remove(u);
		if (n == null && d == null && kn == null) return;
		if (d != null && !trao(p, d, true)) Raid.so.choDo.merge(u, d, Thuong::gop);
		if (kn != null) {
			p.giveExperiencePoints(kn);
			Raid.so.choKn.merge(u, kn, Integer::sum);
			p.sendSystemMessage(Raid.hien("🏆 Trả lại " + kn + " kinh nghiệm thắng raid bị mất khi server tắt đột ngột.", ChatFormatting.GOLD), false);
		}
		if (n != null) traoChoLuu(p, n);
		Raid.luu();
	}
}
