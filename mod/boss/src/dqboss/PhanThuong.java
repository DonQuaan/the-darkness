package dqboss;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

	// ---------- Chia ----------
	static void trao(LoaiBoss l, ServerLevel w, Vec3 cho, Set<UUID> duoc, @Nullable ServerPlayer cuoi) {
		List<String> ten = new ArrayList<>();
		for (UUID u : duoc) {
			boolean dau = SoTran.lanDau(l, u);
			ServerPlayer p = w.getServer().getPlayerList().getPlayer(u);
			if (p == null) for (ServerPlayer x : w.players()) if (x.getUUID().equals(u)) p = x;
			if (p == null || p.isRemoved() || !p.isAlive()) SoTran.ghiNo(u, new SoTran.No(l, dau)); // ra ngoài hoặc đang chết: để dành
			else traoCho(p, l, dau);
			if (p != null) ten.add(p.getGameProfile().name());
		}
		SoTran.luu();
		if (ten.isEmpty()) return;
		Component c = DqBoss.hien(String.join(", ", ten) + " vừa hạ gục ", ChatFormatting.GOLD).append(Component.literal(l.ten).withStyle(x -> x.withColor(l.rgb).withBold(true))).append(Component.literal("!"));
		w.getServer().getPlayerList().broadcastSystemMessage(c, false);
	}

	static void traNo(ServerPlayer p) {
		if (SoTran.no.isEmpty() || !p.isAlive()) return; // đang ở màn hình chết: chờ hồi sinh, kẻo đồ mất theo xác
		List<SoTran.No> ds = SoTran.no.remove(p.getUUID());
		if (ds == null) return;
		p.sendSystemMessage(DqBoss.hien("Bạn còn phần thưởng boss chưa nhận, gửi luôn đây!", ChatFormatting.GREEN), false);
		for (SoTran.No n : ds) traoCho(p, n.loai(), n.dau());
		SoTran.luu();
	}

	private static void traoCho(ServerPlayer p, LoaiBoss l, boolean dau) {
		if (dau || p.getRandom().nextDouble() < CauHinh.doLanSau) {
			ItemStack mon = huyenThoai(l, p.registryAccess());
			p.sendSystemMessage(DqBoss.hien("Bạn nhận được ", ChatFormatting.YELLOW).append(mon.getDisplayName()), false);
			dua(p, mon);
		} else {
			p.sendSystemMessage(DqBoss.hien("Lần này " + l.ten + " giấu kỹ món huyền thoại rồi. Bạn vẫn có sách và kinh nghiệm.", ChatFormatting.GRAY), false);
		}
		for (ItemStack s : sach(p, l)) dua(p, s);
		p.giveExperiencePoints(kinhNghiem(l));
		p.sendSystemMessage(DqBoss.hien("+" + kinhNghiem(l) + " kinh nghiệm", ChatFormatting.GREEN), false);
	}

	/** Theo máu cấu hình: con dễ nhất 800, con khó nhất 5000. Mỗi người góp sức nhận đủ phần, lần nào cũng có. */
	static int kinhNghiem(LoaiBoss l) {
		return (int) Math.clamp(800 + (CauHinh.cua(l).mau() - 300) * 3.5, 500, 10000);
	}

	static void dua(ServerPlayer p, ItemStack s) {
		if (p.getInventory().add(s) && s.isEmpty()) return;
		ItemEntity e = new ItemEntity(p.level(), p.getX(), p.getY() + 0.3, p.getZ(), s);
		e.setTarget(p.getUUID()); // túi đầy: rơi dưới chân, chỉ mình người đó nhặt được
		e.setDeltaMovement(Vec3.ZERO);
		p.level().addFreshEntity(e);
	}

	/** Sách bậc cao từ datapack của máy chủ; bảng chưa có thì dùng bảng sách cũ, cuối cùng là chai kinh nghiệm. */
	static List<ItemStack> sach(ServerPlayer p, LoaiBoss l) {
		for (String ma : new String[] {l.cuoi() ? "dq:sach/bac3" : "dq:sach/bac2", "giap:sach/ngau_nhien"}) {
			LootTable t = p.level().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(ma)));
			if (t == LootTable.EMPTY) continue;
			LootParams g = new LootParams.Builder(p.level()).withParameter(LootContextParams.THIS_ENTITY, p).withParameter(LootContextParams.ORIGIN, p.position()).create(LootContextParamSets.GIFT);
			List<ItemStack> ra = new ArrayList<>(t.getRandomItems(g));
			ra.removeIf(ItemStack::isEmpty);
			if (!ra.isEmpty()) return ra;
		}
		return List.of(new ItemStack(Items.EXPERIENCE_BOTTLE, 16));
	}

	// ---------- Món huyền thoại ----------
	static ItemStack huyenThoai(LoaiBoss l, RegistryAccess r) {
		return switch (l) {
			case MOC_TINH -> vuKhi(l, r, Items.NETHERITE_AXE, "Rìu Cổ Thụ", 1.12, 1.1, "Chặt cây nào, rìu xin lỗi cây đó.", them(Attributes.BLOCK_BREAK_SPEED, 0.15, true));
			case THO_MO -> vuKhi(l, r, Items.NETHERITE_PICKAXE, "Cuốc Tăng Ca", 1.13, 1.1, "Bảo hành một trăm năm. Còn đúng ba ngày.", them(Attributes.BLOCK_BREAK_SPEED, 0.2, true), them(Attributes.BLOCK_INTERACTION_RANGE, 1, false));
			case PHARAOH -> {
				ItemStack s = vuKhi(l, r, Items.NETHERITE_SWORD, "Kiếm Mặt Trời", 1.14, 1.08, "Cầm lên thấy nóng tay. Không phải do nắng.", them(Attributes.BURNING_TIME, -0.3, true));
				s.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("golden_sword"));
				yield s;
			}
			case TUONG_QUAN -> giap(l, r, Items.NETHERITE_HELMET, EquipmentSlotGroup.HEAD, "Mũ Tướng Quân", 1.2, 0.12, TrimMaterials.DIAMOND, TrimPatterns.VEX, "Chủ cũ không còn chỗ để đội.", them(Attributes.ATTACK_DAMAGE, 0.05, true));
			case HEO_VUONG -> giap(l, r, Items.NETHERITE_LEGGINGS, EquipmentSlotGroup.LEGS, "Quần Heo Vương", 1.17, 0.25, TrimMaterials.GOLD, TrimPatterns.SNOUT, "Lưng thun, mặc ăn buffet vẫn vừa.", them(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0.3, false));
			case BANG_VUONG -> giap(l, r, Items.NETHERITE_BOOTS, EquipmentSlotGroup.FEET, "Hài Băng Vực", 1.17, 0.1, TrimMaterials.QUARTZ, TrimPatterns.SPIRE, "Đi êm như ru. Ru trên băng mỏng.", them(Attributes.MOVEMENT_SPEED, 0.08, true), them(Attributes.MOVEMENT_EFFICIENCY, 0.3, false));
			case LOI_DIEU -> vuKhi(l, r, Items.MACE, "Chuỳ Thiên Lôi", 1.12, 1.1, "Sét không đánh hai lần một chỗ. Chuỳ thì có.", them(Attributes.SAFE_FALL_DISTANCE, 4, false));
			case HAI_VUONG -> vuKhi(l, r, Items.TRIDENT, "Đinh Ba Hải Vương", 1.13, 1.1, "Ba mũi: một để đánh, một để dọa, một để xiên cá.", them(Attributes.OXYGEN_BONUS, 2, false), them(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.3, false));
			case THACH_VE -> {
				ItemStack s = mon(l, r, Items.SHIELD, "Khiên Thạch Vệ", "Nặng bằng nửa toà tháp. Nửa kia ở trong lòng bạn.", 3);
				s.set(DataComponents.ATTRIBUTE_MODIFIERS, gan(ItemAttributeModifiers.EMPTY, l, EquipmentSlotGroup.HAND, them(Attributes.ARMOR, 2, false), them(Attributes.ARMOR_TOUGHNESS, 1, false), them(Attributes.KNOCKBACK_RESISTANCE, 0.2, false)));
				yield s;
			}
			case NUOT_SANG -> vuKhi(l, r, Items.NETHERITE_SPEAR, "Thương Tĩnh Lặng", 1.13, 1.1, "Đâm không một tiếng động. Tiếng hét là của người khác.", them(Attributes.SNEAKING_SPEED, 0.3, false), them(Attributes.ATTACK_KNOCKBACK, 0.5, false));
			case DIEM_VUONG -> giap(l, r, Items.NETHERITE_CHESTPLATE, EquipmentSlotGroup.CHEST, "Áo Bào Diêm Vương", 1.18, 0.15, TrimMaterials.REDSTONE, TrimPatterns.SILENCE, "Mặc vào là có quyền gạch tên người khác khỏi sổ nợ.", them(Attributes.BURNING_TIME, -0.6, true), them(Attributes.ATTACK_DAMAGE, 0.05, true));
			case HU_KHONG -> {
				ItemStack s = vuKhi(l, r, Items.NETHERITE_SWORD, "Kiếm Hư Không", 1.15, 1.08, "Nhìn kỹ vào lưỡi kiếm, lưỡi kiếm cũng nhìn kỹ vào bạn.", them(Attributes.ENTITY_INTERACTION_RANGE, 0.5, false));
				s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
				yield s;
			}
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
