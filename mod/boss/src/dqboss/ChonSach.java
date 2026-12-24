package dqboss;

import com.google.gson.JsonElement;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Chọn 1 trong 3 sách boss: bốc ngay lúc boss chết, giữ trong sổ tới khi người chơi chọn. Mở bằng dòng chat hoặc "/dq sach".
 * Sách đã được nên tắt công tắc g10 vẫn chọn được.
 */
final class ChonSach {
	static final String MAN = "sach";

	private ChonSach() {}

	static void dangKy() {
		ManHinh.dangKy(MAN, ChonSach::bam, ChonSach::man);
		LenhChoi.dang("dq sach", (p, a) -> ManHinh.mo(p, MAN));
	}

	/** Ba cuốn khác phép nhau từ bảng sách của boss; bảng không đủ thì ít hơn (khi đó đưa thẳng, không hỏi). */
	static List<JsonElement> boc(ServerLevel w, Vec3 cho, LoaiBoss l) {
		List<ItemStack> ra = new ArrayList<>();
		for (String ma : PhanThuong.bangSach(l)) {
			LootTable t = w.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(ma)));
			if (t == LootTable.EMPTY) continue;
			LootParams g = new LootParams.Builder(w).withParameter(LootContextParams.ORIGIN, cho).create(LootContextParamSets.CHEST);
			for (int i = 0; i < 100 && ra.size() < 3; i++) for (ItemStack s : t.getRandomItems(g)) if (!s.isEmpty() && ra.size() < 3 && ra.stream().noneMatch(x -> trung(x, s))) ra.add(s);
			if (!ra.isEmpty()) break;
		}
		if (ra.isEmpty()) ra.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 16));
		return ra.stream().map(SoTran::ghiMon).toList();
	}

	/** Cùng bộ phép thì coi là một cuốn, dù khác cấp. */
	private static boolean trung(ItemStack a, ItemStack b) {
		var x = EnchantmentHelper.getEnchantmentsForCrafting(a).keySet();
		return x.isEmpty() ? ItemStack.matches(a, b) : x.equals(EnchantmentHelper.getEnchantmentsForCrafting(b).keySet());
	}

	static String ten(ItemStack s) {
		var e = EnchantmentHelper.getEnchantmentsForCrafting(s);
		if (e.isEmpty()) return s.getCount() + " " + s.getHoverName().getString();
		return e.entrySet().stream().map(x -> Enchantment.getFullname(x.getKey(), x.getIntValue()).getString()).collect(Collectors.joining(", "));
	}

	static void bao(ServerPlayer p, LoaiBoss l) {
		p.sendSystemMessage(DqBoss.hien("Bạn được chọn 1 trong 3 sách của " + l.ten + ". ", ChatFormatting.LIGHT_PURPLE).append(nut()), false);
	}

	/** Lúc vào lại: nhắc nếu còn lượt chưa chọn. */
	static void nhac(ServerPlayer p) {
		int n = SoTran.chonCua(p.getUUID()).size();
		if (n > 0) p.sendSystemMessage(DqBoss.hien("Bạn còn " + n + " lượt chọn sách boss. ", ChatFormatting.LIGHT_PURPLE).append(nut()), false);
	}

	private static Component nut() {
		return Component.literal("[Chọn sách]").withStyle(x -> x.withColor(ChatFormatting.AQUA).withBold(true).withInsertion(DqBoss.DAU_HIEN).withClickEvent(new ClickEvent.RunCommand("/dq sach")));
	}

	/** Mỗi lần một lượt, lượt cũ trước. */
	static Man man(ServerPlayer p) {
		Man m = new Man(MAN, "Chọn 1 trong 3 sách");
		List<SoTran.Chon> ds = SoTran.chonCua(p.getUUID());
		if (ds.isEmpty()) return m.them(Khoi.dong("Bạn không còn sách nào đang đợi."));
		SoTran.Chon c = ds.getFirst();
		m.them(Khoi.muc(c.loai().ten + (ds.size() > 1 ? " (còn " + ds.size() + " lượt)" : "")));
		for (int i = 0; i < c.sach().size(); i++) {
			ItemStack s = SoTran.docMon(c.sach().get(i));
			if (s.isEmpty()) m.them(Khoi.the("Cuốn này không đọc được.").mau("gray"));
			else m.them(Khoi.the(ten(s)).mau("aqua").mon(BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).nut("c" + c.id() + "." + i, "Lấy"));
		}
		return m;
	}

	/** Nút "c<lượt>.<cuốn>". Không tin client: lượt phải còn trong sổ của chính người bấm. */
	static void bam(ServerPlayer p, String nut) {
		if (!p.isAlive() || !nut.matches("c\\d{1,18}\\.\\d")) return; // đang chết thì đồ sẽ mất theo xác
		int cham = nut.indexOf('.');
		long id = Long.parseLong(nut.substring(1, cham));
		int i = Integer.parseInt(nut.substring(cham + 1));
		SoTran.Chon c = SoTran.chonCua(p.getUUID()).stream().filter(x -> x.id() == id).findFirst().orElse(null);
		if (c != null && i < c.sach().size()) {
			ItemStack s = SoTran.docMon(c.sach().get(i));
			if (!s.isEmpty()) {
				SoTran.boChon(p.getUUID(), c); // tệp còn giữ lượt này tới khi túi được ghi
				p.sendSystemMessage(DqBoss.hien("Bạn đã lấy " + ten(s) + ".", ChatFormatting.GREEN), false);
				PhanThuong.ghiSoDo(p, s, c.loai());
				PhanThuong.dua(p, s);
			}
		}
		ManHinh.mo(p, MAN);
	}
}
