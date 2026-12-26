package dqlinh;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Nhận loại hồn của món đồ. Chỉ đọc, không sửa dữ liệu vật phẩm. */
final class MonLinh {
	private static final EquipmentSlot[] GIAP = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private MonLinh() {}

	/** null nếu món không mang hồn. Dấu dq_boss lạ thì xét như món thường. */
	static LoaiLinh loai(ItemStack s) {
		if (s.isEmpty()) return null;
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		if (d != null) {
			LoaiLinh l = LoaiLinh.theoMa(d.copyTag().getStringOr("dq_boss", ""));
			if (l != null && l.huyenThoai()) return l;
		}
		if (s.getItem() instanceof ProjectileWeaponItem) return LoaiLinh.THUONG_XA;
		if (s.has(DataComponents.BLOCKS_ATTACKS) || laGiap(s)) return LoaiLinh.THUONG_GIAP;
		return coThuocTinh(s, Attributes.ATTACK_DAMAGE) ? LoaiLinh.THUONG_GAN : null;
	}

	/** Vũ khí gây đòn của chính người này (tên bắn ra giữ đúng cung); không phải đòn của họ thì rỗng. */
	static ItemStack vuKhi(ServerPlayer p, DamageSource nguon) {
		if (nguon == null || nguon.getEntity() != p) return ItemStack.EMPTY;
		if (Chieu.dangChieu) return Chieu.vuKhiChieu; // đòn chiêu không mang món đang cầm
		ItemStack s = nguon.getWeaponItem();
		return s == null ? ItemStack.EMPTY : s;
	}

	/**
	 * Các loại đang mang, mỗi loại một lần: vũ khí gây đòn, khiên, món tay kia, 4 ô giáp.
	 * nguon null (không gắn với đòn nào) thì tính món tay chính.
	 */
	static Set<LoaiLinh> dangMang(ServerPlayer p, DamageSource nguon) {
		Set<LoaiLinh> ra = EnumSet.noneOf(LoaiLinh.class);
		themCam(ra, nguon == null ? p.getMainHandItem() : vuKhi(p, nguon));
		if (p.getMainHandItem().has(DataComponents.BLOCKS_ATTACKS)) themCam(ra, p.getMainHandItem());
		themCam(ra, p.getOffhandItem());
		for (EquipmentSlot o : GIAP) {
			LoaiLinh l = loai(p.getItemBySlot(o));
			if (l != null) ra.add(l);
		}
		return ra;
	}

	/** Món cầm trên tay: giáp thường chỉ tính khi đang mặc. */
	private static void themCam(Set<LoaiLinh> ra, ItemStack s) {
		LoaiLinh l = loai(s);
		if (l == null || l == LoaiLinh.THUONG_GIAP && !s.has(DataComponents.BLOCKS_ATTACKS)) return;
		ra.add(l);
	}

	private static boolean laGiap(ItemStack s) {
		var mac = s.get(DataComponents.EQUIPPABLE);
		return mac != null && mac.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR && coThuocTinh(s, Attributes.ARMOR);
	}

	private static boolean coThuocTinh(ItemStack s, Object thuocTinh) {
		for (var e : s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers()) {
			if (e.attribute().equals(thuocTinh)) return true;
		}
		return false;
	}
}
