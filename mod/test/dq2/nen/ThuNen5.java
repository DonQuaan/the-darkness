package dq2nen;

import chung.Kiem;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/** Vòng chuyển tiếp: phễu không đưa món 2.0 vào lò nung, máy chế tạo. Ngoài game không có mixin nên thử luật, hàm bị chen và đường đi của phễu. */
public class ThuNen5 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(x -> x.apply());

		ItemStack thuong = new ItemStack(Items.BLAZE_ROD), mon = thuong.copy(), khac = thuong.copy();
		CompoundTag dq2 = new CompoundTag(), goc = new CompoundTag(), la = new CompoundTag();
		dq2.putString("m", "bai_thu");
		goc.put("dq2", dq2);
		la.putString("ten", "do cua datapack khac");
		mon.set(DataComponents.CUSTOM_DATA, CustomData.of(goc));
		khac.set(DataComponents.CUSTOM_DATA, CustomData.of(la));
		Kiem.dung("mon 2.0 khong vao may", !Mon2.vaoMayDuoc(true, mon), "");
		Kiem.dung("do thuong, do co dau khac van vao", Mon2.vaoMayDuoc(true, thuong) && Mon2.vaoMayDuoc(true, khac), "");
		Kiem.dung("game da tu choi thi van tu choi", !Mon2.vaoMayDuoc(false, thuong) && !Mon2.vaoMayDuoc(false, mon), "");

		// đối chứng: game gốc cho món ấy vào, và phễu hỏi đúng hàm canPlaceItem mà mixin chen vào
		for (Container may : List.of(new FurnaceBlockEntity(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()), new CrafterBlockEntity(BlockPos.ZERO, Blocks.CRAFTER.defaultBlockState()))) {
			Kiem.dung("game goc cho pheu dua mon 2.0 vao " + may.getClass().getSimpleName(), HopperBlockEntity.addItem(null, may, mon.copy(), null).isEmpty() && !may.isEmpty(), "");
		}
		Container tuChoi = new net.minecraft.world.SimpleContainer(3) {
			@Override
			public boolean canPlaceItem(int o, ItemStack s) {
				return Mon2.vaoMayDuoc(true, s);
			}
		};
		Kiem.dung("canPlaceItem tu choi thi mon con nguyen o pheu", HopperBlockEntity.addItem(null, tuChoi, mon.copy(), null).getCount() == 1 && tuChoi.isEmpty(), "");

		String ham = "canPlaceItem"; // tên hàm ghi trong MayTuDongMixin, phải nằm ngay trong hai lớp này chứ không phải thừa kế
		for (Class<?> c : List.of(AbstractFurnaceBlockEntity.class, CrafterBlockEntity.class)) {
			Kiem.dung("ham bi chen co that trong " + c.getSimpleName(), c.getDeclaredMethod(ham, int.class, ItemStack.class).getReturnType() == boolean.class, ham);
		}
		Path khai = Path.of(System.getProperty("dq2.res")).resolve("../../dq2.mixins.json").normalize();
		String ds = JsonParser.parseString(Files.readString(khai)).getAsJsonObject().get("mixins").toString();
		Kiem.dung("mixin da khai trong dq2.mixins.json", ds.contains("\"MayTuDongMixin\""), ds);
		Kiem.xong();
	}
}
