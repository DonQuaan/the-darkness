package dq2vukhi;

import dq2nen.Chu;
import dq2nen.KhoiTam;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Đào Rộng: đào một ô thì vỡ cả mặt vuông quay về phía người đào; ngồi thì đào một ô. */
public final class DongDaoRong implements Dong {
	/** Trục vuông góc với mặt khối mà tia nhìn đi vào: 0 là x, 1 là y, 2 là z. */
	static int truc(Vec3 mat, Vec3 huong, BlockPos o) {
		double[] e = {mat.x, mat.y, mat.z}, h = {huong.x, huong.y, huong.z};
		int[] q = {o.getX(), o.getY(), o.getZ()};
		int ra = 1;
		double muon = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < 3; i++) {
			if (Math.abs(h[i]) < 1e-9) continue;
			// tia vào khối ở mặt nó chạm sau cùng trong ba cặp mặt
			double vao = Math.min((q[i] - e[i]) / h[i], (q[i] + 1 - e[i]) / h[i]);
			if (vao > muon) {
				muon = vao;
				ra = i;
			}
		}
		return ra;
	}

	/** Các ô còn lại của mặt vuông cạnh canh quanh o. */
	static List<BlockPos> matVuong(BlockPos o, int truc, int canh) {
		List<BlockPos> ra = new ArrayList<>();
		int tu = -(canh - 1) / 2;
		for (int a = tu; a < tu + canh; a++) for (int b = tu; b < tu + canh; b++) {
			if (a == 0 && b == 0) continue;
			ra.add(truc == 0 ? o.offset(0, a, b) : truc == 1 ? o.offset(a, 0, b) : o.offset(a, b, 0));
		}
		return ra;
	}

	/** Ô kề được đào theo: đúng đồ nghề, không chứa đồ, phá được, không cứng quá ba lần ô đã đào. */
	static boolean vua(float cung, float cungGoc, boolean dungDo, boolean coRuot) {
		return dungDo && !coRuot && cung >= 0 && cung <= Math.max(cungGoc, 1) * 3;
	}

	/** Món không có độ bền, hoặc còn hơn một điểm. */
	static boolean conBen(int ben, int hong) {
		return ben <= 0 || ben - hong > 1;
	}

	/** Còn cầm đúng món đó và nó chưa sắp gãy; sắp gãy thì báo cho người chơi biết vì sao dừng. */
	static boolean conPhaDuoc(Dung d) {
		ServerPlayer p = d.nguoi();
		ItemStack s = d.mon();
		if (p.getMainHandItem() != s || s.isEmpty()) return false;
		if (conBen(s.getMaxDamage(), s.getDamageValue())) return true;
		Chu.nhanh(p, "Đồ nghề sắp gãy nên dừng ở đây. Đem sửa đã.", ChatFormatting.YELLOW);
		return false;
	}

	/** Phá bằng đúng đường người chơi tự phá: rơi đồ, hao độ bền, bị chặn ở khu bảo vệ, không đụng khối tạm. */
	static void pha(ServerPlayer p, BlockPos o) {
		ServerLevel w = p.level();
		if (w.isLoaded(o) && w.mayInteract(p, o) && !KhoiTam.la(w, o)) p.gameMode.destroyBlock(o.immutable());
	}

	/** Ô s có được tính khi vừa đào ô cu: đồ đào thì theo đúng đồ nghề; món không phải đồ đào (chổi) chỉ lan trong đúng loại khối vừa đào. */
	static boolean hopDo(ItemStack mon, BlockState s, BlockState cu) {
		if (s.isAir()) return false;
		if (!mon.has(DataComponents.TOOL)) return s.is(cu.getBlock()) && !s.requiresCorrectToolForDrops();
		return mon.getDestroySpeed(s) > 1 && (!s.requiresCorrectToolForDrops() || mon.isCorrectToolForDrops(s));
	}

	@Override
	public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
		ServerPlayer p = d.nguoi();
		// đào cỏ, đuốc bằng cuốc thì không lan sang đá bên cạnh
		if (p.isShiftKeyDown() || !hopDo(d.mon(), cu, cu)) return;
		ServerLevel w = p.level();
		float goc = cu.getDestroySpeed(w, o);
		if (goc <= 0) return; // khối đụng là vỡ (cỏ, đuốc) không kéo theo ô nào
		for (BlockPos q : matVuong(o.immutable(), truc(p.getEyePosition(), p.getViewVector(1), o), d.p().nguyen("canh"))) {
			if (!w.isLoaded(q)) continue;
			BlockState s = w.getBlockState(q);
			if (!vua(s.getDestroySpeed(w, q), goc, hopDo(d.mon(), s, cu), s.hasBlockEntity())) continue;
			if (!conPhaDuoc(d)) return;
			pha(p, q);
		}
	}
}
