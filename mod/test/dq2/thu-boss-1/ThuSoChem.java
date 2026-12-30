package dqboss;

import chung.Kiem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Số chờ đợi của dòng 13, phép lọc phần cộng chỉ số lính và cách dòng 5 đọc khối của bệ. Các số 12,0 và 8,4 khớp đòn đo trên máy thử của thân không Enemy và của witch khi bỏ phần cấp quái. */
public class ThuSoChem {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.gan("chem 10, kho, mot minh", DlThu2A.chemMong(10, Difficulty.HARD, 0.8, 1, 20), 12, 0.001);
		Kiem.gan("chem 7, kho, mot minh", DlThu2A.chemMong(7, Difficulty.HARD, 0.8, 1, 20), 8.4, 0.001);
		Kiem.gan("bac kho 2 cua than Enemy", DlThu2A.chemMong(10, Difficulty.HARD, 0.8, 1.08, 20), 12.96, 0.001);
		Kiem.gan("do kho de tinh truoc he so mot minh", DlThu2A.chemMong(10, Difficulty.EASY, 0.8, 1, 20), 4.8, 0.001);
		Kiem.gan("khong qua mau dang co", DlThu2A.chemMong(30, Difficulty.HARD, 0.8, 1, 20), 20, 0.001);
		Kiem.dung("cap quai cua Runeforged bi bat", !DlThu2A.cuaGameHayMod("runeforged:monster_level_attack_damage"), "runeforged");
		Kiem.dung("do cam tay va net cua mod duoc qua", DlThu2A.cuaGameHayMod("minecraft:base_attack_damage") && DlThu2A.cuaGameHayMod("dq2:net_dem_danh"), "minecraft, dq2");
		docKhoi("trang thai mac dinh", Blocks.MAGMA_BLOCK.defaultBlockState());
		docKhoi("bang xanh", Blocks.BLUE_ICE.defaultBlockState());
		docKhoi("trang thai khac mac dinh", Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		Kiem.xong();
	}

	/** Ghi rồi đọc bằng đúng bộ mã của game: trạng thái mặc định thành chuỗi trơn, còn lại thành bảng, đọc ra phải đúng khối. */
	private static void docKhoi(String y, BlockState s) {
		CompoundTag the = new CompoundTag();
		the.store("block_state", BlockState.CODEC, s);
		BlockState ra = the.read("block_state", BlockState.CODEC).orElse(null);
		Block khoi = ra == null ? null : ra.getBlock();
		Kiem.dung(y + " doc ra dung khoi", khoi == s.getBlock(), the.get("block_state"));
	}
}
