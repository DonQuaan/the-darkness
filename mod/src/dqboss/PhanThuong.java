package dqboss;

import com.google.gson.JsonElement;
import dqchung.CongTac;
import dqchung.Ngay;
import dqchung.QuaSuc;
import dqchung.SoDo;
import dqchung.SuKien;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Chia thưởng sau trận: món huyền thoại riêng của từng boss, sách phù phép, kinh nghiệm. */
final class PhanThuong {
	private record Them(Holder<Attribute> chi, double v, Operation phep) {}

	private PhanThuong() {}

	/** DU: quà đủ. NUA_XP: chỉ nửa kinh nghiệm, không sách, không huyền thoại. */
	enum Muc { DU, NUA_XP }

	// ---------- Chia ----------
	/** duoc: những người có phần. cong: những người đủ công thật (tính "dìu bạn mới"). trongRaid: giữ cách chia cũ. */
	static void trao(LoaiBoss l, ServerLevel w, Vec3 cho, Set<UUID> duoc, Set<UUID> cong, boolean trongRaid) {
		quaRaid = trongRaid;
		try {
			chia(l, w, cho, duoc, cong, trongRaid);
		} finally {
			quaRaid = false;
		}
	}

	/** Đang chia quà của boss trong raid: món quà vào kho chiến lợi phẩm nếu có. */
	private static boolean quaRaid;

	private static void chia(LoaiBoss l, ServerLevel w, Vec3 cho, Set<UUID> duoc, Set<UUID> cong, boolean trongRaid) {
		boolean moi = !trongRaid && CongTac.bat("g10");
		Set<UUID> lanDau = duoc.stream().filter(u -> !SoTran.daHa(l, u)).collect(Collectors.toSet());
		// Có bạn đủ công hạ lần đầu thì cả đội được quà đủ. Phải chơi từ 1 giờ: server không xác thực tài khoản, tên mới ai cũng tạo được.
		boolean coBanMoi = cong.stream().anyMatch(u -> lanDau.contains(u) && daChoi(timNguoi(w, u)));
		long homNay = Ngay.homNay(w.getServer());
		List<String> ten = new ArrayList<>();
		for (UUID u : duoc) {
			boolean dau = SoTran.lanDau(l, u);
			Muc muc = !moi ? null : coBanMoi || SoTran.conNgay(l, u, homNay) == 0 ? Muc.DU : Muc.NUA_XP;
			if (muc == Muc.DU) SoTran.ghiQua(l, u, homNay);
			SoTran.No n = new SoTran.No(l, dau, muc, muc == Muc.DU ? ChonSach.boc(w, cho, l) : List.of());
			ServerPlayer p = timNguoi(w, u);
			if (p == null || p.isRemoved() || !p.isAlive()) SoTran.ghiNo(u, n); // ra ngoài hoặc đang chết: để dành
			else traoCho(p, n);
			if (p != null) ten.add(p.getGameProfile().name());
		}
		SoTran.luu();
		// sự kiện chỉ kể người đủ công: người chỉ chém nhát cuối không làm thành "dìu bạn" (họ vẫn có daHa, hỏi BossApi.daHa)
		SuKien.bossHa(l.ma, cong, lanDau.stream().filter(cong::contains).collect(Collectors.toSet()), trongRaid, w, cho);
		loanTin(l, w, ten);
	}

	/** Trận không quà: chỉ loan tin, không đụng sổ nào. */
	static void baoHa(LoaiBoss l, ServerLevel w, Set<UUID> duoc) {
		List<String> ten = new ArrayList<>();
		for (UUID u : duoc) {
			ServerPlayer p = timNguoi(w, u);
			if (p != null) ten.add(p.getGameProfile().name());
		}
		loanTin(l, w, ten);
	}

	private static void loanTin(LoaiBoss l, ServerLevel w, List<String> ten) {
		if (ten.isEmpty()) return;
		Component c = DqBoss.hien(String.join(", ", ten) + " vừa hạ gục ", ChatFormatting.GOLD).append(Component.literal(l.ten).withStyle(x -> x.withColor(l.rgb).withBold(true))).append(Component.literal("!"));
		w.getServer().getPlayerList().broadcastSystemMessage(c, false);
	}

	private static @Nullable ServerPlayer timNguoi(ServerLevel w, UUID u) {
		ServerPlayer p = w.getServer().getPlayerList().getPlayer(u);
		if (p == null) for (ServerPlayer x : w.players()) if (x.getUUID().equals(u)) p = x;
		return p;
	}

	private static boolean daChoi(@Nullable ServerPlayer p) {
		return p != null && p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) >= 20 * 3600;
	}

	static void traNo(ServerPlayer p) {
		if (SoTran.no.isEmpty() || !p.isAlive()) return; // đang ở màn hình chết: chờ hồi sinh, kẻo đồ mất theo xác
		List<SoTran.No> ds = SoTran.no.remove(p.getUUID());
		if (ds == null) return;
		p.sendSystemMessage(DqBoss.hien("Bạn còn phần thưởng boss chưa nhận, gửi luôn đây!", ChatFormatting.GREEN), false);
		for (SoTran.No n : ds) traoCho(p, n);
	}

	/** Trả lại lễ vật của những trận boss tan mà không bị hạ. */
	static void traHoan(ServerPlayer p) {
		if (SoTran.hoan.isEmpty() || !p.isAlive()) return;
		List<JsonElement> ds = SoTran.hoan.get(p.getUUID());
		if (ds == null) return;
		List<String> ten = new ArrayList<>();
		List<JsonElement> hong = new ArrayList<>();
		List<JsonElement> tra = new ArrayList<>();
		List<ItemStack> mon = new ArrayList<>();
		for (JsonElement x : ds) {
			ItemStack s = SoTran.docMon(x);
			if (s.isEmpty()) hong.add(x);
			else {
				tra.add(x);
				mon.add(s);
			}
		}
		if (mon.isEmpty()) return;
		if (hong.isEmpty()) SoTran.hoan.remove(p.getUUID());
		else SoTran.hoan.put(p.getUUID(), hong);
		SoTran.daTraLeVat(p.getUUID(), tra); // tệp còn ghi là đang nợ tới khi túi được ghi
		for (ItemStack s : mon) {
			ten.add(s.getCount() + " " + SachBoss.tenMon(s.getItem()));
			dua(p, s);
		}
		p.sendSystemMessage(DqBoss.hien("Trận boss đã tan, bạn nhận lại lễ vật: " + String.join(", ", ten) + ".", ChatFormatting.YELLOW), false);
	}

	private static void traoCho(ServerPlayer p, SoTran.No n) {
		LoaiBoss l = n.loai();
		SoTran.daTrao(p.getUUID(), n); // tệp ghi như đang nợ tới khi túi được ghi
		if (n.muc() == Muc.NUA_XP) {
			int xp = kinhNghiem(l) / 2;
			p.giveExperiencePoints(xp);
			int con = SoTran.conNgay(l, p.getUUID(), Ngay.homNay(p.level().getServer()));
			p.sendSystemMessage(DqBoss.hien("Bạn mới nhận quà đủ của " + l.ten + ". Lần này được +" + xp + " kinh nghiệm." + (con > 0 ? " Còn " + con + " ngày game nữa có quà đủ." : ""), ChatFormatting.GRAY), false);
			return;
		}
		boolean chon = n.sach().size() > 1;
		if (chon) SoTran.themChon(p.getUUID(), l, n.sach());
		if (n.dau() || p.getRandom().nextDouble() < CauHinh.doLanSau) {
			ItemStack mon = huyenThoai(l, p.registryAccess());
			if (!mon.isEmpty()) { // boss dữ liệu có thể không khai món riêng
				p.sendSystemMessage(DqBoss.hien("Bạn nhận được ", ChatFormatting.YELLOW).append(mon.getDisplayName()), false);
				ghiSoDo(p, mon, l);
				dua(p, mon);
			}
		} else {
			p.sendSystemMessage(DqBoss.hien("Lần này " + l.ten + " giấu kỹ món huyền thoại rồi. Bạn vẫn có sách và kinh nghiệm.", ChatFormatting.GRAY), false);
		}
		if (n.muc() == null) for (ItemStack s : sach(p, l)) dua(p, s);
		else if (!chon) n.sach().forEach(x -> dua(p, SoTran.docMon(x)));
		if (n.muc() == Muc.DU) quaSuc(p, l); // chỉ luật mới: boss trong raid và g10 tắt cho quà mỗi lần hạ, cày được
		p.giveExperiencePoints(kinhNghiem(l));
		p.sendSystemMessage(DqBoss.hien("+" + kinhNghiem(l) + " kinh nghiệm", ChatFormatting.GREEN), false);
		if (chon) ChonSach.bao(p, l);
	}

	/** Phần tăng sức của quà đủ: Sách Cường Hoá và đá rune; bốn boss hạng cuối được nhiều sách hơn và thêm Đá Thăng Hoa. */
	private static void quaSuc(ServerPlayer p, LoaiBoss l) {
		List<String> duoc = new ArrayList<>();
		int sach = 0;
		for (ItemStack s : QuaSuc.sachCuongHoa(p, l.cuoi() ? 6 : 3)) {
			sach += s.getCount(); // đếm trước khi đưa: vào túi thì chồng về 0
			dua(p, s);
		}
		if (sach > 0) {
			duoc.add("+" + sach + " Sách Cường Hoá");
			ghiQuaSuc(p, l, "giap:sach/cuong_hoa", sach);
		}
		duaDa(p, l, "runeforged:reinforcement_stone", 2, "Đá Gia Cố", duoc);
		duaDa(p, l, "runeforged:tempering_stone", 1, "Đá Tôi Luyện", duoc);
		if (l.cuoi()) duaDa(p, l, "runeforged:ascension_stone", 1, "Đá Thăng Hoa", duoc);
		if (!duoc.isEmpty()) p.sendSystemMessage(DqBoss.hien(String.join(", ", duoc), ChatFormatting.GREEN), false);
	}

	private static void duaDa(ServerPlayer p, LoaiBoss l, String id, int n, String ten, List<String> duoc) {
		ItemStack s = QuaSuc.da(id, n);
		if (s.isEmpty()) return;
		dua(p, s);
		duoc.add("+" + n + " " + ten);
		ghiQuaSuc(p, l, id, n);
	}

	private static void ghiQuaSuc(ServerPlayer p, LoaiBoss l, String mon, int so) {
		SoDo.ghi("monquy", p.getUUID(), Map.of("nguon", "boss", "mon", mon, "so", so, "boss", l.ma));
	}

	/** Sổ đo: nguồn món quý. */
	static void ghiSoDo(ServerPlayer p, ItemStack s, LoaiBoss l) {
		SoDo.ghi("monquy", p.getUUID(), Map.of("nguon", "boss", "mon", BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), "so", s.getCount(), "boss", l.ma));
	}

	/** Theo máu cấu hình: con dễ nhất 800, con khó nhất 5000. Mỗi người góp sức nhận đủ phần, lần nào cũng có. */
	static int kinhNghiem(LoaiBoss l) {
		return (int) Math.clamp(800 + (CauHinh.cua(l).mau() - 300) * 3.5, 500, 10000);
	}

	static void dua(ServerPlayer p, ItemStack s) {
		if (quaRaid && RaidApi.khoRaid.test(p, s)) return;
		if (p.getInventory().add(s) && s.isEmpty()) return;
		ItemEntity e = new ItemEntity(p.level(), p.getX(), p.getY() + 0.3, p.getZ(), s);
		e.setTarget(p.getUUID()); // túi đầy: rơi dưới chân, chỉ mình người đó nhặt được
		e.setDeltaMovement(Vec3.ZERO);
		p.level().addFreshEntity(e);
	}

	/** Sách bậc cao từ datapack của máy chủ; bảng chưa có thì dùng bảng sách cũ, cuối cùng là chai kinh nghiệm. */
	static List<ItemStack> sach(ServerPlayer p, LoaiBoss l) {
		for (String ma : bangSach(l)) {
			LootTable t = p.level().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(ma)));
			if (t == LootTable.EMPTY) continue;
			LootParams g = new LootParams.Builder(p.level()).withParameter(LootContextParams.THIS_ENTITY, p).withParameter(LootContextParams.ORIGIN, p.position()).create(LootContextParamSets.GIFT);
			List<ItemStack> ra = new ArrayList<>(t.getRandomItems(g));
			ra.removeIf(ItemStack::isEmpty);
			if (!ra.isEmpty()) return ra;
		}
		return List.of(new ItemStack(Items.EXPERIENCE_BOTTLE, 16));
	}

	static String[] bangSach(LoaiBoss l) {
		return new String[] {l.cuoi() ? "dq:sach/bac3" : "dq:sach/bac2", "giap:sach/ngau_nhien"};
	}

	// ---------- Món huyền thoại ----------
	static ItemStack huyenThoai(LoaiBoss l, RegistryAccess r) {
		return switch (l.ma) {
			case "moc_tinh" -> vuKhi(l, r, Items.NETHERITE_AXE, "Rìu Cổ Thụ", 1.12, 1.1, "Chặt cây nào, rìu xin lỗi cây đó.", them(Attributes.BLOCK_BREAK_SPEED, 0.15, true));
			case "tho_mo" -> vuKhi(l, r, Items.NETHERITE_PICKAXE, "Cuốc Tăng Ca", 1.13, 1.1, "Bảo hành một trăm năm. Còn đúng ba ngày.", them(Attributes.BLOCK_BREAK_SPEED, 0.2, true), them(Attributes.BLOCK_INTERACTION_RANGE, 1, false));
			case "pharaoh" -> {
				ItemStack s = vuKhi(l, r, Items.NETHERITE_SWORD, "Kiếm Mặt Trời", 1.14, 1.08, "Cầm lên thấy nóng tay. Không phải do nắng.", them(Attributes.BURNING_TIME, -0.3, true));
				s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("golden_sword"));
				yield s;
			}
			case "tuong_quan" -> giap(l, r, Items.NETHERITE_HELMET, EquipmentSlotGroup.HEAD, "Mũ Tướng Quân", 1.2, 0.12, TrimMaterials.DIAMOND, TrimPatterns.VEX, "Chủ cũ không còn chỗ để đội.", them(Attributes.ATTACK_DAMAGE, 0.05, true));
			case "heo_vuong" -> giap(l, r, Items.NETHERITE_LEGGINGS, EquipmentSlotGroup.LEGS, "Quần Heo Vương", 1.17, 0.25, TrimMaterials.GOLD, TrimPatterns.SNOUT, "Lưng thun, mặc ăn buffet vẫn vừa.", them(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0.3, false));
			case "bang_vuong" -> giap(l, r, Items.NETHERITE_BOOTS, EquipmentSlotGroup.FEET, "Hài Băng Vực", 1.17, 0.1, TrimMaterials.QUARTZ, TrimPatterns.SPIRE, "Đi êm như ru. Ru trên băng mỏng.", them(Attributes.MOVEMENT_SPEED, 0.08, true), them(Attributes.MOVEMENT_EFFICIENCY, 0.3, false));
			case "loi_dieu" -> vuKhi(l, r, Items.MACE, "Chuỳ Thiên Lôi", 1.12, 1.1, "Sét không đánh hai lần một chỗ. Chuỳ thì có.", them(Attributes.SAFE_FALL_DISTANCE, 4, false));
			case "hai_vuong" -> vuKhi(l, r, Items.TRIDENT, "Đinh Ba Hải Vương", 1.13, 1.1, "Ba mũi: một để đánh, một để dọa, một để xiên cá.", them(Attributes.OXYGEN_BONUS, 2, false), them(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.3, false));
			case "thach_ve" -> {
				ItemStack s = mon(l, r, Items.SHIELD, "Khiên Thạch Vệ", "Nặng bằng nửa toà tháp. Nửa kia ở trong lòng bạn.", 3);
				s.set(DataComponents.ATTRIBUTE_MODIFIERS, gan(ItemAttributeModifiers.EMPTY, l, EquipmentSlotGroup.HAND, them(Attributes.ARMOR, 2, false), them(Attributes.ARMOR_TOUGHNESS, 1, false), them(Attributes.KNOCKBACK_RESISTANCE, 0.2, false)));
				yield s;
			}
			case "nuot_sang" -> vuKhi(l, r, Items.NETHERITE_SPEAR, "Thương Tĩnh Lặng", 1.13, 1.1, "Đâm không một tiếng động. Tiếng hét là của người khác.", them(Attributes.SNEAKING_SPEED, 0.3, false), them(Attributes.ATTACK_KNOCKBACK, 0.5, false));
			case "diem_vuong" -> giap(l, r, Items.NETHERITE_CHESTPLATE, EquipmentSlotGroup.CHEST, "Áo Bào Diêm Vương", 1.18, 0.15, TrimMaterials.REDSTONE, TrimPatterns.SILENCE, "Mặc vào là có quyền gạch tên người khác khỏi sổ nợ.", them(Attributes.BURNING_TIME, -0.6, true), them(Attributes.ATTACK_DAMAGE, 0.05, true));
			case "hu_khong" -> {
				ItemStack s = vuKhi(l, r, Items.NETHERITE_SWORD, "Kiếm Hư Không", 1.15, 1.08, "Nhìn kỹ vào lưỡi kiếm, lưỡi kiếm cũng nhìn kỹ vào bạn.", them(Attributes.ENTITY_INTERACTION_RANGE, 0.5, false));
				s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
				yield s;
			}
			default -> l.monRieng == null ? ItemStack.EMPTY : l.monRieng.apply(r);
		};
	}

	private static Them them(Holder<Attribute> a, double v, boolean nhan) {
		return new Them(a, v, nhan ? Operation.ADD_MULTIPLIED_BASE : Operation.ADD_VALUE);
	}

	private static ItemStack mon(LoaiBoss l, RegistryAccess r, Item i, String ten, String loi, int ben) {
		ItemStack s = new ItemStack(i);
		s.set(DataComponents.CUSTOM_NAME, Component.literal(ten).withStyle(x -> x.withColor(l.rgb).withBold(true).withItalic(false)));
		s.set(DataComponents.RARITY, Rarity.EPIC);
		s.set(DataComponents.LORE, new ItemLore(List.of(
			Component.literal(loi).withStyle(x -> x.withColor(ChatFormatting.GRAY).withItalic(true)),
			Component.literal("Huyền thoại, lấy từ " + l.ten).withStyle(x -> x.withColor(l.rgb).withItalic(false)))));
		s.enchant(r.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), ben);
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString("dq_boss", l.ma));
		return s;
	}

	/** Vũ khí: nhân sát thương và tốc độ đánh gốc của món đồ. Tích st x toc giữ dưới 1,25. */
	private static ItemStack vuKhi(LoaiBoss l, RegistryAccess r, Item i, String ten, double st, double toc, String loi, Them... them) {
		ItemStack s = mon(l, r, i, ten, loi, 3);
		var b = new ArrayList<ItemAttributeModifiers.Entry>();
		for (var e : s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			double v = e.modifier().amount();
			if (e.attribute().equals(Attributes.ATTACK_DAMAGE)) v = (v + 1) * st - 1; // 1 = tay không
			else if (e.attribute().equals(Attributes.ATTACK_SPEED)) v = (v + 4) * toc - 4; // 4 = nhịp tay không
			b.add(new ItemAttributeModifiers.Entry(e.attribute(), new AttributeModifier(e.modifier().id(), tron(v), e.modifier().operation()), e.slot()));
		}
		s.set(DataComponents.ATTRIBUTE_MODIFIERS, gan(new ItemAttributeModifiers(b), l, EquipmentSlotGroup.MAINHAND, them));
		return s;
	}

	/** Giáp: nhân giáp và độ cứng gốc, đặt lại chống đẩy lùi. */
	private static ItemStack giap(LoaiBoss l, RegistryAccess r, Item i, EquipmentSlotGroup o, String ten, double he, double day, ResourceKey<TrimMaterial> chat, ResourceKey<TrimPattern> mau, String loi, Them... them) {
		ItemStack s = mon(l, r, i, ten, loi, 3);
		var b = new ArrayList<ItemAttributeModifiers.Entry>();
		for (var e : s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			double v = e.attribute().equals(Attributes.KNOCKBACK_RESISTANCE) ? day : e.modifier().amount() * he;
			b.add(new ItemAttributeModifiers.Entry(e.attribute(), new AttributeModifier(e.modifier().id(), tron(v), e.modifier().operation()), e.slot()));
		}
		s.set(DataComponents.ATTRIBUTE_MODIFIERS, gan(new ItemAttributeModifiers(b), l, o, them));
		s.set(DataComponents.TRIM, new ArmorTrim(r.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(chat), r.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(mau)));
		return s;
	}

	private static ItemAttributeModifiers gan(ItemAttributeModifiers m, LoaiBoss l, EquipmentSlotGroup o, Them... them) {
		for (int i = 0; i < them.length; i++) m = m.withModifierAdded(them[i].chi, new AttributeModifier(Identifier.fromNamespaceAndPath("dqboss", l.ma + "/" + i), them[i].v, them[i].phep), o);
		return m;
	}

	private static double tron(double v) {
		return Math.round(v * 100) / 100.0;
	}
}
