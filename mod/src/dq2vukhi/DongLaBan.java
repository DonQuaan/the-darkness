package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** La Bàn Địa Chí: chỉ hướng công trình 2.0 gần nhất mà người cầm chưa tìm ra. */
public final class DongLaBan implements Dong {
	/** Mã của dòng này trong dq2/dong. */
	private static final String MA = "la_ban", MIEN = "thapdem:mien";
	/** Vệt chỉ hướng sống chừng này tick, vẽ lại mỗi VE tick. */
	private static final int LAU = 160, VE = 10;

	/** nho: [0] lượt chỉ. */
	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		if (!w.dimension().identifier().toString().equals(MIEN)) {
			Chu.nhanh(p, "La bàn chỉ quay khi bạn ở Miền Thắp Đêm", ChatFormatting.GRAY);
			return false;
		}
		if (!Bat.co("nd.congtrinh")) {
			Chu.nhanh(p, "Công trình ở Miền Thắp Đêm chưa mở, la bàn chưa quay", ChatFormatting.GRAY);
			return false;
		}
		if (conLai(Kho2.tatCa("congtrinh"), ma -> HoSo.docSo(p, Mon2.khoa("diachi." + ma))).isEmpty()) {
			Chu.nhanh(p, "Bạn đã tìm ra mọi công trình trong Sổ Địa Chí", ChatFormatting.GOLD);
			return false;
		}
		boolean[] doi = {false}, duoc = {false};
		doi[0] = Noi.noi.hoi(p, w, p.blockPosition(), "", (q, o) -> {
			if (o == null) {
				Chu.nhanh(q, "La bàn chưa bắt được hướng, đi thêm một đoạn rồi thử lại", ChatFormatting.GRAY);
				return;
			}
			duoc[0] = true;
			// trả lời ngay thì khung đặt hồi theo giá trị trả về; trả lời muộn thì phải tự đặt, để lúc dò hụt không mất lượt
			if (doi[0]) ChayDong.HOI.dung(ChayDong.khoaHoi(q.getUUID(), MA), Nhip2.tick(), d.p().nguyen("hoi"));
			chi(d, q, w, o);
		});
		if (doi[0]) Chu.nhanh(p, "Kim la bàn đang quay tìm hướng, đợi một chút", ChatFormatting.GRAY);
		return duoc[0];
	}

	/** Nói hướng rồi vẽ vệt sáng về phía o. */
	private static void chi(Dung d, ServerPlayer p, ServerLevel w, BlockPos o) {
		Chu.chat(p, "La Bàn Địa Chí: " + chiXa(o.getX() - p.getBlockX(), o.getZ() - p.getBlockZ()), ChatFormatting.GOLD);
		DongLaoChem.tieng(w, p.position(), d, 1.0F);
		double[] n = d.nho();
		double luot = ++n[0];
		He he = d.he();
		// sổ chưa biết độ cao của nơi chưa ai tới, nên vệt hạt đi ngang tầm mắt
		double x = o.getX() + 0.5, z = o.getZ() + 0.5;
		DongDoQuang.ve(p, he, new Vec3(x, p.getEyeY() - 0.3, z));
		Nhip2.lap(VE, LAU / VE, i -> {
			if (n[0] != luot || !DongLaoChem.conDuoc(p, w)) return false;
			DongDoQuang.ve(p, he, new Vec3(x, p.getEyeY() - 0.3, z));
			return true;
		});
	}

	// ---- tính toán, thử được ngoài game

	/** Mã các công trình đã có ngoài thế giới mà sổ của người này chưa ghi. */
	static List<String> conLai(Map<String, JsonObject> congTrinh, ToLongFunction<String> daTim) {
		return congTrinh.entrySet().stream().filter(e -> !Json2.co(e.getValue(), "nhap", false) && daTim.applyAsLong(e.getKey()) <= 0).map(Map.Entry::getKey).toList();
	}

	/** Câu chỉ đường tới nơi lệch {dx, dz}; quãng làm tròn tới chục khối. */
	static String chiXa(int dx, int dz) {
		long xa = Math.round(Math.hypot(dx, dz) / 10) * 10;
		return xa < 20 ? "công trình chưa tìm ra ở ngay quanh đây" : "công trình chưa tìm ra ở phía " + DongDoQuang.huong(dx, dz) + ", cách chừng " + xa + " khối";
	}
}
