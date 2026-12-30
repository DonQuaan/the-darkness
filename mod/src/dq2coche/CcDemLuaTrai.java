package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Đêm lửa trại: đi một chuyến đủ dài rồi cúi người ngồi bên lửa để nhận phước hấp thụ; đứng quanh lửa thì chia đều món đang cầm. */
public final class CcDemLuaTrai implements CoChe {
	/** Phước dài bao nhiêu tick: thêm người cùng ngồi thì lâu hơn, có trần. */
	static int lau(int nguoiKhac, int phut, int themPhut, int toiDa) { return (phut + themPhut * Math.min(nguoiKhac, toiDa)) * 1200; }
	/** Mỗi người bạn được mấy món khi chia; phần lẻ ở lại tay người chia. */
	static int chia(int so, int soBan) { return soBan <= 0 ? 0 : so / (soBan + 1); }
	/** Đứng dậy giữa chừng thì đếm lại từ đầu. */
	static int ngoi(int truoc, boolean dangNgoi) { return dangNgoi ? truoc + 1 : 0; }
	@Override public void mo(KhungCoChe k) {
		int can = k.nguyen("can_ha", 8), giay = k.nguyen("ngoi_giay", 10), phut = k.nguyen("phut", 10), themPhut = k.nguyen("them_phut", 2), toiDa = k.nguyen("toi_da_ban", 3), tran = k.nguyen("tran_gio", 2);
		String ha = k.khoa("ha");
		k.haQuai((p, e, nguon) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e)) return;
			long n = HoSo.docSo(p, ha); if (n >= can) return;
			HoSo.ghiSo(p, ha, n + 1);
			if (n + 1 == can) k.nhanh(p, "Chuyến đi đã đủ dài. Cúi người ngồi bên lửa trại để nhận phước.", ChatFormatting.GOLD);
		});
		k.moiNguoi(20, p -> {
			int[] dem = k.nho(p, "ngoi", () -> new int[1]);
			dem[0] = ngoi(dem[0], p.isShiftKeyDown() && Nhip2.tuGiaoChien(p) >= 200 && !Guc.dangGuc(p) && benLua(p));
			long n = dem[0] == 1 || dem[0] == giay ? HoSo.docSo(p, ha) : 0;
			if (dem[0] == 1 && n >= can) k.nhanh(p, "Đang ngồi bên lửa, giữ cúi người thêm một lát.", ChatFormatting.YELLOW);
			if (dem[0] != giay) return;
			if (n < can) k.nhanh(p, "Lửa ấm, nhưng chuyến đi còn ngắn: " + n + "/" + can + " quái.", ChatFormatting.GRAY);
			else if (k.tranGio(p, "phuoc", 1, tran) == 0) k.nhanh(p, "Giờ này đã nhận đủ phước lửa trại, chơi thêm một lát nhé.", ChatFormatting.YELLOW);
			else {
				int ban = (int) quanhLua(p).stream().filter(q -> q.isShiftKeyDown()).count(), tick = lau(ban, phut, themPhut, toiDa);
				p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, tick, 0)); HoSo.ghiSo(p, ha, 0);
				Chu.chat(p, "Phước lửa trại: thêm 2 tim đệm trong " + tick / 1200 + " phút" + (ban > 0 ? ", lâu hơn nhờ có " + ban + " người ngồi cùng." : "."), ChatFormatting.GOLD);
			}
		});
		k.trang("minecraft:campfire", (p, man) -> {
			long n = HoSo.docSo(p, ha);
			String tin = k.nho(p, "tin", () -> "");
			if (!tin.isEmpty()) man.them(Khoi.dong(tin).mau("yellow"));
			k.quen(p, "tin"); // câu báo của lần bấm trước chỉ hiện một lượt
			man.them(Khoi.thanh("Chuyến đi: " + Math.min(n, can) + "/" + can + " quái đã hạ", (double) n / can));
			man.them(Khoi.dong("Đủ chuyến thì cúi người ngồi cạnh lửa trại " + giay + " giây để nhận 2 tim đệm. Tối đa " + tran + " lần mỗi giờ chơi."));
			man.them(Khoi.dong("Người đang đứng quanh lửa cùng bạn: " + (benLua(p) ? quanhLua(p).size() : 0) + ". Nút dưới đây chia đều món đang cầm cho họ."));
			man.nut("chia", "Chia chiến lợi phẩm đang cầm");
		}, (p, nut) -> {
			if (nut.equals("chia") && !Guc.dangGuc(p)) {
				String tin = chiaDo(p);
				k.quen(p, "tin"); k.nho(p, "tin", () -> tin);
			}
			k.moTrang(p);
		});
	}
	private static String chiaDo(ServerPlayer p) {
		List<ServerPlayer> ban = benLua(p) ? quanhLua(p) : List.of();
		ItemStack tay = p.getMainHandItem();
		int moi = chia(tay.getCount(), ban.size());
		if (moi == 0) return ban.isEmpty() ? "Cần đứng cạnh lửa trại đang cháy, cùng ít nhất một người nữa." : "Cần cầm ít nhất " + (ban.size() + 1) + " món cùng loại để chia.";
		var ten = tay.getHoverName(); int nhan = 0; // gửi nguyên thành phần tên để máy người nhận tự dịch
		for (ServerPlayer q : ban) {
			ItemStack phan = tay.copyWithCount(moi);
			q.getInventory().add(phan);
			int dua = moi - phan.getCount(); // túi người nhận đầy thì phần dư vẫn nằm trên tay người chia
			tay.shrink(dua);
			if (dua > 0 && ++nhan > 0) q.sendSystemMessage(Chu.hien(p.getScoreboardName() + " chia cho bạn " + dua + " ", ChatFormatting.GREEN).append(ten).append(" bên lửa trại."));
		}
		return nhan > 0 ? "Đã chia đều cho " + nhan + " người quanh lửa." : "Túi của những người quanh lửa đã đầy, món đồ vẫn ở tay bạn.";
	}
	private static List<ServerPlayer> quanhLua(ServerPlayer p) { // người đứng quanh cùng một đống lửa
		return p.level().players().stream().filter(q -> q != p && q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q) && q.distanceToSqr(p) <= 36 && benLua(q)).toList();
	}
	static boolean benLua(ServerPlayer p) { return ganKhoi(p, s -> s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)); }
	/** Có khối thoả điều kiện trong tầm với (3 khối ngang) quanh người này. */
	static boolean ganKhoi(ServerPlayer p, Predicate<BlockState> dung) {
		BlockPos o = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-3, -1, -3), o.offset(3, 2, 3))) if (dung.test(p.level().getBlockState(q))) return true;
		return false;
	}
}
