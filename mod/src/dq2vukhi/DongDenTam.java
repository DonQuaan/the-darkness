package dq2vukhi;

import dq2nen.Chu;
import dq2nen.He;
import dq2nen.KhoiTam;
import dq2nen.Nhip2;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Đèn Tạm: đặt một đốm sáng ở chỗ đang nhìn, tự tan, không tốn đuốc. */
public final class DongDenTam implements Dong {
	/** Số đốm một người đặt được trong một quãng dài bằng tuổi của đốm: khối tạm là của chung cả server. */
	static final int TOI_DA = 16;
	private static final double TAM = 5;

	/** nho[0] là tick mở quãng, nho[1] là số đốm đã đặt trong quãng. Trả true khi còn suất; bên gọi tự cộng khi đặt được. */
	static boolean conSuat(double[] nho, int nay, int lau) {
		if (nho[1] <= 0 || nay < nho[0] || nay - nho[0] >= lau) {
			nho[0] = nay;
			nho[1] = 0;
		}
		return nho[1] < TOI_DA;
	}

	/**
	 * Nhấc đốm sáng của mình trước khi sổ khối tạm tới hạn. Đốm bị đổ nước vào hay múc nước ra đã khác khối lúc đặt, sổ sẽ không trả nó và nó ở lại
	 * mãi. Ô đã bị đặt khối khác đè lên thì chỉ bỏ sổ để người chơi phá lại được.
	 */
	static void tat(ServerLevel w, BlockPos o) {
		if (!KhoiTam.la(w, o)) return;
		if (w.getBlockState(o).is(Blocks.LIGHT)) w.removeBlock(o, false); // còn nước thì ô thành nước, hết nước thì trống
		KhoiTam.go(w, o);
	}

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		if (!p.mayBuild()) return false;
		int lau = d.p().nguyen("lau"), nay = Nhip2.tick();
		if (!conSuat(d.nho(), nay, lau)) {
			Chu.nhanh(p, "Đã đặt " + TOI_DA + " đốm, đợi " + ChayDong.giay((int) d.nho()[0] + lau - nay) + " giây cho bớt tan.", ChatFormatting.GRAY);
			return false;
		}
		BlockPos o = cho(p);
		if (!w.isLoaded(o) || !w.mayInteract(p, o)) return false;
		BlockState cu = w.getBlockState(o);
		boolean nuoc = cu.is(Blocks.WATER) && cu.getFluidState().isSource();
		// hạn của sổ lùi thêm một giây: đốm do nhịp bên dưới tự nhấc, sổ chỉ lo khi server tắt hay chunk ngủ
		if (!(cu.isAir() || nuoc) || !KhoiTam.dat(w, o, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.WATERLOGGED, nuoc), lau + 20, UUID.randomUUID())) {
			Chu.nhanh(p, "Chỗ đó không đặt đốm sáng được.", ChatFormatting.GRAY);
			return false;
		}
		d.nho()[1]++;
		He he = d.he();
		w.sendParticles(he.hat(), o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 8, 0.15, 0.15, 0.15, 0.01);
		w.playSound(null, o, he.tieng(), SoundSource.PLAYERS, 0.6f, 1.8f);
		// khối đèn vô hình nên phải nhả hạt đều để thấy đốm ở đâu và khi nào hết
		int lan = lau / 10;
		Nhip2.lap(10, lan, i -> {
			if (!w.isLoaded(o)) return true;
			if (!KhoiTam.la(w, o)) return false;
			if (i == lan - 1 || !w.getBlockState(o).is(Blocks.LIGHT)) {
				tat(w, o);
				return false;
			}
			w.sendParticles(he.hat(), o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 1, 0.08, 0.08, 0.08, 0);
			return true;
		});
		return true;
	}

	/** Sát mặt khối đang nhìn; không nhìn vào khối nào thì ba ô trước mặt. */
	private static BlockPos cho(ServerPlayer p) {
		HitResult h = p.pick(TAM, 1, false);
		if (h instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) return b.getBlockPos().relative(b.getDirection());
		Vec3 v = p.getEyePosition().add(p.getViewVector(1).scale(3));
		return BlockPos.containing(v);
	}
}
