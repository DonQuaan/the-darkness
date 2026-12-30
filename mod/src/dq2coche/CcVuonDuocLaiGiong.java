package dq2coche;

import dq2nen.*;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Vườn dược lai giống (CC-190): gặt cây dược chín mọc cạnh cây dược khác loại cũng chín là một lần lai, cây vừa gặt làm mẹ. */
public final class CcVuonDuocLaiGiong implements CoChe {
	private static final List<String> CAY = List.of("beetroots", "carrots", "potatoes");
	private static final String[] TEN = {"Củ dền", "Cà rốt", "Khoai tây"}, KHANG = {"chảy máu", "buốt", "choáng"}, HINH = {"beetroot", "carrot", "potato"};

	/** Cha đã thuần thì con tiến xa hơn: cứ 20 % kháng của cha thêm 1 điểm. */
	static int buocLai(int buoc, int khangCha) { return buoc + Math.max(0, khangCha) / 20; }
	/** Giống mẹ tăng buoc (không quá toiDa); tổng ba giống vượt tong thì bớt dần ở giống khác đang cao nhất. */
	static int[] lai(int[] cu, int me, int buoc, int toiDa, int tong) {
		int[] m = cu.clone();
		m[me] = Math.min(toiDa, m[me] + buoc);
		for (int du = m[0] + m[1] + m[2] - tong; du > 0; du--) {
			int lon = (me + 1) % 3, kia = (me + 2) % 3;
			if (m[kia] > m[lon]) lon = kia;
			if (m[lon] <= 0) break;
			m[lon]--;
		}
		return m;
	}

	@Override
	public void mo(KhungCoChe k) {
		double tiLe = k.so("ti_le", 0.25);
		int chac = k.nguyen("chac", 6), tran = k.nguyen("tran_gio", 4), buoc = k.nguyen("buoc", 4), toiDa = k.nguyen("toi_da", 40), tong = k.nguyen("tong", 60);
		k.phaKhoi((p, o, cu) -> {
			int me = chin(cu);
			int cha = me < 0 ? -1 : chaKe(p, o, me);
			if (cha < 0) return;
			int[] kh = doc(k, p);
			if (kh[me] >= toiDa) {
				k.nhanh(p, TEN[me] + " đã thuần hết mức.", ChatFormatting.GRAY);
				return;
			}
			long truot = HoSo.docSo(p, k.khoa("xui"));
			if (!Mon2.trung(p.getRandom().nextDouble(), tiLe, truot, chac)) {
				HoSo.ghiSo(p, k.khoa("xui"), truot + 1);
				k.nhanh(p, "Đã thụ phấn, hạt lần này chưa hơn giống cũ.", ChatFormatting.GRAY);
				return;
			}
			if (k.tranGio(p, "lai", 1, tran) == 0) {
				k.nhanh(p, "Giờ chơi này vườn đã cho đủ giống mới.", ChatFormatting.GRAY);
				return;
			}
			HoSo.ghiSo(p, k.khoa("xui"), 0);
			int[] moi = lai(kh, me, buocLai(buoc, kh[cha]), toiDa, tong);
			for (int i = 0; i < 3; i++) HoSo.ghiSo(p, k.khoa("kh" + i), moi[i]);
			String dong = "Đời " + HoSo.congSo(p, k.khoa("doi"), 1) + ": " + TEN[me] + " (mẹ) và " + TEN[cha] + " (cha), kháng " + KHANG[me] + " " + kh[me] + " % lên " + moi[me] + " %";
			HoSo.ghiChu(p, k.khoa("phahe"), CcQuanRuouCoKhachKeTin.nhoThem(HoSo.docChu(p, k.khoa("phahe")), dong, 8));
			Chu.chat(p, "Vườn dược ra giống mới. " + dong + ".", ChatFormatting.GREEN);
		});
		k.trang("minecraft:beetroot_seeds", (p, man) -> {
			man.them(Khoi.dong("Trồng hai loại dược xen nhau rồi gặt lúc cả hai đã chín. Cây bạn gặt là mẹ: giống của nó kháng thêm."));
			man.them(Khoi.dong("Ba giống cộng lại tối đa " + tong + " %, giống này lên thì giống khác bớt. Kháng giúp trà cùng loại đỡ tốt hơn.").mau("gray"));
			int[] kh = doc(k, p);
			for (int i = 0; i < 3; i++) man.them(Khoi.thanh(TEN[i] + ": kháng " + KHANG[i] + " " + kh[i] + " %", kh[i] / (double) toiDa).mon("minecraft:" + HINH[i]));
			String phaHe = HoSo.docChu(p, k.khoa("phahe"));
			if (!phaHe.isEmpty()) for (String d : phaHe.split("\n")) man.them(Khoi.muc(d));
		}, (p, nut) -> {});
	}

	private static int[] doc(KhungCoChe k, ServerPlayer p) {
		return new int[] {(int) HoSo.docSo(p, k.khoa("kh0")), (int) HoSo.docSo(p, k.khoa("kh1")), (int) HoSo.docSo(p, k.khoa("kh2"))};
	}
	/** Loại cây dược nếu khối này là cây dược đã chín, -1 nếu không. */
	private static int chin(BlockState s) {
		return s.getBlock() instanceof CropBlock c && c.isMaxAge(s) ? CAY.indexOf(BuiltInRegistries.BLOCK.getKey(c).getPath()) : -1;
	}

	private static int chaKe(ServerPlayer p, BlockPos o, int me) {
		for (Direction h : Direction.Plane.HORIZONTAL) {
			int j = chin(p.level().getBlockState(o.relative(h)));
			if (j >= 0 && j != me) return j;
		}
		return -1;
	}
}
