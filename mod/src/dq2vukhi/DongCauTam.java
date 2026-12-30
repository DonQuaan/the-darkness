package dq2vukhi;

import dq2nen.Chu;
import dq2nen.He;
import dq2nen.KhoiTam;
import dq2nen.Nhip2;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Cầu Tạm: trải cầu kính sáng ngang tầm chân theo hướng đang nhìn; trước khi tan thì nhả hạt và kêu. */
public final class DongCauTam implements Dong {
	/** Số tick báo trước khi cầu tan: ba lần hạt và tiếng, cách nhau 15 tick. */
	private static final int BAO = 60;

	/** Tầng đặt cầu: đứng thì mặt cầu ngang chân (đứng trên khối thấp hơn một chút cũng vậy), trên không thì mặt cầu không được cao hơn chân. */
	static int tang(double y, boolean dungDat) {
		return (int) Math.floor(dungDat ? y + 0.2 : y) - 1;
	}

	/** Ô dưới chân rồi dai ô về phía trước. */
	static List<BlockPos> duong(int x, int y, int z, int dx, int dz, int dai) {
		List<BlockPos> ra = new ArrayList<>(dai + 1);
		for (int i = 0; i <= dai; i++) ra.add(new BlockPos(x + dx * i, y, z + dz * i));
		return ra;
	}

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		if (!p.mayBuild()) return false;
		Direction h = p.getDirection();
		int lau = d.p().nguyen("lau");
		UUID chu = UUID.randomUUID();
		BlockState kinh = Blocks.STAINED_GLASS.white().defaultBlockState();
		List<BlockPos> da = new ArrayList<>(), den = new ArrayList<>();
		int i = 0;
		for (BlockPos o : duong(p.getBlockX(), tang(p.getY(), p.onGround()), p.getBlockZ(), h.getStepX(), h.getStepZ(), d.p().nguyen("dai"))) {
			boolean sang = i++ % 4 == 1;
			// không bọc kính quanh người hay quái đang đứng ở ô đó
			if (!w.isLoaded(o) || !w.mayInteract(p, o) || !w.getEntitiesOfClass(LivingEntity.class, new AABB(o), e -> e != p).isEmpty()) continue;
			if (!KhoiTam.dat(w, o, kinh, lau, chu)) continue;
			da.add(o);
			// đèn nằm dưới mặt cầu, không chiếm chỗ người đi
			if (sang && w.getBlockState(o.below()).isAir() && KhoiTam.dat(w, o.below(), Blocks.LIGHT.defaultBlockState(), lau, chu)) den.add(o.below());
		}
		if (da.isEmpty()) {
			Chu.nhanh(p, "Phía trước không còn chỗ trống để trải cầu.", ChatFormatting.GRAY);
			return false;
		}
		He he = d.he();
		for (BlockPos o : da) w.sendParticles(he.hat(), o.getX() + 0.5, o.getY() + 1.05, o.getZ() + 0.5, 2, 0.3, 0, 0.3, 0);
		w.playSound(null, p.blockPosition(), he.tieng(), SoundSource.PLAYERS, 1, 1.4f);
		Nhip2.sau(lau - BAO, () -> Nhip2.lap(15, 3, lan -> {
			boolean keu = false;
			for (BlockPos o : da) {
				if (!w.isLoaded(o) || !KhoiTam.la(w, o)) continue;
				w.sendParticles(he.hat(), o.getX() + 0.5, o.getY() + 1.1, o.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
				if (!keu) w.playSound(null, o, he.tieng(), SoundSource.PLAYERS, 0.7f, 0.6f + 0.2f * lan);
				keu = true;
			}
			// đèn tắt ngay trước khi cầu tan, để không đốm nào sót lại
			if (lan == 2) for (BlockPos o : den) if (w.isLoaded(o)) DongDenTam.tat(w, o);
			return keu;
		}));
		return true;
	}
}
