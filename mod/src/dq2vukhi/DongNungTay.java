package dq2vukhi;

import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Nung Tay: đào quặng sắt, vàng, đồng hay mảnh vỡ cổ đại thì một phần quặng rơi ra đã nung sẵn.
 * Phần lẻ cộng dồn sang lần đào sau (không may rủi). Lụa Chạm rơi khối quặng nên giữ nguyên.
 */
public final class DongNungTay implements Dong {
	/** Dấu trên vật rơi đã xét, để khối đào cạnh nhau không nung hai lần một chồng. */
	private static final String DA_XET = "dq2.nung";

	@Override
	public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
		if (!laQuang(cu)) return;
		ServerLevel w = d.nguoi().level();
		BlockPos cho = o.immutable();
		double[] nho = d.nho();
		double phan = d.p().so("phan");
		// lúc móc này chạy vật phẩm chưa rơi ra, đợi sang nhịp sau
		Nhip2.sau(1, () -> nung(w, cho, nho, phan, d));
	}

	private static void nung(ServerLevel w, BlockPos o, double[] nho, double phan, Dung d) {
		if (!w.isLoaded(o)) return;
		List<ItemEntity> roi = w.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(0.75),
			e -> DongHutDo.moiRoi(e) && !e.entityTags().contains(DA_XET));
		boolean xong = false;
		for (ItemEntity e : roi) {
			ItemStack s = e.getItem();
			Item thanh = thanh(s.getItem());
			// món mang tên hay dữ liệu riêng thì để yên
			if (thanh == null || !s.getComponentsPatch().isEmpty()) continue;
			e.addTag(DA_XET);
			int so = s.getCount(), n = chia(nho, so, phan);
			if (n <= 0) continue;
			xong = true;
			if (n >= so) {
				e.setItem(new ItemStack(thanh, so));
				continue;
			}
			e.setItem(s.copyWithCount(so - n));
			ItemEntity moi = new ItemEntity(w, e.getX(), e.getY(), e.getZ(), new ItemStack(thanh, n));
			moi.setDefaultPickUpDelay();
			moi.addTag(DA_XET);
			w.addFreshEntity(moi);
		}
		if (!xong) return;
		DongLaoChem.hat(w, ParticleTypes.FLAME, Vec3.atCenterOf(o), 8, 0.25);
		DongLaoChem.tieng(w, Vec3.atCenterOf(o), d, 1.6F);
	}

	static boolean laQuang(BlockState s) {
		return s.is(BlockTags.IRON_ORES) || s.is(BlockTags.GOLD_ORES) || s.is(BlockTags.COPPER_ORES) || s.is(Blocks.ANCIENT_DEBRIS);
	}

	/** Thứ có được khi nung món rơi từ quặng; null là không nung. */
	static @Nullable Item thanh(Item tho) {
		if (tho == Items.RAW_IRON) return Items.IRON_INGOT;
		if (tho == Items.RAW_GOLD) return Items.GOLD_INGOT;
		if (tho == Items.RAW_COPPER) return Items.COPPER_INGOT;
		return tho == Items.ANCIENT_DEBRIS ? Items.NETHERITE_SCRAP : null;
	}

	// ---- tính toán, thử được ngoài game

	/** Trong "so" món thì nung mấy món; phần lẻ giữ ở nho[0] cho lần sau nên về lâu dài đúng tỉ lệ. */
	static int chia(double[] nho, int so, double phan) {
		if (so <= 0 || !(phan > 0)) return 0;
		double tong = nho[0] + so * Math.min(1, phan);
		int n = (int) Math.min(so, Math.floor(tong + 1e-9));
		nho[0] = Math.clamp(tong - n, 0, 1);
		return n;
	}
}
