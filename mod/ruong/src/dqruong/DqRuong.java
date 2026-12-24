package dqruong;

import java.util.Arrays;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Rương sắt, vàng, kim cương, netherite. Không mixin, không đụng rương khác. */
public final class DqRuong implements ModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqruong");
	static BlockEntityType<RuongBlockEntity> loai;

	static Identifier ma(String ten) {
		return Identifier.fromNamespaceAndPath("dqruong", ten);
	}

	@Override
	public void onInitialize() {
		for (Bac b : Bac.values()) {
			var khoi = ResourceKey.create(Registries.BLOCK, ma(b.id));
			b.khoi = Registry.register(BuiltInRegistries.BLOCK, khoi, new RuongBlock(b,
				BlockBehaviour.Properties.of().setId(khoi).mapColor(b.mau).strength(3.0F, b.chongNo).sound(b.am).noOcclusion()));
			var mon = ResourceKey.create(Registries.ITEM, ma(b.id));
			var tinh = new Item.Properties().setId(mon).useBlockDescriptionPrefix();
			if (b == Bac.NETHERITE) tinh.fireResistant();
			var vp = new RuongItem(b, tinh);
			vp.registerBlocks(Item.BY_BLOCK, vp);
			b.vatPham = Registry.register(BuiltInRegistries.ITEM, mon, vp);
			b.menu = Registry.register(BuiltInRegistries.MENU, ma(b.id),
				new ExtendedMenuType<>((id, tui, du) -> new RuongMenu(b, id, tui), StreamCodec.unit(Unit.INSTANCE)));
		}
		loai = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ma("ruong"),
			FabricBlockEntityTypeBuilder.create(RuongBlockEntity::new, Arrays.stream(Bac.values()).map(b -> b.khoi).toArray(Block[]::new)).build());
		var tab = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("functional_blocks"));
		CreativeModeTabEvents.modifyOutputEvent(tab).register(ra -> ra.insertAfter(Items.CHEST, Arrays.stream(Bac.values()).map(b -> b.vatPham).toArray(Item[]::new)));
		CommandRegistrationCallback.EVENT.register((d, r, moiTruong) -> TuKiem.lenh(d));
	}
}
