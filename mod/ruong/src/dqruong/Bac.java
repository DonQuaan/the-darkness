package dqruong;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.material.MapColor;

/** Bốn bậc rương, xếp từ thấp lên cao. Luôn 6 hàng để vừa mọi cỡ GUI; thêm sức chứa bằng cột. */
enum Bac {
	SAT("iron_chest", 9, 6, MapColor.METAL, BlockSoundSets.IRON),
	VANG("gold_chest", 12, 6, MapColor.GOLD, BlockSoundSets.METAL),
	KIM_CUONG("diamond_chest", 15, 6, MapColor.DIAMOND, BlockSoundSets.METAL),
	NETHERITE("netherite_chest", 18, 1200, MapColor.COLOR_BLACK, BlockSoundSets.NETHERITE_BLOCK);

	static final int HANG = 6;
	final String id;
	final int cot;
	final float chongNo;
	final MapColor mau;
	final ResourceKey<BlockSoundSet> am;
	RuongBlock khoi;
	Item vatPham;
	MenuType<RuongMenu> menu;

	Bac(String id, int cot, float chongNo, MapColor mau, ResourceKey<BlockSoundSet> am) {
		this.id = id;
		this.cot = cot;
		this.chongNo = chongNo;
		this.mau = mau;
		this.am = am;
	}

	int soO() {
		return cot * HANG;
	}

	// Kích thước màn hình: ve.py vẽ nền theo đúng các công thức này.
	// Giới hạn đã biết: netherite rộng 338, GUI hẹp nhất 320 (riêng 18 cột ô đã 324) nên ở cỡ đó khung hai bên bị cắt 9 px,
	// cột ngoài cùng lệch 1 px; hạ GUI scale một nấc là hết.
	int rong() {
		return Math.max(cot * 18 + 14, 176);
	}

	int ruongX() {
		return (rong() - cot * 18) / 2 + 1;
	}

	int tuiX() {
		return (rong() - 162) / 2 + 1;
	}
}
